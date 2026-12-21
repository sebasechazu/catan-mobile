# Ampliaciones para 5 y 6 jugadores

Resumen propio, en español, para programar. Ante cualquier duda manda el reglamento oficial.

**Fuentes oficiales**
- Ampliación 5-6 del juego base (edición 2025): https://www.catan.com/sites/default/files/2025-03/CN3082%20CATAN%20%E2%80%93%205-6%20Rulebook%202025%20reduced.pdf
- Ampliación 5-6 del juego base (edición anterior, con fase de construcción especial): https://www.catan.com/sites/default/files/2021-08/catan_5-6_basegame_rules.pdf
- Regla nueva de "jugadores emparejados" para todas las ampliaciones 5-6: https://www.catan.com/sites/default/files/2021-09/CATAN_New5-6Player_ruleEN.pdf
- Navegantes 5-6: https://www.catan.com/sites/default/files/2021-08/catan_seafarers_5-6_2020_rules.pdf
- Ciudades y Caballeros 5-6: https://www.catan.com/sites/default/files/2021-08/catan_c_k_5-6_2020_rules.pdf
- Mercaderes y Bárbaros 5-6: https://www.catan.com/sites/default/files/2025-04/CN3090%20CATAN%20%E2%80%93%20T&B%205-6%20Expansion%20Rulebook.pdf

---

## 1. Juego base 5-6: qué agrega
| Componente | Cantidad agregada |
|---|---|
| Hexágonos de tierra | 11: 2 bosque, 2 pastos, 2 campos, 2 colinas, 2 montañas, 1 desierto |
| Fichas de número | 28 en total (reemplazan las 18 del base), con letras A a Z y luego Za, Zb, Zc |
| Puertos | 2 más (1 genérico 3:1 y 1 de lana 2:1), total 11 |
| Cartas de recurso | 25 (5 de cada recurso), total 120 |
| Cartas de desarrollo | 9: 6 Caballero, 1 Monopolio, 1 Año de abundancia (Invento), 1 Construcción de carreteras; total 34 |
| Piezas | 2 colores nuevos, cada uno con 5 poblados, 4 ciudades, 15 caminos |

El tablero queda de 30 hexágonos con 2 desiertos. Las fichas se colocan igual que en el base: por orden alfabético, en espiral antihoraria desde una esquina, saltando los desiertos. El reglamento trae también un armado fijo.

Se gana igual que en el base, con 10 puntos en tu propio turno.

## 2. Cómo se juega el turno con 5-6

Hay dos versiones oficiales. La app debería implementar la actual y, si se quiere, ofrecer la vieja como opción.

### Versión actual: jugadores emparejados
Reemplaza a la fase de construcción especial en todas las ampliaciones 5-6.
- En cada turno juegan **dos** jugadores: el **Jugador 1** (activo) y el **Jugador 2**, que es el que está **tres lugares a la izquierda** del Jugador 1. Al terminar, los dos marcadores pasan un lugar a la izquierda.
- **Jugador 1:** turno normal. Tira los dados (producción para todos), comercia con jugadores y con la banca, construye y puede jugar una carta de desarrollo.
- **Jugador 2:** solo tiene fase de acción. Puede comerciar **con la banca** (no con jugadores), construir y jugar una carta de desarrollo. No tira los dados y no puede jugar una carta antes de la tirada del Jugador 1.
- Una carta comprada siendo Jugador 2 se puede jugar después siendo Jugador 1, y al revés.
- Solo se gana en el propio turno. Si los dos llegan a 10 en el mismo turno, se mira primero al Jugador 1: si gana, el Jugador 2 no llega a jugar.

### Versión anterior: fase de construcción especial
- Después del turno del jugador activo, **cada uno de los demás**, en orden horario, tiene una fase de construcción especial.
- En esa fase solo puede **construir y comprar cartas de desarrollo** con las cartas que ya tiene.
- No puede comerciar (ni con jugadores ni con la banca) ni jugar cartas de desarrollo.
- Las cartas compradas en esa fase se pueden jugar a partir de su próximo turno.

## 3. Navegantes 5-6
Agrega hexágonos de mar y tierra, más barcos y piezas para 2 colores, y adapta los escenarios para 5-6. Aplica la regla de jugadores emparejados; además, el Jugador 2 puede mover un barco. Ver [navegantes.md](navegantes.md).

## 4. Ciudades y Caballeros 5-6
Agrega piezas de 2 colores (incluidos caballeros, murallas y tablas de mejoras), hexágonos, recursos y materias primas. Aplica la regla de jugadores emparejados; el Jugador 2 también puede jugar cartas de progreso, mejorar ciudades y manejar caballeros. Ver [ciudades-y-caballeros.md](ciudades-y-caballeros.md).

## 5. Mercaderes y Bárbaros 5-6
Adapta los escenarios para 5-6 y aplica la regla de jugadores emparejados. Ver [mercaderes-y-barbaros.md](mercaderes-y-barbaros.md).

## 6. Exploradores y Piratas 5-6
La regla de jugadores emparejados también aplica. La ampliación 5-6 de esta expansión se publicó más tarde; hay que bajar su reglamento de catan.com antes de implementarla. Ver [exploradores-y-piratas.md](exploradores-y-piratas.md).

## Pendiente de verificar contra el reglamento
- Cantidades exactas de componentes de las ampliaciones 5-6 de cada expansión.
- Qué hace el Jugador 2 en cada expansión, punto por punto (la regla general solo da ejemplos).
