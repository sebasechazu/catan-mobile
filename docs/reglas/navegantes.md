# Navegantes de Catán (Seafarers)

Resumen propio, en español, para programar. Se juega **encima** de las reglas del [juego base](base.md): acá solo van los cambios. Ante cualquier duda manda el reglamento oficial.

**Fuentes oficiales**
- Reglamento y escenarios (edición 2021): https://www.catan.com/sites/default/files/2021-06/catan-seafarers_2021_rule_book_201201.pdf
- Ampliación 5-6: https://www.catan.com/sites/default/files/2021-08/catan_seafarers_5-6_2020_rules.pdf

Jugadores: 3-4 (5-6 con la ampliación). Los puntos para ganar dependen del escenario.

---

## 1. Componentes que agrega
| Componente | Cantidad |
|---|---|
| Hexágonos de mar | 19 |
| Hexágonos de tierra extra | 11: 2 yacimientos de oro, 2 desiertos, 1 campos, 1 bosque, 1 pastos, 2 montañas, 2 colinas |
| Fichas de número extra | 10 |
| Puertos (fichas sueltas) | 10 |
| Barcos | 15 por jugador (60 en total) |
| Barco pirata | 1 |
| Fichas de Catán (puntos especiales y marcadores) | 50 |
| Piezas de marco | 6 |

Cada escenario dice qué hexágonos, números y puertos usa y cómo se arma.

## 2. Barcos
- **Costo:** 1 madera + 1 lana. No dan puntos.
- Van en aristas entre dos hexágonos de mar, o entre mar y tierra (costa). **Nunca** entre dos hexágonos de tierra.
- Una arista de costa puede tener un barco o un camino, no los dos.
- Un barco nuevo tiene que tocar un poblado o ciudad propio en la costa, o un barco propio. Se puede ramificar.
- **Barcos y caminos no se conectan directamente.** Solo se unen a través de un poblado o ciudad propio en el vértice donde se tocan.
- Con barcos se llega a otras costas e islas: al final de una línea de barcos se puede fundar un poblado (con la regla de distancia).

### Rutas abiertas y cerradas
- **Ruta cerrada:** cadena de barcos propios que une dos poblados/ciudades propios.
- **Ruta abierta:** cualquier otra cadena de barcos.

### Mover barcos
- Máximo **1 barco por turno**, en la fase de construcción.
- Solo se mueve el barco del **extremo libre** de una ruta abierta (el que no toca otra pieza propia por un lado).
- Los barcos de una ruta cerrada no se mueven nunca.
- No se puede mover un barco construido en ese mismo turno.
- El lugar nuevo tiene que cumplir las reglas normales de colocación.

## 3. Gran Ruta Comercial con barcos
- Se cuentan caminos y barcos juntos, siempre que estén unidos por un poblado o ciudad propio en el vértice donde pasan de camino a barco.
- Mismas reglas de mínimo (5), empates y pérdida que en el base.

## 4. Construcción de carreteras
Permite poner 2 caminos, 2 barcos, o 1 camino y 1 barco, gratis.

## 5. Yacimientos de oro
- Cuando sale su número, cada poblado pegado recibe 1 recurso **a elección** y cada ciudad 2 (pueden ser distintos).
- El oro no es una carta: el jugador elige directamente el recurso de la banca.
- Para la app: cuando sale el oro, **cada jugador afectado tiene que elegir**, aunque no sea su turno.

## 6. El pirata
- Con un 7 o un Caballero, el jugador elige mover **el ladrón o el pirata**.
- El pirata va a un hexágono de mar. El que lo movió roba 1 carta al azar a un jugador con un **barco** pegado a ese hexágono.
- Mientras el pirata está en un hexágono:
  - No se pueden poner barcos en sus aristas.
  - Los barcos que están en sus aristas no se pueden mover.

## 7. Puntos especiales
- Muchos escenarios dan puntos extra por el primer poblado en una isla nueva. Se marcan con fichas de Catán debajo del poblado.
- Esos puntos se suman a los normales.

## 8. Colocación inicial
- Suele ser en la isla principal, pero cada escenario lo define.
- Un poblado inicial en la costa puede llevar un barco en lugar de un camino.

## 9. Escenarios
| # | Escenario | Jugadores | Puntos | De qué se trata |
|---|---|---|---|---|
| 1 | Rumbo a nuevas costas | 3-4 | 14 | Isla grande y islitas. 2 puntos extra por el primer poblado en cada islita. |
| 2 | Las cuatro islas | 3-4 | 13 | Se arranca en una o dos islas propias; 2 puntos por el primer poblado en cada isla ajena. |
| 3 | Las islas de niebla | 3-4 | 12 | Exploración: al llegar a hexágonos ocultos se dan vuelta; descubrir tierra da 1 recurso. |
| 4 | A través del desierto | 3-4 | 14 | Un desierto parte la isla; 2 puntos por el primer poblado en cada zona ajena. |
| 5 | La tribu olvidada | 3-4 | 13 | Pueblos tribales que dan puntos, cartas de desarrollo y puertos al llegar con barcos. |
| 6 | Telas para Catán | 3-4 | 14 | Se consiguen telas de pueblos; 2 telas = 1 punto. Termina también cuando quedan 3 pueblos o menos con telas. |
| 7 | Las islas piratas | 3-4 | 10 + tomar tu fortaleza pirata | Mapa fijo, flota pirata que ataca, barcos de guerra. |
| 8 | Las maravillas de Catán | 3-4 | 4.º nivel de maravilla, o 10 con el nivel más alto | Cada jugador construye una maravilla por niveles. |
| 9 | Nuevo mundo | 3-4 | 12 | Mapa armado libremente; 1 punto por cada isla ajena donde construyas. |

Los nombres en español son traducción propia; hay que verificar los de la edición en castellano.

## 10. Notas para programar
- El tablero ya no es fijo: cada escenario es un mapa distinto. Conviene un formato de mapa (archivo de datos) con hexágonos, números, puertos, zonas e islas.
- Hace falta saber a qué **isla** pertenece cada vértice para dar los puntos especiales.
- La Gran Ruta Comercial se calcula sobre caminos y barcos, con la regla de unión por poblado.
- El oro pide una decisión a jugadores que no están en su turno.

## Pendiente de verificar contra el reglamento
- Mapa exacto de cada escenario (hexágonos, números, puertos y zonas) y sus reglas especiales completas (sobre todo 5 a 8).
- Si el pirata en 7 también provoca el descarte (sí: el descarte es por el 7, no por el ladrón; confirmar).
