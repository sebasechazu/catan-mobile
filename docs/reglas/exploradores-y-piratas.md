# Exploradores y Piratas

Resumen propio, en español, para programar. Usa el material del [juego base](base.md) pero cambia bastante las reglas. Ante cualquier duda manda el reglamento oficial.

**Fuentes oficiales**
- Reglamento (edición 2025): https://www.catan.com/sites/default/files/2025-04/CN3085%20CATAN%20%E2%80%93%20E&P%20Rulebook.pdf
- Guía de misiones (escenarios): https://www.catan.com/sites/default/files/2025-04/CN3085%20CATAN%20%E2%80%93%20E&P%20Missions.pdf

Jugadores: 3-4 (hay variante para 2 en el reglamento y ampliación 5-6 aparte). En el escenario completo **se gana con 17 puntos** en tu turno.

---

## 1. Qué cambia respecto del base
- **Se sacan:** cartas de desarrollo, cartas especiales (Gran Ruta, Gran Ejército), ciudades, el ladrón y algunos hexágonos y números del base.
- **El ladrón se reemplaza por barcos piratas** (uno por color).
- **Se agrega:** mar con hexágonos ocultos que se exploran, barcos que se mueven, colonos, tripulaciones, poblados portuarios, oro, pesca, especias, guaridas piratas y misiones.
- El turno tiene **tres fases**: producción, acción y **movimiento**.

## 2. Componentes por jugador
| Pieza | Cantidad |
|---|---|
| Poblados | 5 |
| Poblados portuarios | 4 |
| Caminos | 15 |
| Barcos | 3 |
| Colonos | 2 |
| Tripulaciones | 9 |
| Barco pirata | 1 |
| Marcadores de misión | 3 |

Además: monedas de oro (76), bancos de pesca, sacos de especias, fichas de guarida pirata, yacimientos de oro, 3 tableros de misión con su ficha de punto extra, el hexágono del Consejo de Catán.

## 3. Preparación
- Se arma una isla inicial visible; el resto del mar empieza boca abajo.
- Cada jugador pone un **poblado portuario** (sin camino) en un lugar marcado y un **poblado** (sin camino) en la isla inicial.
- Al poblado se le agrega un camino; al poblado portuario, un barco con un colono.
- Recursos iniciales: 1 por hexágono pegado al poblado. Cada jugador arranca con **2 de oro**.

## 4. Producción
- Cada poblado o poblado portuario recibe 1 recurso por hexágono con el número que salió.
- Si en una tirada no recibís ningún recurso, tomás **1 de oro**.
- Los yacimientos de oro están tomados por piratas hasta que se conquista su guarida; después dan 2 de oro por edificio.
- **Con un 7:** todos descartan la mitad de sus recursos (redondeando hacia abajo) y el que tiró activa su barco pirata.

## 5. Acción
- **Comercio con jugadores:** recursos y oro, en cualquier combinación.
- **Con la banca:** 3 cartas iguales por 1 recurso o 1 de oro.
- **Oro:** hasta 2 veces por turno, 2 de oro = 1 recurso a elección.
- **Construir:** caminos y poblados solo en tierra ya explorada (regla de distancia), poblados portuarios reemplazando un poblado propio en la costa (valen 2 puntos), barcos pegados a un poblado portuario propio, colonos y tripulaciones en un poblado portuario o en un barco pegado.
- Capacidad: un poblado portuario o un barco lleva 1 pieza grande (colono o pesca) o 2 chicas (tripulación o especia).

## 6. Movimiento
- Cada barco tiene **4 puntos de movimiento** (1 por arista de mar). Pagando 1 lana, ese barco tiene 6.
- Hasta 2 barcos pueden compartir una arista.
- Cargar y descargar no cuesta movimiento.
- **Explorar:** si un barco llega al lado de un hexágono oculto, se da vuelta; eso termina el movimiento de ese barco. Si es tierra, recibe su número y el jugador toma 1 recurso de ese tipo (o 2 de oro si no tiene recurso).
- **Fundar:** un barco con colono al lado de un vértice de costa puede convertirse en poblado (vuelven barco y colono a la reserva).
- **Tributo:** pasar por un hexágono con un barco pirata rival cuesta 1 de oro por barco.

## 7. Barco pirata
- Con un 7, el jugador pone o mueve **su** barco pirata a un hexágono de mar (si hay uno rival, el rival vuelve a su reserva). No puede ir al lado de la isla inicial.
- Roba 1 recurso al azar a un jugador con un barco en ese hexágono; si no tiene cartas, le roba 1 de oro.
- **Echar al pirata:** cada barco listo para pelear (que no se movió y toca el hexágono del pirata) tira 1 dado; con 6 lo echa y el jugador activa su propio pirata.

## 8. Misiones
Cada misión tiene un recorrido de puntos; avanzar da los puntos marcados y el que va primero tiene 1 punto extra (en empate lo conserva el que está abajo de la pila).
- **Guaridas piratas:** con la 3.ª tripulación (de cualquiera) en un yacimiento de oro, se conquista. Cada participante recibe 2 de oro y avanza; se tira un dado más tripulaciones para elegir al héroe, que avanza uno más. El hexágono pasa a producir.
- **Especias para Catán:** dejar una tripulación en una granja de especias (queda ahí para siempre), cargar 1 saco por granja y llevarlo al Consejo de Catán. Cada granja con tripulación da una ventaja (pelear mejor contra piratas, +1 movimiento, cambiar 1 recurso por 1 de oro).
- **Pesca para Catán:** una vez por fase de movimiento se tira un dado; si coincide con un banco de pesca explorado, aparece pesca. Se lleva al Consejo de Catán para avanzar.

## 9. Escenarios
La guía de misiones trae **4 escenarios** que van agregando reglas de a poco. El último ("Exploradores y Piratas") usa todo, con las tres misiones, a 17 puntos.

## 10. Notas para programar
- El mapa oculto exige que el servidor (o quien maneje la partida) guarde hexágonos que los jugadores todavía no ven.
- El movimiento por puntos y la carga y descarga hacen que el turno tenga muchas acciones chicas: conviene una interfaz de "arrastrar barco".
- Las guaridas piratas piden tiradas de varios jugadores.

## Pendiente de verificar contra el reglamento
- **Costos de construcción** (no se pudieron leer del PDF): camino, poblado portuario, barco, colono y tripulación.
- Puntos a ganar y reglas de cada uno de los 4 escenarios.
- Cuánto avanza la misión de pesca por entrega.
- Reglas de la variante de 2 jugadores y de la ampliación 5-6.
- Si existe Gran Ruta Comercial (parece que no).
