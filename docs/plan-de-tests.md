# Plan de tests de Ovejas y Ladrillos

Última actualización: 2026-12-22

Primero se prueba el motor de reglas, después partidas completas de compu contra compu y por último el online. Al final hay una lista corta para revisar a mano en el celular.

Es solo planificación: dice qué probar, no cómo programarlo. El orden es el de las pruebas y no decide en qué etapas se construye la v1.

**Cómo leerlo:** la parte en negrita dice qué demuestra la prueba, y sigue el caso a probar. Entre paréntesis va de dónde sale: “base” es [base.md](reglas/base.md), “dos” es la sección 1 de [mercaderes-y-barbaros.md](reglas/mercaderes-y-barbaros.md), “diseño” es [diseno.md](diseno.md), y RF y RNF son los [requisitos](requisitos.md). “Caso 3” es el tercero de la lista de base §15.

## 1. Motor de reglas

Se prueba solo `catan-core`, sin celular ni internet. Cada prueba arma una situación, hace una jugada y compara el resultado. Los dados y los mazos los fija la prueba, así siempre da lo mismo.

### Tablero y colocación inicial

- [ ] **M01. El tablero está completo.** Tiene 19 hexágonos, 54 vértices, 72 aristas, 18 números y 9 puertos, sea fijo o al azar. (base §1 y §2, RF-13)
- [ ] **M02. El tablero de principiantes es siempre el mismo.** Coincide con `beginner_board.json` y empieza sin piezas: cada jugador coloca las suyas. (base §3, RF-13)
- [ ] **M03. El tablero al azar es justo y siempre termina de armarse.** En 1.000 tableros no hay ningún 6 u 8 al lado de otro 6 u 8. Los números van en la espiral oficial. (base §3, caso 20)
- [ ] **M04. Se coloca en serpiente.** Con 4 jugadores el orden es 1-2-3-4-4-3-2-1, y empieza a jugar el 1. (base §4)
- [ ] **M05. Solo el segundo poblado da cartas.** Da 1 por cada hexágono que toca, y el desierto no da nada. (base §4)
- [ ] **M06. No se puede colocar en un lugar inválido.** Se rechaza un poblado a un camino de otro, o un camino que no toca el poblado recién puesto. (base §4 y §9)

### Producción y dados

- [ ] **M07. Todos cobran lo que les toca.** Un poblado cobra 1 y una ciudad 2. Dos edificios en el mismo hexágono suman. (base §6, caso 1)
- [ ] **M08. El ladrón frena su hexágono y ningún otro.** Otro hexágono con el mismo número paga igual. (base §6)
- [ ] **M09. La banca corta se reparte bien.** Si no alcanza para dos jugadores, no cobra ninguno. Si cobra uno solo, se lleva lo que queda. Los otros recursos se pagan normal. (base §6, casos 3 y 4)
- [ ] **M10. El mazo de dados respeta las probabilidades.** Son 36 cartas, con seis 7 y un solo 2, y se vuelve a mezclar cuando quedan 5. (RF-14)

### El 7 y el ladrón

- [ ] **M11. El descarte se calcula bien.** Con 7 cartas no se descarta, con 8 o 9 se descartan 4 y con 11 se descartan 5. Vale para todos, y las cartas de desarrollo no cuentan. (base §7)
- [ ] **M12. El ladrón siempre se mueve.** Puede ir al desierto, y se rechaza dejarlo donde está. (base §7, caso 7)
- [ ] **M13. El robo es válido.** Saca 1 carta al azar a un rival pegado al hexágono. Si el rival no tiene cartas, no pasa nada. (base §7, caso 6)
- [ ] **M14. El 7 frena el comercio y nada más.** No se comercia hasta resolverlo. El ladrón no impide construir ni usar un puerto. (base §7, caso 8)

### Comercio

- [ ] **M15. Cada puerto da su tasa, solo a su dueño.** 4:1 sin puerto, 3:1 con uno genérico y 2:1 solo con el recurso de ese puerto. (base §8, caso 10)
- [ ] **M16. La banca no entrega lo que no tiene.** Vale al comerciar y con Año de abundancia. (caso 17)
- [ ] **M17. Se rechazan los intercambios inválidos.** Regalos, un recurso por el mismo recurso, cartas que no tenés, cartas de desarrollo, o dos jugadores que no son el activo. (base §8, caso 9)
- [ ] **M18. Las ofertas no quedan abiertas para siempre.** La tercera contraoferta se rechaza. En partidas por turnos, lo que quedó sin responder vence al terminar el turno. (RF-10, RF-19)
- [ ] **M19. Se puede comerciar y construir en cualquier orden.** Un puerto sirve en el mismo turno en que se construye. (base §5, RF-15)

