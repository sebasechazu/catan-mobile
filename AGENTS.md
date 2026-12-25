# AGENTS.md — Guía para agentes de IA

*Ovejas y Ladrillos* es un juego de estrategia de colonizar una isla para Android (en español, gratis, distribución por APK en GitHub Releases). **Por ahora el código es el motor de reglas para 2, 3 y 4 jugadores con la compu y las reglas caseras (`core`), las pantallas para crear y jugar una partida de 2, 3 o 4 contra ella (`app`), y la base del servidor online, con las cuentas y las partidas en Firestore (`server`); la app lo usa para entrar, elegir el nombre de usuario, la lista de amigos y su ranking, la sala y jugar una partida online con reloj de turno, chat, pausa, abandono y aviso de quién no está conectado.** Pruebas: `./gradlew :core:test :server:test :app:testDebugUnitTest`. Las de Firestore y sus reglas se saltean sin el emulador: `firebase emulators:exec --only firestore,database "./gradlew :server:test"`. APK de prueba: `./gradlew :app:assembleDebug` (necesita el SDK de Android en `local.properties`).

## Stack decidido
- **Cliente Android:** Kotlin nativo, `applicationId = "com.ovejasyladrillos"` (no cambiarlo), `minSdk = 28` (Android 9.0), orientación **horizontal**, Jetpack Compose + SceneView (Filament) para 3D. Ver [ADR 0001](docs/decisiones/0001-android-kotlin.md) y [ADR 0002](docs/decisiones/0002-motor-3d.md).
- **Motor de reglas e IA:** módulo Kotlin puro (`core`), sin dependencias de Android, compartido entre app (offline) y servidor (online).
- **Backend online:** Firebase Blaze (alerta de \$1 y corte automático en \$5) + Cloud Run (Ktor + `core` en Kotlin/JVM) + Cloud Tasks + Cloud Scheduler + FCM + Realtime Database (solo presencia) + Crashlytics + Firebase Hosting (`latest.json` y App Links). Ver [ADR 0003](docs/decisiones/0003-backend-firebase-cloud-run.md).

## Qué leer para implementar la v1 (en orden)
1. [docs/diseno.md](docs/diseno.md) — todas las decisiones funcionales de la v1 (ya cerradas).
2. [docs/requisitos.md](docs/requisitos.md) — lista verificable de `RF-01`–`RF-45` y `RNF-01`–`RNF-11`.
3. [docs/arquitectura.md](docs/arquitectura.md) — componentes, modelo de datos y separación `ServerGameState` / `PlayerGameView`.
4. [docs/pantallas.md](docs/pantallas.md) — flujo de las 8 pantallas en horizontal.
   - Referencia visual interactiva: [docs/maqueta-ovejas-y-ladrillos.html](docs/maqueta-ovejas-y-ladrillos.html). Es ilustrativa: si no coincide con los documentos, mandan los documentos.
5. **Reglas de la v1 únicamente:**
   - [docs/reglas/base.md](docs/reglas/base.md)
   - [docs/reglas/beginner_board.json](docs/reglas/beginner_board.json)
   - Secciones 1 (*Duelo en la isla*) y 4 (*Ladrón amigable*) de [docs/reglas/mercaderes-y-barbaros.md](docs/reglas/mercaderes-y-barbaros.md)
   - [docs/reglas/modos-de-juego.md](docs/reglas/modos-de-juego.md)
6. [docs/plan-de-tests.md](docs/plan-de-tests.md) — qué hay que probar y en qué orden.
7. [docs/etapas.md](docs/etapas.md) — en qué etapas se reparte la v1 (empezando por la etapa 0 de pruebas técnicas), y qué requisitos y pruebas cierran cada una.

> **Ignorar durante la v1:** `navegantes.md`, `ciudades-y-caballeros.md`, `exploradores-y-piratas.md`, `ampliacion-5-6.md` y las secciones 2, 3 y 5–10 de `mercaderes-y-barbaros.md`. Son para versiones futuras.

## Reglas de oro del proyecto
- Usar siempre identidad, nombre y arte propios (el nombre del juego es **Ovejas y Ladrillos**, y el modo de a dos es **Duelo en la isla**; sin marcas ni arte de terceros).
- No duplicar reglas del juego fuera de `core`.
- No agregar el permiso `REQUEST_INSTALL_PACKAGES` (las actualizaciones se descargan desde el navegador).
- En online, nunca exponer manos ajenas, cartas de PV ocultas ni el orden del mazo al cliente.
- Mantener la app en español y con accesibilidad (paleta daltónica Okabe-Ito, letra más grande, símbolos `● ▲ ■ ◆` en las piezas).
- No usar emojis en la UI (botones, menús, avisos); los emojis del chat entre jugadores sí van.
- Para la iconografía, usar iconos vectoriales de librería (por ejemplo Material Symbols o Lucide) o assets propios de `assets/`.
