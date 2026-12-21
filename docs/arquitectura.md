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
  ├── Almacenamiento local (partidas offline + cola de XP/logros)
  └── catan-core (módulo Kotlin puro, compartido)
        ▲
        │ (online: comandos HTTPS / lectura en vivo Firestore)
        ▼
Backend (Firebase Blaze + Cloud Run en Kotlin/JVM)
  ├── Firebase Auth (Google Sign-In vía Credential Manager)
  ├── Firestore (estado público, PlayerGameView filtrada, chat, amigos, ranking)
  ├── Cloud Run (Ktor + catan-core: valida comandos, RNG, estado oculto, IA)
  ├── Cloud Tasks (timers exactos: 5 min, 24 h, 12 h descarte, 1 min pausa)
  ├── FCM (notificaciones push gratis: turno, descarte, invitaciones, ofertas)
  └── Firebase Hosting (latest.json para actualizar APK + assetlinks.json / web de invitación)
```

## Cómo responde a las preguntas clave
- **¿Dónde viven las reglas del juego?** En el módulo `catan-core` (Kotlin puro, sin dependencias de Android), compartido entre el cliente (modo offline y tests) y el servidor en Cloud Run (modo online). No se duplican reglas.
- **¿Cómo se sortean dados y mazos sin trampas?** En partidas online, **solo** en Cloud Run. El estado completo (`ServerGameState`) se guarda en una colección privada inaccesible al cliente; cada jugador recibe una proyección filtrada (`PlayerGameView`) donde solo ve sus propias cartas y la cantidad de cartas de los demás.
- **¿Cómo se manejan los relojes y timeouts con la app cerrada?** Cloud Tasks programa la ejecución exacta al `deadlineAt` de cada turno/descarte/voto de pausa y llama a Cloud Run.
- **¿Cómo se avisa "es tu turno"?** Cloud Run envía una notificación push vía FCM v1 al cambiar el turno, al pedir descarte, al recibir una invitación o una oferta de comercio.
- **¿Cómo se representan los mapas?** Con coordenadas hexagonales axiales `(q, r)` en JSON declarativos (`VertexId` y `EdgeId` derivados canónicamente). El mismo modelo sirve para el mapa base (19 hex), 5-6 (30 hex) y las expansiones.
- **¿Cómo se agregan las expansiones como módulos?** El motor funciona como un reducer determinista `(GameState, GameCommand, Rng) -> Result<Pair<GameState, List<GameEvent>>>` con hooks de reglas (`RuleSet`). Los eventos alimentan animaciones 3D, efectos de sonido, resumen al entrar, estadísticas y logros.
- **¿Cómo funciona la distribución por APK y los links de invitación?** GitHub Actions publica el APK firmado en GitHub Releases y actualiza `latest.json` en Firebase Hosting; la app lee `latest.json` al abrirse y ofrece abrir la descarga en el navegador. Se separa `appVersion` de `protocolVersion`. Los links de invitación usan App Links con página web de respaldo en Firebase Hosting.

## Alternativas evaluadas
- **AWS serverless (Amplify Gen 2 / Lambda Kotlin + DynamoDB + EventBridge Scheduler + Cognito):** también tiene capa *Always Free* permanente y ejecuta Kotlin en Lambda, pero agrega complejidad (IAM, API Gateway/AppSync) e igual requiere FCM para push en Android. Descartado por simplicidad a favor de Firebase + Cloud Run.
- **Godot 4 + Godot-JVM:** descartado en [0002](decisiones/0002-motor-3d.md) por fricción con plugins de terceros para Firebase/Google/FCM.

## Modelo de datos (alto nivel)
Entidades principales de `catan-core`: `Board` (hexágonos axiales, vértices, aristas, puertos), `GameConfig` (jugadores, mapa, origen de números, reglas caseras, `protocolVersion`), `GameState` (fase, jugador activo, piezas, manos privadas, mazo, ladrón, ofertas de comercio, `pendingResponses`, `pauseVote`, `turnDeadlineAt`), `GameCommand`, `GameEvent` y `PlayerGameView`.