### Construcción

- [ ] **M20. Se cobra el costo exacto.** Si falta una carta, no se construye y no se descuenta nada. (base §9)
- [ ] **M21. Los caminos se conectan bien.** Tienen que tocar algo propio y no pasan a través de un edificio rival. Un camino cortado se puede seguir. (base §9, caso 13)
- [ ] **M22. Los poblados respetan la distancia.** Necesitan un camino propio y los vértices vecinos vacíos. (base §9)
- [ ] **M23. Las piezas tienen límite.** Son 5 poblados, 4 ciudades y 15 caminos. Al hacer una ciudad, el poblado vuelve a la reserva. Nada más sale del tablero. (base §1 y §9, casos 11 y 12)

### Cartas de desarrollo

- [ ] **M24. Se juega una por turno, y nunca la recién comprada.** Jugarla antes de tirar también cuenta. Los puntos de victoria son la excepción. (base §10)
- [ ] **M25. El Caballero mueve y roba, sin descarte.** Se puede usar en el mismo turno en que salió un 7. (base §7 y §10)
- [ ] **M26. Construcción de carreteras funciona con pocos caminos.** Con 1 en la reserva pone 1. Con 0 no pone ninguno, y la carta se gasta igual. (caso 18)
- [ ] **M27. Monopolio se lleva todo.** Junta todas las cartas de ese recurso. Si nadie tiene, la carta se gasta igual. (casos 5 y 19)
- [ ] **M28. El mazo tiene las cartas justas.** Son 25, las usadas no vuelven, y con el mazo vacío no se puede comprar. (base §1 y §9)

### Gran Ruta, Gran Ejército y final

- [ ] **M29. La Gran Ruta se mide bien.** Con 4 tramos no alcanza y con 5 sí. Las ramas no suman, un circuito cerrado de 6 vale 6 y los edificios propios no cortan. Un circuito de 6 con una rama de 1 vale 7. (base §11, caso 14)
- [ ] **M30. Una ruta cortada cambia de dueño como corresponde.** Son cuatro finales: la conserva, pasa a otro, queda afuera por empate, o queda afuera porque nadie llega a 5. (base §11)
- [ ] **M31. El Gran Ejército se gana superando.** Se consigue con 3 Caballeros jugados, y empatar no alcanza para sacarlo. (base §12)
- [ ] **M32. Se gana con 10 puntos y en el turno propio.** Llegar a 10 en turno ajeno espera. Empezar el turno con 10 gana sin tirar. Comprar el punto que falta gana en el momento. La app lo detecta sola. (base §13, caso 15, RF-16)

### De a dos

- [ ] **M33. Los neutrales reciben su pieza y nunca cartas.** Un camino propio da un camino neutral. Un poblado propio da un poblado neutral, o un camino si no hay lugar, o nada. También pueden tener la Gran Ruta. Al empezar, la app pone sus poblados al azar en lugares válidos. (dos, RF-11)
- [ ] **M34. La tirada doble da dos números distintos.** Si se repite, se tira de nuevo. Un 7 en la primera se resuelve antes de la segunda. (dos)
- [ ] **M35. Las fichas de comercio se cobran y se ganan bien.** Se arranca con 5. Cada acción cuesta 1, o 2 si vas ganando en puntos visibles. Un poblado pegado al desierto da 2, uno en la costa da 1 y uno en ambos da 3. Hay 1 acción por turno y 20 fichas en total. (dos)
- [ ] **M36. Descartar un Caballero puede costar el Gran Ejército.** Da 2 fichas, una vez por turno, y se recalcula en el momento. (dos, base §12)

### Reglas caseras y tiempo vencido

