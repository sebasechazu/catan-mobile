# Diseño de *Ovejas y Ladrillos*

Especificación funcional de referencia (**v1 cerrada**). Todo lo listado en las secciones 1–11 está **decidido**. La sección 12 solo guarda temas post-v1 (no bloquean el desarrollo de la v1).

Última actualización: 2026-12-23

---

## 1. Visión y público
- Juego de colonizar una isla, comerciar y construir, basado en las reglas de Catán, para Android.
- **Nombre propio:** *Ovejas y Ladrillos* (sin la palabra "Catán", que es marca registrada). Antes de publicarlo algún día, verificar que el nombre esté libre.
- **Principio de diseño:** todo el juego tiene que ser fácil de entender, también para chicos y adolescentes.
- **Público:** grupo de amigos de alrededor de 40 años, con onda gamer.

## 2. Plataforma y tecnología
- **Android en Kotlin nativo** (Jetpack Compose + SceneView/Filament para 3D). Ver [ADR 0001](decisiones/0001-android-kotlin.md) y [ADR 0002](decisiones/0002-motor-3d.md).
- **Versión mínima de Android:** **API 28 (Android 9.0)**.
- **Backend online:** Firebase Blaze (alerta de presupuesto en \$1) + Cloud Run en Kotlin/JVM. Ver [ADR 0003](decisiones/0003-backend-firebase-cloud-run.md) y [arquitectura.md](arquitectura.md).
- **Identificador de la app** (`applicationId`): `com.ovejasyladrillos`. Es interno: en el celular se lee "Ovejas y Ladrillos". No se cambia después de repartir la app, porque Android la tomaría como otra distinta y se perderían los datos locales.
- Solo celular en **horizontal** (tablet queda para más adelante).
- Solo **español**.
- **Rendimiento mínimo:** el tablero se mueve a 30 cuadros por segundo o más en un celular de referencia con Android 9 y 3 GB de RAM, la app arranca en menos de 5 s y el APK pesa menos de 80 MB.
- **Errores y datos:** los cierres inesperados se informan con Firebase Crashlytics, sin datos personales. Los datos locales (incluido el perfil de invitado y la partida guardada) entran en la copia de seguridad automática de Android, que ayuda al cambiar de celular o reinstalar. No es una garantía: depende de que esté activada y de cuándo se hizo la última copia. Lo seguro es vincular Google.

## 3. Modos de juego
- Contra la computadora: se juega siempre en el celular, **sin internet** y sin el bono de XP de online. XP, logros y estadísticas se sincronizan al volver la conexión. Hay **una sola partida contra la compu guardada** a la vez: empezar otra pide confirmar que se descarta la guardada.
- Contra amigos online.
- Mezclando amigos y compu en la misma partida (ej. 2 amigos + 2 compus). Una partida online necesita **al menos 2 humanos** para empezar. Si los invitados no aceptan, el creador puede pasarla a una partida contra la compu en el celular, con la misma configuración.
- Partidas **en vivo** (5 min/turno) o **por turnos / asincrónicas** (24 h/turno).
- Varias partidas asincrónicas abiertas a la vez; en vivo, **una activa a la vez** (una partida en vivo pausada no ocupa ese lugar).
- Varios jugadores en un mismo teléfono ("pasar el teléfono") queda para después de la v1.

