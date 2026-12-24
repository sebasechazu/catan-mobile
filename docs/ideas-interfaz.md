# Ideas para la interfaz

Última actualización: 2026-12-24

Lo que fue notando el dueño del proyecto al ver jugar la primera versión. **Son ideas para conversar, no decisiones:** antes de programar una hay que definirla con él, y lo que se decida pasa a [diseno.md](diseno.md) y [pantallas.md](pantallas.md).

## Las ideas

| | Idea | Cómo es hoy | Falta definir |
|---|---|---|---|
| 1 | **Jugadores alrededor del tablero**, como mirando la partida | Los rivales son una lista en el panel de la izquierda | **Definida** (ver [detalle abajo](#1-jugadores-alrededor-del-tablero) y [maqueta-ovejas-y-ladrillos.html](maqueta-ovejas-y-ladrillos.html)) |
| 2 | **Rivales personalizados:** Yorch, Turco y Gushtavo, cada uno con lo suyo | Los tres usan el mismo robot | **Definida** (identidad visual + frases al jugar; ver [detalle abajo](#2-rivales-personalizados)) |
| 3 | **Animar los dados** al tirarlos | Aparecen directamente en la barra de arriba | **Definida** (caída breve sobre el tablero y pase a la barra superior; ver [detalle abajo](#3-y-4-dados-y-cobro-de-recursos)) |
| 4 | **Animar lo que se cobra:** se destaca el número que salió y las cartas van hacia quien las cobra | Solo cambian las cantidades | **Definida** (secuencia pegada a los dados; ver [detalle abajo](#3-y-4-dados-y-cobro-de-recursos)) |
| 5 | **Que se note qué hay que colocar**, casa o camino | Una línea de texto arriba y marcas blancas en el tablero | **Definida** (cartel con pieza + marcas que laten + vista previa 3D al tocar; ver [detalle abajo](#5-que-se-note-qué-hay-que-colocar)) |
| 6 | **Mostrar al ladrón:** que camine, que la carta robada vuele y un aviso corto | Salta de golpe, y el robo solo figura en el panel de jugadas, que empieza cerrado | **Definida** (saltitos + carta volando + cartel breve arriba; ver [detalle abajo](#6-mostrar-al-ladrón-y-el-robo)) |
| 7 | **Puertos con vida:** un comerciante o un barquito con un cartel de lo que cambia | Un círculo con texto chico, como "2:1 Lana" | **Definida** (muelle con botecito 3D y cartel legible; ver [detalle abajo](#7-puertos-con-vida)) |
| 8 | **Más animaciones en general** | Casi no hay | **Definida** (jugada por jugada + sensación de juego de mesa; ver [detalle abajo](#8-más-animaciones-y-sensación-de-juego-de-mesa)) |

## Detalle para implementar

### 1. Jugadores alrededor del tablero

Referencia visual acordada: pantalla **5. Tablero y turno** de [maqueta-ovejas-y-ladrillos.html](maqueta-ovejas-y-ladrillos.html) (probar con 4 jugadores y con el momento *Duelo en la isla*).

- **Ubicación en las esquinas del tablero (horizontal):**
  - **4 jugadores:** rivales en arriba-izquierda, arriba-derecha y abajo-izquierda; jugador local en abajo-derecha.
  - **3 jugadores:** rivales en arriba-izquierda y arriba-derecha; jugador local en abajo-derecha (abajo-izquierda libre).
  - **2 jugadores (*Duelo en la isla*):** rival en arriba-izquierda (deja arriba-centro libre para las fichas de comercio) y jugador local en abajo-derecha. Los neutrales no ocupan esquina.
- **Ficha compacta (prioriza espacio para el tablero):**
  - Avatar circular con borde del color del jugador y su símbolo (`● ▲ ■ ◆`) cuando está activo.
  - Solo lo esencial a la vista: nombre corto, **puntos visibles** y **cantidad de cartas** (con ícono de mazo).
  - Anillo/borde destacado en quien tiene el turno activo.
- **Detalle al tocar:**
  - Al tocar cualquier jugador se abre una tarjeta flotante anclada a su esquina (sin cortarse en el borde de la pantalla) con: rol, puntos visibles, cartas en mano, caballeros jugados, caminos construidos, cantidad de cartas de desarrollo y premios (*Gran Ruta* / *Gran Ejército*).
  - Se cierra tocando fuera de la tarjeta, tocando de nuevo al jugador o con el botón de cerrar.
- **Relación con los paneles retráctiles:**
  - El panel izquierdo queda solo para **Mis cartas** (se quita la lista de jugadores).
  - El panel derecho mantiene **Chat / últimas jugadas**.
  - Ambos paneles arrancan cerrados para despejar el tablero; al abrir cualquiera de los dos, las fichas de las esquinas de ese lado se desplazan hacia adentro para no quedar tapadas.
- **Conexión con otras ideas:** la ficha de cada jugador (en especial su contador de cartas) pasa a ser el destino de las cartas que vuelan al cobrar recursos (idea 4) y al robar con el ladrón (idea 6).

### 2. Rivales personalizados

- **Alcance:** identidad visual y frases características para **Yorch**, **Turco** y **Gushtavo**. No cambian las reglas ni la estrategia de la IA (todos usan el mismo motor de juego).
- **Avatares propios:** usan las imágenes ya generadas en `assets/avatares/` (`avatar_yorch.png`, `avatar_turco.png`, `avatar_gushtavo.png`, ver [assets/README.md](../assets/README.md#avatares)) en las fichas de las esquinas, crear partida, lobby y podio.
- **Frases al jugar:**
  - En su turno dicen una frase corta con personalidad propia, mostrada en un globito breve junto a su avatar (aprovechando la ubicación en las esquinas de la idea 1).
  - El globito dura unos segundos y se va solo, sin frenar el ritmo de la partida ni tapar el tablero (y sin bloquear los toques).
  - **Por escribir más adelante:** el listado de frases de cada uno (por ejemplo: al arrancar turno o tirar dados, al construir, al mover el ladrón/robar, al comerciar y al ganar/perder), con variedad para que no se repitan seguido.

### 3 y 4. Dados y cobro de recursos

Secuencia continua, ágil y corta (se repite en todos los turnos, así que no debe frenar la partida):

1. **Caída de los dados (~0,7–1 s):** al tirar (humano o compu), los dos dados caen y rebotan brevemente sobre el centro del tablero (con el sonido `dados.ogg`), sin alargar la animación.
2. **Subida a la barra (~0,25 s):** apenas frenan y muestran el resultado, se achican y pasan a su lugar en la barra superior.
3. **Destaque de casillas (~0,4 s):** al llegar el resultado arriba, se iluminan los hexágonos cuyo número coincide (y laten sus fichas de número). Si uno está bloqueado por el ladrón, no produce.
4. **Vuelo de cartas (~0,5 s):** desde cada hexágono destacado salen las cartas de recurso y vuelan hacia el contador de cartas de cada jugador que cobra (en su esquina de la idea 1), con el sonido `cobrar_recursos.ogg`, y al llegar se actualizan las cantidades (y tu mano si cobraste vos).

*(Si se juega con Mazo de dados de 36 cartas en lugar de 2d6, el paso 1 muestra la carta que sale del mazo con la misma duración corta y después sigue igual con los pasos 2–4.)*

### 5. Que se note qué hay que colocar

- **Cartelito compacto arriba:** muestra la imagen de la pieza que corresponde (`poblado.png`, `camino.png`, `ciudad.png` o `ladron.png`, ya listas en `assets/piezas/`) junto con un texto corto (*"Colocá un poblado"*, *"Colocá un camino"*, *"Mejorá a ciudad"*, *"Mové al ladrón"*).
- **Marcas en el tablero:** los lugares válidos se muestran con marcas luminosas que laten suave (evitando renderizar decenas de piezas 3D a la vez para no ensuciar el mapa ni bajar de 30 FPS).
- **Vista previa al tocar:** al tocar un lugar válido, recién ahí se apoya la pieza 3D translúcida en el tablero para confirmar con **Poner acá** / **Mover acá** o **Cancelar** (sensación de apoyar la ficha en la mesa antes de soltarla).

### 6. Mostrar al ladrón y el robo

- **Movimiento del ladrón (~0,6 s):** en lugar de teletransportarse, el ladrón da 2 o 3 saltitos rápidos sobre el tablero hasta el nuevo hexágono (como mover un peón con la mano), acompañado del sonido `mover_ladron.ogg`.
- **Vuelo de la carta robada (~0,5 s):** sale una carta desde la esquina del jugador robado hacia la esquina de quien roba (con `robo.ogg`).
  - Para los demás jugadores vuela siempre boca abajo (dorso).
  - Para quien roba y para el robado, muestra brevemente el recurso robado antes de sumarse/restarse.
- **Aviso breve arriba (~2 s):** un cartelito corto en la parte superior para no chocar con los globitos de frases de los rivales (idea 2): *"Yorch le robó a Turco"*, o con el recurso si estás involucrado (*"Le robaste 1 ladrillo a Turco"* / *"Yorch te robó 1 lana"*). La mecánica de reglas no cambia.

### 7. Puertos con vida

- **Diseño 3D por código:** muelle corto de madera con un **botecito 3D** que se balancea suavemente en el agua (en línea con [assets/README.md](../assets/README.md#tablero-y-piezas-3d), sin necesidad de generar imágenes de un comerciante).
- **Cartel claro:** junto al puerto, un cartel bien legible con `3:1` o `2:1` y el ícono del recurso (usando los PNG de `assets/recursos/`).

### 8. Más animaciones y sensación de juego de mesa

Todas las animaciones de turno son cortas (< 0,5 s) para no trabar la partida, y sirven también para dar ritmo a los turnos de la compu (RF-22).

**Jugada por jugada:**
- **Construir (camino, poblado, ciudad):** la pieza baja desde arriba con sensación de peso y un ligero rebote al apoyarse en el tablero (`construir_madera.ogg` / `construir_piedra.ogg`). Al mejorar un poblado a ciudad, el poblado se retira y cae la ciudad en su lugar.
- **Comerciar:** las cartas cruzan rápido entre las esquinas de los jugadores involucrados (o entre el jugador y la banca), con `comercio.ogg`.
- **Descarte por un 7:** las cartas descartadas salen de la esquina de quien descarta y se van hacia el centro (`descarte.ogg`).
- **Cartas de desarrollo:** al comprar, sale una carta boca abajo hacia el jugador; al jugar (Caballero, Abundancia, Monopolio, Carreteras), se muestra brevemente dada vuelta en el centro (`carta_desarrollo.ogg`).
- **Gran Ruta / Gran Ejército:** destello corto en la ficha del jugador que la toma + aviso breve arriba.
- **Cambio de turno:** pulso suave en el borde activo del siguiente jugador (`terminar_turno.ogg`).

**Toques de mesa y ambiente (para que se sienta físico y no una seguidilla seca de eventos):**
- **Física y tacto:** rebote natural en la caída de los dados (idea 3), peso/asentamiento al apoyar piezas y elevación suave de las cartas al seleccionarlas en la mano.
- **Ambiente vivo y liviano:** movimiento sutil del agua alrededor de la isla, balanceo suave de los botecitos en los puertos y nubes pasajeras lentas o sombras suaves sobre el tablero (siempre cuidando mantener 30 FPS o más en el celular de referencia, RNF-11).

## Orden sugerido

1. ~~**Definir los lugares de los jugadores (1).**~~ *(Definida)*
2. ~~**Rivales (2).**~~ *(Definida; falta cargar las frases de cada uno)*
3. ~~**Dados y cobro (3 y 4).**~~ *(Definidas)*
4. ~~**Qué colocar (5) y ladrón (6).**~~ *(Definidas)*
5. ~~**Puertos (7) y el repaso general (8).**~~ *(Definidas)*

## A tener en cuenta

- Los turnos de la compu animados (RF-22) son parte de la [etapa 1](etapas.md#etapa-1-primera-partida) y están pendientes.
- En la partida no hay scroll y los paneles no tapan el tablero ([pantallas.md](pantallas.md)).
- Las animaciones que se repiten en todos los turnos tienen que ser cortas.
- El tablero tiene que seguir a 30 cuadros por segundo o más (RNF-11).
- El tablero, las piezas y los barquitos se arman por código ([decisión 0002](decisiones/0002-motor-3d.md)): para los puertos no hace falta generar imágenes, salvo que se quiera un retrato del comerciante.
- Las imágenes de los rivales ya están en [assets/README.md](../assets/README.md#avatares) (`avatar_yorch.png`, `avatar_turco.png`, `avatar_gushtavo.png`).