- [ ] **M37. El ladrón amigable cuida a quien tiene 2 puntos visibles o menos.** El ladrón no puede ponerse al lado de sus poblados ni robarle. Si no hay otro lugar, va al desierto o se queda ahí. El descarte por el 7 sigue igual, y las cartas de punto ocultas no cuentan. De a dos, los neutrales no están protegidos. (RF-15, mercaderes-y-barbaros.md §4)
- [ ] **M38. Sin ladrón al principio, un 7 no hace nada.** Vale hasta que todos tengan 3 puntos visibles. Los Caballeros se compran pero no se juegan. De a dos, los neutrales no cuentan. (RF-15)
- [ ] **M39. Las dos reglas caseras funcionan juntas.** (RF-15)
- [ ] **M40. Si vence el turno, la compu tira y nada más.** No construye ni comercia. Se pierde 1 carta de recurso al azar, si hay, y vuelve a la banca. Si el jugador ya había tirado, no se tira de nuevo, pero la carta se pierde igual. Con un 7, el ladrón va al desierto sin robar, o se queda ahí si ya estaba. (RF-08)
- [ ] **M41. Si vence la colocación inicial, la compu elige un lugar válido.** (RF-08)
- [ ] **M42. A la tercera vez seguida, la compu reemplaza al jugador.** Un turno jugado en el medio vuelve la cuenta a cero. Un turno que vence después de tirar también suma. No contestar un descarte ajeno no suma. (RF-08)

El caso 16, las alianzas, no necesita prueba porque el juego no las controla.

## 2. Compu contra compu

La compu juega partidas enteras sola, muy rápido y sin pantalla. Sirve para encontrar errores que nadie pensó en probar.

- [ ] **C01. Toda partida termina.** Se juegan 1.000 partidas mezclando 2, 3 y 4 jugadores, los dos tableros, los dos tipos de dados y las reglas caseras. Un tope de turnos avisa si alguna se traba. (RF-01, RF-11, RF-13, RF-14, RF-15)
- [ ] **C02. No aparecen ni desaparecen cartas.** Después de cada jugada, manos y banca suman 19 de cada recurso, y las cartas de desarrollo suman 25. (base §1)
- [ ] **C03. La compu nunca hace una jugada inválida.** El motor no le rechaza ninguna en las 1.000 partidas. (RF-17)
- [ ] **C04. La compu juega limpio.** Si solo cambian las cartas ocultas del rival, decide lo mismo. (diseño §6)
- [ ] **C05. Una partida se puede repetir y retomar.** Con el mismo azar y las mismas jugadas, el final es igual. Guardarla a la mitad y seguirla no cambia nada. (arquitectura, RF-01)
- [ ] **C06. La compu comercia sin trabarse.** Ofrece, acepta, contraoferta y usa la banca. En partidas por turnos responde al instante y no manda ofertas que frenen el turno. (RF-19, RF-20)
- [ ] **C07. La compu también responde fuera de su turno.** Descarta cuando sale un 7 y contesta ofertas. (modos de juego §5)

## 3. Online

Lo primero es que nadie vea cartas ajenas. Para los relojes conviene un reloj simulado, así no hay que esperar 24 horas.

### Cartas ocultas y trampas

- [ ] **O01. Cada jugador recibe solo lo suyo.** Ve cuántas cartas tienen los demás, pero no cuáles. Tampoco le llega el orden del mazo de desarrollo ni el del mazo de dados. (RNF-08, caso 2)
- [ ] **O02. Los avisos no cuentan de más.** En un robo, solo los dos involucrados saben qué carta fue. Lo mismo vale para las cartas compradas, las notificaciones y el resumen al entrar. (RNF-08, RF-10)
- [ ] **O03. La base de datos tampoco lo muestra.** Con la cuenta de un jugador, leer directo el estado privado da acceso denegado. (RNF-08, arquitectura)
- [ ] **O04. Un espectador no ve manos.** Quien fue reemplazado por la compu ve solo lo público, sin las cartas de nadie. (RF-08, RNF-08)
- [ ] **O05. El servidor no acepta trampas.** Rechaza jugar fuera de turno, jugar por otro o mandar un resultado de dados propio. (RNF-08)
- [ ] **O06. Una jugada enviada dos veces cuenta una sola.** Es lo que pasa cuando se corta la conexión y la app reintenta. (RF-02)

### Relojes y desconexión

