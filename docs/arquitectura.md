# Arquitectura

Decisiones registradas en [decisiones/](decisiones/):
- [0001](decisiones/0001-android-kotlin.md): App Android en Kotlin.
- [0002](decisiones/0002-motor-3d.md): Kotlin nativo con Jetpack Compose + SceneView (Filament) para el 3D.
- [0003](decisiones/0003-backend-firebase-cloud-run.md): Firebase Blaze (alerta de presupuesto en \$1) + Cloud Run en Kotlin/JVM.

## Componentes principales

```text
Cliente Android (Kotlin + Jetpack Compose + SceneView/Filament)
  ├── UI 2D / menús retro / chat / comercio / tutorial / accesibilidad
  ├── Render 3D tipo juguete (cámara fija, doble toque para acercar)
  ├── Almacenamiento local (partidas offline + cola de XP/logros, con migraciones y copia de seguridad de Android)
  ├── Crashlytics (informe de cierres, sin datos personales)
  └── core (módulo Kotlin puro, compartido)
        ▲
        │ (online: comandos HTTPS / lectura en vivo Firestore)
        ▼
Backend (Firebase Blaze + Cloud Run en Kotlin/JVM)
  ├── Firebase Auth (Google Sign-In vía Credential Manager)
  ├── Firestore (estado público, PlayerGameView filtrada, chat, amigos, ranking)
  ├── Realtime Database (solo presencia: un registro por conexión y hora de la última desconexión, con onDisconnect)
  ├── Cloud Run (Ktor + core: valida comandos, RNG, estado oculto, IA; máximo 2 instancias)
  ├── Cloud Tasks (timers de hasta 24 h: turno, descarte, voto de pausa, ofertas de la compu en vivo)
  ├── Cloud Scheduler (barrido por minuto: señal de vida, vencimientos perdidos y plazos largos)
  ├── FCM (notificaciones push gratis: turno, descarte, invitaciones, propuesta de reanudar pausa y, por turnos, ofertas)
  ├── Firebase Hosting (latest.json para actualizar APK + assetlinks.json / web de invitación)
  └── Corte de gasto (presupuesto → Pub/Sub → función que desactiva la facturación)
```

