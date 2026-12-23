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
  └── catan-core (módulo Kotlin puro, compartido)
        ▲
        │ (online: comandos HTTPS / lectura en vivo Firestore)
        ▼
Backend (Firebase Blaze + Cloud Run en Kotlin/JVM)
  ├── Firebase Auth (Google Sign-In vía Credential Manager)
  ├── Firestore (estado público, PlayerGameView filtrada, chat, amigos, ranking)
  ├── Realtime Database (solo presencia: quién tiene la partida abierta, con onDisconnect)
  ├── Cloud Run (Ktor + catan-core: valida comandos, RNG, estado oculto, IA; máximo 2 instancias)
  ├── Cloud Tasks (timers exactos: 5 min, 24 h, 12 h o 1 min descarte, 1 min pausa, 30 días de pausa)
  ├── FCM (notificaciones push gratis: turno, descarte, invitaciones y, por turnos, ofertas)
  ├── Firebase Hosting (latest.json para actualizar APK + assetlinks.json / web de invitación)
  └── Corte de gasto (presupuesto → Pub/Sub → función que desactiva la facturación)
```

## Cómo responde a las preguntas clave
- **¿Dónde viven las reglas del juego?** En el módulo `catan-core` (Kotlin puro, sin dependencias de Android), compartido entre el cliente (modo offline y tests) y el servidor en Cloud Run (modo online). No se duplican reglas.
- **¿Cómo se sortean dados y mazos sin trampas?** En partidas online, **solo** en Cloud Run. El estado completo (`ServerGameState`) se guarda en una colección privada inaccesible al cliente; cada jugador recibe una proyección filtrada (`PlayerGameView`) donde solo ve sus propias cartas y la cantidad de cartas de los demás.
- **¿Cómo se manejan los relojes y timeouts con la app cerrada?** Cloud Tasks programa la ejecución exacta al `deadlineAt` de cada turno/descarte/voto de pausa y llama a Cloud Run. Cada tarea lleva el `turnId` y el `deadlineAt` que vence: si la partida ya no está en ese turno, la tarea no hace nada. Si el servidor estuvo caído, al volver no castiga los turnos que vencieron durante la caída y le da al jugador activo un nuevo `deadlineAt` ([diseño §3](diseno.md#desconexión-y-vencimiento-de-tiempo)).
- **¿Cómo se sabe que el servidor estuvo caído?** Hay dos señales: la tarea de vencimiento se ejecuta más de 1 minuto después de `deadlineAt` (Cloud Tasks reintenta mientras Cloud Run no responde), o en los 2 minutos previos hay registrado en la partida un error propio del servidor (`serverErrorAt`) al procesar una jugada de ese jugador. Con cualquiera de las dos, no hay castigo.
- **¿Cómo se sabe quién está conectado?** Firestore no tiene presencia, así que se usa Firebase Realtime Database solo para eso: la app escribe `/presence/{uid}/{gameId}` al abrir la partida y registra `onDisconnect` para borrarlo. Cloud Run lo lee para armar el quórum de la pausa (desconectado más de 30 s = fuera).
- **¿Quién puede llamar al servidor?** Cada comando de la app lleva el ID token de Firebase Auth y Ktor lo verifica. El endpoint de vencimientos solo acepta llamadas de Cloud Tasks con token OIDC de una cuenta de servicio propia; cualquier otra llamada se rechaza. Las reglas de Firestore bloquean del todo el estado privado y dejan leer a cada uno solo su `PlayerGameView`.
- **¿Qué pasa si llegan dos jugadas a la vez?** Cada comando trae un `commandId` único (lo genera la app y lo repite si reenvía) y la `stateVersion` que vio. Cloud Run lo aplica dentro de una transacción de Firestore: si el `commandId` ya se procesó, devuelve el mismo resultado sin repetir nada; si la `stateVersion` cambió, vuelve a validar contra el estado nuevo. Cada cambio aceptado sube `stateVersion` en 1. Los vencimientos pasan por la misma transacción, así una jugada y un vencimiento nunca valen los dos.
- **¿Qué pasa con las partidas abiertas cuando sale una versión nueva?** Cada partida guarda `rulesVersion` (la `protocolVersion` con la que se creó) y `schemaVersion` (formato del estado guardado). `catan-core` conserva el `RuleSet` de cada versión que todavía tenga partidas abiertas, y tanto el servidor como la app aplican a cada partida el suyo. El estado se migra al formato nuevo al leerlo. Un `RuleSet` viejo se borra recién cuando no queda ninguna partida abierta con él. El servidor atiende solo la `protocolVersion` de mensajes más nueva (por eso las apps viejas tienen que actualizar, RF-43).
- **¿Cómo se evita una factura inesperada?** La alerta de presupuesto solo avisa, así que además hay un corte: al llegar a \$5 de gasto en el mes, el presupuesto publica en Pub/Sub y una función desactiva la facturación del proyecto. Lo online deja de andar hasta reactivarla a mano; contra la compu se sigue jugando. También hay topes: Cloud Run con máximo 2 instancias y la cola de Cloud Tasks con límite de envíos por segundo.
- **¿Cómo se avisa "es tu turno"?** Cloud Run envía una notificación push vía FCM v1 al cambiar el turno, al pedir descarte, al recibir una invitación o, solo en partidas por turnos, una oferta de comercio.
- **¿Cómo se representan los mapas?** Con coordenadas hexagonales axiales `(q, r)` en JSON declarativos (`VertexId` y `EdgeId` derivados canónicamente). El mismo modelo sirve para el mapa base (19 hex), 5-6 (30 hex) y las expansiones.
- **¿Cómo se agregan las expansiones como módulos?** El motor funciona como un reducer determinista `(GameState, GameCommand, Rng) -> Result<Pair<GameState, List<GameEvent>>>` con hooks de reglas (`RuleSet`). Los eventos alimentan animaciones 3D, efectos de sonido, resumen al entrar, estadísticas y logros.
- **¿Cómo funciona la distribución por APK y los links de invitación?** GitHub Actions compila, corre las pruebas del motor, firma con el keystore guardado en los secretos de GitHub (con otra copia fuera de GitHub), publica el APK en GitHub Releases y actualiza `latest.json` en Firebase Hosting; la app lee `latest.json` al abrirse y ofrece abrir la descarga en el navegador. Se separa `appVersion` de `protocolVersion`. Los links de invitación usan App Links con página web de respaldo en Firebase Hosting.

## latest.json
Existe desde la primera versión que se reparte, con todos sus campos:

```json
{
  "appVersion": "1.2.0",
  "versionCode": 12,
  "protocolVersion": 3,
  "apkUrl": "https://github.com/sebasechazu/ovejas-y-ladrillos/releases/download/v1.2.0/ovejas-y-ladrillos-1.2.0.apk",
  "notas": "Arreglos en el comercio con la banca.",
  "publicadoEl": "2026-12-23"
}
```

- Si `versionCode` es mayor que el de la app, se ofrece actualizar (aviso que se puede cerrar).
- Si además `protocolVersion` es distinta de la de la app, la actualización es **obligatoria para el online**: se bloquea lo online y se sigue pudiendo jugar contra la compu.
- Si no se puede leer `latest.json`, la app abre igual.

## Modelo de datos (alto nivel)
Entidades principales de `catan-core`: `Board` (hexágonos axiales, vértices, aristas, puertos), `GameConfig` (jugadores, mapa, origen de números, reglas caseras, `protocolVersion`), `GameState` (fase, jugador activo, piezas, manos privadas, mazo, ladrón, ofertas de comercio, `pendingResponses`, `pauseVote`, `turnDeadlineAt`, `turnId`, `stateVersion`, `rulesVersion`, `schemaVersion`, `processedCommandIds`), `GameCommand`, `GameEvent` y `PlayerGameView`.
