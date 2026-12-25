# Plan de tests de Ovejas y Ladrillos

Última actualización: 2026-12-24

Primero se prueba el motor de reglas, después partidas completas de compu contra compu y por último el online. Al final hay una lista corta para revisar a mano en el celular.

Es solo planificación: dice qué probar, no cómo programarlo. El orden es el de las pruebas y no decide en qué etapas se construye la v1.

**Cómo leerlo:** la parte en negrita dice qué demuestra la prueba. **Éxito** es lo que tiene que pasar cuando todo va bien. **Fallo** es una jugada que no vale, una condición que no se cumple o algo que se corta, y qué tiene que pasar entonces. Si una prueba no tiene un fallo con sentido, lo dice.

Entre paréntesis va de dónde sale: “base” es [base.md](reglas/base.md), “dos” es la sección 1 de [mercaderes-y-barbaros.md](reglas/mercaderes-y-barbaros.md), “diseño” es [diseno.md](diseno.md), y RF y RNF son los [requisitos](requisitos.md). “Caso 3” es el tercero de la lista de base §15.

## 1. Motor de reglas

Se prueba solo `core`, sin celular ni internet. Cada prueba arma una situación, hace una jugada y compara el resultado. Los dados y los mazos los fija la prueba, así siempre da lo mismo.

En todas las jugadas que se rechazan, la partida tiene que quedar exactamente como estaba.

### Tablero y colocación inicial

- [x] **M01. El tablero está completo.** (base §1 y §2, RF-13)
    - **Éxito:** Tiene 19 hexágonos, 54 vértices, 72 aristas, 18 números y 9 puertos, sea fijo o al azar.
    - **Fallo:** No tiene uno propio: solo comprueba cantidades.
- [x] **M02. El tablero de principiantes es siempre el mismo.** (base §3, RF-13)
    - **Éxito:** Coincide con `beginner_board.json` y empieza sin piezas: cada jugador coloca las suyas.
    - **Fallo:** No tiene uno propio: el tablero viene dentro de la app y no cambia.
- [x] **M03. El tablero al azar es justo y siempre termina de armarse.** (base §3, caso 20)
    - **Éxito:** En 1.000 tableros, con los números en la espiral oficial, no hay ningún 6 u 8 al lado de otro 6 u 8.
    - **Fallo:** No tiene uno propio: la espiral siempre completa el tablero, caiga donde caiga el desierto.
- [x] **M04. Se coloca en serpiente.** (base §4)
    - **Éxito:** El sistema sortea el orden de los jugadores. Con 4, se coloca 1-2-3-4-4-3-2-1 y empieza a jugar el 1.
    - **Fallo:** Se rechaza que coloque alguien a quien no le toca.
- [x] **M05. Solo el segundo poblado da cartas.** (base §4)
    - **Éxito:** Da 1 por cada hexágono que toca.
    - **Fallo:** El primer poblado no da nada, y el desierto tampoco.
- [x] **M06. No se puede colocar en un lugar inválido.** (base §4 y §9)
    - **Éxito:** Se acepta un poblado con los vértices vecinos vacíos y un camino pegado a ese poblado.
    - **Fallo:** Se rechaza un poblado a un camino de otro, o un camino que no toca el poblado recién puesto.

### Producción y dados

- [x] **M07. Todos cobran lo que les toca.** (base §6, caso 1)
    - **Éxito:** Un poblado cobra 1 y una ciudad 2, aunque no sea su turno. Dos edificios en el mismo hexágono suman.
    - **Fallo:** Quien no tiene edificios en un hexágono de ese número no cobra. Nadie puede renunciar a lo que le toca.
- [x] **M08. El ladrón frena su hexágono y ningún otro.** (base §6)
    - **Éxito:** Otro hexágono con el mismo número paga igual.
    - **Fallo:** El hexágono del ladrón no le paga a nadie.
- [x] **M09. La banca corta se reparte bien.** (base §6, casos 3 y 4)
    - **Éxito:** Si cobra un solo jugador, se lleva lo que queda. Los otros recursos se pagan normal.
    - **Fallo:** Si no alcanza para dos o más jugadores, ninguno cobra ese recurso.
- [x] **M10. El mazo de dados respeta las probabilidades.** (RF-14)
    - **Éxito:** Son 36 cartas, con seis 7 y un solo 2.
    - **Fallo:** Nunca se queda sin cartas: se vuelve a mezclar cuando quedan 5.

### El 7 y el ladrón

- [x] **M11. El descarte se calcula bien.** (base §7)
    - **Éxito:** Con 8 o 9 cartas se descartan 4 y con 11 se descartan 5. Vale para todos los jugadores.
    - **Fallo:** Con 7 cartas no se descarta, y las de desarrollo no cuentan. Se rechaza descartar de más, de menos o cartas que no tenés.
- [x] **M12. El ladrón siempre se mueve.** (base §7, caso 7)
    - **Éxito:** Puede ir a cualquier otro hexágono, incluido el desierto.
    - **Fallo:** Se rechaza dejarlo donde está.
- [x] **M13. El robo es válido.** (base §7, caso 6)
    - **Éxito:** Saca 1 carta al azar a un rival pegado al hexágono. Si hay varios, elige quien movió el ladrón.
    - **Fallo:** Se rechaza robar a quien no está pegado, o a uno mismo. Si el rival no tiene cartas, no pasa nada y el turno sigue.
- [x] **M14. El 7 frena el comercio y nada más.** (base §7, caso 8)
    - **Éxito:** Una vez resuelto, se comercia y se construye normal, también al lado del ladrón o con un puerto de ese hexágono.
    - **Fallo:** Se rechaza comerciar antes de terminar de resolverlo.

