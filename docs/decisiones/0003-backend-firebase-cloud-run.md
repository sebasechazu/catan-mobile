# 0003. Backend online: Firebase Blaze + Cloud Run (Kotlin)

- Fecha: 2026-12-21 (ampliada el 2026-12-23: presencia, seguridad, jugadas simultáneas, versiones, corte de gasto, barrido de vencimientos y región)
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
- **Cloud Run (Ktor + `core` en Kotlin/JVM)** para validar comandos, sortear dados/mazos, ejecutar timeouts/IA y mantener el estado oculto en un documento/colección privada inaccesible al cliente.
- **Cloud Tasks** para disparar los vencimientos de hasta 24 h (turno, descarte, voto de pausa, ofertas de la compu en vivo) contra Cloud Run.
- **Cloud Scheduler** para un barrido por minuto: deja la señal de vida del servidor, procesa los vencimientos que se perdieron y cierra lobbies y pausas viejas. Una sola tarea, dentro de la cuota gratis.
- **Firebase Cloud Messaging (FCM)** para notificaciones push (gratis sin límite).
- **Firebase Hosting** para servir `latest.json` (actualizaciones del APK) y la página de respaldo / `assetlinks.json` de los links de invitación.
- **Firebase Realtime Database**, solo para la presencia (quién tiene la partida abierta), porque Firestore no tiene `onDisconnect`.
- **Firebase Crashlytics** para enterarse de los cierres de la app, que se reparte por APK.

### Región
Todo en **`us-central1`** (Iowa): Realtime Database no está disponible en Sudamérica, y conviene que el servidor y las bases estén juntos. Para un juego por turnos, la demora extra desde Argentina no molesta; se mide en la etapa 0. **La ubicación de Firestore no se puede cambiar después de crearla**, así que se confirma antes de crear el proyecto definitivo.

**Medido el 2026-12-24** desde la PC de desarrollo, con el servidor en Cloud Run, antes de conectarlo a Firestore:
- Un pedido tarda unos 210 ms de ida y vuelta (el peor de 120, 272 ms).
- Después de 17 minutos sin uso, la primera respuesta tardó 1,6 s con la caché de clases de Java (AOT) y 3,8 s sin ella, con una sola medición de cada una. La caché se arma en [server/Dockerfile](../../server/Dockerfile).
- Con Firestore conectado, encender tarda 4,2 s según el registro de Cloud Run (5,3 s antes de ajustar la caché), porque la conexión se abre antes de aceptar pedidos. Por eso la app tiene que despertar al servidor (`GET /salud`) al entrar a lo online, sin esperar a la primera jugada.
- Con una cuenta de verdad, leer la cuenta tardó 0,65 s y guardar el nombre de usuario 0,51 s, medidos en el servidor (una vez cada uno). Falta medir una jugada.

### Seguridad, jugadas simultáneas y versiones
- Ktor verifica el ID token de Firebase en cada comando. Los endpoints de vencimientos y del barrido solo aceptan llamadas de Cloud Tasks y Cloud Scheduler con token OIDC de una cuenta de servicio propia.
- Cada comando lleva `commandId` y `stateVersion`, y se aplica en una transacción de Firestore (detalle en [arquitectura.md](../arquitectura.md)).
- Cada partida guarda `rulesVersion` y `schemaVersion`; `core` conserva las reglas de cada versión con partidas abiertas.

### Costo
- La alerta de presupuesto en \$1 **solo avisa**: no corta nada. Por eso hay además un **corte automático en \$5/mes**: el presupuesto publica en Pub/Sub y una función desactiva la facturación del proyecto (lo online se frena hasta reactivarla a mano).
- El corte **no garantiza** un máximo de \$5: los gastos se informan con demora y se puede pasar.
- **Cómo está puesto (2026-12-24):** el presupuesto *Ovejas y Ladrillos: alerta y corte* avisa por mail en \$1 y en \$5, y publica el gasto en el tema `gasto` de Pub/Sub. Lo lee la función `corte-de-gasto` ([código](../../corte-de-gasto/corte.js)), que al llegar a \$5 desvincula la facturación. En cada aviso comprueba que tenga el permiso para cortar y falla si no. Su cuenta de servicio solo puede vincular o desvincular la facturación de este proyecto. Pruebas: `node --test` en `corte-de-gasto/`.
- Topes: Cloud Run con máximo 2 instancias y cola de Cloud Tasks con límite de envíos por segundo.

### Cómo volver después de un corte
El corte apaga **todos** los servicios del proyecto, también los gratuitos. Para volver:
1. Buscar qué causó el gasto y arreglarlo **antes** de reactivar.
2. Reactivar la facturación cuanto antes, porque Google puede borrar recursos si queda mucho tiempo así.
3. Comprobar que sigan Cloud Run, la cola de Cloud Tasks, la tarea de Cloud Scheduler y las bases; volver a crear lo que falte.
4. Correr el barrido. El corte se ve como una caída más: los turnos vencidos no se castigan, los relojes se reponen y las partidas siguen.
5. Entrar a una partida de prueba y hacer una jugada.

## Alternativas evaluadas
- **AWS Amplify Gen 2 / serverless** (Lambda Kotlin + DynamoDB + EventBridge Scheduler + Cognito + SNS/FCM): también ofrece capa *Always Free* permanente y corre Kotlin en Lambda, pero tiene mayor complejidad de configuración (IAM, API Gateway/AppSync) e igual depende de FCM en Android.
- **Supabase Free Tier**: Postgres + Edge Functions + `pg_cron` gratis, pero se pausa tras 7 días sin tráfico y no ejecuta Kotlin de forma nativa.

## Consecuencias
- **A favor:**
  - Un solo código de reglas (`core` en Kotlin puro) para offline, online, IA y tests.
  - Integración oficial y sencilla con Android nativo ([0002](0002-motor-3d.md)).
  - Costo real esperado: \$0/mes para un grupo de amigos (las cuotas gratuitas de Firestore, Auth, FCM y Cloud Run cubren sobradamente el tráfico).
- **En contra:**
  - Requiere tarjeta asociada en Google Cloud (mitigado con la alerta en \$1 y el corte automático en \$5).
  - *Cold start* ocasional de Cloud Run al escalar a cero en la primera jugada tras un período inactivo (imperceptible en asincrónico; en vivo hay que medirlo en la etapa 0 de [etapas.md](../etapas.md) y, si pasa de unos segundos, usar CDS/AppCDS o arrancar la instancia al abrir el lobby).
  - Desactivar la facturación puede borrar recursos si queda así mucho tiempo: hay que reactivarla pronto después de un corte.
