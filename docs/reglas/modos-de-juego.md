# Reglas que pesan en cada modo de juego

Notas para programar. **No deciden la arquitectura**: solo marcan qué reglas obligan a pensar bien cada modo (contra la compu, en vivo online, y por turnos asincrónicos).

## 1. Momentos en que juega alguien que no es el jugador activo
Son los puntos delicados en online y, sobre todo, en asincrónico, porque la partida tiene que esperar a otra persona.

| Regla | Quién actúa | Dónde está |
|---|---|---|
| Descarte por el 7 | **Todos** los que tienen más de 7 cartas, a la vez | [base](base.md) §7 |
| Elegir a quién robar | El activo, pero el resultado (carta al azar) sale de la mano de otro | base §7 |
| Comercio entre jugadores | Los demás ofrecen, aceptan o contraofertan durante el turno ajeno | base §8 |
| Monopolio | Afecta a todos sin que decidan nada | base §10 |
| Fase de construcción especial (5-6, edición vieja) | Cada uno de los demás, por turno | [ampliacion-5-6](ampliacion-5-6.md) |
| Jugadores emparejados (5-6, edición actual) | Dos jugadores en el mismo turno, el segundo sin comercio con jugadores | ampliacion-5-6 |
| Oro de Navegantes | Cada jugador que cobra oro elige sus recursos | [navegantes](navegantes.md) §5 |
| Cartas de progreso por la puerta | Varios reciben cartas; si alguno se pasa de 4, descarta | [ciudades-y-caballeros](ciudades-y-caballeros.md) §7-8 |
| Ataque bárbaro perdido | Cada afectado elige qué ciudad pierde | ciudades-y-caballeros §11 |
| Caballero desplazado | El dueño elige adónde va | ciudades-y-caballeros §10 |
| Cartas de progreso contra otros | El afectado a veces elige (por ejemplo, qué carta entrega) | ciudades-y-caballeros §8 |
| Guaridas piratas | Varios jugadores tiran dados | [exploradores-y-piratas](exploradores-y-piratas.md) §8 |
| Colocación inicial en serpiente | Uno por vez, en orden fijo | base §4 |

## 2. Notas para el modo asincrónico (por turnos)
- Cada interrupción de la tabla de arriba frena la partida hasta que responda alguien más. Hace falta definir un **plazo** y qué pasa si vence (por ejemplo, descarte automático o rechazo automático de una oferta). Es una decisión de diseño pendiente.
- El comercio entre jugadores es charla en vivo en la mesa; en asincrónico necesita un formato de **ofertas** con plazo.
- La variante "comerciar y construir combinados" simplifica el turno en todos los modos.
- La fase de construcción especial de la edición vieja multiplica las esperas; la de jugadores emparejados las reduce a dos jugadores por turno.

## 3. Notas para el modo en vivo online
- El descarte por el 7 se puede hacer en paralelo (todos a la vez).
- Las ofertas de comercio necesitan mostrarse a todos y poder retirarse.
- Hace falta decidir qué pasa si un jugador se desconecta (pendiente).

## 4. Información oculta y azar
Sea cual sea el modo, ningún jugador debería poder ver ni manipular:
- Las cartas en la mano de otros (solo se ve **cuántas** tiene).
- Las cartas de desarrollo sin jugar, incluidas las de punto (que dan la victoria apenas llegás a 10).
- El orden del mazo de desarrollo y de los mazos de progreso.
- Los dados y los robos al azar.
- Los hexágonos sin explorar (Navegantes, Exploradores y Piratas).

Dónde se guarda y se sortea todo eso (en el teléfono o en un servidor) es una decisión de arquitectura pendiente.

## 5. Contra la computadora
- La IA tiene que tomar todas las decisiones de la tabla del punto 1, además de las de su propio turno.
- Si la IA solo ve lo que vería un jugador (no la mano de los demás), juega "limpio".
- Los jugadores neutrales de "Catán para dos" no son IA: no deciden nada.

## 6. Elegir partida según la cantidad de jugadores
La tabla de qué versión admite cuántos jugadores está en [docs/README.md](../README.md).
