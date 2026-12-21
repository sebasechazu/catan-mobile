# Arquitectura

Todavía sin decidir. Cada decisión que se tome acá se registra también en [decisiones/](decisiones/).

## Preguntas a responder
- ¿Dónde viven las reglas del juego (motor de reglas) y cómo se comparten entre el modo contra la compu y el modo online?
- ¿Hace falta un servidor? ¿Cuál?
- ¿Dónde se guardan las partidas asincrónicas?
- ¿Cómo se sortean los dados y los mazos para que nadie pueda hacer trampa?
- ¿Cómo se avisa "es tu turno"?
- ¿Cómo se representan los mapas (base, escenarios de expansiones)?
- ¿Cómo se agregan las expansiones como módulos?

## Motor gráfico para el 3D (pendiente)
El diseño pide gráficos 3D vistosos. Eso afecta qué tecnología usar junto con Kotlin. Opciones a evaluar, sin elegir todavía:
- **Kotlin con una biblioteca 3D para Android** (por ejemplo Filament o SceneView): todo en Kotlin, pero el 3D y las animaciones son más trabajo a mano.
- **libGDX**: motor de juegos que se puede usar con Kotlin; el soporte 3D es más básico.
- **Un motor de juegos completo** (por ejemplo Unity o Godot): mucho más fácil para el 3D, pero el código del juego no sería Kotlin (C# o GDScript), lo que choca con la decisión [0001](decisiones/0001-android-kotlin.md).
- **Mezcla:** reglas del juego en Kotlin y la parte visual en otro motor.

Comparación y recomendación en la decisión propuesta [0002](decisiones/0002-motor-3d.md).

## Componentes
Pendiente.

## Modelo de datos
Pendiente. Las reglas ya describen las entidades: hexágonos, vértices, aristas, piezas, cartas, jugadores, turno.
