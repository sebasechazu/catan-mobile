# Etapas de la primera versión

Última actualización: 2026-12-25

Orden para construir la v1 de a partes, empezando por jugar contra la compu sin internet. No cambia el alcance ni las reglas: solo reparte lo que ya está en [requisitos.md](requisitos.md), [pantallas.md](pantallas.md) y [plan-de-tests.md](plan-de-tests.md). No tiene fechas.

| Etapa | Qué se puede jugar al terminarla | Requisitos | Pruebas |
|---|---|---|---|
| [0. Pruebas técnicas](#etapa-0-pruebas-técnicas) | Nada todavía: se comprueba que lo más riesgoso funciona | — | — |
| [1. Primera partida](#etapa-1-primera-partida) | Una partida completa contra la compu, de 3 o 4, sin internet | 8 | 38 |
| [1.5. Interfaz de la partida](#etapa-15-interfaz-de-la-partida) | La misma partida, con los jugadores alrededor del tablero y las jugadas animadas | 1 | 1 |
| [2. Juego completo sin internet](#etapa-2-juego-completo-sin-internet) | También *Duelo en la isla*, con reglas caseras, tutorial, niveles y logros, y se publica el primer APK | 13 | 15 |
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
- Para la prueba de Google, la clave para firmar la app. Se crea al cerrar la [etapa 2](#etapa-2-juego-completo-sin-internet), así que esa prueba se hace después de crearla y antes de empezar la 3. Las demás no la necesitan.
- Firebase en el plan pago (Blaze), con tarjeta y la alerta de \$1, porque Cloud Run lo pide. Ahí se registra la app con su identificador, `com.ovejasyladrillos`, y el SHA-1 de la clave. Google no deja repetir esa combinación en dos proyectos: si el de esta etapa es solo de prueba, hay que quitarla de ahí antes de registrarla en el definitivo.
- Un celular con Android 9 y 3 GB de RAM, o lo más parecido que se consiga, para medir el rendimiento.

---

## Etapa 1. Primera partida

**Al terminarla:** entrás como invitado, elegís 3 o 4 jugadores y jugás una partida entera contra la compu, en modo avión si querés. Si cerrás la app, la partida se puede seguir después.

**Requisitos (8):** RF-01, RF-13, RF-16, RF-17, RF-26, RF-28, RNF-02, RNF-04.

**Pantallas:** inicio como invitado, principal con compu rápida y la partida guardada, crear partida, tablero y turno, comercio, y un final simple con las posiciones.

**Pruebas que la cierran (38):**
- Motor: M01 a M32.
- Compu contra compu: C02, C03, C04, C05, C07.
- A mano: A13.

**Se adelanta:**
- Requisitos: los dos tipos de dados con 3 y 4 jugadores (RF-14), las ofertas contra la compu (RF-19), la calidad de la compu (RF-21), RF-11 de 3 y 4 jugadores, comerciar y construir combinados (RF-15), la compu que comercia (RF-20), la partida guardada en la pantalla principal (RF-23), el panel de cartas (RF-29), entrar como invitado (RF-30) y los símbolos en las piezas (RNF-07).
- Pruebas: A01 en modo avión, A03 sin el chat, C01 con 3 y 4 jugadores y sin reglas caseras, C06 sin lo de partidas por turnos, y de C08, cuánto gana la compu.

**Necesita antes:**
- De la etapa 0, el tablero 3D.
- De la lista de [assets/README.md](../assets/README.md): las cartas, incluidas Gran Ruta y Gran Ejército, los recursos y las piezas que hay que rehacer, y el icono de la app. El tablero y las piezas en 3D se arman por código ([decisión 0002](decisiones/0002-motor-3d.md)).

**Estado (2026-12-24):** se juega entera, con M01 a M32, C02 a C05, C07 y A13 cumplidas. Mientras se desarrolla, el juego se prueba en la computadora: la firma, el APK publicado y las mediciones en el celular se hacen al cerrar la [etapa 2](#etapa-2-juego-completo-sin-internet).

## Etapa 1.5. Interfaz de la partida

**Al terminarla:** la partida contra la compu se siente como un juego de mesa: los rivales están alrededor del tablero, cada uno con su cara y sus frases, y se ve lo que hace cada jugador. No cambia las reglas ni cómo juega la compu.

Cada punto está definido en el [detalle](#1-jugadores-alrededor-del-tablero) de abajo. La referencia visual es la pantalla 5 de la [maqueta](maqueta-ovejas-y-ladrillos.html).

**Requisitos (1):** RF-22.

**Orden de trabajo:**

| | Qué se hace | Cómo es hoy |
|---|---|---|
| 1 | **Jugadores alrededor del tablero**, con 3 y 4 jugadores. Va primero porque las cartas vuelan hacia esas fichas | Los rivales son una lista en el panel de la izquierda |
| 2 | **Rivales personalizados** | Los tres usan el mismo robot |
| 3 y 4 | **Dados y cobro de recursos** | Los dados aparecen en la barra de arriba y solo cambian las cantidades |
| 5 | **Que se note qué hay que colocar** | Una línea de texto arriba y marcas blancas en el tablero |
| 6 | **Ladrón y robo** | El ladrón salta de golpe y el robo solo figura en el panel de jugadas, que empieza cerrado |
| 7 | **Puertos con vida** | Un círculo con texto chico, como "2:1 Lana" |
| 8 | **Las demás animaciones y el ambiente** | Casi no hay |

**Pantallas:** tablero y turno. Los avatares de los rivales van también en crear partida y en el final.

**Pruebas que la cierran (1):**
- A mano: A02.

**Se adelanta:**
- Requisitos: los sonidos de las jugadas que se animan (RNF-05).
- Pruebas: A03 sin el chat, con las fichas en las esquinas.

**Queda para después:** las esquinas de *Duelo en la isla* se hacen en la etapa 2, junto con ese modo, y los avatares en el lobby, en la 3.

**Necesita antes:**
- La partida de la etapa 1, que ya se juega entera.
- Pasar a la app los avatares de los rivales, que ya están listos en [assets/README.md](../assets/README.md#avatares). Los sonidos ya están en la app.

**Para tener en cuenta en todos los puntos:**
- No hay scroll y ningún aviso, globito o barra de acciones tapa el tablero ni las fichas de las esquinas, incluso con letra grande (RNF-07). Los paneles retráctiles sí se abren por encima.
- Las animaciones van en una cola visual separada del estado guardado: si se cierra la app a mitad de una animación, la partida sigue consistente al volver.
- Lo que se repite en cada turno es corto para que varios turnos seguidos de la compu no se hagan largos.
- Al cerrarla, conviene hacer una comprobación rápida de fluidez en el celular de referencia para detectar a tiempo si el ambiente 3D baja de 30 FPS (la medición formal de A14 y C08 queda al cierre de la etapa 2).

**Detalles técnicos a resolver:**
- **De qué hexágono sale cada carta (punto 4):** hoy `ResourcesProduced` dice cuánto cobró cada jugador, pero no desde qué hexágono. Ese detalle lo tiene que informar `core`, con su prueba: la app no lo recalcula, porque ahí entran el ladrón y la banca corta. El mismo evento sale con las cartas del segundo poblado, sin tirada de dados.
- **Movimiento continuo en el tablero (puntos 3 a 8):** hoy `BoardScene` dibuja solo cuando algo cambia (`FrameRatePolicy.OnDemand`) y rearma todas las piezas juntas. Lo que se mueve (pieza que cae, ladrón, botecitos, agua, marcas que laten) va en nodos propios que cambian de posición o de escala, sin rearmar mallas en cada cuadro. Se redibuja seguido solo mientras algo se mueve y con la partida a la vista: en segundo plano se frena.

### 1. Jugadores alrededor del tablero

Referencia visual acordada: pantalla **5. Tablero y turno** de [maqueta-ovejas-y-ladrillos.html](maqueta-ovejas-y-ladrillos.html) (probar con 4 jugadores y con el momento *Duelo en la isla*).

- **Ubicación en las esquinas del tablero (horizontal):**
  - **4 jugadores:** rivales en arriba-izquierda, arriba-derecha y abajo-derecha; jugador local siempre en abajo-izquierda.
  - **3 jugadores:** rivales en arriba-izquierda y arriba-derecha; jugador local en abajo-izquierda (abajo-derecha libre).
  - **2 jugadores (*Duelo en la isla*):** rival en arriba-izquierda (deja arriba-centro libre para las fichas de comercio) y jugador local en abajo-izquierda. Los neutrales no ocupan esquina.
- **Ficha compacta (prioriza espacio para el tablero):**
  - Avatar circular con borde del color del jugador y su símbolo (`● ▲ ■ ◆`) cuando está activo.
  - Solo lo esencial a la vista: nombre corto, **puntos visibles** y **cantidad de cartas** (con ícono de mazo).
  - Anillo/borde destacado en quien tiene el turno activo.
- **Detalle al tocar:**
  - Al tocar cualquier jugador se abre una tarjeta flotante anclada a su esquina (sin cortarse en el borde de la pantalla) con: rol, puntos visibles, cartas en mano, caballeros jugados, caminos construidos, cantidad de cartas de desarrollo y premios (*Gran Ruta* / *Gran Ejército*).
  - Se cierra tocando fuera de la tarjeta, tocando de nuevo al jugador o con el botón de cerrar.
- **Relación con los paneles retráctiles y barras:**
  - El panel izquierdo queda solo para **Mis cartas** (se quita la lista de jugadores).
  - El panel derecho mantiene **Chat / últimas jugadas**.
  - Ambos paneles arrancan cerrados para despejar el tablero; al abrirlos ocupan todo el alto de la pantalla, por encima del contenido y sin moverlo.
  - La ficha del jugador local (abajo-izquierda) queda ubicada por encima o al costado de la barra de acciones rápidas, sin pisarse con los botones ni al agrandar la letra.
- **Conexión con otros puntos:** la ficha de cada jugador (en especial su contador de cartas) pasa a ser el destino de las cartas que vuelan al cobrar recursos (punto 4) y al robar con el ladrón (punto 6).

### 2. Rivales personalizados

- **Alcance:** identidad visual y frases características para **Yorch**, **Turco** y **Gushtavo**. No cambian las reglas ni la estrategia de la IA (todos usan el mismo motor de juego).
- **Avatares propios:** usan las imágenes ya generadas en `assets/avatares/` (`avatar_yorch.png`, `avatar_turco.png`, `avatar_gushtavo.png`, pasadas a `drawable-nodpi` en `.webp`, ver [assets/README.md](../assets/README.md#avatares)) en las fichas de las esquinas, crear partida, lobby y podio. En esta etapa el jugador local sigue con `avatar_oveja.webp` (elegir avatar entra en la etapa 2).
- **Frases al jugar:**
  - En su turno dicen una frase corta con personalidad propia, mostrada en un globito breve junto a su avatar (punto 1).
  - El globito dura unos segundos y se va solo, sin frenar el ritmo de la partida ni tapar el tablero (y sin bloquear los toques).
  - **Turco** es el comerciante y saluda con "maquinón"; **Yorch** es el más bueno y saluda con "hermano"; **Gushtavo** es el malvado, saluda con "pibe" y usa términos de informática. Las frases están en `Phrases.kt`.
  - Hablan siempre al robar, al ofrecer o cerrar un cambio y al terminar la partida; al empezar el turno y al construir, solo a veces. No repiten la misma frase dos veces seguidas.
  - Si una ventana tapa la ficha (una oferta o el final), la frase se muestra en la ventana.

### 3 y 4. Dados y cobro de recursos

Secuencia continua, ágil y corta (se repite en todos los turnos, así que no debe frenar la partida):

1. **Caída de los dados (~0,8 s, más ~1,2 s quietos para que se lea qué salió):** al tirar (humano o compu), los dos dados caen y rebotan brevemente en el aire, sobre una bandeja translúcida que flota por encima del centro del tablero y de sus piezas (con el sonido `dados.ogg`), sin alargar más la animación.
2. **Subida a la barra (~0,25 s):** apenas frenan y muestran el resultado, se achican y pasan a su lugar en la barra superior.
3. **Destaque de casillas (~0,4 s):** al llegar el resultado arriba, se iluminan los hexágonos cuyo número coincide (y laten sus fichas de número). Si uno está bloqueado por el ladrón, no produce.
4. **Vuelo de cartas (~0,5 s):** desde la posición en pantalla de cada hexágono destacado (proyectada según el zoom actual, o desde el borde más cercano si quedó fuera de cámara) salen las cartas de recurso y vuelan hacia la posición actual del contador de cartas de cada jugador que cobra (en su esquina, punto 1), con el sonido `cobrar_recursos.ogg`, y al llegar se actualizan las cantidades (y tu mano si cobraste vos).

*(Si sale un **7**, en lugar de los pasos 3 y 4 suena `siete.ogg` y la cola encadena en orden: descartes de quienes tengan más de 7 cartas, movimiento del ladrón y robo — puntos 6 y 8 — sin solapar pasos. Si se juega con Mazo de dados de 36 cartas en lugar de 2d6, los dados ruedan igual y muestran lo que salió del mazo.)*

### 5. Que se note qué hay que colocar

- **Cartelito compacto arriba:** muestra la imagen de la pieza que corresponde (`pieza_poblado.webp`, `pieza_camino.webp`, `pieza_ciudad.webp` o `pieza_ladron.webp`, ya en la app desde `assets/piezas/`) junto con un texto corto (*"Colocá un poblado"*, *"Colocá un camino"*, *"Mejorá a ciudad"*, *"Mové al ladrón"*), en una zona fija que no se pisa con los avisos breves ni con los globitos de los rivales.
- **Marcas en el tablero:** los lugares válidos se muestran con marcas luminosas que laten suave (evitando renderizar decenas de piezas 3D a la vez para no ensuciar el mapa ni bajar de 30 FPS).
- **Vista previa al tocar:** al tocar un lugar válido, recién ahí se apoya la pieza 3D translúcida en el tablero para confirmar con **Poner acá** / **Mover acá** o **Cancelar** (sensación de apoyar la ficha en la mesa antes de soltarla).
- **Si alcanza para varias piezas:** el cartelito muestra todas con *"Elegí dónde construir"*, y al tocar un lugar queda solo la que va ahí.

### 6. Mostrar al ladrón y el robo

- **Movimiento del ladrón (~0,6 s):** en lugar de teletransportarse, el ladrón da 2 o 3 saltitos rápidos sobre el tablero hasta el nuevo hexágono (como mover un peón con la mano), acompañado del sonido `mover_ladron.ogg`.
- **Vuelo de la carta robada (~0,5 s):** sale una carta desde la esquina del jugador robado hacia la esquina de quien roba (con `robo.ogg`).
  - Para los demás jugadores vuela siempre boca abajo (dorso).
  - Para quien roba y para el robado, muestra brevemente el recurso robado antes de sumarse/restarse.
- **Aviso breve arriba (~2 s):** un cartelito corto en la parte superior para no chocar con los globitos de frases de los rivales (punto 2): *"Yorch le robó a Turco"*, o con el recurso si estás involucrado (*"Le robaste 1 arcilla a Turco"* / *"Yorch te robó 1 lana"*). La mecánica de reglas no cambia.

### 7. Puertos con vida

- **Diseño 3D por código:** muelle corto de madera con un **botecito 3D** amarrado contra la costa, que se balancea suavemente en el agua (en línea con [assets/README.md](../assets/README.md#tablero-y-piezas-3d), sin necesidad de generar imágenes de un comerciante).
- **Cartel claro:** del lado del mar, más afuera que el barco, un cartel bien legible con `3:1` o `2:1` y el ícono del recurso (usando los `recurso_*.webp` ya en la app desde `assets/recursos/`).

### 8. Más animaciones y sensación de juego de mesa

Las animaciones de esta lista son cortas (menos de 0,5 s; los dados, el cobro y el ladrón tienen sus propios tiempos, más arriba) para no trabar la partida, y sirven también para dar ritmo a los turnos de la compu (RF-22).

**Jugada por jugada:**
- **Construir (camino, poblado, ciudad):** la pieza baja desde arriba con sensación de peso y un ligero rebote al apoyarse en el tablero (`construir_madera.ogg` / `construir_piedra.ogg`). Al mejorar un poblado a ciudad, el poblado se retira y cae la ciudad en su lugar.
- **Comerciar:** las cartas cruzan rápido entre las esquinas de los jugadores involucrados (o entre el jugador y la banca), con `comercio.ogg`.
- **Descarte por un 7:** las cartas descartadas salen de la esquina de quien descarta y se van hacia el centro (`descarte.ogg`).
- **Cartas de desarrollo:** al comprar, sale una carta boca abajo hacia el jugador; al jugar (Caballero, Abundancia, Monopolio, Carreteras), se muestra brevemente dada vuelta en el centro (`carta_desarrollo.ogg`).
- **Gran Ruta / Gran Ejército:** destello corto en la ficha del jugador que la toma + aviso breve arriba.
- **Cambio de turno:** pulso suave en el borde activo del siguiente jugador (`terminar_turno.ogg`).

**Toques de mesa y ambiente (para que se sienta físico y no una seguidilla seca de eventos):**
- **Física y tacto:** rebote natural en la caída de los dados (punto 3), peso/asentamiento al apoyar piezas y elevación suave de las cartas al seleccionarlas en la mano.
- **Ambiente vivo y liviano:** movimiento sutil del agua alrededor de la isla, balanceo suave de los botecitos en los puertos y nubes pasajeras lentas o sombras suaves sobre el tablero. Se arman simples y desacoplados para poder bajarles el detalle o apagarlos si al medir en el celular de referencia (A14, etapa 2) bajan de 30 FPS (RNF-11).

---

## Etapa 2. Juego completo sin internet

**Al terminarla:** está todo lo que se puede jugar sin internet: *Duelo en la isla*, reglas caseras, tutorial, reglamento, estadísticas, niveles y logros. Es una buena versión para pasarles a los amigos, porque la app ya avisa cuando hay una más nueva.

**Requisitos (13):** RF-11, RF-14, RF-15, RF-24, RF-25, RF-41, RF-42, RNF-03, RNF-05, RNF-06, RNF-07, RNF-09, RNF-11.

**Pantallas:** se completan crear partida, comercio y fin de partida para jugar contra la compu. Se suman *Duelo en la isla* en el tablero (con sus [esquinas](#1-jugadores-alrededor-del-tablero)), el tutorial, el reglamento, la configuración, el perfil local y el aviso de versión nueva.

**Pruebas que la cierran (15):**
- Motor: M33 a M39.
- Compu contra compu: C01, C08.
- A mano: A04, A05, A06, A09, A10, A14.

**Se adelanta:**
- Requisitos: estadísticas (RF-36) y logros con sus premios (RF-39) de lo jugado en el celular, fin de partida con datos curiosos y revancha contra la compu (RF-27), avatar y color en el perfil local (RF-31) y nivel con lo jugado en el celular (RF-38).
- Pruebas: O18 y O20 sin lo online, y los datos curiosos y la revancha offline de A08.

**Al final de la etapa, con el juego ya completo:**
1. Crear la clave de firma, con una copia de respaldo fuera de GitHub. Tiene que ser siempre la misma desde el primer APK.
2. Publicar el primer APK en Releases con el flujo de GitHub Actions, que compila, corre las pruebas del motor, firma y publica (RF-41). El flujo ya está armado: falta cargar los secretos de GitHub y darle permiso para publicar `latest.json` ([arquitectura](arquitectura.md#secretos-de-github-actions)).
3. Medir en el celular cuánto tarda la compu en decidir (C08) y si el tablero anda fluido con todas las animaciones (A14).
4. Publicar una segunda versión y comprobar que se actualiza sin perder datos (A09), antes de pasársela a los amigos.

**Necesita antes:**
- Las etapas 1 y 1.5.
- Los avatares de [assets/README.md](../assets/README.md#avatares), que ya están listos. Los tres diseños de piezas que dan los logros se arman por código.
- El proyecto de Firebase **definitivo** (por ahora en el plan gratuito, solo para publicar `latest.json` en Hosting y para Crashlytics; en la etapa 3 se pasa al plan pago Blaze sin cambiar `google-services.json` ni el SHA-1). `latest.json` sale ya con todos sus campos, incluida `protocolVersion` ([formato](arquitectura.md#latestjson)), para que estas versiones entiendan la actualización obligatoria de la etapa 3.
- Migraciones de la base local desde esta versión, que es la primera que se reparte.

**Estado (2026-12-24):** cerrada con la v0.1.2. A06 y A14 se dieron por buenas con lo que anota el [plan de tests](plan-de-tests.md). El motor ya tiene *Duelo en la isla* y las dos reglas caseras, y la compu los juega (M33 a M39 y C01 cumplidas). Las dos cosas ya se eligen al crear la partida, y *Duelo en la isla* se juega entero en pantalla. El reglamento, con buscador, se abre desde crear partida y en medio de una partida, que queda en pausa mientras se lee. El tutorial es una partida corta ya armada, que se juega de a un paso y no toca la partida guardada. La configuración tiene la paleta daltónica, la letra grande y el volumen de los efectos; la cuenta se suma en la etapa 3. El perfil local tiene los 6 avatares del principio y los 6 colores de cada paleta: tu color se respeta en cualquier lugar que te toque y los demás se reparten entre los rivales. Las estadísticas se cuentan en el motor, se guardan con cada partida terminada y se ven en el perfil. De ahí salen el nivel y los 10 logros, que se avisan al terminar la partida; sus premios, 7 avatares y 3 diseños de piezas, se eligen en el perfil (O18 y O20 cumplidas, sin lo online). El final muestra la experiencia ganada y los datos curiosos: los dados que salieron, las cartas cobradas, quién robó más y el camino más largo. El aviso de versión nueva ya está en la app: aparece en el inicio, cuenta qué trae y abre la descarga en el navegador. El proyecto de Firebase definitivo ya está creado y la app informa los cierres con Crashlytics en las versiones publicadas. `latest.json` sale con el primer APK ([cómo](arquitectura.md#latestjson)).

## Etapa 3. En vivo con amigos

**Al terminarla:** entrás con Google, agregás amigos, los invitás y juegan en vivo, con la compu en los lugares libres. Nadie puede ver cartas ajenas ni tocar los dados, y un corte de internet no rompe la partida.

**Requisitos (17):** RF-02, RF-03, RF-04, RF-09, RF-21, RF-27, RF-30, RF-31, RF-32, RF-36, RF-38, RF-39, RF-40, RF-44, RF-45, RNF-01, RNF-08.

**Orden de trabajo sugerido:**
1. **Cuentas y amigos:** entrar con Google, elegir nombre de usuario, perfil, amigos/solicitudes y migración sin tope del invitado.
2. **Servidor y partida en vivo básica:** Ktor + `core` en Cloud Run, lobby, comandos con `commandId` y `stateVersion`, vistas filtradas (`PlayerGameView`) y eventos por jugador (que después usa el resumen de la etapa 5).
3. **Relojes, estabilidad y versiones:** presencia en Realtime Database, Cloud Tasks, barrido de Cloud Scheduler con detección de caídas, desconexión/espectador, revancha online y `protocolVersion`.

**Pantallas:** entrar con Google, elegir nombre de usuario, lobby (incluida la revancha online y los avatares de los rivales de la compu), amigos y solicitudes, eliminar cuenta, reloj de turno, descarte con cuenta regresiva, abandonar, y espectador sin chat.

**Pruebas que la cierran (26):**
- Motor: M40, M41.
- Online: O01, O03, O05, O06, O08, O10, O12, O13, O18, O19, O20, O21, O22, O23, O25, O26, O27, O28, O29, O30, O31.
- A mano: A01, A11, A12.

**Se adelanta:**
- Requisitos: ofertas en vivo (RF-19) y las de la compu en vivo (RF-20), tiempo vencido y reemplazo en vivo (RF-08), invitar dentro de la app y por link (RF-33), y que solo jueguen juntas las versiones compatibles (RF-43).
- Pruebas: C06 en vivo, M42 sin el ranking, O02 sin notificaciones ni resumen, O04 y A07 sin el chat, O07 y O24 en vivo, O14 con una sola partida en vivo, O15 sin el reloj de partidas por turnos, y la revancha online de A08.

**Necesita antes:**
- La etapa 2, porque todo lo que ganó el invitado se pasa a la cuenta de Google y la clave de firma ya está creada.
- Las pruebas técnicas pendientes de la [etapa 0](#etapa-0-pruebas-técnicas): **Entrar con Google** (con la clave de la etapa 2), **arranque en frío** de Cloud Run, **presencia** en Realtime Database y **latencia de `us-central1`** (antes de crear el Firestore definitivo, porque su región no se puede cambiar).
- Pasar el proyecto de Firebase definitivo al plan pago (Blaze), con tarjeta, alerta de \$1 y corte automático en \$5, y levantar el servidor con verificación de tokens, comandos con `commandId` y `stateVersion`, presencia en Realtime Database y el barrido por minuto de Cloud Scheduler ([decisión 0003](decisiones/0003-backend-firebase-cloud-run.md), [arquitectura](arquitectura.md)).
- La página web que abre el link de invitación. *Publicada con la v0.2.0 (`hosting/public/invitacion.html`).*

**Estado (2026-12-25):** cerrada con la v0.2.0, la primera con juego online. En el celular del usuario, con la app publicada, anduvieron la actualización, la entrada con Google y el link de una sala. Antes se jugó con el servidor de internet, entre un celular y un emulador, una partida de 3 hasta el final, con experiencia y revancha, y se eliminó una cuenta. Cómo quedó armada la nube está en [arquitectura](arquitectura.md), y las medidas, en la [decisión 0003](decisiones/0003-backend-firebase-cloud-run.md#región).

De sus 26 pruebas quedan 3 abiertas, y ninguna frena la etapa 4:
- **O25 y O28:** hacen falta dos versiones de las reglas, y todavía hay una sola. El límite de 7 días para la app anterior ya está programado.
- **A12:** falta pasar el progreso de un invitado a una cuenta con la versión publicada.

Lo jugado con la v0.2.0 no va a contar para el ranking de la etapa 4: el historial no guarda el puesto, y el usuario eligió que arranque de cero.

## Etapa 4. En vivo completo

**Al terminarla:** durante la partida se puede chatear, pausar y seguir otro día, y las partidas entre humanos suman para el ranking.

**Requisitos (3):** RF-29, RF-35, RF-37.

**Cómo va (2026-12-25):** publicada en el servidor y en la v0.3.0. Están el chat (RF-29 y RF-35), la pausa (RF-07, menos seguir sin quien no vuelve) y el ranking (RF-37), en el servidor y en la app. Se probaron en local, entre un celular y un emulador de Android: chat, pausa, vuelta, final y ranking. Para cerrarla faltan A03 y A07 a mano, con la app publicada.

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

**Cómo va (2026-12-25):** toda programada y publicada. Está el reloj de 24 horas en el servidor, con las 12 horas para descartar, y se elige **En vivo** o **Por turnos** al tocar "Con amigos". Se vio en local en el emulador de Android, con la otra persona simulada. La principal muestra todas las partidas abiertas, primero donde te toca, y el servidor no deja jugar dos en vivo a la vez (O14). Las notificaciones están programadas en el servidor y en la app, y se vieron en el emulador entregando a mano lo que manda el servidor. Con el servidor publicado, la de invitación y la de "es tu turno" llegaron por Firebase a un celular con la app cerrada (O16). Al entrar se muestra el resumen desde el último turno propio, visto en el emulador. En una partida en pausa se puede **Seguir sin los que faltan** (O11), visto en el emulador con las fechas adelantadas. El plazo de 7 días para la versión anterior está en el servidor y en la app (O15), y se vio en el emulador con una versión nueva de prueba. Todo esto está publicado en el servidor y en la v0.4.0. Con esa versión se jugó parte de una partida por turnos entre un celular y un emulador: anduvieron los avisos, la lista de partidas abiertas y el resumen. Para cerrarla faltan O07, O24 y A08.

**Pantallas:** principal con varias partidas y las que te toca jugar primero, resumen desde tu último turno, **Seguir sin los que faltan** en la sala de reanudación, y actualización obligatoria con el tiempo que queda.

**Pruebas que la cierran (10):**
- Compu contra compu: C06.
- Online: O02, O07, O09, O11, O14, O15, O16, O24.
- A mano: A08.

**Necesita antes:** las etapas 3 y 4. El icono de las notificaciones ya está en la app.

---

## Aclaración

Contra la compu sin internet se toma que no hay reloj, porque los plazos están definidos solo para partidas en vivo y por turnos.

## Recuento

- **Requisitos v1:** 43 funcionales y 10 no funcionales, 53 en total. Cada uno está en una etapa. RF-12, RF-18 y RNF-10 son para más adelante.
- **Pruebas:** 42 del motor, 8 de compu contra compu, 31 online y 14 a mano, 95 en total. Cada una está en una etapa.