- [ ] **O07. El turno vence aunque la app esté cerrada.** A los 5 minutos en vivo y a las 24 horas por turnos. (RF-04, RF-05, RF-08)
- [ ] **O08. Una jugada justo al vencer no rompe la partida.** Vale la jugada o el vencimiento, nunca los dos. (RF-08)
- [ ] **O09. El 7 por turnos respeta los plazos.** Se frena el reloj del activo y hay 12 horas para descartar. Después se descarta al azar, y el activo retoma con 4 horas como mínimo. (RF-10)
- [ ] **O10. El 7 en vivo no traba la partida.** Hay 1 minuto para descartar, y mientras tanto se frena el reloj de quien está jugando. Si alguien no elige, se descarta al azar y el juego sigue. (RF-04)
- [ ] **O11. La pausa necesita a todos los conectados.** No votar en 1 minuto es un no. Los desconectados hace más de 30 segundos y la compu no cuentan. Al volver quedan 2 minutos como mínimo. (RF-07)
- [ ] **O12. Quien se desconecta puede volver.** Su reloj sigue corriendo. Si vence, la compu solo tira los dados y él pierde 1 carta, como en M40. Al volver retoma su lugar, si no fue reemplazado. (RF-09)

### Partidas y progreso

- [ ] **O13. Se pueden mezclar amigos y compu.** Una partida con 2 y 2 llega al final. (RF-02, RF-03)
- [ ] **O14. Se respeta el cupo de partidas.** Varias por turnos a la vez y una sola en vivo. Una pausada no ocupa lugar. (RF-06, RF-07)
- [ ] **O15. Solo juegan juntas las versiones compatibles.** Con distinta `protocolVersion` no se entra. Con distinta `appVersion` sí. (RF-43)
- [ ] **O16. Llegan las notificaciones.** Cuando te toca y cuando te invitan sin tener la app abierta. (RF-33, RF-34)
- [ ] **O17. El ranking suma solo partidas 100% humanas.** Una mixta no suma. Una en la que la compu reemplazó a alguien sí. Los puntos coinciden con la tabla para 2, 3 y 4 jugadores. Si dos empatan, los dos cobran el puesto más alto. (RF-37)
- [ ] **O18. La experiencia se calcula bien.** 50 por terminar, 50 más por ganar y 25 más si es online. Del nivel 1 al 2 hacen falta 100, y del 2 al 3, 200. (RF-38)
- [ ] **O19. Lo jugado sin internet se suma una sola vez.** Sincronizar dos veces no duplica, y el tope es de 200 por día y se reinicia a la medianoche de Argentina. Lo jugado otro día cuenta para el día en que se vuelve a conectar. (RF-40)
- [ ] **O20. Cada logro se desbloquea en su momento.** Con 9 cartas robadas todavía no, con 10 sí. Se prueban los 10 logros y las estadísticas. (RF-36, RF-39)

## 4. A mano en el celular

Son cosas que se ven o se sienten, y conviene probarlas jugando.

- [ ] **A01. Se puede jugar sin internet desde el primer día.** En modo avión, entrar como invitado y terminar una partida. Después, vincular Google sin perder nada. (RF-01, RF-30)
- [ ] **A02. Se entiende qué se puede hacer.** Se marca dónde construir y qué alcanza. Los turnos de la compu se siguen paso a paso. (RF-22, RF-26)
- [ ] **A03. El tablero y los paneles son cómodos en horizontal.** Doble toque acerca y vuelve. El chat y las cartas se esconden. (RF-28, RF-29, RNF-02)
- [ ] **A04. Se puede jugar con la paleta daltónica y la letra grande.** Los símbolos distinguen a los jugadores sin mirar el color. (RNF-07)
- [ ] **A05. Todo está en español y en ningún lado dice “Catán”.** El modo de a dos aparece como “Duelo en la isla”. (RNF-03, RNF-09)
- [ ] **A06. Alguien que nunca jugó termina el tutorial sin ayuda.** El reglamento se abre en medio de una partida. (RF-24, RF-25, RNF-06)
- [ ] **A07. Amigos, perfil y chat funcionan entre dos celulares.** Agregar por usuario y por link, elegir el mismo color, y mandar texto, frases y emojis. (RF-31, RF-32, RF-35)
- [ ] **A08. Las pantallas de entrada y de final dicen lo justo.** Primero las partidas que te toca jugar, el resumen al entrar, los datos curiosos y la revancha. (RF-10, RF-23, RF-27)
- [ ] **A09. La app se actualiza sin perder datos.** Avisa que hay versión nueva, abre el navegador, y el APK se instala encima del anterior. (RF-41, RF-42)
- [ ] **A10. Se ve y suena como querés.** 3D tipo juguete, efectos retro y sin música. (RNF-05)

No llevan prueba propia RF-21, RNF-01 y RNF-04, porque son decisiones. RF-12, RF-18 y RNF-10 son para más adelante.
