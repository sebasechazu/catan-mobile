# Cambios

## Sin versión
### Agregado
- Estructura de documentación: README, diseño, requisitos, arquitectura y registro de decisiones.
- Reglas del juego base, de las expansiones (Navegantes, Ciudades y Caballeros, Mercaderes y Bárbaros, Exploradores y Piratas) y de las ampliaciones 5-6.
- Notas sobre qué reglas pesan en cada modo de juego.
- Diseño de la v1 cerrado, con requisitos por versión y las decisiones 0002 (motor 3D) y 0003 (backend).
- Plan de tests (`docs/plan-de-tests.md`).
- Los 6 colores de jugador de cada paleta.
- Tipografías: Pixelify Sans para los títulos y Nunito para el resto.
- Las 8 frases rápidas del chat.
- Premio de cada uno de los 10 logros: siete avatares y tres diseños de piezas.
- Etapas de la v1 (`docs/etapas.md`), con el reparto de requisitos y pruebas.
- Reglas que faltaba definir: plazo de descarte en vivo, tiempo vencido, espectador, empates en el ranking, fichas y neutrales de a dos, números del tablero al azar, colocación en el tablero de principiantes y tope diario de XP.
- Flujo de las 8 pantallas y maqueta interactiva de referencia, con acceso directo a cuatro momentos: descarte por un 7, abandonar, actualización obligatoria y Duelo en la isla.
- Tablero fijo para principiantes (`beginner_board.json`).
- `AGENTS.md`, guía para agentes de IA.
- 13 imágenes 3D tipo juguete e iconos propios para 2, 3 y 4 jugadores.

### Cambiado
- El tablero y las piezas en 3D se arman por código, sin modelos generados aparte.
- Al vincular Google, el invitado conserva toda su experiencia, sus logros y sus estadísticas, sin tope y una sola vez.
- Jugar solo contra la compu es siempre sin internet y sin el bono de online.
- Las ofertas de comercio mandan notificación solo en partidas por turnos.
- El modo de a dos se llama "Duelo en la isla" en la app.
- El ladrón amigable sigue la variante oficial (`mercaderes-y-barbaros.md` §4).

### Corregido
- Contradicciones entre el diseño, los requisitos, las reglas y las pantallas.
- Gran Ejército de a dos, cuando se descarta un Caballero, y ladrón que ya está en el desierto al vencer el tiempo.
- Cómo medir la Gran Ruta Comercial cuando hay circuitos (`base.md` §11).
- Datos de ejemplo de la maqueta que no seguían el diseño (XP, ranking y logros).

### Quitado
- Alternativas repetidas en `arquitectura.md` (siguen en las decisiones 0002 y 0003).
- Fuentes de la decisión 0002 que no respaldaban nada del texto.
