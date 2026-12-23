# Reglas del juego base (3 a 4 jugadores)

Resumen propio, en español, de las reglas de *CATAN* (Los Colonos de Catán), pensado como especificación para programar. No reemplaza al reglamento oficial: ante cualquier duda, manda el original.

**Fuentes oficiales**
- Reglamento y almanaque (edición 2020, en inglés): https://www.catan.com/sites/default/files/2021-06/catan_base_rules_2020_200707.pdf
- Preguntas frecuentes oficiales del juego base: https://www.catan.com/faq/basegame
- Página de reglamentos: https://www.catan.com/understand-catan/game-rules

Nombres de recursos que usamos en todo el proyecto: **madera** (bosque), **arcilla** (colinas), **lana** (pastos), **cereal** (campos), **mineral** (montañas).

---

## 1. Componentes y cantidades

### Tablero
| Pieza | Cantidad | Produce |
|---|---|---|
| Bosque | 4 | madera |
| Pastos | 4 | lana |
| Campos | 4 | cereal |
| Colinas | 3 | arcilla |
| Montañas | 3 | mineral |
| Desierto | 1 | nada |
| **Total hexágonos de tierra** | **19** | |

- Marco de mar en 6 piezas, que rodea los 19 hexágonos (isla de 3-4-5-4-3).
- **Puertos: 9 en total.** 4 genéricos (3:1) y 5 especiales (2:1), uno por cada recurso.

### Fichas de número (18)
Van sobre cada hexágono menos el desierto. No hay 7.

| Número | 2 | 3 | 4 | 5 | 6 | 8 | 9 | 10 | 11 | 12 |
|---|---|---|---|---|---|---|---|---|---|---|
| Fichas | 1 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 1 |
| Formas de sacarlo con 2 dados (de 36) | 1 | 2 | 3 | 4 | 5 | 5 | 4 | 3 | 2 | 1 |

El 6 y el 8 van en rojo porque son los más probables. El 7 sale 6 de 36 veces (el resultado más común).

Cada ficha tiene una letra del lado de atrás (A a R) para el armado variable. La secuencia oficial por letra es:
`A5 B2 C6 D3 E8 F10 G9 H12 I11 J4 K8 L10 M9 N4 O5 P6 Q3 R11`

### Cartas
- **Recursos: 95**, 19 de cada uno de los 5 recursos.
- **Desarrollo: 25.**
  - 14 Caballero
  - 6 Progreso: 2 Construcción de carreteras, 2 Invento/Año de abundancia (tomar 2 recursos), 2 Monopolio
  - 5 Punto de victoria
- **Cartas especiales: 2.** Gran Ruta Comercial y Gran Ejército (2 puntos cada una).
- 4 cartas de costos de construcción (ayuda, una por jugador).

### Otros
- 2 dados (uno rojo, uno amarillo).
- 1 ladrón (empieza en el desierto).

### Piezas por jugador (4 colores)
| Pieza | Por jugador |
|---|---|
| Poblados | 5 |
| Ciudades | 4 |
| Caminos (carreteras) | 15 |

Son límites duros: si no te quedan piezas de un tipo, no podés construir ese tipo.

---

## 2. Coordenadas que la app necesita
Para programar conviene pensar el tablero en tres elementos:
- **Hexágono**: tiene un tipo de terreno y una ficha de número (o ninguna, si es desierto).
- **Vértice (intersección)**: donde se tocan hasta 3 hexágonos. Ahí van poblados y ciudades. Un vértice de la costa toca 1 o 2 hexágonos de tierra.
- **Arista (camino)**: el lado entre dos vértices. Ahí van los caminos. Un puerto se asocia a 2 vértices costeros.

El tablero base tiene 19 hexágonos, 54 vértices y 72 aristas.

---

## 3. Armado del tablero

### Armado para principiantes
El reglamento trae un tablero fijo dibujado (terrenos, números, puertos y posiciones iniciales de cada color). Sirve como "mapa recomendado" para la primera partida. En la app se carga desde [beginner_board.json](beginner_board.json), que tiene terrenos, números y puertos. No trae piezas puestas: en la v1 cada jugador coloca sus primeros poblados y caminos, como en la sección 4.

### Armado variable
1. Mezclar los 19 hexágonos y ubicarlos al azar.
2. Ubicar los 9 puertos al azar en los lugares de puerto del marco.
3. Poner las fichas de número por orden alfabético: empezar en un hexágono de una esquina y seguir en espiral en sentido antihorario hacia el centro, saltando el desierto. **Es la forma que usa la app en la v1:** con la secuencia de la sección 1, el 6 y el 8 nunca quedan vecinos.
4. Variante totalmente al azar (no se usa en la v1): poner las fichas mezcladas y después intercambiar las necesarias para que **no queden dos números rojos (6 y 8) en hexágonos vecinos**.

