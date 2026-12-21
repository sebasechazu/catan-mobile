# 0002. Motor para los gráficos 3D

- Fecha: 2026-12-21
- Estado: **aceptada**

## Contexto
El [diseño](../diseno.md) pide un juego en 3D tipo juguete, colorido, con cámara fija y doble toque para acercar. La decisión [0001](0001-android-kotlin.md) fija Android en Kotlin. Además el juego necesita:
- Partidas online en vivo y por turnos asincrónicos.
- Entrar con Google, amigos, invitaciones, chat, accesibilidad (letra más grande, daltonismo) y notificaciones al celular.
- Jugar contra la compu sin internet.
- Costo cero / mínimo (la app es gratis) y que lo pueda llevar adelante una sola persona.

Con la decisión [0003](0003-backend-firebase-cloud-run.md) (Firebase Blaze + Cloud Run en Kotlin), usar un motor con plugins de terceros para Firebase/Google/FCM sumaba fricción innecesaria.

## Decisión
**Kotlin nativo con Jetpack Compose + SceneView (Filament)** para los gráficos 3D, con las reglas del juego y la IA en un módulo separado de Kotlin puro (`catan-core`).

## Consecuencias
- **A favor:**
  - 100% Kotlin en cliente, reglas, IA y servidor (`catan-core` compartido).
  - Integración oficial y sin fricción con Firebase Auth (Credential Manager), Firestore, FCM, App Links, accesibilidad de letra grande y distribución por APK.
  - Para un tablero de cámara fija con estética low-poly tipo juguete, SceneView/Filament sobra en rendimiento y calidad visual.
- **En contra:**
  - Las animaciones 3D (dados, piezas, resaltados) y el raycasting se programan en código en vez de un editor visual tipo Godot/Unity.
- **Alternativa evaluada y descartada por ahora:** Godot 4 + Godot-JVM (mejor editor 3D, pero depende de plugins comunitarios para Firebase/Google/FCM y genera APK más pesado). Unity fue descartado por requerir C#.

## Fuentes (consultadas el 2026-12-21)
- SceneView: https://github.com/sceneview/sceneview
- libGDX 1.14.1: https://libgdx.com/news/2026/05/gdx-1-14-1
- Godot en celulares (abril 2026): https://godotengine.org/article/godot-mobile-update-apr-2026/
- Godot-JVM (Kotlin para Godot): https://github.com/utopia-rise/godot-kotlin-jvm
- Plugins de Firebase para Godot: https://github.com/godot-x/firebase
- Unity, fin del cargo por instalación y plan Personal: https://unity.com/blog/unity-is-canceling-the-runtime-fee
- Unity, planes y precios: https://unity.com/products/pricing-updates