### Comercio

- [x] **M15. Cada puerto da su tasa, solo a su dueño.** (base §8, caso 10)
    - **Éxito:** 4:1 sin puerto, 3:1 con uno genérico y 2:1 con el recurso de ese puerto.
    - **Fallo:** Se rechaza usar un puerto ajeno, o un 2:1 con otro recurso.
- [x] **M16. La banca no entrega lo que no tiene.** (caso 17)
    - **Éxito:** Si queda el recurso, el cambio o el Año de abundancia se cumplen.
    - **Fallo:** Si no queda, se rechaza el pedido y no se gastan ni las cartas ni el Año de abundancia.
- [x] **M17. Se rechazan los intercambios inválidos.** (base §8, caso 9)
    - **Éxito:** Un cambio aceptado entre el jugador activo y otro se hace en el momento.
    - **Fallo:** Se rechazan regalos, un recurso por el mismo recurso, cartas que no tenés, cartas de desarrollo, y cambios entre dos jugadores que no son el activo.
- [x] **M18. Las ofertas no quedan abiertas para siempre.** (RF-19, diseño §3)
    - **Éxito:** Se acepta una oferta, o su primera o segunda contraoferta. Si va a varios, se la lleva el primero que acepta. Quien ofreció la puede retirar, y mandar otra retira la anterior.
    - **Fallo:** La tercera contraoferta se rechaza, y también una oferta iniciada por quien no es el activo o aceptar una ya cerrada. Si al aceptar a uno no le alcanzan las cartas, se cancela sin mover nada. Lo que quedó sin responder vence al terminar el turno.
- [x] **M19. Se puede comerciar y construir en cualquier orden.** (base §5, RF-15)
    - **Éxito:** Un puerto sirve en el mismo turno en que se construye.
    - **Fallo:** Se rechaza comerciar o construir antes de tirar los dados.

### Construcción

- [x] **M20. Se cobra el costo exacto.** (base §9)
    - **Éxito:** Al construir o comprar, se descuentan justo las cartas del costo y vuelven a la banca.
    - **Fallo:** Si falta una carta, no se construye y no se descuenta nada.
- [x] **M21. Los caminos se conectan bien.** (base §9, caso 13)
    - **Éxito:** Se acepta un camino que toca algo propio. Un camino cortado se puede seguir.
    - **Fallo:** Se rechaza si está suelto, si la arista ya está ocupada o si pasa a través de un edificio rival.
- [x] **M22. Los poblados respetan la distancia.** (base §9)
    - **Éxito:** Se acepta con un camino propio y los vértices vecinos vacíos.
    - **Fallo:** Se rechaza si falta el camino, o si hay cualquier edificio a un camino de distancia.
- [x] **M23. Las piezas tienen límite.** (base §1 y §9, casos 11 y 12)
    - **Éxito:** Hay 5 poblados, 4 ciudades y 15 caminos. Al hacer una ciudad, el poblado vuelve a la reserva y se puede usar de nuevo.
    - **Fallo:** Se rechaza construir sin piezas en la reserva, hacer una ciudad donde no hay un poblado propio, o sacar algo del tablero.

### Cartas de desarrollo

- [x] **M24. Se juega una por turno, y nunca la recién comprada.** (base §10)
    - **Éxito:** Se puede jugar una comprada en un turno anterior, incluso antes de tirar. Los puntos de victoria no cuentan para el límite.
    - **Fallo:** Se rechaza una segunda carta en el turno, aunque la primera haya sido antes de tirar, y una comprada en ese turno.
- [x] **M25. El Caballero mueve y roba, sin descarte.** (base §7 y §10)
    - **Éxito:** Se puede usar en el mismo turno en que salió un 7.
    - **Fallo:** Nadie descarta, aunque tenga más de 7 cartas. Se rechaza dejar el ladrón donde está.
- [x] **M26. Construcción de carreteras funciona con pocos caminos.** (base §10, caso 18)
    - **Éxito:** Pone 2 caminos gratis en lugares válidos.
    - **Fallo:** Con 1 en la reserva pone 1. Con 0 no pone ninguno, y la carta se gasta igual.
- [x] **M27. Monopolio se lleva todo.** (casos 5 y 19)
    - **Éxito:** Junta todas las cartas de ese recurso que tienen los demás.
    - **Fallo:** Si nadie tiene, no recibe nada y la carta se gasta igual.
- [x] **M28. El mazo tiene las cartas justas.** (base §1 y §9)
    - **Éxito:** Son 25, y las usadas no vuelven.
    - **Fallo:** Con el mazo vacío se rechaza la compra y no se descuenta nada.

### Gran Ruta, Gran Ejército y final

- [x] **M29. La Gran Ruta se mide bien.** (base §11, caso 14)
    - **Éxito:** Se gana con 5 tramos. Un circuito cerrado de 6 vale 6, y con una rama de 1 vale 7. Los edificios propios no cortan.
    - **Fallo:** Con 4 tramos no alcanza, las ramas no suman, y empatar no alcanza para sacarla.
- [x] **M30. Una ruta cortada cambia de dueño como corresponde.** (base §11)
    - **Éxito:** El dueño la conserva si sigue primero o empatado. Si no, pasa al único que tenga la más larga.
    - **Fallo:** Queda afuera si dos o más empatan sin el dueño, o si nadie llega a 5.
- [x] **M31. El Gran Ejército se gana superando.** (base §12)
    - **Éxito:** Se consigue con 3 Caballeros jugados, y pasa a quien juegue más que el dueño.
    - **Fallo:** Con 2 no alcanza, empatar no alcanza para sacarlo, y los que están en la mano no cuentan.