### Pausa en partidas en vivo
- Se puede pausar y retomar otro día mediante votación unánime de los jugadores **conectados** (se excluye del quórum a quienes estén desconectados >30 s o ya fueron reemplazados por la compu).
- Si un jugador elegible no vota en 1 minuto, cuenta como **no**.
- Para pedir una pausa tiene que haber **al menos 2 humanos conectados**. Mientras se vota, el reloj del turno se frena. Cada jugador puede pedirla **una sola vez** entre un turno propio y el siguiente.
- No se puede pedir durante la colocación inicial, mientras se resuelve un 7 ni con una acción a medias. Al pausar, las ofertas de comercio abiertas se cancelan.
- Al pausar se guarda el tiempo restante del turno; al reanudar, el jugador activo conserva ese tiempo (mínimo 2 minutos).
- Para reanudar tienen que estar todos los jugadores que no fueron reemplazados por la compu. Cualquiera de ellos propone reanudar desde la pantalla principal: a los demás les llega un aviso dentro de la app (o push si no la tienen abierta) y la partida sigue cuando están todos en la sala de reanudación.
- Mientras está pausada, un jugador puede abandonarla: la compu lo reemplaza y ya no hace falta para reanudar.
- **Si alguien no vuelve:** cuando la partida lleva 7 días o más en pausa y pasaron 48 h desde el **aviso de reanudación** a los que faltan, los que están en la sala pueden seguir sin él, si todos los presentes aceptan (alcanza con un humano). La compu lo reemplaza y cobra 0 de ranking, como si hubiera abandonado. Así, dejar una partida colgada no sirve para evitar una derrota.
  - Cuenta el primer aviso enviado **desde el día 5 de la pausa**. Los anteriores no valen para esto, y volver a proponer no reinicia las 48 h.
  - Esta opción se habilita junto con las notificaciones push ([etapa 5](etapas.md#etapa-5-por-turnos)), para no reemplazar a alguien que nunca se enteró.
- Una partida pausada que no se reanuda en **30 días** se cierra sola, sin ranking ni XP (cuenta como no terminada).
- **Conectado** quiere decir que la app tiene esa partida abierta. Se mide con la presencia de Firebase Realtime Database, que guarda cada conexión por separado y la hora de la última desconexión: con dos celulares, alcanza con que uno siga conectado.

### Desconexión y vencimiento de tiempo
- En vivo, si sale un **7**, los afectados tienen **1 minuto** para descartar, y mientras tanto se pausa el reloj de quien está jugando. Si no eligen a tiempo, se descarta al azar.
- En vivo, si alguien se desconecta, su reloj de 5 min sigue corriendo; al vencer, la compu juega en su contra hasta que vuelva (como mucho 3 turnos seguidos, porque a la tercera lo reemplaza del todo).
- Cuando vence el tiempo de un **turno propio**, la partida no se cancela; la compu juega en contra:
  - En fase de **tirar/jugar:** solo tira los dados (no construye ni comercia). Si sale 7, descarta al azar y mueve el ladrón al desierto (sin robar). Si ya está en el desierto, se queda ahí.
  - En **colocación inicial:** coloca en un vértice/arista legal al azar de bajo puntaje. No se pierde ninguna carta, pero cuenta para el reemplazo.
  - Al final de todo, pierde 1 carta de **recurso** al azar, que vuelve a la banca (si tiene 0, no pierde nada).
  - Si el tiempo vence **después de tirar**, no se tira de nuevo, pero también pierde la carta y el turno cuenta para el reemplazo.
  - Si la compu tiró y salió un 7, los demás tienen su plazo normal para descartar. Cuando terminan, la compu mueve el ladrón, se pierde la carta y **el turno termina**: el jugador no lo retoma.
  - **Acciones a medias:** la compu las cierra de la forma más simple. Los caminos gratis de *Construcción de carreteras* que faltaban no se ponen (la carta ya se gastó). Un ladrón que faltaba mover, por un 7 o por un Caballero, va al desierto sin robar (o se queda ahí si ya estaba).
  - En ***Duelo en la isla***: si falta la segunda tirada, la compu la hace (y si sale 7, lo resuelve como arriba). Si falta ubicar una pieza neutral, va al azar a un lugar válido. Si en un comercio forzado ya se sacaron las 2 cartas, las 2 que hay que dar se eligen al azar.
  - A la **tercera vez seguida** en turnos propios, la compu lo reemplaza del todo, queda como espectador (ve solo la información pública, sin las cartas de nadie, y puede seguir escribiendo en el chat) y la partida sigue. (Vencer un descarte ajeno por 7 no suma a ese contador.)
- Un jugador puede **abandonar** la partida a propósito: la compu lo reemplaza del todo, igual que a la tercera vez.
- Si la compu reemplazó a **todos los humanos**, la partida se cierra y no suma al ranking.
- Si se cae el **servidor**, un turno que vence durante la caída no tiene castigo ni cuenta para el reemplazo. Al volver, el jugador activo retoma con su tiempo restante (mínimo 2 minutos en vivo y 4 h por turnos).
  - Se considera que hubo caída si pasa cualquiera de estas tres cosas:
    1. El servidor estuvo **3 minutos o más sin dar señales de vida** en algún momento de ese turno. Deja una señal por minuto, así que el hueco se ve aunque no haya podido anotar ningún error.
    2. El vencimiento se procesa **más de 1 minuto tarde**.
    3. En los 2 minutos antes del vencimiento, el servidor no pudo procesar una jugada de ese jugador por un error propio.
  - Si el servidor se cayó y volvió **antes** del vencimiento, al vencer tampoco hay castigo: el jugador recibe el tiempo que duró la caída, con los mismos mínimos. Cada caída se compensa una sola vez por turno.
  - Si la caída fue durante un **descarte**, los que faltan descartar tienen de nuevo 1 minuto en vivo o 4 h por turnos. Si fue durante una **votación de pausa**, la votación se cancela.

### Ofertas de comercio
Valen en todos los modos:
- Solo el **jugador activo** inicia una oferta. Los demás aceptan, rechazan o contraofertan.
- Hay **una oferta abierta por vez**. El que la hizo la puede retirar mientras nadie la aceptó, y mandar otra retira la anterior.
- Si va dirigida a varios, **se la lleva el primero que acepta**; para los demás se cierra.
- Cada destinatario tiene su propio hilo con el activo, con **2 contraofertas en total por hilo como máximo** (por ejemplo: el rival contraoferta y el activo puede contraofertar una vez más; después el rival solo acepta o rechaza). Contraofertar (incluso si lo hace el jugador activo en el hilo de un rival) no cierra la oferta original para los demás; cuando alguien acepta cualquier oferta o contraoferta, se cierran todos los hilos.
- Al aceptar se vuelve a comprobar que los dos tengan las cartas. Si a uno ya no le alcanzan, la oferta se cancela y se avisa.
- Lo que queda sin respuesta se rechaza solo al terminar el turno.
- **La compu, en vivo:** cuando ofrece a humanos espera **30 segundos** como máximo; sin respuesta, cuenta como rechazo y sigue. Hace 2 ofertas por turno como máximo. Cuando recibe una oferta que también va a humanos, contesta a los **10 segundos**, para no ganarles siempre de mano.
- **La compu en el celular**, sin otros humanos, espera tu respuesta sin límite y contesta al instante. Si una oferta de la compu también va a otros, primero contestás vos. Si te piden cartas que no tenés, se rechaza sola.

### Partidas por turnos (asincrónicas)
- Al entrar, resumen rápido de lo ocurrido desde el último turno propio.
- Si sale un **7**, se pausa el reloj de 24 h del jugador activo y se abre una ventana paralela de **12 h** para que descarten los afectados. Si no descartan a tiempo, la compu descarta al azar. Al resolverse, el activo retoma con su tiempo restante (mínimo 4 h).
- Al crear una partida por turnos se avisa que puede durar semanas (con 4 jugadores, una vuelta puede tardar hasta 4 días).

### Versiones nueva y vieja de la app
Vale para las partidas en vivo y por turnos:
- Cuando sale una versión con otra `protocolVersion`, la anterior sigue sirviendo **7 días** para terminar o seguir las partidas que ya estaban abiertas. Para crear una partida o entrar a una nueva hay que actualizar.
- Pasados los 7 días, sin actualizar no se puede jugar online. Una partida **en vivo** que está activa en ese momento puede terminar igual.
- No actualizar **no frena el reloj ni suma un castigo aparte**: el turno vence como cualquier otro, y a la tercera vez seguida la compu lo reemplaza.
- Entre dos cambios de `protocolVersion` tienen que pasar 7 días como mínimo.
- Cada partida se juega hasta el final con las reglas de la versión con la que se creó, aunque mientras tanto salga una versión nueva. Las partidas nuevas usan las reglas nuevas.

### Información pública y oculta
- **Públicas** (las ven todos, también el espectador): las cartas que se descartan por un 7, los cambios con la banca y con otros jugadores, lo que se pide con Año de abundancia y lo que se lleva un Monopolio, la cantidad de cartas de cada mano y que alguien compró una carta de desarrollo.
- **Ocultas:** qué carta se robó (solo la saben el ladrón y el robado), qué carta de desarrollo se compró (solo el comprador), las manos ajenas, las cartas de PV sin revelar y el orden de los mazos.

## 4. Crear una partida (v1)
- **Jugadores:** 2, 3 o 4. De a 2, el modo se llama **Duelo en la isla** en la app y usa la variante oficial *Catán para dos* ([mercaderes-y-barbaros.md §1](reglas/mercaderes-y-barbaros.md#1-catán-para-dos-variante-oficial-de-2-jugadores)).
  - Los poblados neutrales se ponen **antes** que los de los jugadores, en los dos lugares fijos del reglamento. Los poblados iniciales de los jugadores también dan fichas si tocan el desierto o la costa.
  - Las acciones con fichas y el descarte de un Caballero se pueden hacer en cualquier momento del turno propio, también antes de tirar.
  - Los dos caminos gratis de *Construcción de carreteras* también le dan un camino cada uno a un neutral.
  - Los neutrales tienen las piezas de cualquier jugador (5 poblados y 15 caminos). Si a los dos se les acaban los poblados, va un camino; si no queda ninguna pieza que se pueda poner, no se pone nada.
  - En versiones futuras (5-6 y expansiones), mostrar solo las versiones compatibles según [docs/README.md](README.md#cantidad-de-jugadores-por-versión).
- **Tablero:** al azar (con los números en la espiral oficial, [base.md §3](reglas/base.md#3-armado-del-tablero)) o fijo para principiantes ([reglas/beginner_board.json](reglas/beginner_board.json)). En los dos, cada jugador coloca sus primeros poblados.
- **Origen de números:** dados al azar (2d6) o mazo de dados (36 cartas, se vuelve a mezclar cuando quedan 5). En *Duelo en la isla* con mazo, si la segunda carta repite el número de la primera, esa carta se aparta como usada (no produce) y se saca otra; el "quedan 5" se cuenta igual que siempre.
- **Puntos para ganar:** fijos en 10.
- **Orden de los jugadores:** lo sortea el sistema al empezar (también en la revancha) y se muestra a todos. El primero coloca primero y juega primero.
- **Variante activa siempre en v1:** *comerciar y construir combinados* (en cualquier orden y varias veces en el mismo turno).
- **Reglas caseras opcionales** (fijas toda la partida, combinables entre sí):
  - **Ladrón amigable:** el ladrón no puede ponerse al lado de un poblado de quien tiene **2 puntos visibles o menos** (no cuenta cartas de PV ocultas), ni robarle. Si no hay otro lugar, va al desierto o se queda ahí. De a dos protege solo a los dos jugadores, no a los neutrales. Es la variante oficial de [mercaderes-y-barbaros.md §4](reglas/mercaderes-y-barbaros.md#4-ladrón-amigable-variante).
  - **Sin ladrón al principio:** el ladrón no actúa hasta que todos tengan **3 puntos visibles** (de a dos cuentan solo los dos jugadores, no los neutrales). Antes de eso, si sale 7 no hay descarte ni robo; los Caballeros se pueden comprar pero no jugar. **Una vez que el ladrón se activa, queda activo** toda la partida, aunque después alguien baje de 3 puntos.

### Lobby
- La configuración queda fija al crear la partida. Solo el creador puede empezar o sacar a alguien. En vivo, para empezar tienen que estar todos los humanos conectados.
- Si el creador se va, su lugar pasa al humano que entró primero después de él. Si no queda ninguno, el lobby se cierra.
- Un lobby que no empieza en **24 horas** se cierra solo.
- El link de invitación a una partida sirve mientras el lobby esté abierto y haya lugar. Si no, se avisa y se ofrece volver al inicio.

## 5. Contenido y versiones
- **v1:** solo juego base (2–4 jugadores).
- **Más adelante:** Navegantes, Ciudades y Caballeros, Mercaderes y Bárbaros, Exploradores y Piratas, y ampliaciones 5-6.

## 6. Inteligencia artificial
- Un solo nivel de dificultad en v1. **Mínimo de calidad:** en 1.000 partidas de 4, una compu contra tres jugadores que eligen jugadas válidas al azar gana al menos el 80 %, y contra tres jugadores con una **estrategia simple** gana al menos el 35 % (lo parejo sería 25 %). La estrategia simple coloca donde hay más probabilidad de cobrar, construye lo más valioso que puede pagar (ciudad, poblado, carta, camino), cambia solo con la banca y pone el ladrón donde más le duele al que va ganando. Cada decisión tarda menos de 2 s en el celular y menos de 1 s en el servidor.
- Comercia con todos (ofrece/acepta/contraoferta con jugadores y comercia con la banca).
- En **asincrónico**, responde ofertas de humanos al instante y **no** envía ofertas que frenen el turno esperando respuesta humana.
- Juega "limpio" (no ve cartas ocultas de los rivales).
- Los rivales de la compu se llaman **Yorch**, **Turco** y **Gushtavo**. Al armar la partida se elige quién ocupa cada lugar libre, uno por uno entre los que quedan, así ninguno se repite. Siempre juega al menos una persona, así que hay tres como máximo.
- Sus turnos se muestran animados paso a paso.

## 7. Pantallas, ayudas y experiencia de juego
Flujo completo en [pantallas.md](pantallas.md). Resumen:
- Pantalla principal con partidas abiertas; primero las que te toca jugar.
- Tutorial interactivo para quien nunca jugó.
- Reglamento consultable dentro de la app en cualquier momento.
- Durante la partida, marcar dónde se puede construir y qué construcciones alcanzan con las cartas actuales.
- Fin de partida con resumen, datos curiosos (ej. qué números salieron más) y botón de revancha. En online, la revancha abre un lobby nuevo con la misma configuración e invita a los mismos jugadores; los lugares de quien no acepta se pueden llenar con la compu (con al menos 2 humanos).

## 8. Estilo visual, zoom, sonido y accesibilidad
- **3D tipo juguete**, colorido y caricaturesco (referencia visual: Monopoly en celular). El tablero y las piezas se arman por código con SceneView, sin modelos generados aparte ([ADR 0002](decisiones/0002-motor-3d.md)).
- **Cámara fija** (el jugador no la rota).
- **Zoom:** doble toque acerca **~2×** centrado en esa zona; pellizcar con dos dedos acerca o aleja de a poco, hasta **3×**; arrastrar mueve el tablero dentro de límites; otro doble toque (o botón "ver todo") vuelve a la vista completa.
- **Cartas y chat en paneles que se esconden** a los costados del tablero.
- **Jugadores alrededor del tablero:** una ficha compacta en cada esquina, con el detalle al tocarla.
- **Jugadas animadas y cortas:** dados, cobro, construcciones, ladrón, robo y comercio. Los rivales de la compu tienen avatar y frases propias. Detalle en la [etapa 1.5](etapas.md#etapa-15-interfaz-de-la-partida).
- **Paletas (2 curadas):** estándar vibrante y daltónica (**Okabe-Ito**), con 6 colores de jugador para elegir en cada una:
  - **Estándar:** rojo `#e11d48`, azul `#2563eb`, verde `#16a34a`, ámbar `#f59e0b`, violeta `#9333ea` y turquesa `#06b6d4`.
  - **Daltónica:** naranja `#d55e00`, azul `#0072b2`, verde `#009e73`, rosa `#cc79a7`, ámbar `#e69f00` y celeste `#56b4e9`.
- **Tipografía:** **Pixelify Sans** para los títulos, con onda retro pixel de los 90, y **Nunito** para el texto normal y los números, redondeada y muy legible (con opción de letra más grande). Las dos son gratuitas y tienen ñ y tildes. El tamaño no depende de los ajustes de letra ni de visualización del celular: sale del tamaño de la pantalla, para que nada se corte.
- **Símbolos por jugador en sus piezas** (además del color): `●` círculo, `▲` triángulo, `■` cuadrado, `◆` rombo.
- **Iconografía:** no usar emojis en la UI (los del chat entre jugadores sí van, ver §9); usar iconos vectoriales de librería (ej. Material Symbols / Lucide) o assets propios de `assets/`.
- **Sonido:** **sin música**; efectos de sonido retro de los 90 para todas las acciones (dados, construir madera/piedra, comercio, robo, 7, victoria, click de menú).
- Arte e identidad visual 100% propios (no usar nombre, logo ni arte de CATAN).

## 9. Cuentas, amigos y comunicación
- Inicio de sesión con **Google**. Si no hay internet la primera vez, o si Google falla, permite **invitado local** contra la compu y vincular Google después. Al vincular, conserva **toda** su experiencia, sus logros y sus estadísticas, una sola vez y sin el tope diario de §10. Si esa cuenta de Google ya tenía perfil, se le suma todo eso; si además ya tenía una partida offline guardada en ese mismo celular, se pide elegir cuál conservar (si no elige, queda la más reciente). El pase sin tope ocurre **una sola vez por cuenta de Google**: si después se vincula otro invitado a la misma cuenta, su experiencia entra con el tope diario.
- Perfil con **avatar** y **color preferido**. Si dos jugadores chocan en el lobby, el primero lo conserva y al segundo se le asigna otro libre (editable antes de empezar).
- **Nombre de usuario:** se elige la primera vez que se entra con Google. Es único, sin distinguir mayúsculas, de 3 a 15 letras, números o guion bajo, y se puede cambiar desde el perfil.
- **Lista de amigos:** buscar por nombre de usuario o compartir link de invitación (ej. WhatsApp, con página web de respaldo si todavía no tiene la app).
  - Al agregar por nombre se manda una solicitud, y la amistad empieza cuando el otro la acepta. El link de amistad dura 7 días y quien lo abre confirma antes de quedar como amigo.
  - Se puede eliminar a un amigo: desaparece de la lista y del ranking de los dos, sin aviso.
- **Cerrar sesión:** lo pendiente de sincronizar queda guardado en el celular para esa cuenta y se manda cuando vuelve a entrar. Si hay algo pendiente, se avisa antes de cerrar. Cada cuenta y el invitado tienen sus datos locales separados.
- **Eliminar la cuenta:** desde Configuración, con internet y confirmación. Se borran el perfil, los amigos, el progreso y sus avisos. En las partidas abiertas la reemplaza la compu, y en las terminadas figura como "Jugador eliminado".
- Invitaciones dentro de la app si el amigo está conectado; **notificación push** si no lo está.
- Push en partidas por turnos: cuando te toca jugar, cuando tenés que descartar y cuando te llega una oferta de comercio. En vivo, solo cuando te toca o tenés que descartar y la app está en segundo plano (las ofertas no mandan push), y cuando alguien propone reanudar una partida pausada sin que tengas la app abierta.
- **Chat dentro de la partida:** texto, frases rápidas prearmadas y emojis. Las 8 frases de la v1:
  - ¡Buena jugada!
  - ¿Quién cambia?
  - Dale, te toca.
  - ¡Qué suerte!
  - ¡A mí no me robes!
  - ¡Otra vez el siete!
  - Ya vuelvo.
  - ¡Buena partida!
- **Comercio entre jugadores:** ofrecer a todos o a jugadores elegidos, con contraofertas (máx. 2 por hilo).

## 10. Progreso, estadísticas, ranking y logros
- **Estadísticas** de partidas por jugador y resumen al final de cada partida.
- **Ranking entre amigos** (solo partidas **100% humanas** desde el inicio, validadas online; si un amigo es reemplazado por compu en medio de la partida igual cuenta; partidas contra compu y mixtas dan XP/logros pero no ranking):
  - Si hay empate en puntos, los empatados cobran el puesto más alto.
  - Los puestos se calculan con todos los asientos, también los que juega la compu en lugar de alguien. Quien abandonó o fue reemplazado por la compu cobra **0 puntos de ranking**, aunque la compu termine bien en su lugar (así abandonar nunca conviene). Si gana la compu en su lugar, los demás quedan del 2.° puesto para abajo.
  - **2 jugadores:** 1.° `+3`, 2.° `0`
  - **3 jugadores:** 1.° `+3`, 2.° `+1`, 3.° `0`
  - **4 jugadores:** 1.° `+3`, 2.° `+2`, 3.° `+1`, 4.° `0`
- **Nivel y XP:**
  - `50 XP` por terminar una partida + `50 XP` por ganar + `25 XP` bonus si es online (jugar solo contra la compu nunca lo es). Quien fue reemplazado por la compu no cobra XP por esa partida.
  - Sincronización offline con deduplicación por ID local de partida y **tope diario de `200 XP` offline**, que corre para lo jugado después de vincular Google (lo del invitado pasa entero, §9). El tope vale para **toda** partida jugada en el celular (contra la compu), haya o no internet, porque el servidor no las ve. El día cambia a la medianoche de Argentina, según el servidor, y lo jugado sin internet cuenta para el día en que se vuelve a conectar. **Lo que pasa del tope no se pierde:** queda pendiente y entra en los días siguientes en que se abre la app con internet, hasta 200 por día. La app muestra cuánto falta acreditar.
  - Fórmula de nivel simple: `xpParaSubir(nivel) = 100 * nivel` (nivel 1→2: 100 XP, 2→3: 200 XP, etc.).
- **10 logros iniciales (v1)** (visibles en el perfil). Siete dan un avatar y tres, un diseño de piezas:
  1. *Primera colonia:* ganar tu primera partida. Premio: avatar de colono.
  2. *Minimalista:* ganar sin construir ninguna ciudad. Premio: poblados rústicos de madera.
  3. *Ladrón profesional:* robar 10 cartas en total (acumulado). Premio: avatar de mapache.
  4. *Señor de los caminos:* conseguir la Gran Ruta Comercial 3 veces. Premio: caminos de piedra.
  5. *Comandante:* conseguir el Gran Ejército 3 veces. Premio: avatar de caballero.
  6. *Mercader nato:* cerrar 10 intercambios con otros jugadores (acumulado). Premio: avatar de mercader.
  7. *Rey de la banca:* hacer 5 intercambios marítimos en una sola partida. Premio: avatar de rey.
  8. *Estratega oculto:* ganar teniendo 2 o más cartas de Punto de Victoria. Premio: avatar de búho.
  9. *Duelo en la isla:* ganar una partida de a dos. Premio: avatar de duelista.
  10. *Maratonista:* terminar 10 partidas. Premio: todas las piezas doradas.
  - Los diseños de piezas dejan siempre a la vista el color y el símbolo del jugador.
  - Los logros también se ganan contra la compu (los intercambios y robos con la compu cuentan).
  - Los logros y las estadísticas de partidas en el celular se aceptan como los manda la app: el servidor no puede comprobarlos. Es un riesgo aceptado, porque se juega entre amigos.

## 11. Distribución y negocio
- Gratis, para jugar entre amigos; no se publica en tiendas.
- APK publicado en [releases de GitHub](https://github.com/sebasechazu/ovejas-y-ladrillos/releases), firmado siempre con el mismo keystore permanente respaldado.
- Al abrirse, la app revisa `latest.json` (en Firebase Hosting) y, si hay versión nueva, ofrece abrir la descarga del APK en el navegador (sin `REQUEST_INSTALL_PACKAGES`). El formato está en [arquitectura.md](arquitectura.md#latestjson) y trae `protocolVersion` desde la primera versión que se reparte.
- Cada versión que se reparte migra los datos locales de la anterior sin perderlos.
- GitHub Actions compila, corre las pruebas del motor, firma y publica el APK. El keystore vive en los secretos de GitHub y tiene además una copia fuera de GitHub.
- Se separa `appVersion` (visible) de `protocolVersion` (compatibilidad de reglas/mensajes). Online solo juegan juntos jugadores con la misma `protocolVersion`.

## 12. Post-v1 (no bloquea la primera versión)
- Orden de las expansiones y sus combinaciones.
- Emparejamiento con desconocidos.
- Más niveles de IA.
- Tablet y modo "pasar el teléfono".
- Frase corta de visión/marketing.
