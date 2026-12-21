# Documento de diseño del juego

Plantilla para ir completando. Lo marcado como **Decidido** lo definió Sebas; lo marcado como **Pendiente** está por decidir.

Última actualización: 2026-12-21

---

## 1. Visión
**Decidido:** un juego de Catán para Android, con el juego base y todas las expansiones oficiales, para jugar contra la computadora y contra amigos.

**Principio de diseño (decidido):** todo el juego tiene que ser fácil de entender, también para chicos y adolescentes.

Pendiente: frase corta que resuma la experiencia que buscamos.

## 2. Plataforma y tecnología
- **Decidido:** Android, en Kotlin.
- **Decidido:** por ahora solo para celular. Tablet queda para más adelante.
- **Decidido:** se juega con el celular horizontal, con las cartas del jugador y el chat a los costados del tablero.
- Pendiente: versión mínima de Android.
- **Decidido:** por ahora la app sale solo en español.

## 3. Público
**Decidido:** un grupo de amigos de alrededor de 40 años. Algo orientado al gaming.

## 4. Modos de juego
- **Decidido:** contra la computadora.
- **Decidido:** las partidas contra la compu se pueden jugar sin internet. El login, la experiencia y los logros se actualizan cuando vuelve la conexión.
- **Decidido:** contra amigos.
- **Decidido:** se pueden mezclar amigos y compu en la misma partida (por ejemplo, dos amigos y dos compus).
- **Decidido:** partidas por turnos asincrónicos (cada uno juega cuando puede) o en vivo online.
- **Decidido:** se pueden tener varias partidas por turnos abiertas a la vez, con distintos grupos de amigos. En vivo, una a la vez (a confirmar).
- **Decidido:** una partida en vivo se puede pausar y seguir otro día.
- **Decidido:** para pausar se vota y tienen que estar de acuerdo todos los jugadores.
- **Decidido:** si alguien no vota la pausa en 1 minuto, cuenta como que no.
- Pendiente: ¿varios jugadores en el mismo teléfono (pasar el teléfono)?

### Tiempo por turno
- **Decidido:** en vivo los tiempos son más cortos; en asincrónico el tiempo entre jugadas es largo, "pero no eterno".
- **Decidido:** 5 minutos por turno en vivo y 24 horas por turno en asincrónico.

### Si alguien no juega a tiempo
- **Decidido:** la partida no se cancela. Si se vence el tiempo, la compu juega por ese jugador, pero en su contra:
  - Solo tira los dados (no construye ni comercia).
  - El jugador pierde una carta al azar.
  - Si le pasa tres veces seguidas, la compu lo reemplaza del todo y la partida sigue.

### Partidas en vivo
- **Decidido:** en vivo, si un jugador se desconecta, su reloj de turno sigue corriendo normal; al vencer, la compu juega por él (con la regla de arriba) hasta que vuelva.

### Partidas por turnos (asincrónicas)
- **Decidido:** al entrar, el jugador ve un resumen rápido de lo que hicieron los demás desde su último turno.
- **Decidido:** si sale un 7 y un jugador no descarta a tiempo, la compu descarta al azar por él.
- **Decidido:** una oferta de comercio sin respuesta se rechaza sola cuando termina ese turno.

Reglas que complican cada modo: ver [reglas/modos-de-juego.md](reglas/modos-de-juego.md).