## Cómo responde a las preguntas clave
- **¿Dónde viven las reglas del juego?** En el módulo `core` (Kotlin puro, sin dependencias de Android), compartido entre el cliente (modo offline y tests) y el servidor en Cloud Run (modo online). No se duplican reglas.
- **¿Cómo se sortean dados y mazos sin trampas?** En partidas online, **solo** en Cloud Run. El estado completo (`ServerGameState`) se guarda en una colección privada inaccesible al cliente; cada jugador recibe una proyección filtrada (`PlayerGameView`) donde solo ve sus propias cartas y la cantidad de cartas de los demás.
- **¿Cómo se manejan los relojes y timeouts con la app cerrada?** Cloud Tasks programa la ejecución exacta al `deadlineAt` de cada turno/descarte/voto de pausa y llama a Cloud Run. Cada tarea lleva el `turnId` y el `deadlineAt` que vence: si la partida ya no está en ese turno, la tarea no hace nada. El plazo se guarda en la partida y se revisa con un barrido, así que perder una tarea no la congela (ver abajo). Si el servidor estuvo caído, al volver no castiga los turnos que vencieron durante la caída y le da al jugador activo un nuevo `deadlineAt` ([diseño §3](diseno.md#desconexión-y-vencimiento-de-tiempo)).
- **¿Qué pasa si se pierde un vencimiento?** Guardar la jugada (Firestore) y crear la tarea (Cloud Tasks) no se pueden hacer en una sola transacción, así que una caída entre las dos dejaría el turno sin reloj. Por eso manda Firestore: cada partida o lobby guarda `nextDeadlineAt` y `deadlineKind` **en la misma transacción** que la jugada, y la tarea es solo el despertador. Cloud Scheduler llama cada minuto a un **barrido** que busca lo que tiene `nextDeadlineAt` vencido hace más de 1 minuto y lo procesa por el mismo camino que la tarea, sin repetir nada. Los plazos largos (24 h del lobby, 30 días de pausa) usan solo el barrido, porque Cloud Tasks no acepta más de 30 días. Si una jugada llega después del plazo y antes que la tarea, en la misma transacción se cierra lo vencido y se rechaza la jugada con `TIME_OVER`.
- **¿Cómo se sabe que el servidor estuvo caído?** Hay tres señales, y con cualquiera no hay castigo:
  1. **Hueco en la señal de vida:** cada barrido escribe `system/heartbeat`. Si entre dos señales pasaron 3 minutos o más, la caída queda anotada en ese mismo documento, con inicio y fin (las últimas 50). Al vencer un turno se mira si alguna se cruza con él. El vencimiento revisa antes la última señal, por si llega antes que el primer barrido después de la caída.
  2. **Vencimiento tardío:** se procesa más de 1 minuto después de `deadlineAt`.
  3. **Error propio:** en los 2 minutos previos quedó anotado en la partida un error al procesar una jugada de ese jugador (`GameClock.errors`). Vale una vez por turno, para que un error que se repite no trabe la partida.

  La partida guarda qué caídas ya compensó en ese turno (`GameClock.compensated`), para no regalar tiempo dos veces.
- **¿Cómo se sabe quién está conectado?** Firestore no tiene presencia, así que se usa Firebase Realtime Database solo para eso: al abrir la sala o la partida, que comparten el identificador, la app agrega un registro propio en `/presence/{sala}/{nombre}/connections/{connId}`. Va por nombre porque los uid no salen del servidor: él anota en `/rooms/{sala}/{uid}` con qué nombre entró cada uno, y las reglas (`database.rules.json`) solo dejan avisar con ese nombre y mirar las salas propias. Antes de escribirlo registra `onDisconnect`, que borra ese registro y guarda la hora del servidor en `lastSeenAt`. Al reconectarse repite los dos pasos, y al pasar a segundo plano se da de baja. Alguien está conectado si tiene al menos un registro, y cuenta como desconectado cuando no tiene ninguno y `lastSeenAt` es de hace más de 30 s (o no existe). Así, dos celulares con la misma cuenta no se pisan. Si la base no contesta, el servidor deja empezar igual. Cloud Run lo lee para armar el quórum de la pausa, para empezar en vivo y para decidir si manda push.
- **¿Quién puede llamar al servidor?** Cada comando de la app lleva el ID token de Firebase Auth y Ktor lo verifica. Los endpoints de vencimientos y del barrido solo aceptan llamadas de Cloud Tasks y Cloud Scheduler con token OIDC de una cuenta de servicio propia; cualquier otra llamada se rechaza. Las reglas de Firestore bloquean del todo el estado privado y dejan leer a cada uno solo su `PlayerGameView`.
- **¿Qué pasa si llegan dos jugadas a la vez?** Cada comando trae un `commandId` único (lo genera la app y lo repite si reenvía) y la `stateVersion` que vio. Cloud Run lo aplica dentro de una transacción de Firestore: si el `commandId` ya se procesó, devuelve el mismo resultado sin repetir nada; si la `stateVersion` cambió, vuelve a validar contra el estado nuevo. Cada cambio aceptado sube `stateVersion` en 1. Se recuerdan los últimos 100 `commandId` de cada partida, para que el documento no crezca sin límite. Los vencimientos pasan por la misma transacción, así una jugada y un vencimiento nunca valen los dos. Para evitar estados intermedios al mover el ladrón y robar, ambos viajan en un único comando atómico (`MoveRobber(hex, victimId?)`).
- **¿Qué pasa con las partidas abiertas cuando sale una versión nueva?** Cada partida guarda `rulesVersion` (la `protocolVersion` con la que se creó) y `schemaVersion` (formato del estado guardado). `core` conserva el `RuleSet` de cada versión que todavía tenga partidas abiertas, y tanto el servidor como la app aplican a cada partida el suyo. El estado se migra al formato nuevo al leerlo. Un `RuleSet` viejo se borra recién cuando no queda ninguna partida abierta con él. El servidor entiende la `protocolVersion` de mensajes más nueva y la **anterior**, y le contesta a cada app en la suya. La anterior sirve 7 días y solo para partidas ya abiertas (una en vivo que está activa al cumplirse el plazo puede terminar); crear una o entrar a una nueva exige la más nueva (RF-43). El orden para publicar es: primero el servidor, después el APK y al final `latest.json`.
- **¿Cómo reciben los jugadores lo que va pasando?** Cada jugada genera eventos numerados. En la misma transacción se guarda, para cada jugador, su `PlayerGameView` y su copia de los eventos en `games/{gameId}/views/{uid}/events/{stateVersion}`, ya filtrada (una jugada y lo que contesta la compu van juntas en un documento, porque Firestore cobra por documento, separadas en pasos con cómo queda la mesa después de cada uno): en un robo ajeno solo dice que hubo un robo. La app los reproduce en orden, así no se pierde ningún paso aunque lleguen varios juntos, y con ellos arma el resumen al entrar (`Recap.kt`: los pide de a 25, del más nuevo al más viejo, hasta el último turno propio, y solo si hay algo que no se vio en ese celular). A quien pasa a espectador se le reemplaza la vista por una con solo lo público. El barrido borra los eventos 30 días después de terminada la partida.
- **¿Cómo se evita una factura inesperada?** La alerta de presupuesto solo avisa, así que además hay un corte: al llegar a \$5 de gasto en el mes, el presupuesto publica en Pub/Sub y una función desactiva la facturación del proyecto. Lo online deja de andar hasta reactivarla a mano; contra la compu se sigue jugando. **No es un tope exacto:** Google informa los gastos con demora, a veces de horas, y se puede pasar de \$5. Los pasos para volver están en la [decisión 0003](decisiones/0003-backend-firebase-cloud-run.md#cómo-volver-después-de-un-corte). También hay topes: Cloud Run con máximo 2 instancias y la cola de Cloud Tasks con límite de envíos por segundo.
- **¿Qué cambia por turnos?** `isByTurns` va en la sala y en la partida, y elige los plazos (`TurnTimes.BY_TURNS`): 24 h por turno, 12 h para descartar y 4 h como mínimo después de un descarte o de una caída. La compu contesta en el momento y solo se ofrece intercambios con la compu. No se pausa, y se empieza aunque falte alguno.
- **¿Cuántas a la vez?** Por turnos, las que quiera; en vivo, una. Lo controla el servidor (`LobbyService.isPlayingLive`) al crear una sala, entrar, empezar, pedir la revancha o reanudar, y contesta `BUSY`. Una en pausa no cuenta.
- **¿Cómo se avisa "es tu turno"?** Cloud Run envía una notificación push vía FCM v1 al cambiar el turno, al pedir descarte, al recibir una invitación, al proponerse reanudar una partida pausada o, solo en partidas por turnos, al recibir una oferta de comercio. El detalle está en [Notificaciones](#notificaciones).
- **¿Cómo se representan los mapas?** Con coordenadas hexagonales axiales `(q, r)` en JSON declarativos (`VertexId` y `EdgeId` derivados canónicamente). El mismo modelo sirve para el mapa base (19 hex), 5-6 (30 hex) y las expansiones.
- **¿Cómo se agregan las expansiones como módulos?** El motor funciona como un reducer determinista `(GameState, GameCommand, Rng) -> Result<Pair<GameState, List<GameEvent>>>` con hooks de reglas (`RuleSet`). Los eventos alimentan animaciones 3D, efectos de sonido, resumen al entrar, estadísticas y logros.
- **¿Cómo funciona la distribución por APK y los links de invitación?** GitHub Actions compila, corre las pruebas del motor, firma con el keystore guardado en los secretos de GitHub (con otra copia fuera de GitHub), publica el APK en GitHub Releases y actualiza `latest.json` en Firebase Hosting; la app lee `latest.json` al abrirse y ofrece abrir la descarga en el navegador. Se separa `appVersion` de `protocolVersion`. Los links de invitación usan App Links con página web de respaldo en Firebase Hosting.

## Secretos de GitHub Actions
El repositorio es público, así que esto no se sube (lo frena `.gitignore`) y se guarda en los secretos de GitHub:
- **El keystore** y sus contraseñas, para firmar el APK: `KEYSTORE_BASE64` (el archivo en base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD`.
- **`google-services.json`**, en `GOOGLE_SERVICES_JSON`. El flujo lo escribe en la carpeta de la app antes de compilar. Sin él la app compila igual, pero no informa los cierres.

Para publicar en Firebase Hosting no hay ninguna credencial guardada: GitHub se identifica ante Google (*Workload Identity Federation*) con una cuenta de servicio que solo puede publicar en Hosting, y solo desde las etiquetas `v*` de este repositorio.

**Publicar una versión:** subir `versionCode` y `versionName` en `app/build.gradle.kts` y, con eso en `main`, subir la etiqueta `v` + `versionName` (por ejemplo `v0.1.0`). Lo que trae la versión se escribe en `hosting/notas.txt`. El flujo corre las pruebas, firma el APK, lo publica como versión de prueba y al final actualiza `latest.json`. Sin los secretos se detiene antes de publicar.

## Cuentas, amigos y salas en Firestore
- `users/{uid}`: la cuenta, con el nombre de usuario.
- `usernames/{nombre en minúscula}`: de quién es cada nombre. Así es único.
- `friends/{uid}`: todos los amigos y solicitudes de alguien, en un solo documento porque se cobra por documento leído. Entre los dos suman hasta 100. Los dos lados cambian en la misma transacción.
- `lobbies/{id}`: la sala completa, con los uid. Solo la lee el servidor. La partida que sale de ella usa el mismo `id`.
- `friendLinks/{id}`: de quién es cada link de amistad y cuándo vence. Se borran al pedir otro.
- `devices/{huella del token}`: de quién es cada celular, para mandarle las [notificaciones](#notificaciones). Solo lo lee el servidor.
- `history/{uid}`: las partidas que terminó alguien, con lo que hizo en cada una, y la experiencia que falta acreditarle. Las online se anotan en la misma transacción que la jugada final. Las del celular las manda la app a `POST /me/progress`, que contesta cómo quedó la cuenta; el tope diario y el pase del invitado están en `AccountProgress`, en `core`. La app guarda una copia por cuenta, con lo que falta mandar.
- `ranking/{uid}`: los puntos, las victorias y las partidas que suman para el [ranking](#ranking), y el avatar de la última.
- `home/{uid}`: las salas y las invitaciones de alguien, cuáles de sus partidas están en pausa (`paused`) y cómo está cada una por turnos (`turns`: si le toca, de quién es el turno y cuándo vence), en un solo documento. Cambia en la misma transacción que la sala o la partida.

`home/{uid}` es lo único de esta lista que la app escucha directo, para enterarse al instante. De una partida empezada lee solo lo propio: `games/{id}/views/{uid}` al abrirla, y sus eventos desde la última versión que vio. Lo demás pasa por el servidor (`/me`, `/friends`, `/lobbies`), que nombra a los demás por su usuario y nunca muestra su uid.

## Relojes de la partida
Cada partida guarda sus plazos (`GameClock`): el del turno, que se frena mientras alguien descarta, y el de lo que haya que contestar en el medio (un descarte, o una oferta de la compu). `games/{id}.nextDeadlineAt` es el primero de los dos, o el de la [pausa](#pausa) si hay una.

A la app le llegan con la hora del servidor. Cada respuesta trae `X-Hora`, y con eso la app calcula cuánto se corre el reloj del celular.

En Cloud Run hacen falta una cola de Cloud Tasks, una tarea de Cloud Scheduler por minuto que llame a `POST /internal/sweep`, una cuenta de servicio para las dos y estas variables: `TASKS_QUEUE` (nombre completo de la cola), `TASKS_ACCOUNT` (la cuenta) y `SERVICE_URL`. Sin ellas el servidor no arranca ahí. Están creadas: la cola `relojes`, la tarea `barrido` y la cuenta `tareas` ([cómo se armó](#la-nube)). El barrido (`Sweep`) da la señal de vida, cierra los turnos que se perdieron y cierra las salas de más de 24 horas sin empezar, en ese orden. **Todavía no borra los eventos de las partidas viejas.**

## Pausa
`POST /games/{id}/pause` pide la pausa, la vota (`ACCEPT` o `REFUSE`) propone seguir la partida (`RESUME`) o acepta seguirla sin los que faltan (`SKIP`). La votación y la pausa van guardadas con la partida (`GamePause`).

- **Relojes:** mientras se vota o está en pausa, `GameClock.freeze` frena todos los plazos y el único que corre es el de la votación (1 minuto) o el de los 30 días. Al seguir, se corren lo que duró. No se acepta ninguna jugada.
- **Quiénes votan:** las personas conectadas en el momento de pedirla, según la presencia. Si la presencia no contesta, votan todas.
- **Volver:** la partida sigue cuando entraron todos y siguen conectados. La app abierta lo vuelve a pedir sola si el último entró antes de que se viera conectado a los demás.
- **Qué recibe la app:** `games/{id}/views/{uid}/pause/now`, que escucha durante la partida, y el mapa `paused` de `home/{uid}`, para el inicio. Cambian en la misma transacción que la partida.
- **Propuesta de seguir:** vale 10 minutos. Repetirla antes no avisa de nuevo.
- **Seguir sin los que faltan:** `GameBreak.warned` guarda el primer aviso a cada uno desde el día 5, y `skippableAt` dice desde cuándo se puede seguir sin esa persona. A quien propone no se le avisa, así que su cuenta empieza cuando propone otro. Falta quien lleva más de 30 segundos sin conexión: si alguien tiene la partida abierta, hay que esperarlo. Si la presencia no contesta, no se reemplaza a nadie. Tienen que aceptar todos los que están, y si cambia quién falta se pregunta de nuevo (`SkipVote`).
- **Cierre a los 30 días:** lo hace el barrido, sin despertador. No suma para nadie.
- **Una sola en vivo a la vez:** para seguir una en pausa no se puede estar jugando otra. Contesta `BUSY`.

## Notificaciones
Después de guardar un cambio, el servidor compara cómo estaba la partida y cómo quedó (`noticesFor`) y manda un aviso a cada persona a la que ahora le toca hacer algo, menos a quien hizo la jugada. Las invitaciones salen de la sala.

- **Qué lleva:** `Notice`, en `core`: el motivo, la partida, los nombres y hasta cuándo vale. Nunca cartas ni qué se ofrece. El texto lo arma la app (`NoticeText.kt`).
- **En vivo** no se le manda a quien está conectado a la partida, ni se avisan las ofertas. **Por turnos** se manda siempre, y la app no lo muestra si se está viendo esa partida o la lista del inicio.
- **Celulares:** la app se anota con `POST /me/devices` al entrar con la cuenta, y de nuevo una vez por semana o si Firebase le cambia el identificador. Cada celular es de la última persona que entró. Se borra al cerrar sesión, al eliminar la cuenta o si FCM contesta que ya no tiene la app.
- **Si falla,** la jugada sale igual. El servidor espera los envíos antes de contestar, 3 segundos como mucho, porque después Cloud Run le frena el procesador.
- **En Android** hay dos canales, "Cuando te toca" e "Invitaciones", que se apagan por separado. El permiso se pide una sola vez, al entrar a la primera sala o a Amigos. Hay un aviso por partida: el nuevo reemplaza al anterior, y tocarlo abre esa partida o sala.
- **En la computadora** el servidor no manda nada: lo anota en su registro ("Aviso por … s").

## Ranking
`GET /ranking` devuelve los puntos de una persona y los de sus amigos, por nombre de usuario. La tabla está en `rankingPoints`, en `core`.

- Los puntos se suman en `ranking/{uid}` en la misma transacción que la jugada final, así que no se pierden ni se cuentan dos veces. Va aparte del historial porque se lee el de todos los amigos.
- Cada uno lleva un solo total, con todas sus partidas entre personas, aunque en alguna no haya jugado con esos amigos.
- A quien abandonó o fue reemplazado la partida le cuenta como jugada, con 0 puntos.
- Las partidas terminadas antes de que existiera no suman.

## Revancha
`POST /games/{id}/rematch` abre una sala con las mismas reglas, los mismos rivales de la compu y los demás invitados. Su identificador sale del de la partida terminada, así que si dos la piden a la vez se encuentran en la misma. Se puede pedir aunque los otros ya hayan salido, y una revancha que ya empezó no se vuelve a abrir.

## Límite del historial
`history/{uid}` guarda todas las partidas de una cuenta en un solo documento, y Firestore acepta hasta 1 MiB por documento: entran unas 3.500. Si se llenara, fallaría la jugada que termina la partida, porque se guardan juntas. Antes de llegar ahí hay que juntar las viejas en un resumen.

## Eliminar la cuenta
`DELETE /me` borra el nombre, los amigos y links, las salas e invitaciones, lo que veía de cada partida, su progreso y su usuario de Firebase. En las partidas abiertas la sigue la compu, y en todas figura como "Jugador eliminado". Si se corta en el medio, pedirlo de nuevo sigue con lo que falte (`AccountDeletion`).

- La cuenta de servicio de Cloud Run tiene permiso para borrar usuarios de Firebase Authentication, y ningún otro sobre las cuentas (rol propio `borrarUsuarios`). Comprobado el 2026-12-25 borrando una cuenta de verdad.
- En los eventos ya enviados a los demás jugadores (`games/{id}/views/{uid}/events`) queda el nombre que tenía. La app no los vuelve a mostrar.

## Links
`https://ovejas-y-ladrillos.web.app/sala/{id}` entra a una sala y `/amigo/{id}` suma un amigo. El identificador no se puede adivinar, y tenerlo alcanza para entrar. La app siempre pregunta antes. Sin cuenta, primero ofrece entrar y después sigue con el link.

Sin la app, esas direcciones muestran `hosting/public/invitacion.html`. Que el link abra directo el juego depende de `hosting/public/.well-known/assetlinks.json`, con la huella de la clave de publicación. Para probar en el celular con la app de prueba, que no tiene esa clave:

`adb shell am start -a android.intent.action.VIEW -d https://ovejas-y-ladrillos.web.app/sala/ID -p com.ovejasyladrillos.prueba`

## Presencia en la nube
La base Realtime Database está en `us-central1`, con `database.rules.json` publicado. El servidor recibe la dirección en `DATABASE_URL`: sin eso no arranca en Cloud Run.

## La nube
Creada el 2026-12-24 en `us-central1`:
- **Cola `relojes`** (Cloud Tasks): hasta 5 envíos por segundo, 5 a la vez y 5 intentos.
- **Tarea `barrido`** (Cloud Scheduler): una vez por minuto. Se frena con `gcloud scheduler jobs pause barrido --location us-central1`.
- **Cuenta `tareas`**: con ella llaman la cola y la tarea. No tiene permisos sobre el proyecto.
- **Cuenta `servidor`**: puede usar Firestore y Realtime Database, crear tareas en la cola en nombre de `tareas` y borrar usuarios. **Falta darle permiso para mandar notificaciones** (Firebase Cloud Messaging) y comprobar que ese servicio esté activado, antes de publicar lo de la etapa 5.

Para publicar el servidor, con las variables que ya tiene:
1. `./gradlew :server:clean :server:installDist`
2. `gcloud run deploy servidor --source server --region us-central1 --build-service-account projects/ovejas-y-ladrillos/serviceAccounts/compilar@ovejas-y-ladrillos.iam.gserviceaccount.com`

Las reglas de las dos bases van aparte: `firebase deploy --only firestore,database`.

## Chat
`POST /games/{id}/chat` suma un mensaje. El servidor guarda los últimos 50 en `games/{id}/chat/log`, que no lee nadie más, y en la misma transacción una copia para cada persona en `games/{id}/views/{uid}/chat/log`, que es la que escucha la app. Va con lo demás que ve cada uno, así la protege la misma regla: una lista compartida tendría que decir los uid de quienes la leen. El mensaje dice el lugar de quien habla, no su nombre ni su uid.

- Hasta 120 caracteres, en un renglón, y 5 mensajes cada 10 segundos por persona (`Chat`, en `core`).
- La app inventa el identificador y lo repite si reenvía. Un mensaje figura como enviado recién cuando vuelve en la copia.
- Quien abandonó o fue reemplazado sigue leyendo y escribiendo.
- Al eliminar la cuenta se borra todo lo que esa persona dijo.
- Un mensaje cobra una escritura por persona, más la del servidor.
- El chat no se borra al terminar la partida: falta, igual que con los eventos viejos.

## Reemplazo y abandono
El motor cuenta los turnos propios vencidos seguidos (`PlayerState.missedTurns`) y, al tercero o si alguien abandona (`POST /games/{id}/abandon`), marca su lugar con `isReplaced`. Desde ahí lo juega la compu con sus mismas cartas. La persona sigue recibiendo la partida con `spectatorViewFrom`: sin manos, cartas de desarrollo ni ofertas, y con los eventos filtrados como para alguien de afuera. Cuando toca salir, la sala deja de mostrársela y puede entrar en otra.

Si ya no queda ninguna persona jugando, la partida se cierra (`OnlineGame.isClosed`): no tiene más plazos ni ganador.

## Probar lo online en la computadora
Sin tocar la nube, con cuentas inventadas (una por modelo de celular):

1. `./gradlew :server:installDist` y después `firebase emulators:exec --only auth,firestore,database "env FIREBASE_PROJECT=ovejas-y-ladrillos server/build/install/server/bin/server"`.
2. `./gradlew :app:assembleDebug -Pemuladores=true` e instalar ese APK. Es una app aparte, **Ovejas prueba** (`com.ovejasyladrillos.prueba`), que convive con la publicada y no necesita `google-services.json`. Con `-Pprueba=true` en lugar de `-Pemuladores=true`, la misma app usa el servidor y las cuentas de internet: ahí sí hace falta `google-services.json`, y está registrada en Firebase con la clave de depuración de esta computadora.
3. Por cada celular, `adb reverse` de los puertos 8080 (servidor), 9099 (cuentas), 8085 (Firestore) y 9000 (presencia), para que su `localhost` sea la computadora.

En la computadora, el despertador y el barrido corren dentro del servidor. Con `SEGUNDOS_POR_TURNO=40` los turnos vencen enseguida.

El servidor acepta esas cuentas solo si está `FIREBASE_AUTH_EMULATOR_HOST`, y con ella no arranca en Cloud Run.

## latest.json
Existe desde la primera versión que se reparte, con todos sus campos:

```json
{
  "appVersion": "1.2.0",
  "versionCode": 12,
  "protocolVersion": 3,
  "protocoloAnteriorHasta": "2026-12-30T23:59:59Z",
  "apkUrl": "https://github.com/sebasechazu/ovejas-y-ladrillos/releases/download/v1.2.0/ovejas-y-ladrillos-v1.2.0.apk",
  "notas": "Arreglos en el comercio con la banca.",
  "publicadoEl": "2026-12-23"
}
```

- Si `versionCode` es mayor que el de la app, se ofrece actualizar (aviso que se puede cerrar).
- Si además `protocolVersion` es distinta de la de la app, la actualización es **obligatoria para el online**: no se puede crear ni entrar a partidas nuevas, y las abiertas se pueden seguir hasta `protocoloAnteriorHasta` (ISO-8601 UTC, 7 días desde que se publicó). Después se bloquea todo lo online, salvo la reconexión y continuidad de una partida **en vivo** que ya estuviera activa en el momento en que se cumplió el plazo (el servidor la autoriza hasta que termine). Una app que quedó más de una `protocolVersion` atrás se bloquea enseguida. Contra la compu se puede jugar siempre.
- Si no se puede leer `latest.json`, la app abre igual.
- La `protocolVersion` es `GameState.RULES_VERSION`, y la app la manda en cada pedido (`X-Protocolo`). El servidor contesta 426 a lo que esa versión ya no puede hacer: con la anterior, crear una sala, entrar, empezarla o pedir la revancha; con una más vieja, todo salvo eliminar la cuenta. Una sala armada antes del cambio se cierra. Pasado el plazo, la anterior solo puede terminar una partida en vivo que no esté en pausa (`GameService.canFinish`), salir de una sala y eliminar la cuenta.
- El servidor lee el plazo del mismo `latest.json` (`VersionLimit`), como mucho cada 10 minutos y solo si llama una app con la versión anterior. Mientras el publicado no anuncie su versión de las reglas, no hay plazo. Si no lo puede leer, vale lo último que supo. En una computadora de desarrollo no hay plazo, salvo que se indique la dirección en `LATEST_URL`.
- La dirección de `latest.json` se pasa al compilar: `-PlatestUrl=https://…/latest.json`. El flujo de publicación usa `https://ovejas-y-ladrillos.web.app/latest.json`. Sin ella, la app no busca versiones nuevas; así salen las compilaciones locales.
- Lo arma `hosting/crear_latest.py` con la versión de la app, la de las reglas y las notas. Mira el publicado: `protocoloAnteriorHasta` cambia solo cuando cambian las reglas, y si todavía no venció el plazo del cambio anterior, la publicación se frena antes de subir el APK.

## Modelo de datos (alto nivel)
Entidades principales de `core`: `Board` (hexágonos axiales, vértices, aristas, puertos), `GameConfig` (jugadores, mapa, origen de números, reglas caseras, `protocolVersion`), `GameState` (fase, jugador activo, piezas, manos privadas, mazo, ladrón, ofertas de comercio, `pendingResponses`, `pauseVote`, `turnDeadlineAt`, `nextDeadlineAt`, `deadlineKind`, `compensatedOutageIds`, `turnId`, `stateVersion`, `rulesVersion`, `schemaVersion`, `processedCommandIds`), `GameCommand`, `GameEvent` y `PlayerGameView`.