- [x] **M32. Se gana con 10 puntos y en el turno propio.** (base §13, caso 15, RF-16)
    - **Éxito:** Empezar el turno con 10 gana sin tirar. Comprar el punto que falta gana en el momento. La app lo detecta sola.
    - **Fallo:** Llegar a 10 en turno ajeno no termina la partida: hay que esperar al turno propio. Después del final se rechaza cualquier jugada.

### De a dos

- [x] **M33. Los neutrales reciben su pieza y nunca cartas.** (dos, RF-11)
    - **Éxito:** Un camino propio da un camino neutral (conectado a piezas de ese mismo neutral) y un poblado propio, un poblado neutral (en cualquier vértice legal por distancia, sin requerir camino neutral). Los caminos de *Construcción de carreteras* también dan uno cada uno. Pueden tener la Gran Ruta. Al empezar, la app pone sus dos poblados en los lugares fijos del reglamento, antes que los de los jugadores.
    - **Fallo:** Si no hay lugar o piezas para el poblado neutral, va un camino. Si tampoco hay, no se pone nada y el turno sigue. Se rechaza un poblado inicial de un jugador a un camino de un poblado neutral, y conectar un camino neutral a piezas del otro neutral.
- [x] **M34. La tirada doble da dos números distintos.** (dos, RF-14)
    - **Éxito:** Cada tirada produce. Un 7 en la primera se resuelve antes de la segunda.
    - **Fallo:** Si el segundo número repite el primero, se tira de nuevo y el repetido no produce. Con mazo de dados, la carta repetida se aparta como usada, se saca otra y el "quedan 5" se cuenta igual.
- [x] **M35. Las fichas de comercio se cobran y se ganan bien.** (dos)
    - **Éxito:** Hay 20 y se arranca con 5. La acción cuesta 1, o 2 si vas ganando en puntos visibles. Un poblado pegado al desierto da 2, uno en la costa da 1 y uno en ambos da 3, también en la colocación inicial. La acción se puede hacer antes de tirar, entre las tiradas o después; con el ladrón en el desierto antes de tirar, el hexágono que bloqueaba ya produce.
    - **Fallo:** Se rechaza usar fichas en el turno ajeno o mientras se resuelve un 7, una segunda acción en el turno, una acción sin fichas suficientes, un comercio forzado si no te quedan 2 cartas para dar, o pagar por mover el ladrón al desierto si ya está ahí. Si se acaban las 20, se cobran las que queden.
- [x] **M36. Descartar un Caballero puede costar el Gran Ejército.** (dos, base §12)
    - **Éxito:** Da 2 fichas, también antes de tirar, y se recalcula en el momento. Si el rival queda con más y tiene 3 o más, pasa al rival. Si empatan, o nadie llega a 3, la carta queda afuera hasta que uno supere al otro.
    - **Fallo:** Se rechaza descartar en el turno ajeno o mientras se resuelve un 7, descartar un segundo en el mismo turno, o descartar uno que no está jugado.

### Reglas caseras y tiempo vencido

- [x] **M37. El ladrón amigable cuida a quien tiene 2 puntos visibles o menos.** (RF-15, mercaderes-y-barbaros.md §4)
    - **Éxito:** El ladrón se mueve y roba normal donde no hay nadie protegido. El descarte por el 7 sigue igual. De a dos, los neutrales no están protegidos.
    - **Fallo:** Se rechaza ponerlo al lado de un poblado protegido, aunque ese jugador tenga cartas de punto ocultas. Si no hay otro lugar, va al desierto o se queda ahí.
- [x] **M38. Sin ladrón al principio, un 7 no hace nada.** (RF-15)
    - **Éxito:** Cuando todos tienen 3 puntos visibles, el 7 y los Caballeros funcionan normal, y siguen así aunque después alguien baje de 3 (por ejemplo, al perder la Gran Ruta). De a dos, los neutrales no cuentan.
    - **Fallo:** Antes de eso, con un 7 no hay descarte ni robo. Los Caballeros se compran, pero se rechaza jugarlos.
- [x] **M39. Las dos reglas caseras funcionan juntas.** (RF-15)
    - **Éxito:** Cuando todos llegan a 3 puntos visibles, el ladrón empieza a actuar, y desde ahí protege a quien vuelva a tener 2 o menos.
    - **Fallo:** Si falta uno solo para llegar a 3, un 7 no hace nada.
- [x] **M40. Si vence el turno, la compu tira y nada más.** (RF-08)
    - **Éxito:** Quien termina a tiempo no pierde nada.
    - **Fallo:** Al vencer, la compu no construye ni comercia. Al final se pierde 1 carta de recurso al azar, si hay, y vuelve a la banca. Si salió un 7, el turno termina cuando se resuelve el descarte: el jugador no lo retoma. Si el jugador ya había tirado, no se tira de nuevo, pero la carta se pierde igual. Con un 7, el ladrón va al desierto sin robar, o se queda ahí si ya estaba. Acciones a medias: los caminos que faltaban de *Construcción de carreteras* no se ponen, y un ladrón por Caballero sin mover va al desierto sin robar. De a dos: si falta la segunda tirada se hace, una pieza neutral pendiente va al azar a un lugar válido y, en un comercio forzado a medias, las 2 cartas a dar se eligen al azar.
- [x] **M41. Si vence la colocación inicial, la compu elige un lugar válido.** (RF-08)
    - **Éxito:** Quien coloca a tiempo elige su lugar.
    - **Fallo:** Al vencer, el poblado y el camino van al azar a un lugar válido de bajo puntaje, y la colocación sigue con el próximo. No se pierde ninguna carta, pero suma para el reemplazo.
