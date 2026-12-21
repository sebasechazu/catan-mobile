# 0003. Backend online: Firebase Blaze + Cloud Run (Kotlin)

- Fecha: 2026-12-21
- Estado: **aceptada**

## Contexto
La app necesita:
- Partidas online en vivo (5 min/turno) y asincrónicas (24 h/turno), con relojes que corran aunque nadie tenga la app abierta.
- Información oculta y azar confiable (ningún jugador ve manos ajenas ni manipula dados/mazos).
- Login con Google, lista de amigos, chat, ranking y notificaciones push.
- Mantener el costo en \$0 en la práctica para un grupo de amigos, y **no duplicar las reglas del juego** en dos lenguajes.

El plan Spark de Firebase no incluye Cloud Functions ni Cloud Tasks, por lo que no alcanza para timers ni validación autoritativa.

## Decisión
Usar **Firebase (plan Blaze con alerta de presupuesto en \$1)** dentro del mismo proyecto GCP junto con **Cloud Run** corriendo en **Kotlin/JVM**:
- **Firebase Auth** (Google Sign-In vía Credential Manager).
- **Firestore** (estado público de la partida, vista filtrada por jugador `PlayerGameView`, chat, amigos, perfiles, ranking).
- **Cloud Run (Ktor + `catan-core` en Kotlin/JVM)** para validar comandos, sortear dados/mazos, ejecutar timeouts/IA y mantener el estado oculto en un documento/colección privada inaccesible al cliente.
- **Cloud Tasks** para disparar vencimientos exactos (5 min, 24 h, 12 h de descarte, 1 min de voto de pausa) contra Cloud Run.
- **Firebase Cloud Messaging (FCM)** para notificaciones push (gratis sin límite).
- **Firebase Hosting** para servir `latest.json` (actualizaciones del APK) y la página de respaldo / `assetlinks.json` de los links de invitación.

## Alternativas evaluadas
- **AWS Amplify Gen 2 / serverless** (Lambda Kotlin + DynamoDB + EventBridge Scheduler + Cognito + SNS/FCM): también ofrece capa *Always Free* permanente y corre Kotlin en Lambda, pero tiene mayor complejidad de configuración (IAM, API Gateway/AppSync) e igual depende de FCM en Android.
- **Supabase Free Tier**: Postgres + Edge Functions + `pg_cron` gratis, pero se pausa tras 7 días sin tráfico y no ejecuta Kotlin de forma nativa.

## Consecuencias
- **A favor:**
  - Un solo código de reglas (`catan-core` en Kotlin puro) para offline, online, IA y tests.
  - Integración oficial y sencilla con Android nativo ([0002](0002-motor-3d.md)).
  - Costo real esperado: \$0/mes para un grupo de amigos (las cuotas gratuitas de Firestore, Auth, FCM y Cloud Run cubren sobradamente el tráfico).
- **En contra:**
  - Requiere tarjeta asociada en Google Cloud (mitigado con alerta de presupuesto en \$1).
  - *Cold start* ocasional de Cloud Run al escalar a cero en la primera jugada tras un período inactivo (imperceptible en asincrónico; manejable en vivo).
