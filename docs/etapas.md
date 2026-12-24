# Etapas de la primera versión

Última actualización: 2026-12-23

Orden para construir la v1 de a partes, empezando por jugar contra la compu sin internet. No cambia el alcance ni las reglas: solo reparte lo que ya está en [requisitos.md](requisitos.md), [pantallas.md](pantallas.md) y [plan-de-tests.md](plan-de-tests.md). No tiene fechas.

| Etapa | Qué se puede jugar al terminarla | Requisitos | Pruebas |
|---|---|---|---|
| [0. Pruebas técnicas](#etapa-0-pruebas-técnicas) | Nada todavía: se comprueba que lo más riesgoso funciona | — | — |
| [1. Primera partida](#etapa-1-primera-partida) | Una partida completa contra la compu, de 3 o 4, sin internet | 10 | 40 |
| [2. Juego completo sin internet](#etapa-2-juego-completo-sin-internet) | También *Duelo en la isla*, con reglas caseras, tutorial, niveles y logros | 12 | 14 |
| [3. En vivo con amigos](#etapa-3-en-vivo-con-amigos) | Partidas online en vivo, con amigos y compu mezclados | 17 | 26 |
| [4. En vivo completo](#etapa-4-en-vivo-completo) | Lo mismo, con chat, pausa y ranking | 3 | 5 |
| [5. Por turnos](#etapa-5-por-turnos) | Partidas de 24 horas por turno, con avisos al celular | 11 | 10 |
| **Total** | | **53** | **95** |

**Cómo se reparte:**
- Cada requisito y cada prueba figura en una sola etapa: aquella en la que queda **completo**.
- Si una parte se puede hacer antes, va en “Se adelanta”. Para cerrar la etapa, esa parte también tiene que andar.
- Lo que ya pasó se vuelve a probar en las etapas siguientes, sobre todo el español, el nombre, la letra grande y las partidas de compu contra compu.

**Por qué este orden:** primero se prueba lo que más puede fallar. Las reglas y la compu se usan en todos los modos, así que van después y se prueban sin servidor. El online en vivo trae la cuenta, el servidor y los relojes que después usan las partidas por turnos. La 5 va después de la 4, porque ahí se termina la pausa que empieza en la 4.

---

## Etapa 0. Pruebas técnicas

**Al terminarla:** se sabe que lo más riesgoso funciona, o se cambia de idea antes de construir encima. Son prototipos descartables: no cierran requisitos ni pruebas.

**Qué se prueba:**
- **Tablero 3D con SceneView:** los 19 hexágonos armados por código, tocar un hexágono, un vértice y una arista y saber cuál es, y el doble toque para acercar. Tiene que ir a 30 cuadros por segundo o más en un celular con Android 9 y 3 GB de RAM (RNF-11).
- **Entrar con Google** con Credential Manager desde un APK firmado con el keystore definitivo e instalado a mano (con el SHA-1 de ese keystore registrado en Firebase).
- **Arranque en frío** de Ktor en Cloud Run: cuánto tarda la primera jugada después de un rato sin uso. Si pasa de unos segundos, probar AppCDS o arrancar la instancia al abrir el lobby.
- **Presencia** con Realtime Database: cuánto tarda el servidor en enterarse de que una app se cerró de golpe, también con dos celulares.
- **Región:** cuánto tarda una jugada desde Argentina con todo en `us-central1`. Se confirma antes de crear el Firestore definitivo, porque después no se puede cambiar.

**Necesita antes:**
- La clave para firmar la app, creada y con copia de respaldo fuera de GitHub. Tiene que ser siempre la misma desde el primer APK.
- Firebase en el plan pago (Blaze), con tarjeta y la alerta de \$1, porque Cloud Run lo pide. Ahí se registra la app con su identificador, `com.ovejasyladrillos`, y el SHA-1 de la clave. Google no deja repetir esa combinación en dos proyectos: si el de esta etapa es solo de prueba, hay que quitarla de ahí antes de registrarla en el definitivo.
- Un celular con Android 9 y 3 GB de RAM, o lo más parecido que se consiga, para medir el rendimiento.

---

## Etapa 1. Primera partida

**Al terminarla:** entrás como invitado, elegís 3 o 4 jugadores y jugás una partida entera contra la compu, en modo avión si querés. Si cerrás la app, la partida se puede seguir después.

**Requisitos (10):** RF-01, RF-13, RF-16, RF-17, RF-22, RF-26, RF-28, RF-41, RNF-02, RNF-04.

**Pantallas:** inicio como invitado, principal con compu rápida y la partida guardada, crear partida, tablero y turno, comercio, y un final simple con las posiciones.

**Pruebas que la cierran (40):**
- Motor: M01 a M32.
- Compu contra compu: C02, C03, C04, C05, C07, C08.
- A mano: A02, A13.

**Se adelanta:**
- Requisitos: los dos tipos de dados con 3 y 4 jugadores (RF-14), las ofertas contra la compu (RF-19), la calidad de la compu y su velocidad en el celular (RF-21), RF-11 de 3 y 4 jugadores, comerciar y construir combinados (RF-15), la compu que comercia (RF-20), la partida guardada en la pantalla principal (RF-23), el panel de cartas (RF-29), entrar como invitado (RF-30), los símbolos en las piezas (RNF-07) y el rendimiento de RNF-11.
- Pruebas: A01 en modo avión, A03 sin el chat, C01 con 3 y 4 jugadores y sin reglas caseras, C06 sin lo de partidas por turnos, y lo de rendimiento de A14.

**Necesita antes:**
- La etapa 0.
- De la lista de [assets/README.md](../assets/README.md): las cartas, incluidas Gran Ruta y Gran Ejército, los recursos y las piezas que hay que rehacer, y el icono de la app. El tablero y las piezas en 3D se arman por código ([decisión 0002](decisiones/0002-motor-3d.md)).
- El flujo de GitHub Actions que compila, corre las pruebas del motor, firma con el keystore guardado en los secretos de GitHub y publica el APK en Releases (RF-41). Desde la etapa 2 necesita también `google-services.json`, que no está en el repositorio ([arquitectura](arquitectura.md#secretos-de-github-actions)). En esta etapa sale como **versión de prueba** (*pre-release*) y no se les pasa a los amigos: todavía no avisa de versiones nuevas ni asegura conservar los datos.

**Estado (2026-12-24):** se juega entera, con M01 a M32, C02 a C05, C07 y A13 cumplidas. Queda pendiente:
- Animar los turnos de la compu (RF-22, A02), junto con los dados y las demás animaciones.
- Medir en un celular cuánto tarda cada decisión de la compu (C08).
- Crear la clave de firma y publicar el primer APK (RF-41).

## Etapa 2. Juego completo sin internet

**Al terminarla:** está todo lo que se puede jugar sin internet: *Duelo en la isla*, reglas caseras, tutorial, reglamento, estadísticas, niveles y logros. Es una buena versión para pasarles a los amigos, porque la app ya avisa cuando hay una más nueva.

**Requisitos (12):** RF-11, RF-14, RF-15, RF-24, RF-25, RF-42, RNF-03, RNF-05, RNF-06, RNF-07, RNF-09, RNF-11.

**Pantallas:** se completan crear partida, comercio y fin de partida para jugar contra la compu. Se suman *Duelo en la isla* en el tablero, el tutorial, el reglamento, la configuración, el perfil local y el aviso de versión nueva.

**Pruebas que la cierran (14):**
- Motor: M33 a M39.
- Compu contra compu: C01.
- A mano: A04, A05, A06, A09, A10, A14.

**Se adelanta:**
- Requisitos: estadísticas (RF-36) y logros con sus premios (RF-39) de lo jugado en el celular, fin de partida con datos curiosos y revancha contra la compu (RF-27), avatar y color en el perfil local (RF-31) y nivel con lo jugado en el celular (RF-38).
- Pruebas: O18 y O20 sin lo online, y los datos curiosos y la revancha offline de A08.

**Necesita antes:**
- La etapa 1.
- Los efectos de sonido y los avatares de esa misma lista. Los tres diseños de piezas que dan los logros se arman por código.
- El proyecto de Firebase, por ahora para publicar `latest.json` y para Crashlytics. `latest.json` sale ya con todos sus campos, incluida `protocolVersion` ([formato](arquitectura.md#latestjson)), para que estas versiones entiendan la actualización obligatoria de la etapa 3.
- Migraciones de la base local desde esta versión, que es la primera que se reparte.

## Etapa 3. En vivo con amigos

**Al terminarla:** entrás con Google, agregás amigos, los invitás y juegan en vivo, con la compu en los lugares libres. Nadie puede ver cartas ajenas ni tocar los dados, y un corte de internet no rompe la partida.

**Requisitos (17):** RF-02, RF-03, RF-04, RF-09, RF-21, RF-27, RF-30, RF-31, RF-32, RF-36, RF-38, RF-39, RF-40, RF-44, RF-45, RNF-01, RNF-08.

**Pantallas:** entrar con Google, elegir nombre de usuario, lobby (incluida la revancha online), amigos y solicitudes, eliminar cuenta, reloj de turno, descarte con cuenta regresiva, abandonar, y espectador sin chat.

**Pruebas que la cierran (26):**
- Motor: M40, M41.
- Online: O01, O03, O05, O06, O08, O10, O12, O13, O18, O19, O20, O21, O22, O23, O25, O26, O27, O28, O29, O30, O31.
- A mano: A01, A11, A12.

**Se adelanta:**
- Requisitos: ofertas en vivo (RF-19) y las de la compu en vivo (RF-20), tiempo vencido y reemplazo en vivo (RF-08), invitar dentro de la app y por link (RF-33), y que solo jueguen juntas las versiones compatibles (RF-43).
- Pruebas: C06 en vivo, M42 sin el ranking, O02 sin notificaciones ni resumen, O04 y A07 sin el chat, O07 y O24 en vivo, O14 con una sola partida en vivo, O15 sin el reloj de partidas por turnos, y la revancha online de A08.

**Necesita antes:**
- La etapa 2, porque todo lo que ganó el invitado se pasa a la cuenta de Google.
- El proyecto de Firebase definitivo en el plan pago, con tarjeta, alerta de \$1 y corte automático en \$5, y el servidor con verificación de tokens, comandos con `commandId` y `stateVersion`, presencia en Realtime Database y el barrido por minuto de Cloud Scheduler ([decisión 0003](decisiones/0003-backend-firebase-cloud-run.md), [arquitectura](arquitectura.md)).
- La página web que abre el link de invitación.

## Etapa 4. En vivo completo

**Al terminarla:** durante la partida se puede chatear, pausar y seguir otro día, y las partidas entre humanos suman para el ranking.

**Requisitos (3):** RF-29, RF-35, RF-37.

**Pantallas:** panel de chat, también para el espectador, votación de pausa, ranking, y puntos de ranking en el final.

**Pruebas que la cierran (5):**
- Motor: M42.
- Online: O04, O17.
- A mano: A03, A07.

**Se adelanta:** la pausa completa (RF-07, O11), menos seguir sin quien no vuelve, y de O14, que una partida pausada no ocupe lugar. En esta etapa el aviso de reanudación se ve solo dentro de la app. Por eso todavía no se puede reemplazar a quien falta: eso llega en la etapa 5, con la notificación push (RF-34).

**Necesita antes:** la etapa 3.

## Etapa 5. Por turnos

**Al terminarla:** hay varias partidas abiertas a la vez, con 24 horas por turno. El celular avisa cuando te toca o te ofrecen un intercambio, y al entrar ves un resumen de lo que pasó. Con esto la v1 está completa.

**Requisitos (11):** RF-05, RF-06, RF-07, RF-08, RF-10, RF-19, RF-20, RF-23, RF-33, RF-34, RF-43.

**Pantallas:** principal con varias partidas y las que te toca jugar primero, resumen desde tu último turno, **Seguir sin los que faltan** en la sala de reanudación, y actualización obligatoria con el tiempo que queda.

**Pruebas que la cierran (10):**
- Compu contra compu: C06.
- Online: O02, O07, O09, O11, O14, O15, O16, O24.
- A mano: A08.

**Necesita antes:** las etapas 3 y 4. Hace falta también el icono de las notificaciones.

---

## Aclaración

Contra la compu sin internet se toma que no hay reloj, porque los plazos están definidos solo para partidas en vivo y por turnos.

## Recuento

- **Requisitos v1:** 43 funcionales y 10 no funcionales, 53 en total. Cada uno está en una etapa. RF-12, RF-18 y RNF-10 son para más adelante.
- **Pruebas:** 42 del motor, 8 de compu contra compu, 31 online y 14 a mano, 95 en total. Cada una está en una etapa.