- [x] **M42. A la tercera vez seguida, la compu reemplaza al jugador.** (RF-08) *En `ExpiredTurnTest` y `GameClockTest`.*
    - **Éxito:** Un turno jugado a tiempo vuelve la cuenta a cero. No contestar un descarte ajeno no suma.
    - **Fallo:** Tres turnos propios vencidos seguidos lo dejan como espectador. Un turno que vence después de tirar también suma. Si la compu reemplazó a todos los humanos, la partida se cierra y no suma al ranking.

El caso 16, las alianzas, no necesita prueba porque el juego no las controla.

## 2. Compu contra compu

La compu juega partidas enteras sola, muy rápido y sin pantalla. Sirve para encontrar errores que nadie pensó en probar. Si algo falla, la prueba guarda la partida para poder repetirla igual.

- [x] **C01. Toda partida termina.** (RF-01, RF-11, RF-13, RF-14, RF-15)
    - **Éxito:** Se juegan 1.000 partidas mezclando 2, 3 y 4 jugadores, los dos tableros, los dos tipos de dados y las reglas caseras.
    - **Fallo:** Se rechaza crear una partida con 1 o con 5 jugadores. Un tope de turnos avisa si alguna partida se traba.
- [x] **C02. No aparecen ni desaparecen cartas.** (base §1)
    - **Éxito:** Después de cada jugada, manos y banca suman 19 de cada recurso, y las cartas de desarrollo suman 25.
    - **Fallo:** No tiene uno propio. La cuenta también se hace después de cada jugada rechazada y de cada turno vencido.
- [x] **C03. La compu nunca hace una jugada inválida.** (RF-17)
    - **Éxito:** El motor no le rechaza ninguna en las 1.000 partidas.
    - **Fallo:** No tiene uno propio: un solo rechazo ya es un error a corregir.
- [x] **C04. La compu juega limpio.** (diseño §6)
    - **Éxito:** Si solo cambian las cartas ocultas del rival, decide lo mismo.
    - **Fallo:** No tiene uno propio: si decide distinto, está viendo cartas que no debería.
- [x] **C05. Una partida se puede repetir y retomar.** (arquitectura, RF-01)
    - **Éxito:** Con el mismo azar y las mismas jugadas, el final es igual. Guardarla a la mitad y seguirla no cambia nada.
    - **Fallo:** No tiene uno propio: el cierre de golpe se prueba en A13.
- [x] **C06. La compu comercia sin trabarse.** (RF-19, RF-20) *Sin relojes y por turnos, en `BotTest` y `ByTurnsTest`; las esperas en vivo, en `GameClockTest`.*
    - **Éxito:** Ofrece, acepta, contraoferta y usa la banca. En partidas por turnos responde al instante. En vivo, a una oferta que también va a humanos contesta a los 10 segundos.
    - **Fallo:** Si le rechazan una oferta, o en vivo nadie contesta en 30 segundos, sigue su turno. No hace más de 2 ofertas por turno en vivo. En partidas por turnos no manda ofertas que lo frenen.
- [x] **C07. La compu también responde fuera de su turno.** (modos de juego §5)
    - **Éxito:** Descarta cuando sale un 7 y contesta ofertas.
    - **Fallo:** Si no tiene las cartas que le piden, rechaza la oferta y la partida sigue.
- [x] **C08. La compu juega bien y rápido.** (RF-21, diseño §6)
    - **Éxito:** En 1.000 partidas de 4, una compu contra tres jugadores que eligen jugadas válidas al azar gana al menos el 80 %. En otras 1.000 contra tres con la estrategia simple del diseño, gana al menos el 35 %.
    - **Fallo:** Si una decisión tarda más de 2 s en el celular de referencia, la prueba falla. El tiempo en el servidor se prueba en O29.
    - **Medido:** En un Motorola Edge 50 Fusion, la peor de 80.790 decisiones tardó 11 ms (2026-12-24).

## 3. Online

Lo primero es que nadie vea cartas ajenas. Para los relojes conviene un reloj simulado, así no hay que esperar 24 horas. Los cortes también se simulan.

### Cartas ocultas y trampas

- [x] **O01. Cada jugador recibe solo lo suyo.** (RNF-08, caso 2) *En `GameServiceTest`, y revisado todo lo que recibió un jugador en una partida de verdad.*
    - **Éxito:** Ve sus cartas y cuántas tienen los demás.
    - **Fallo:** En lo que recibe no aparece ninguna carta ajena, ni el orden del mazo de desarrollo o del mazo de dados.
- [x] **O02. Los avisos no cuentan de más.** (RNF-08, RF-10) *En `GameServiceTest`, `NoticeServiceTest` (las notificaciones) y `RecapTest` (el resumen).*
    - **Éxito:** En un robo, los dos involucrados saben qué carta fue. Quien compra una carta sabe cuál es. Las cartas descartadas por un 7, los cambios con la banca y con otros, Año de abundancia y Monopolio los ven todos.
    - **Fallo:** A los demás les llega solo que hubo un robo o una compra. Vale también para las notificaciones y el resumen al entrar.
- [x] **O03. La base de datos tampoco lo muestra.** (RNF-08, arquitectura)
    - **Éxito:** Un jugador puede leer su propia vista de la partida.
    - **Fallo:** Leer directo el estado privado, o la vista de otro jugador, da acceso denegado.
- [x] **O04. Un espectador no ve manos.** (RF-08, RF-35, RNF-08) *Probado en `GameClockTest` y en un celular; el chat, en `ChatServiceTest` y en el emulador.*
    - **Éxito:** Quien abandonó o fue reemplazado por la compu ve el tablero y todo lo público, y puede seguir escribiendo en el chat.
    - **Fallo:** No ve las cartas de nadie, y se rechaza cualquier jugada suya.