### Preparación común
- Recursos en 5 pilas boca arriba (la "banca").
- Cartas de desarrollo mezcladas, boca abajo.
- Cartas especiales y dados al costado.
- Ladrón en el desierto.

---

## 4. Colocación inicial
1. Cada uno tira los dados; empieza el que saca más (el reglamento sugiere también que empiece el mayor; el FAQ dice que es solo una sugerencia). **En la app** lo sortea el sistema ([diseño §4](../diseno.md#4-crear-una-partida-v1)).
2. **Primera ronda (horario):** cada jugador pone 1 poblado y 1 camino pegado a ese poblado.
3. **Segunda ronda (antihorario, "en serpiente"):** empieza el último de la primera ronda y termina el primero. Cada uno pone otro poblado y un camino pegado a **ese** poblado.
4. El segundo poblado no tiene que estar conectado al primero, pero respeta la regla de distancia.
5. Recursos iniciales: al poner el segundo poblado, el jugador recibe 1 recurso por cada hexágono que toca ese poblado (el desierto no da nada).
6. Se puede poner un poblado inicial en un puerto.
7. Cada jugador arranca con 2 puntos. El primero en jugar es el que colocó primero (el último de la segunda ronda).

---

## 5. Turno
Un turno tiene estas fases, en orden:
1. **Producción:** el jugador tira los 2 dados. La suma produce para **todos** los jugadores.
2. **Comercio:** con otros jugadores y/o con la banca (marítimo).
3. **Construcción:** caminos, poblados, ciudades y compra de cartas de desarrollo.

Además:
- Se puede jugar **una** carta de desarrollo en cualquier momento del turno, incluso **antes** de tirar los dados.
- **Variante oficial "comerciar y construir combinados":** dentro del turno se puede comerciar y construir en cualquier orden y varias veces. Con esta variante, un puerto se puede usar en el mismo turno en que se construye. En la v1 está siempre activa ([diseño §4](../diseno.md#4-crear-una-partida-v1)).
- Al terminar, el turno pasa al jugador de la izquierda (horario).

---

## 6. Producción
- Cada hexágono con el número tirado produce su recurso para cada poblado (1 carta) y cada ciudad (2 cartas) que lo toquen.
- Si tenés dos edificios en el mismo hexágono, cobrás por cada uno.
- El hexágono donde está el ladrón **no produce**. Otro hexágono con el mismo número sí produce.
- Es obligatorio tomar lo que te toca: no se puede rechazar producción.
- **Banca sin recursos:** si para un recurso no alcanza para pagar a todos los que deben cobrar, **nadie** cobra ese recurso en esa tirada. Excepción: si solo un jugador debe cobrar ese recurso, recibe lo que quede. Los otros recursos se pagan normal.

---

## 7. El 7 y el ladrón
Si la suma es 7:
1. Nadie produce.
2. **Descarte:** cada jugador con **más de 7 cartas de recurso** en la mano descarta la mitad, redondeando hacia abajo (8 → descarta 4, 9 → 4, 11 → 5). Las cartas de desarrollo no cuentan. Cada jugador elige qué descarta. Esto afecta a **todos**, no solo al que tiró.
3. **Mover el ladrón (obligatorio):** el que tiró lo mueve a **otro** hexágono (no puede dejarlo donde está, salvo cuando juega la compu por tiempo vencido: ver [diseno.md, sección 3](../diseno.md#desconexión-y-vencimiento-de-tiempo)). Puede ir al desierto.
4. **Robar:** el que lo movió elige a un rival que tenga poblado o ciudad pegado al hexágono nuevo y le saca **1 carta de recurso al azar**. Si hay varios rivales, elige a uno. Si ese rival no tiene cartas, no roba nada. No se roba a uno mismo.
5. Después, el turno sigue con comercio y construcción.

Aclaraciones del FAQ:
- Mientras se resuelve el 7 no se puede comerciar (sí ofrecer o negociar de palabra).
- No se puede mostrar la mano para "elegir" qué carta te roban, ni regalar cartas.
- El ladrón no impide construir ni usar un puerto: solo bloquea la producción del hexágono.
- En un mismo turno se puede mover el ladrón por el 7 y otra vez con un Caballero.
- Con el Caballero no hay descarte.

---

## 8. Comercio

### Con otros jugadores (comercio interior)
- Solo en tu turno, y vos tenés que ser parte de cada intercambio. Los demás no comercian entre ellos.
- Fuera de tu turno solo podés comerciar con el jugador activo, si él acepta.
- Se puede hacer cualquier cantidad de intercambios, de una o varias cartas.
- No se pueden **regalar** cartas (todo intercambio tiene que dar algo a cambio).
- No se puede cambiar el mismo recurso por sí mismo (por ejemplo 3 minerales por 1 mineral).
- Las cartas de desarrollo **no se comercian**.
- Los intercambios son inmediatos y a la vista: no hay crédito, ni promesas, ni intercambios "en triángulo", ni pagar por favores.

### Con la banca (comercio marítimo)
Solo en tu turno.
| Tasa | Requisito | Cómo funciona |
|---|---|---|
| 4:1 | ninguno | 4 cartas iguales por 1 de cualquier recurso |
| 3:1 | poblado o ciudad en un puerto genérico | 3 cartas iguales por 1 de cualquier recurso |
| 2:1 | poblado o ciudad en un puerto especial | 2 cartas del recurso del puerto por 1 de cualquier recurso |

- Un puerto solo lo usa su dueño.
- Un puerto 2:1 sirve únicamente para su recurso.

---

## 9. Construcción y costos
| Qué | Costo | Puntos |
|---|---|---|
| Camino | 1 madera + 1 arcilla | 0 |
| Poblado | 1 madera + 1 arcilla + 1 lana + 1 cereal | 1 |
| Ciudad (mejora un poblado) | 3 mineral + 2 cereal | 2 |
| Carta de desarrollo | 1 mineral + 1 lana + 1 cereal | depende |

Se construye todo lo que se pueda pagar y que quede en las piezas del jugador.

### Caminos
- Van en una arista libre y tienen que tocar un camino, poblado o ciudad propio.
- Una arista admite un solo camino.
- No se puede pasar **a través** de un poblado o ciudad rival (el camino puede llegar al vértice, pero no seguir desde ahí).
- Se pueden construir por la costa.

### Poblados
- Van en un vértice libre.
- **Regla de distancia:** los 3 vértices vecinos (a un camino de distancia) tienen que estar vacíos, sean de quien sean.
- Fuera de la colocación inicial, el poblado tiene que tocar un camino propio.
- No se puede "reservar" un lugar.
- Se puede construir en la costa aunque no haya puerto.

### Ciudades
- Solo reemplazando un poblado propio. El poblado vuelve a tu reserva y se puede volver a usar.
- Producen el doble.
- Si no te quedan ciudades en la reserva, no podés mejorar.
- Si ya tenés los 5 poblados en el tablero, para poner otro primero tenés que convertir uno en ciudad.
- Caminos y ciudades no se sacan nunca del tablero.

### Cartas de desarrollo
- Se toma la de arriba del mazo. Si el mazo está vacío, no se puede comprar.
- Las cartas jugadas no vuelven al mazo.

---

## 10. Cartas de desarrollo

### Reglas generales
- Máximo **una carta de Caballero o de Progreso por turno**.
- **No** se puede jugar una carta comprada en ese mismo turno.
- Se puede jugar en cualquier momento del propio turno, incluso antes de tirar. Si la jugás antes de tirar, ya no podés jugar otra en ese turno.
- Las cartas de Punto de victoria son la excepción: no tienen límite por turno y no hace falta esperar un turno (ver abajo).
- Se pueden comprar varias en un turno.
- Las cartas en mano se mantienen ocultas para los rivales (se ve cuántas tiene cada uno).

### Efectos
| Carta | Cantidad | Efecto |
|---|---|---|
| Caballero | 14 | Mover el ladrón y robar, igual que con el 7 pero sin descarte. La carta queda boca arriba frente al jugador (cuenta para el Gran Ejército). Puede moverse aunque el ladrón no esté en un hexágono tuyo. |
| Construcción de carreteras | 2 | Poner 2 caminos gratis, con las reglas normales. Se puede jugar en medio del comercio. |
| Año de abundancia (Invento) | 2 | Tomar 2 recursos cualquiera de la banca (pueden ser iguales). Se pueden usar en ese mismo turno. |
| Monopolio | 2 | Nombrar un recurso: todos los demás te dan **todas** sus cartas de ese recurso. |
| Punto de victoria | 5 | 1 punto cada una. Se guardan ocultas. Se revelan al llegar a 10 puntos en tu turno (pueden revelarse varias a la vez y en el mismo turno en que se compran), o al final de la partida si gana otro. |

Las cartas de Progreso usadas salen del juego.

---

## 11. Gran Ruta Comercial (2 puntos)
- La gana el primero que tenga un **camino continuo de al menos 5 tramos**.
- Se mide la rama continua más larga: los desvíos (bifurcaciones) no suman. Un circuito cerrado cuenta entero (un hexágono rodeado son 6 tramos).
- Los poblados y ciudades **propios** no cortan el camino.
- Un poblado **rival** construido legalmente en un vértice del medio de tu camino lo **corta** en dos.
- Si otro jugador hace un camino **más largo** (empatar no alcanza), se la lleva en ese momento.
- **Si se corta un camino:**
  - Si el dueño actual sigue teniendo el más largo, aunque sea empatado, la conserva.
  - Si el dueño la pierde y hay **un solo** jugador con el más largo (5 o más), pasa a ese jugador.
  - Si el dueño la pierde y **dos o más empatan** en el más largo, la carta queda **afuera** (nadie la tiene).
  - Si nadie tiene 5 o más, queda afuera.
- Vuelve al juego cuando un único jugador tenga el camino más largo de 5 o más.

Para programar: es el recorrido más largo **sin repetir aristas** en el grafo de aristas propias. Se puede pasar dos veces por el mismo vértice (si no, un circuito con una rama se mediría de menos), y un vértice ocupado por un edificio rival puede ser punta del recorrido pero no se puede atravesar. Con 15 caminos por jugador, una búsqueda en profundidad (DFS) desde **cada vértice** de la red alcanza; empezar solo desde los extremos no sirve, porque un circuito cerrado no tiene.

---

## 12. Gran Ejército (2 puntos)
- La gana el primero que tenga **3 Caballeros jugados** (boca arriba). Los que tenés en la mano no cuentan.
- Otro jugador se la saca cuando tiene **más** Caballeros jugados que el dueño (empatar no alcanza).
- Con 3 o 4 jugadores, los Caballeros jugados no se pierden nunca, así que esta carta solo cambia de mano por superación. De a dos se pueden descartar: ver [mercaderes-y-barbaros.md, sección 1](mercaderes-y-barbaros.md#1-catán-para-dos-variante-oficial-de-2-jugadores).

---

## 13. Puntos de victoria y fin del juego
| Fuente | Puntos |
|---|---|
| Poblado | 1 |
| Ciudad | 2 |
| Gran Ruta Comercial | 2 |
| Gran Ejército | 2 |
| Carta de Punto de victoria | 1 c/u |

- Gana el primero que llega a **10 puntos durante su propio turno**. La partida termina en ese momento.
- Si llegás a 10 en el turno de otro (por ejemplo, porque te pasa la Gran Ruta Comercial), tenés que esperar a tu turno para ganar.
- Si empezás tu turno con 10 o más, ganás sin tirar.
- Si comprás una carta de Punto de victoria que te lleva a 10, la revelás y ganás en ese momento.

---

## 14. Variante oficial para 3 jugadores
Se juega igual, sacando las piezas de un color. El tablero no cambia.

---

## 15. Casos borde y aclaraciones (FAQ oficial)
Ya mencionados arriba, juntos acá para la lista de pruebas:
1. La producción es obligatoria.
2. Cada jugador debe decir cuántas cartas tiene si se lo preguntan. La app lo muestra siempre.
3. Banca sin recursos: nadie cobra ese recurso, salvo que un solo jugador deba cobrarlo.
4. Se puede contar la banca antes de repartir.
5. Monopolio: no se puede obligar a mostrar la mano antes. Se puede comerciar primero y jugar Monopolio después.
6. Robo: si el elegido no tiene cartas, no se roba nada.
7. Ladrón: puede ir al desierto, no puede quedarse en el mismo hexágono.
8. El ladrón no bloquea construir ni usar puertos.
9. No hay intercambios en triángulo, regalos, crédito ni pago por servicios.
10. Un puerto solo lo usa su dueño.
11. No se puede mover un poblado. Un poblado que volvió a la reserva al mejorar a ciudad se puede construir en otro lugar.
12. Un camino que une dos edificios propios no se puede desarmar (nunca se sacan caminos).
13. Se puede seguir un camino cortado, siempre que el nuevo tramo toque algo propio.
14. Los poblados propios no cortan tu Gran Ruta.
15. Un jugador gana aunque no se haya dado cuenta de que tenía 10 puntos (la app lo detecta sola).
16. Las alianzas entre jugadores están permitidas.
17. **Banca sin recursos al comerciar o con Año de abundancia:** no podés pedir a la banca un recurso del que no quedan cartas.
18. **Construcción de carreteras con pocos caminos:** si te queda 1 o 0 caminos en tu reserva, la carta igual se consume y colocás solo los que puedas.
19. **Monopolio sin efecto:** si nadie tiene el recurso elegido, la carta igual se gasta.
20. **Generación de tablero sin 6/8 vecinos:** la espiral oficial ya lo garantiza. Si más adelante se usa la variante totalmente al azar, usar un algoritmo acotado (*backtracking* o reintentos con tope) para garantizar que nunca quede en bucle infinito.

---

## 16. Ampliación para 5 y 6 jugadores (opcional)
Detalle en [ampliacion-5-6.md](ampliacion-5-6.md). Resumen: agrega 11 hexágonos, más puertos, fichas de número nuevas, 25 recursos, 9 cartas de desarrollo y piezas de 2 colores más. Las ediciones viejas usaban la **fase de construcción especial** entre turnos; las ediciones actuales la reemplazan por **jugadores emparejados**.