## 5. Crear una partida
- **Decidido:** al crear la partida se elige cuántos juegan. En la primera versión se elige de 2 a 4 jugadores y solo el juego base. Cuando lleguen la ampliación 5-6 y las expansiones (en versiones siguientes), la app va a mostrar solo las versiones que sirven para la cantidad elegida. Tabla en [README.md](README.md#cantidad-de-jugadores-por-versión).
- **Decidido:** al crear la partida se elige el tablero: al azar o el tablero fijo para principiantes.
- **Decidido:** hay reglas caseras o variantes opcionales. Se eligen al crear la partida y quedan fijas toda la partida.
- **Decidido:** reglas caseras que se pueden elegir:
  - **Ladrón amigable:** el ladrón no le roba ni bloquea a quien tiene 2 puntos o menos.
  - **Sin ladrón al principio:** el ladrón no actúa hasta que todos los jugadores tengan 3 puntos.
- Pendiente: si se suman otras variantes (por ejemplo comerciar y construir combinados, cartas de eventos).
- **Decidido:** los puntos para ganar quedan fijos en 10.
- **Decidido:** al crear la partida se elige cómo salen los números: dados al azar o mazo de dados (36 cartas, una por cada combinación de dos dados, para que los números salgan más parejos).

## 6. Contenido
- **Decidido:** juego base y todas las expansiones: Navegantes, Ciudades y Caballeros, Mercaderes y Bárbaros, Exploradores y Piratas, y sus ampliaciones 5-6.
- **Decidido:** la primera versión sale solo con el Catán base. Las expansiones se van agregando en versiones siguientes, a medida que el base funcione bien.
- **Decidido:** la primera versión es para 2, 3 y 4 jugadores (de a 2 con la variante oficial "Catán para dos"). La ampliación 5-6 queda para más adelante.
- Pendiente: en qué orden se suman las expansiones.
- Pendiente: combinaciones entre expansiones.

## 7. Inteligencia artificial
- **Decidido:** por ahora la compu tiene un solo nivel de dificultad (se pueden sumar más adelante).
- **Decidido:** la compu comercia con todos: ofrece y acepta intercambios con los jugadores, además de comerciar con la banca.
- **Decidido:** los turnos de la compu se muestran animados paso a paso, como si jugara una persona conectada.

## 8. Pantallas y flujo
Pendiente:
- Inicio
- Crear partida
- Lobby / invitar amigos
- Tablero y turno
- Comercio
- Fin de partida
- Configuración
- Tutorial / reglas dentro de la app

**Decidido:** la pantalla principal muestra las partidas abiertas, con las que te toca jugar arriba de todo.

**Decidido:** la app incluye un tutorial que enseña a jugar a quien nunca jugó Catán.

**Decidido:** aunque el sistema aplica las reglas solo, el reglamento del juego se puede consultar desde dentro de la app en cualquier momento.

**Decidido:** durante la partida, el juego marca dónde se puede construir y qué construcciones te alcanzan con las cartas que tenés.

**Decidido:** al terminar la partida se muestra un resumen con datos curiosos (por ejemplo, qué números salieron más) y un botón de revancha.

## 9. Estilo visual y sonido
- **Decidido:** gráficos en 3D, vistosos. Referencia: cómo se ve el juego de Monopoly en el celular.
- **Decidido:** cámara fija, como en el Monopoly de Steam. El jugador no gira la cámara: mira el tablero como a través de una cámara. Con un doble toque se acerca una zona del tablero.
- **Decidido:** el chat y las cartas van en paneles que se esconden.
- Pendiente: afinar cómo funciona el acercamiento (zoom).
- Pendiente: el 3D condiciona el motor o la tecnología gráfica; ver [arquitectura.md](arquitectura.md).
- **Decidido:** sin música; con efectos de sonido para todas las acciones (dados, construir, etc.).
- **Decidido:** estilo caricaturesco y colorido (no realista).
- **Decidido:** la identidad visual tiene que tener onda gamer, pensada para el público del punto 3.
- **Decidido:** identidad visual: tablero 3D tipo juguete, colorido, con menús y efectos de sonido con guiños retro a los juegos de los 90 (sigue sin música).
- **Decidido:** accesibilidad: opción de colores para daltónicos y opción de letra más grande.
- **Decidido:** además del color, cada jugador tiene un símbolo propio en sus piezas, para distinguirlos sin depender del color.
- Pendiente: paleta, tipografía y animaciones.

Nota: el nombre, logo y arte de CATAN tienen dueño. El arte y la identidad visual tienen que ser propios.

## 10. Online y cuentas
- **Decidido:** las cuentas se crean y se entra con Google.
- **Decidido:** cada jugador tiene un perfil con avatar y un color elegido.
- **Decidido:** lista de amigos. A un amigo conectado le llega la invitación a la partida dentro de la app.
- **Decidido:** un amigo se agrega buscándolo por nombre de usuario o compartiéndole un link de invitación (por ejemplo, por WhatsApp).
- **Decidido:** si el amigo no está conectado, le llega una notificación al celular con la invitación.
- **Decidido:** chat dentro de la partida, para negociar los intercambios.
- **Decidido:** el chat tiene texto, frases rápidas ya armadas y emojis para reaccionar sin escribir.
- **Decidido:** en el comercio entre jugadores se puede ofrecer a todos a la vez o elegir a quién ofrecer, y se pueden hacer contraofertas.
- **Decidido:** en partidas por turnos, llega una notificación al celular cuando te toca jugar.
- **Decidido:** estadísticas de partidas y ranking entre amigos.
- **Decidido:** el ranking entre amigos cuenta solo las partidas con amigos. Las partidas contra la compu (también las sin internet) suman experiencia y logros, pero no ranking.
- **Decidido:** cada jugador tiene un nivel que sube con la experiencia que gana en las partidas.
- **Decidido:** el juego tiene logros (por ejemplo, "ganaste sin construir ciudades" o "robaste 10 veces").
- **Decidido:** los logros desbloquean cosas (por ejemplo avatares o diseños nuevos para las piezas) y se ven en el perfil, para que los amigos vean quién es el mejor.
- Pendiente: emparejamiento con desconocidos.

## 11. Negocio
- **Decidido:** por ahora la app es gratis.
- **Decidido:** es para jugar entre amigos; no se publica en tiendas.
- **Decidido:** los amigos la instalan con un APK publicado en GitHub (releases), sin tienda.
- **Decidido:** al abrirse, la app revisa si hay una versión nueva en los releases de GitHub y ofrece actualizar.
- **Decidido:** online solo juegan juntos los jugadores que tienen la misma versión.
- **Decidido:** el juego va a tener un nombre propio, sin la palabra "Catán" (es marca registrada), por si algún día se publica. "Catán Mobile" queda como nombre de trabajo del repo.
- **Decidido:** el juego se llama **Ovejas y Ladrillos**.
- Nota: antes de publicarlo, verificar que el nombre esté libre.
- Nota: si algún día se publicara, también haría falta arte propio.

## 12. Arquitectura
Pendiente. Ver [arquitectura.md](arquitectura.md).

## 13. Preguntas abiertas
- (agregar acá)