- [x] **O05. El servidor no acepta trampas.** (RNF-08) *En `GameServiceTest` y `ApiTest`.*
    - **Éxito:** Una jugada válida del jugador que corresponde se acepta.
    - **Fallo:** Se rechaza jugar fuera de turno, jugar por otro, mandar un resultado de dados propio o mandar un comando sin un token de Firebase válido.
- [x] **O06. Una jugada enviada dos veces cuenta una sola.** (RF-02) *En `GameServiceTest`, `FirestoreGameStoreTest` y `OnlineMatchTest`; la misma cuenta en dos celulares, solo simulada.*
    - **Éxito:** Llega una vez y se hace una vez.
    - **Fallo:** Si se corta la conexión y la app la reenvía con el mismo `commandId`, no se repite ni se cobra dos veces. Tampoco si la misma cuenta juega desde dos celulares a la vez: la segunda jugada se valida contra el estado nuevo.

### Relojes y desconexión

- [ ] **O07. El turno vence aunque la app esté cerrada.** (RF-04, RF-05, RF-08) *En vivo, probado en `GameClockTest` y con un celular con la app cerrada, contra la computadora. Con Cloud Tasks de verdad venció una partida de prueba, sin nadie conectado. Las 24 horas, en `ByTurnsTest`; falta verlo con Cloud Tasks.*
    - **Éxito:** Quien juega antes del plazo no pierde nada: 5 minutos en vivo y 24 horas por turnos.
    - **Fallo:** Al vencer pasa lo de M40, aunque nadie tenga la app abierta.
- [x] **O08. Una jugada justo al vencer no rompe la partida.** (RF-08) *En `GameClockTest`.*
    - **Éxito:** Si llega antes del plazo, vale la jugada y no hay castigo.
    - **Fallo:** Si llega después, se rechaza y vale el vencimiento. Nunca valen los dos.
- [x] **O09. El 7 por turnos respeta los plazos.** (RF-10) *En `ByTurnsTest`.*
    - **Éxito:** Se frena el reloj del activo, hay 12 horas para descartar, y el activo retoma con 4 horas como mínimo, salvo que su turno ya hubiera vencido.
    - **Fallo:** Si alguien no descarta a tiempo, se descarta al azar y la partida sigue.
- [x] **O10. El 7 en vivo no traba la partida.** (RF-04) *En `GameClockTest` y en el celular.*
    - **Éxito:** Hay 1 minuto para descartar, y mientras tanto se frena el reloj de quien está jugando.
    - **Fallo:** Si alguien no elige, se descarta al azar y el juego sigue.
- [x] **O11. La pausa necesita a todos los conectados.** (RF-07) *Probada en `PauseTest`, `FirestoreGameStoreTest` y el emulador de Android, también seguir sin quien no vuelve, con las fechas adelantadas.*
    - **Éxito:** Si todos votan que sí, se pausa. Cualquiera propone reanudar desde la pantalla principal y sigue cuando están todos los que no reemplazó la compu, con 2 minutos como mínimo. Mientras se vota, el reloj está frenado. Con 7 días en pausa y 48 h desde el primer aviso enviado a partir del día 5, los presentes pueden seguir sin quien falta, que cobra 0.
    - **Fallo:** Se rechaza pedirla con un solo humano conectado, dos veces entre turnos propios, en la colocación, durante un 7 o con una acción a medias. Un no, o no votar en 1 minuto, deja la partida en marcha. Los desconectados hace más de 30 segundos (según la presencia, también si la app se cerró de golpe) y la compu no cuentan. Si falta alguno para volver, la partida sigue en pausa; si ese abandona, ya no hace falta. A los 30 días sin reanudar se cierra sola, sin ranking ni XP.
- [x] **O12. Quien se desconecta puede volver.** (RF-09) *Probado con el servidor de internet entre un celular y un emulador, y en `GameClockTest`.*
    - **Éxito:** Si vuelve antes de que venza su reloj, sigue jugando como si nada.
    - **Fallo:** Su reloj sigue corriendo. Si vence, pasa lo de M40. Al volver retoma su lugar, salvo que ya haya sido reemplazado. Si alguien abandona a propósito, la compu lo reemplaza.

### Partidas y progreso

- [x] **O13. Se pueden mezclar amigos y compu.** (RF-02, RF-03) *Las de 2 y 2, en `GameServiceTest`; con el servidor de internet, una de 2 y 1.*
    - **Éxito:** Una partida con 2 y 2 llega al final.
    - **Fallo:** Si un amigo no acepta la invitación, su lugar se puede llenar con la compu. Con un solo humano no se puede empezar online, pero se puede pasar la partida al celular contra la compu.
- [x] **O14. Se respeta el cupo de partidas.** (RF-06, RF-07) *Probado en `LobbyServiceTest`, `ByTurnsTest` y `LobbiesTest`.*
    - **Éxito:** Se pueden tener varias por turnos a la vez y una en vivo. Una pausada no ocupa lugar.
    - **Fallo:** Se rechaza entrar a una segunda partida en vivo.
- [x] **O15. Solo juegan juntas las versiones compatibles.** (RF-43) *Probado en `ApiTest`, `LobbyServiceTest`, `VersionLimitTest` y `OnlineGateTest`, y el aviso, en el emulador de Android con una versión nueva de prueba.*
    - **Éxito:** Con distinta `appVersion` se entra igual.
    - **Fallo:** Con la `protocolVersion` anterior no se puede crear ni entrar a una partida nueva, y pasados los 7 días tampoco seguir las abiertas. El reloj de quien no actualizó corre igual: vence como cualquier turno y lo reemplazan recién a la tercera vez seguida.
