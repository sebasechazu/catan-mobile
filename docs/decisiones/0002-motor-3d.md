# 0002. Motor para los gráficos 3D

- Fecha: 2026-12-21
- Estado: **propuesta** (no decidida)
- Nota (2026-12-21): Sebas posterga la decisión para más adelante; todavía no conoce mucho Godot. El prototipo queda para cuando se pase a código.

## Contexto
El [diseño](../diseno.md) pide un juego en 3D, vistoso, con el Monopoly del celular como referencia. La decisión [0001](0001-android-kotlin.md) dice Android en Kotlin. Además el juego necesita:
- Partidas online en vivo y por turnos asincrónicos.
- Entrar con Google, amigos, invitaciones, chat y notificaciones al celular.
- Jugar contra la compu.
- Costo cero (la app es gratis) y que lo pueda llevar adelante una sola persona.

## Opciones

| Opción | 3D vistoso | Cuánto Kotlin | Online, Google y notificaciones | Costo | Para un dev solo | Madurez |
|---|---|---|---|---|---|---|
| **Kotlin + SceneView (Filament)** | Bueno para mostrar modelos; para un juego hay que armar todo a mano (cámara, animaciones, selección de piezas, efectos) | Todo | Directo: es una app Android normal, con los SDK de Google y Firebase | Gratis (Apache 2.0) | Fácil de empezar, difícil de llegar a "vistoso" | Estable en Android, pero su propia página dice que es para apps que quieren un modelo en pantalla **sin** motor de juegos |
| **Korge** | Pensado para 2D; el 3D no es su fuerte | Todo | Hay que integrarlo a mano | Gratis | Medio | Comunidad chica |
| **libGDX + KTX** | Posible, pero el 3D es básico y lleva mucho trabajo propio | Todo | Integración a mano con Android | Gratis (Apache 2.0) | Medio a difícil para 3D | Muy maduro, con versiones en 2026 (1.14.x), pero fuerte en 2D |
| **Godot 4 + Godot-JVM** | Motor 3D completo: escenas, luces, animaciones, efectos | **Casi todo**: Godot-JVM permite programar el juego en Kotlin. Godot-JVM 1.0 se declara lista para producción y exporta a Android | Plugins oficiales de Google Play (logros, compras) y plugins de la comunidad para Firebase (login, notificaciones) | Gratis (MIT), sin regalías | Editor visual que ayuda mucho; curva media | Godot muy activo (versión 4.6 en 2026, trabajo fuerte en Android). Godot-JVM es un proyecto de la comunidad, más chico |
| **Unity** | El más probado para juegos 3D en celulares | **Nada**: se programa en C# | SDK oficiales de Firebase y Google, muchísimo material | Gratis (Personal) mientras se facture menos de USD 200.000 al año; la pantalla "Made with Unity" es opcional desde Unity 6 | Curva media; muchísimos tutoriales | El más maduro, pero cambió su política de precios en 2023 y la revirtió en 2024 |
| **Híbrido: reglas en Kotlin + gráficos en otro motor** | El del motor elegido | Las reglas, la IA y el servidor en Kotlin; los gráficos en el lenguaje del motor | Según el motor | Según el motor | Más difícil: dos lenguajes y un puente entre ellos | Depende |

## Recomendación
**Godot 4 programado en Kotlin con Godot-JVM**, con las reglas del juego y la IA en un módulo de Kotlin puro, separado de los gráficos.

Por qué:
- Es la única opción que da un motor 3D de verdad y a la vez deja programar en Kotlin.
- Es gratis para siempre (licencia MIT, sin regalías ni límites de facturación).
- El módulo de reglas en Kotlin puro se puede usar igual en el teléfono, en la IA y, si hace falta, en un servidor también escrito en Kotlin.

Riesgos y cómo cubrirlos:
- **Godot-JVM es un proyecto de la comunidad.** Si en algún momento falla, Godot se puede programar en su propio lenguaje (GDScript) sin cambiar de motor, y el módulo de reglas en Kotlin no se toca.
- **Login con Google y notificaciones dependen de plugins de terceros en Godot.** Hay que probarlos al principio con un prototipo chico.

Si la prioridad fuera solo "lo más vistoso con menos riesgo", la opción sería **Unity**, pero implica dejar Kotlin y programar en C#.

### Prueba sugerida antes de decidir
Un prototipo de pocos días en Godot + Godot-JVM que:
1. Muestre el tablero 3D de Catán con cámara y fichas.
2. Exporte a un celular Android.
3. Entre con Google y reciba una notificación.

Si las tres cosas andan, la decisión pasa a "aceptada".

## Fuentes (consultadas el 2026-12-21)
- SceneView: https://github.com/sceneview/sceneview
- libGDX 1.14.1: https://libgdx.com/news/2026/05/gdx-1-14-1
- Godot en celulares (abril 2026): https://godotengine.org/article/godot-mobile-update-apr-2026/
- Godot-JVM (Kotlin para Godot): https://github.com/utopia-rise/godot-kotlin-jvm
- Plugins de Firebase para Godot: https://github.com/godot-x/firebase
- Unity, fin del cargo por instalación y plan Personal: https://unity.com/blog/unity-is-canceling-the-runtime-fee
- Unity, planes y precios: https://unity.com/products/pricing-updates
