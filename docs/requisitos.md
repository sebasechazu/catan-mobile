# Requisitos

Lo que la app tiene que hacer, sacado del [diseño](diseno.md). Si algo cambia en el diseño, se actualiza acá.

La columna **Versión** dice si va en la primera versión (v1) o más adelante.

## Requisitos funcionales

### Modos de juego
| Id | Requisito | Versión |
|---|---|---|
| RF-01 | Jugar contra la compu, también sin internet. Si no hay otros humanos, la partida se juega siempre en el celular, sin pasar por el servidor; hay una sola partida contra la compu guardada a la vez | v1 |
| RF-02 | Jugar contra amigos online | v1 |
| RF-03 | Mezclar amigos y compu en la misma partida; una partida online necesita al menos 2 humanos para empezar (si no, se puede pasar al celular contra la compu) | v1 |
| RF-04 | Partidas en vivo, con 5 minutos por turno y 1 minuto para descartar cuando sale un 7 (pausa el reloj del activo; vencido, descarte al azar) | v1 |
| RF-05 | Partidas por turnos (asincrónicas), con 24 horas por turno | v1 |
| RF-06 | Tener varias partidas por turnos abiertas a la vez | v1 |
| RF-07 | Pausar una partida en vivo y seguirla otro día si todos los jugadores conectados votan que sí (excluye desconectados >30 s o bots); quien no vota en 1 min cuenta como no; para reanudar tienen que estar todos los no reemplazados por la compu; al reanudar conserva el tiempo restante (mín. 2 min) y la pausada no ocupa el cupo de 1 partida en vivo; cualquiera propone reanudar desde la pantalla principal; se puede abandonar estando pausada; se pide con al menos 2 humanos conectados, una vez entre turnos propios, con el reloj frenado durante la votación y nunca en la colocación, un 7 o una acción a medias; tras 7 días en pausa y 48 h desde el primer aviso de reanudación enviado a partir del día 5, se puede seguir sin quien no vuelve; si no se reanuda en 30 días se cierra sin ranking ni XP; "conectado" se mide con presencia en tiempo real | v1 |
| RF-08 | Si vence el tiempo de un turno propio, la compu juega en contra: tira dados (si sale 7 descarta al azar y mueve el ladrón al desierto sin robar, o lo deja ahí si ya estaba) o coloca al azar de bajo puntaje en colocación inicial (sin perder carta), y al final el jugador pierde 1 carta de recurso al azar, que vuelve a la banca (si tiene); vencer después de tirar también cuenta; las acciones a medias las cierra la compu de la forma más simple, también en *Duelo en la isla* ([diseño §3](diseno.md#desconexión-y-vencimiento-de-tiempo)); a la 3.ª vez seguida pasa a espectador, que ve solo lo público y puede seguir escribiendo en el chat, y la compu lo reemplaza; también lo reemplaza si abandona a propósito; si no queda ningún humano, la partida se cierra; un turno que vence con el servidor caído no se castiga (hubo caída si durante el turno el servidor estuvo 3 min o más sin dar señales, si el vencimiento se procesa más de 1 min tarde o si el servidor falló al procesar una jugada de ese jugador en los 2 min previos; al volver, mín. 2 min en vivo y 4 h por turnos); una caída que terminó antes del vencimiento también se compensa; ningún turno queda sin vencer aunque se pierda su aviso | v1 |
| RF-09 | En vivo, si un jugador se desconecta, su reloj sigue corriendo y al vencer la compu juega en su contra hasta que vuelva (como mucho 3 turnos seguidos, después lo reemplaza) | v1 |
| RF-10 | En partidas por turnos: resumen al entrar; con el 7 se pausa el reloj del activo y se abre ventana paralela de 12 h para descartar (vencida, descarte al azar; al retomar, mín. 4 h al activo, salvo que su turno ya hubiera vencido: ahí termina); al crearla se avisa que puede durar semanas | v1 |

### Crear una partida
| Id | Requisito | Versión |
|---|---|---|
| RF-11 | Elegir de 2 a 4 jugadores, solo con el juego base (de a 2 con la variante oficial "Catán para dos", que en la app se llama "Duelo en la isla") | v1 |
| RF-12 | Elegir de 2 a 6 jugadores y ver solo las versiones que sirven para esa cantidad | Más adelante |
| RF-13 | Elegir tablero al azar (números en la espiral oficial) o tablero fijo para principiantes; en los dos, cada jugador coloca sus primeros poblados | v1 |
| RF-14 | Elegir dados al azar o mazo de dados (36 cartas; se rebaraja cuando quedan 5; en *Duelo en la isla*, una carta que repite el primer número se aparta como usada y se saca otra) | v1 |
| RF-15 | Elegir reglas caseras fijas toda la partida (combinables): ladrón amigable (no se pone al lado de quien tiene ≤2 puntos visibles ni le roba, sin proteger a los neutrales; [variante oficial](reglas/mercaderes-y-barbaros.md#4-ladrón-amigable-variante)) y sin ladrón al principio (hasta que todos tengan 3 puntos visibles, sin contar a los neutrales; antes no actúa ni el 7 ni los Caballeros; una vez activo, queda activo). Variante "comerciar y construir combinados" siempre activa en v1 | v1 |
| RF-16 | Puntos para ganar fijos en 10 | v1 |

### Reglas y contenido
| Id | Requisito | Versión |
|---|---|---|
| RF-17 | Juego base con sus reglas completas ([reglas/base.md](reglas/base.md)), aplicadas por el sistema | v1 |
| RF-18 | Expansiones oficiales y ampliaciones 5-6 | Más adelante |

### Comercio y compu
| Id | Requisito | Versión |
|---|---|---|
| RF-19 | Ofrecer un intercambio a todos o a quien uno elija, con hasta 2 contraofertas por hilo; solo ofrece el jugador activo, una oferta por vez, que puede retirar; se la lleva el primero que acepta; lo que queda sin responder vence al terminar el turno ([diseño §3](diseno.md#ofertas-de-comercio)) | v1 |
| RF-20 | La compu ofrece y acepta intercambios y comercia con la banca (en asincrónico responde al instante y no envía ofertas que frenen el turno esperando respuesta humana; en vivo espera 30 s como máximo por oferta, hace 2 por turno como máximo y contesta a los 10 s las que también van a humanos) | v1 |
| RF-21 | La compu tiene un solo nivel de dificultad, que gana al menos el 80 % de las partidas contra tres jugadores al azar y el 35 % contra tres con una estrategia simple ([diseño §6](diseno.md#6-inteligencia-artificial)), y decide en menos de 2 s en el celular y 1 s en el servidor | v1 |
| RF-22 | Los turnos de la compu se ven animados paso a paso | v1 |

### Pantallas y ayudas
| Id | Requisito | Versión |
|---|---|---|
| RF-23 | Pantalla principal con las partidas abiertas, primero las que te toca jugar | v1 |
| RF-24 | Tutorial para quien nunca jugó | v1 |
| RF-25 | Reglamento consultable dentro de la app en cualquier momento | v1 |
| RF-26 | Marcar dónde se puede construir y qué alcanza con las cartas que tenés | v1 |
| RF-27 | Pantalla de fin de partida con datos curiosos y botón de revancha (en online, lobby nuevo con la misma configuración y los mismos invitados) | v1 |
| RF-28 | Cámara fija; doble toque o pellizco con dos dedos para acercar una zona del tablero | v1 |
| RF-29 | Chat y cartas en paneles que se esconden | v1 |

### Cuentas, amigos y comunicación
| Id | Requisito | Versión |
|---|---|---|
| RF-30 | Entrar con Google; si no hay internet la primera vez, o si Google falla, permitir invitado local contra la compu y vincular después; al vincular, el invitado conserva toda su experiencia, sus logros y sus estadísticas, sin tope y una sola vez por cuenta de Google (otro invitado vinculado después a la misma cuenta entra con tope); si la cuenta ya tenía perfil, se le suman | v1 |
| RF-31 | Perfil con avatar y color preferido (si dos jugadores chocan en el lobby, al segundo se le asigna otro libre editable antes de empezar) | v1 |
| RF-32 | Lista de amigos; agregar por nombre de usuario (con solicitud que el otro acepta) o con un link de invitación que dura 7 días; eliminar a un amigo | v1 |
| RF-33 | Invitar a una partida: dentro de la app si el amigo está conectado, con notificación al celular si no | v1 |
| RF-34 | Notificación al celular, en partidas por turnos, cuando te toca jugar, cuando tenés que descartar y cuando te llega una oferta de comercio; en vivo, cuando te toca o tenés que descartar con la app en segundo plano, y cuando alguien propone reanudar una partida pausada sin que tengas la app abierta | v1 |
| RF-35 | Chat en la partida con texto, 8 frases rápidas ([diseño §9](diseno.md#9-cuentas-amigos-y-comunicación)) y emojis | v1 |

### Progreso
| Id | Requisito | Versión |
|---|---|---|
| RF-36 | Estadísticas de partidas | v1 |
| RF-37 | Ranking entre amigos por puntos de posición (solo partidas 100% humanas validadas online; las mixtas y contra compu dan XP/logros pero no ranking, y las cerradas porque no quedó ningún humano tampoco suman); en un empate, los dos cobran el puesto más alto; quien abandonó o fue reemplazado cobra 0, aunque la compu termine bien en su lugar | v1 |
| RF-38 | Nivel de jugador que sube con la experiencia; las jugadas solo contra la compu también suman, sin el bono de online; quien fue reemplazado por la compu no cobra XP por esa partida | v1 |
| RF-39 | Logros que desbloquean avatares o diseños de piezas y se ven en el perfil (el premio de cada uno está en [diseño §10](diseno.md#10-progreso-estadísticas-ranking-y-logros)); también se ganan contra la compu | v1 |
| RF-40 | Experiencia, logros y estadísticas de partidas sin internet se sincronizan al volver la conexión (con deduplicación y tope diario de experiencia, que se reinicia a la medianoche de Argentina según el servidor y cuenta para el día en que se vuelve a conectar; lo que pasa del tope queda pendiente y entra en los días siguientes; el tope no corre para lo jugado como invitado antes de vincular, y vale para toda partida contra la compu, haya o no internet) | v1 |

### Distribución
| Id | Requisito | Versión |
|---|---|---|
| RF-41 | Instalación con un APK publicado en los releases de GitHub (keystore permanente respaldado fuera de GitHub; GitHub Actions compila, prueba, firma y publica) | v1 |
| RF-42 | Al abrirse, la app lee `latest.json` ([formato](arquitectura.md#latestjson), con `protocolVersion` desde la primera versión repartida), avisa si hay versión nueva y ofrece abrir la descarga en el navegador (sin `REQUEST_INSTALL_PACKAGES`); cada versión migra los datos locales de la anterior sin perderlos | v1 |
| RF-43 | Online solo juegan juntos jugadores con la misma `protocolVersion` (separada de `appVersion` para no congelar partidas ante arreglos menores); la versión anterior sirve 7 días más solo para las partidas ya abiertas, y una en vivo activa puede terminar; no actualizar no frena el reloj ni suma otro castigo; cada partida termina con las reglas de la versión con la que se creó | v1 |

### Lobby y cuenta
| Id | Requisito | Versión |
|---|---|---|
| RF-44 | Lobby: orden de los jugadores sorteado al empezar, solo el creador empieza o saca a alguien, si se va lo hereda otro humano, y se cierra solo a las 24 h; el link sirve mientras haya lugar ([diseño §4](diseno.md#lobby)) | v1 |
| RF-45 | Cuenta: elegir un nombre de usuario único la primera vez y poder cambiarlo, cerrar sesión sin perder lo pendiente y eliminar la cuenta desde la app ([diseño §9](diseno.md#9-cuentas-amigos-y-comunicación)) | v1 |

## Requisitos no funcionales
| Id | Requisito | Versión |
|---|---|---|
| RNF-01 | App Android en Kotlin nativo (Compose + SceneView/Filament, [decisión 0002](decisiones/0002-motor-3d.md)) con backend Firebase Blaze + Cloud Run en Kotlin ([decisión 0003](decisiones/0003-backend-firebase-cloud-run.md)) | v1 |
| RNF-02 | Solo celular, en horizontal | v1 |
| RNF-03 | Solo en español | v1 |
| RNF-04 | Gratis, para jugar entre amigos, sin publicar en tiendas | v1 |
| RNF-05 | Gráficos 3D tipo juguete, coloridos, con guiños retro de los 90; efectos de sonido sin música | v1 |
| RNF-06 | Fácil de entender, también para chicos y adolescentes | v1 |
| RNF-07 | Accesibilidad: colores para daltónicos, letra más grande y un símbolo propio por jugador en sus piezas | v1 |
| RNF-08 | En partidas online, ningún jugador ni espectador puede ver la mano ni las cartas ocultas de otro, ni manipular el azar (validado en servidor); qué es público y qué es oculto está en [diseño §3](diseno.md#información-pública-y-oculta) | v1 |
| RNF-09 | Nombre propio: "Ovejas y Ladrillos", sin la palabra "Catán" | v1 |
| RNF-10 | Tablet y modo "pasar el teléfono" (varios jugadores en un mismo celular) | Más adelante |
| RNF-11 | Calidad técnica: 30 cuadros por segundo o más en un celular con Android 9 y 3 GB de RAM, arranque en menos de 5 s, APK de menos de 80 MB, cierres informados con Crashlytics (sin datos personales) y datos locales en la copia de seguridad de Android | v1 |