- [x] **O16. Llegan las notificaciones.** (RF-05, RF-23, RF-33, RF-34) *A quién y cuándo se avisa está en `NoticeServiceTest`, `ApiTest`, `NoticeTextTest` y `DevicesTest`. Por Firebase, con la app cerrada, se vieron llegar la de invitación y la de "es tu turno"; las demás salen por el mismo camino y no se vieron llegar. Con la v0.4.0 publicada, los avisos también llegaron al celular.*
    - **Éxito:** Avisan cuando te toca, cuando tenés que descartar, cuando te invitan o alguien propone reanudar una partida pausada sin tener la app abierta y, en partidas por turnos, cuando te llega una oferta de comercio. En vivo avisan que te toca o que tenés que descartar solo si la app está en segundo plano.
    - **Fallo:** Una oferta en vivo no manda aviso. Si el aviso no llega o no diste permiso, la partida igual aparece primera al abrir la app. El reloj no espera al aviso.
- [x] **O17. El ranking suma solo partidas 100% humanas.** (RF-37) *En `RankingTest`, `GameClockTest`, `ApiTest`, `FirestoreGameStoreTest` y el emulador de Android.*
    - **Éxito:** Los puntos coinciden con la tabla para 2, 3 y 4 jugadores. Si dos empatan, los dos cobran el puesto más alto. Suma igual si la compu reemplazó a alguien: el asiento ocupa su puesto, pero quien fue reemplazado cobra 0. Si gana la compu en su lugar, los demás cobran del 2.° puesto para abajo.
    - **Fallo:** Una partida mixta o contra la compu no suma. Tampoco una que se cerró porque no quedó ningún humano.
- [x] **O18. La experiencia se calcula bien.** (RF-38) *Probado en `ProgressTest`, `GameServiceTest` y `GameClockTest`.*
    - **Éxito:** 50 por terminar, 50 más por ganar y 25 más si es online. Del nivel 1 al 2 hacen falta 100, y del 2 al 3, 200.
    - **Fallo:** Una partida sin terminar no suma, una perdida no cobra los 50 de ganar y una contra la compu sola no cobra los 25 de online. Quien fue reemplazado por la compu no cobra nada.
- [x] **O19. Lo jugado sin internet se suma una sola vez.** (RF-40) *Probado en `AccountProgressTest`, `FirestoreGameStoreTest` y `AccountHistoryTest`.*
    - **Éxito:** Al volver la conexión se suma, y cuenta para ese día, no para el día en que se jugó.
    - **Fallo:** Sincronizar dos veces no duplica. Pasados los 200 del día no suma más hasta la medianoche de Argentina, y lo que sobra queda pendiente para los días siguientes, también si las partidas contra la compu se jugaron con internet. Ese tope no toca lo que ya traía el primer invitado vinculado a la cuenta (A12); un segundo invitado vinculado a la misma cuenta sí entra con tope.
- [x] **O20. Cada logro se desbloquea en su momento.** (RF-36, RF-39) *En `ProgressTest`, `ProfileTest` y `SavedHistoryTest`.*
    - **Éxito:** Con 10 cartas robadas se desbloquea, con su premio, también si se le robaron a la compu. Se prueban los 10 logros, sus premios y las estadísticas.
    - **Fallo:** Con 9 todavía no, y uno ya desbloqueado no se repite.

### Fallas técnicas

- [x] **O21. Un vencimiento repetido o demorado no castiga dos veces.** (RF-08, arquitectura) *En `GameClockTest` y `ApiTest`.*
    - **Éxito:** El servidor recibe un aviso de vencimiento y lo aplica una vez.
    - **Fallo:** Si el aviso llega dos veces, el segundo no hace nada. Si llega tarde, no afecta al turno siguiente. Un aviso de vencimiento o un barrido sin el token de Cloud Tasks o Cloud Scheduler se rechaza.
- [x] **O22. Un corte de internet no deja una jugada a medias.** (RF-02, RF-09) *En `OnlineMatchTest`, `GameServiceTest` y `FirestoreGameStoreTest`.*
    - **Éxito:** Si el servidor llegó a recibirla, al reconectarse se la ve hecha.
    - **Fallo:** Si no llegó, la partida sigue como estaba y se puede jugar de nuevo mientras quede tiempo.
- [x] **O23. Una sincronización cortada se completa después.** (RF-40, arquitectura) *En `AccountHistoryTest`, `AccountProgressTest` y `FirestoreGameStoreTest`.*
    - **Éxito:** Todo lo pendiente llega al servidor y sale de la cola del celular; lo que pasa del tope diario queda pendiente en la cuenta.
    - **Fallo:** Si se corta a la mitad, lo que faltaba queda guardado en el celular y se manda en la próxima conexión, sin duplicar lo anterior.
- [ ] **O24. Una caída del servidor no rompe la partida.** (RF-02, arquitectura) *Probado en vivo en `GameClockTest`, la votación de pausa en `PauseTest`, y por turnos en `ByTurnsTest`.*
    - **Éxito:** Al volver, la partida sigue desde la última jugada aceptada, con 2 minutos como mínimo en vivo y 4 horas por turnos.
    - **Fallo:** Si se cae en medio de una jugada, esa jugada quedó entera o no quedó. Un turno que venció durante la caída no tiene castigo ni suma para el reemplazo: se reconoce porque hubo 3 minutos o más sin señal de vida, porque el vencimiento se procesó más de 1 minuto tarde o porque el servidor falló al procesar una jugada de ese jugador en los 2 minutos previos. Si se cayó y volvió antes del vencimiento, al vencer se devuelve ese tiempo, una sola vez. Si la caída ocurre durante un descarte, los afectados vuelven a tener 1 minuto en vivo o 4 horas por turnos; si ocurre durante una votación de pausa, la votación se cancela.
