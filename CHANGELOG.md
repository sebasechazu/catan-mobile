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
- Etapa 0 de pruebas técnicas (tablero 3D, Google desde el APK, arranque en frío, presencia).
- Requisito RNF-11 (rendimiento, Crashlytics y copia de seguridad) y pruebas C08, O25 y A14.
- Arquitectura: presencia con Realtime Database, verificación de tokens, jugadas con `commandId` y `stateVersion`, versiones de reglas por partida, formato de `latest.json` y corte automático de gasto en \$5.
- Reglas que faltaba definir: acciones a medias y *Duelo en la isla* al vencer el tiempo, mazo de dados con tirada doble, qué es público y qué es oculto, caída del servidor, pausa que vence a los 30 días, partida online con un solo humano y mínimo de calidad de la compu.
- Reglas de las ofertas de comercio, del lobby y del orden de los jugadores.
- Nombre de usuario, solicitudes de amistad, cerrar sesión y eliminar la cuenta.
- Barrido por minuto con señal de vida del servidor, para que un vencimiento perdido no congele la partida y para detectar caídas.
- Eventos filtrados por jugador, región del servidor y pasos para volver después de un corte de gasto.
- Requisitos RF-44 y RF-45, y pruebas O26 a O31.
- Motor de reglas del juego base para 3 y 4 jugadores (`core`), con las pruebas M01 a M32 y 1.000 partidas simuladas con jugadores al azar.
- La compu, para 3 y 4 jugadores: decide solo con lo que ve su jugador (`PlayerGameView`), comercia con todos y con la banca, y contesta fuera de su turno. En 1.000 partidas de cada tipo ganó todas contra tres jugadores al azar y el 50,5 % contra tres con la estrategia simple.
- Prueba técnica del tablero 3D con SceneView (módulo `app`): hexágonos y piezas por código con relieve, sombras y el símbolo de cada jugador, caminos que se unen con lo propio, qué se toca, doble toque o pellizco para acercar.
- Partida completa contra la compu en el celular: elegir a los rivales, tablero, mano, construir, comerciar, cartas de desarrollo, descarte, ladrón, final y revancha. Se guarda sola y se puede seguir después.
- Efectos de sonido para cada jugada y para los botones, con un botón para apagarlos que queda recordado.
- Tipografías Pixelify Sans y Nunito dentro de la app, con sus licencias en `app/src/main/assets/licencias/`.
- El juego se ve igual aunque el celular tenga la letra o la pantalla agrandadas.
- Pantallas como la maqueta: cartas y jugadas en paneles que se esconden, barra de arriba, botones de colores y **Construir** marcando los lugares en el tablero. Nada necesita scroll.
- El tablero se arma en segundo plano: abrir una partida ya no congela la pantalla varios segundos.
- Icono de la app.
- Avatares propios para cada rival de la compu.
- Etapa 1.5 (`docs/etapas.md`) con las 8 mejoras de interfaz de la partida, definidas en detalle. RF-22 y A02 pasan de la etapa 1 a esta.
- Pruebas automáticas en GitHub con cada pull request, y publicación del APK firmado como versión de prueba al subir una etiqueta `v*`.
- Informe de cierres con Crashlytics en las versiones publicadas, y `latest.json` en Firebase Hosting, que se actualiza al publicar.
- Identificador de la app (`com.ovejasyladrillos`), secretos de GitHub Actions y lo que necesita la etapa 0 (Firebase en el plan pago y un celular modesto).
- Turnos y colocación vencidos en el motor, y eventos filtrados para cada jugador.
- Alerta de \$1 y corte automático en \$5 en el proyecto de Firebase (`corte-de-gasto`).
- Amigos: agregar por nombre de usuario, contestar solicitudes y eliminar. El ícono avisa cuántas hay sin contestar.
- Sala para armar una partida online: invitar amigos, sumar a la compu, elegir color, sacar y empezar.
- Partida online en la app, de 2, 3 o 4: las jugadas de los demás se ven una por una, se puede salir y volver, y si se corta la conexión la jugada se reenvía sin repetirse. Las partidas online también dan experiencia (25 más que contra la compu), logros y estadísticas, que quedan en la cuenta.
- Relojes de la partida online: 5 minutos por turno y 1 para descartar, que vencen aunque nadie tenga la app abierta. La compu espera 30 segundos a que le contesten una oferta. Si el servidor estuvo caído no hay castigo.
- Revancha online: abre una sala con las mismas reglas e invita a los mismos, y en el final se ve quién la propone.
- Al entrar con una cuenta, la experiencia, los logros y las estadísticas de invitado pasan enteros a ella. Lo que se juega después contra la compu también se guarda en la cuenta y acredita hasta 200 XP por día; el perfil muestra lo que falta.
- Links para mandar por WhatsApp u otra app: uno para entrar a una sala y otro para hacerse amigos, que dura 7 días. Quien no tiene el juego ve una página para descargarlo.
- En la sala y en la partida online se ve quién no está conectado, pasados 30 segundos. Para empezar tienen que estar todos.
- Abandonar una partida online: la compu sigue en ese lugar y la persona puede quedarse mirando, sin ver las cartas de nadie. Pasa lo mismo al dejar vencer 3 turnos seguidos. Si no queda ninguna persona, la partida se cierra.
- Pantalla de entrada: con Google o sin cuenta, nombre de usuario único que se puede cambiar, y cerrar sesión.
- Firestore en `us-central1`, con reglas que solo le dejan leer a cada uno su vista (`firestore.rules`).
- Base del servidor online (`server`): recibe jugadas con el token de Firebase, no repite las reenviadas y hace jugar a la compu. Publicada en Cloud Run para medirla.