- [ ] **O25. Una versión nueva no cambia las partidas abiertas.** (RF-43, arquitectura) *Se prueba cuando cambien las reglas: por ahora hay una sola versión.*
    - **Éxito:** Una partida creada con las reglas de una versión sigue con esas reglas después de actualizar el servidor, y su estado guardado se migra y se lee bien. Una partida nueva usa las reglas nuevas.
    - **Fallo:** No se puede borrar del servidor una versión de reglas mientras haya partidas abiertas con ella: la prueba falla si alguna queda sin poder cargarse.
- [x] **O26. Un vencimiento perdido no congela la partida.** (RF-08, arquitectura) *En `GameClockTest` y `FirestoreGameStoreTest`. Si el turno se cierra con más de 1 minuto de atraso no hay castigo: quedan 2 minutos.*
    - **Éxito:** Si el servidor se corta después de guardar la jugada y antes de crear la tarea, el barrido encuentra el turno vencido y la partida sigue.
    - **Fallo:** Si la tarea y el barrido llegan a la vez, se aplica uno solo. También se prueba con la cola de tareas vacía, como después de un corte de facturación.
- [x] **O27. La presencia aguanta dos celulares y cierres de golpe.** (RF-07, arquitectura) *En `RealtimePresenceStoreTest`, con las dos conexiones simuladas; el cierre de golpe, con un celular.*
    - **Éxito:** Con la misma cuenta en dos celulares, cerrar uno no la marca desconectada.
    - **Fallo:** Al cerrarse el último, cuenta como desconectada recién a los 30 segundos. Si vuelve antes, no pasa nada.
- [ ] **O28. Publicar una versión no corta una partida en vivo.** (RF-43, arquitectura) *Se prueba cuando cambie la `protocolVersion`. El límite de los 7 días ya está probado en `ApiTest`.*
    - **Éxito:** Con el servidor nuevo, una partida en vivo con una app nueva y una vieja llega al final.
    - **Fallo:** Al cumplirse los 7 días, la app vieja termina la partida en vivo activa, pero se le rechaza cualquier otra.
- [x] **O29. La compu decide rápido en el servidor.** (RF-21) *El 2026-12-25, en 116 jugadas contra Cloud Run, cada pedido tardó 0,09 s en general y 0,32 s el peor, con las decisiones de la compu incluidas.*
    - **Éxito:** Cada decisión tarda menos de 1 segundo en Cloud Run.
    - **Fallo:** Si alguna tarda más, la prueba falla. El arranque en frío se mide aparte.
- [x] **O30. El lobby no queda colgado.** (RF-44) *Probado en `LobbyServiceTest`, también con el link y el barrido.*
    - **Éxito:** Si se va el creador, otro humano puede empezar. El orden de los jugadores lo sortea el servidor.
    - **Fallo:** A las 24 horas sin empezar se cierra. Se rechaza que empiece o saque a alguien quien no es el creador, y entrar con el link de un lobby lleno o cerrado.
- [x] **O31. La cuenta y las amistades se manejan bien.** (RF-32, RF-45) *Probado en `FriendServiceTest`, `LobbyServiceTest`, `ApiTest` y `SessionTest`.*
    - **Éxito:** Se elige un nombre único y se puede cambiar. Una solicitud aceptada crea la amistad. Cerrar sesión y volver a entrar no pierde lo pendiente.
    - **Fallo:** Se rechaza un nombre repetido, aunque cambien las mayúsculas, también si dos lo piden a la vez. Al eliminar la cuenta se borran sus datos, la compu la reemplaza en las partidas abiertas y en las terminadas figura como "Jugador eliminado". Un link de amistad vencido no agrega a nadie.

## 4. A mano en el celular

Son cosas que se ven o se sienten, y conviene probarlas jugando.

- [x] **A01. Se puede jugar sin internet desde el primer día.** (RF-01, RF-30) *En un emulador en modo avión, sin cuenta: se jugaron varias rondas y no deja jugar online. El usuario la dio por buena sin llegar al final.*
    - **Éxito:** En modo avión, entrar como invitado y terminar una partida contra la compu.
    - **Fallo:** Un invitado no puede entrar a partidas online.
- [x] **A02. Se entiende qué se puede hacer.** (RF-22, RF-26)
    - **Éxito:** Se marca dónde construir y qué alcanza, y un cartel dice qué pieza toca poner. Los turnos de la compu se siguen paso a paso: se ve qué salió en los dados, quién cobró, qué se construyó y a quién le robaron.
    - **Fallo:** Si no alcanzan las cartas o no hay lugar, no se marca nada.
- [ ] **A03. El tablero y los paneles son cómodos en horizontal.** (RF-28, RF-29, RNF-02) *Con la v0.4.0, en un celular, los bordes de arriba y de abajo se ven un poco justos. Se ajustan más adelante.*
    - **Éxito:** Doble toque acerca y vuelve. Pellizcar acerca y aleja de a poco, sin pasarse de los límites. El chat y las cartas se esconden. Los jugadores se ven en las esquinas y el detalle se abre al tocarlos.
    - **Fallo:** Al arrastrar, el tablero no se sale de sus límites. La cámara no gira. Al abrir un panel, el tablero, las fichas y las barras no se mueven.
- [x] **A04. Se puede jugar con la paleta daltónica y la letra grande.** (RNF-07)
    - **Éxito:** Los símbolos distinguen a los jugadores sin mirar el color.
    - **Fallo:** Con un diseño de piezas especial, el color y el símbolo se siguen viendo. Con la letra grande, ningún texto ni botón queda cortado o tapado.
- [x] **A05. Todo está en español y usa solo el nombre propio del juego.** (RNF-03, RNF-09)
    - **Éxito:** El modo de a dos aparece como “Duelo en la isla”.
    - **Fallo:** No tiene uno propio. Conviene mirar también los mensajes de error.
- [x] **A06. Alguien que nunca jugó termina el tutorial sin ayuda.** (RF-24, RF-25, RNF-06)
    - **Éxito:** El reglamento se abre en medio de una partida.
    - **Fallo:** No tiene uno propio. Si la persona se traba, se anota en qué paso.
    - **Cómo se cerró (2026-12-24):** El dueño del proyecto se trabó en el paso 2 de la v0.1.1, se corrigió en la v0.1.2 y lo dio por bueno. No lo hizo alguien que nunca jugó.
- [ ] **A07. Amigos, perfil y chat funcionan entre dos celulares.** (RF-31, RF-32, RF-35) *El chat está probado en `ChatServiceTest`, `GameChatTest` y, el 2026-12-25, en local entre un celular y un emulador de Android: solicitud, invitación, texto, frase, emoji y un mensaje sin conexión que se reintenta. Falta agregar por link y abrir la página web sin la app.*
    - **Éxito:** Agregar por usuario y por link, y mandar texto, frases y emojis. Sin la app instalada, el link abre la página web.
    - **Fallo:** Si los dos eligen el mismo color, el segundo recibe otro libre. Un usuario que no existe no se agrega, y se avisa. Un mensaje que no salió no aparece como enviado.
- [ ] **A08. Las pantallas de entrada y de final dicen lo justo.** (RF-10, RF-23, RF-27) *El resumen está probado en `RecapTest` y en el emulador de Android con personas simuladas. La revancha está probada contra la compu y online (`LobbyServiceTest`). El 2026-12-25 se jugó una de 3 con el servidor de internet hasta el final, entre un celular y un emulador: final, 75 XP y revancha bien. Con la v0.4.0, en un celular, se vieron bien las partidas abiertas y el resumen de una por turnos. Falta ver el final de una por turnos.*
    - **Éxito:** Primero las partidas que te toca jugar, el resumen al entrar, los datos curiosos y la revancha. En online, la revancha abre un lobby con la misma configuración e invita a los mismos jugadores.
    - **Fallo:** Sin partidas abiertas, igual se puede crear una o jugar rápido contra la compu.
- [x] **A09. La app se actualiza sin perder datos.** (RF-41, RF-42)
    - **Éxito:** Avisa que hay versión nueva, abre el navegador, y el APK se instala encima del anterior con todos los datos locales migrados (perfil, partida guardada, cola de sincronización). Se prueba desde la primera versión repartida.
    - **Fallo:** Si no se puede consultar la versión, la app abre igual. Si la descarga se corta, sigue funcionando la versión anterior con sus datos. Con distinta `protocolVersion` en `latest.json`, se bloquea solo lo online.
- [x] **A10. Se ve y suena como querés.** (RNF-05)
    - **Éxito:** 3D tipo juguete, efectos retro y sin música.
    - **Fallo:** No tiene uno propio: es cuestión de gusto.
- [x] **A11. Se entra con Google.** (RF-30) *Con la v0.2.0 publicada, en el celular del usuario; los fallos, en `SessionTest`.*
    - **Éxito:** Al entrar aparecen el perfil, los amigos y las partidas abiertas.
    - **Fallo:** Sin internet la primera vez, o si Google falla, se puede jugar como invitado.
- [ ] **A12. Vincular Google no pierde el progreso del invitado.** (RF-30, RF-40) *Visto en un celular con el servidor local; falta con la versión publicada y una cuenta sin progreso.*
    - **Éxito:** Después de vincular siguen toda la experiencia, sin tope diario, los logros, las estadísticas y las partidas. Si esa cuenta ya tenía perfil, se le suma todo lo del invitado.
    - **Fallo:** Vincular dos veces no suma dos veces. Si se cancela o se corta, sigue como invitado con todo lo que tenía y puede probar de nuevo.
- [x] **A13. Cerrar la app de golpe no pierde la partida contra la compu.** (RF-01, RF-23, arquitectura)
    - **Éxito:** Al abrirla de nuevo, la partida está en la pantalla principal y se puede seguir.
    - **Fallo:** Si se cerró en medio de una jugada, esa jugada quedó entera o no quedó. Empezar otra partida contra la compu pide confirmar que se descarta la guardada.
- [x] **A14. Anda fluido en un celular modesto y los cierres se informan.** (RNF-11)
    - **Éxito:** En un celular con Android 9 y 3 GB de RAM, el tablero va a 30 cuadros por segundo o más, la app arranca en menos de 5 s y el APK pesa menos de 80 MB.
    - **Fallo:** Un cierre forzado aparece en Crashlytics sin datos personales. Al reinstalar en otro celular con la misma cuenta de Android, vuelven el perfil de invitado y la partida guardada.
    - **Cómo se cerró (2026-12-24):** Medido en un Motorola Edge 50 Fusion con la v0.1.0: arranca en menos de 1 s, el tablero va a 30 cuadros o más y el APK pesa 56 MB. El cierre forzado llegó a Crashlytics. Al actualizar, la partida sigue. Volver a instalar desde cero, con la copia de seguridad de Android, no se probó.

No llevan prueba propia RNF-01 y RNF-04, porque son decisiones. RF-12, RF-18 y RNF-10 son para más adelante.