### Cambiado
- No actualizar la app ya no frena el reloj ni reemplaza a las 24 h: la versión anterior sirve 7 días para las partidas abiertas.
- La pausa pide 2 humanos conectados, y a los 7 días se puede seguir sin quien no vuelve.
- La experiencia que pasa del tope diario queda pendiente en vez de perderse.
- La compu también se mide contra una estrategia simple.
- La clave de firma, el primer APK (RF-41) y las mediciones en el celular (C08) pasan al final de la etapa 2.
- RF-14, RF-19 y RF-21 se cierran en etapas posteriores.
- El tablero y las piezas en 3D se arman por código, sin modelos generados aparte.
- Al vincular Google, el invitado conserva toda su experiencia, sus logros y sus estadísticas, sin tope y una sola vez.
- Jugar solo contra la compu es siempre sin internet y sin el bono de online.
- Las ofertas de comercio mandan notificación solo en partidas por turnos.
- El modo de a dos se llama "Duelo en la isla" en la app.
- El ladrón amigable sigue la variante oficial (`mercaderes-y-barbaros.md` §4).
- "Sin ladrón al principio": una vez activo, el ladrón queda activo.
- Ranking: quien abandona o es reemplazado cobra 0 puntos.
- El tope diario de XP vale para toda partida contra la compu, y el pase sin tope del invitado es una sola vez por cuenta.
- Las ofertas de comercio vencen al terminar el turno también en vivo, y en vivo hay push de turno y descarte con la app en segundo plano.
- Una sola partida contra la compu guardada a la vez.
- El tutorial señala con flechas lo que hay que tocar: el lugar del tablero, los botones, tus cartas, cada paso del comercio y a dónde llevar al ladrón. Si tocás otro lado, te avisa.
- Las marcas de los lugares para construir son más grandes y amarillas.
- El botón de zoom es solo un icono, que cambia entre acercar y alejar.
- Configuración se abre también desde la partida, y los colores cambian al momento.

### Corregido
- Al cobrar, las cartas ya no parpadean y salen de a un jugador por vez.
- Contradicciones entre el diseño, los requisitos, las reglas y las pantallas.
- Cierre de `RF-27` y `O20` movido a la etapa 3 (online), push de reanudación de pausa alineado en todos los documentos, casos borde de *Duelo en la isla* (piezas neutrales), hilos de contraofertas, timestamp UTC en `protocoloAnteriorHasta`, comando atómico `MoveRobber`, pausa tras 7 días, colisión de partida local al vincular Google y reglamento completo en la app.
- Gran Ejército de a dos, cuando se descarta un Caballero, y ladrón que ya está en el desierto al vencer el tiempo.
- Cómo medir la Gran Ruta Comercial cuando hay circuitos (`base.md` §11).
- Datos de ejemplo de la maqueta que no seguían el diseño (XP, ranking y logros).
- La presencia guarda cada conexión y la hora de la última, para poder medir los 30 segundos.
- *Duelo en la isla* según el reglamento oficial: neutrales primero y en lugares fijos, fichas también por los poblados iniciales y en cualquier momento del turno propio, y Gran Ejército que queda afuera si hay empate al descartar un Caballero.
- Desde cuándo cuentan las 48 h para seguir sin quien no vuelve de una pausa, y recién con notificaciones push (`RF-07` y `O11` cierran en la etapa 5).
- `RF-36` y `RF-39` cierran en la etapa 3, junto con su prueba `O20`.
- Al tocar una esquina para construir un poblado o una ciudad ya no se elige el camino de al lado.
- La compu acepta también los cambios que le dan igual, si le emparejan la mano y quien ofrece no le va ganando.
- Las ventanas de comercio y de descarte muestran cuántas cartas tenés de cada recurso.
- La revancha online se prueba en la etapa 3, donde se construye, y no recién en la 5.

### Quitado
- Alternativas repetidas en `arquitectura.md` (siguen en las decisiones 0002 y 0003).
- Fuentes de la decisión 0002 que no respaldaban nada del texto.
