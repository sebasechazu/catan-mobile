# Mercaderes y Bárbaros (Traders & Barbarians)

Resumen propio, en español, para programar. Es una colección de **variantes y escenarios** que se juegan encima del [juego base](base.md). Ante cualquier duda manda el reglamento oficial.

**Fuentes oficiales**
- Reglas de variantes y escenarios (edición 2020): https://www.catan.com/sites/default/files/2021-06/catan-t_b_2020_rule_book_200820.pdf
- Ampliación 5-6: https://www.catan.com/sites/default/files/2025-04/CN3090%20CATAN%20%E2%80%93%20T&B%205-6%20Expansion%20Rulebook.pdf

Jugadores: 3-4 (5-6 con la ampliación), y **2 jugadores** con la variante "Catán para dos".

---

## 1. Catán para dos (variante oficial de 2 jugadores)
- 2 jugadores reales y 2 jugadores **neutrales** (colores que nadie usa).
- Colocación: **primero** se pone 1 poblado sin camino de cada neutral, en los dos vértices que marca el reglamento; **después**, cada jugador real pone 2 poblados y 2 caminos en serpiente como siempre, respetando la distancia también con los neutrales. En la app los neutrales los pone el sistema. Los dos vértices son siempre los mismos, con cualquier tablero (coordenadas de [beginner_board.json](beginner_board.json)):
  - el que comparten los hexágonos `(1,-2)`, `(0,-1)` y `(1,-1)`;
  - el que comparten los hexágonos `(-1,2)`, `(-1,1)` y `(0,1)`.
- **Tirada doble:** en cada turno se tiran los dados dos veces seguidas; si el segundo resultado es igual al primero, se vuelve a tirar. Cada tirada produce (y si sale 7 en la primera, se resuelve el descarte/ladrón antes de la segunda tirada).
- Cada vez que construís un camino o poblado, le das gratis un camino o poblado a un neutral (**lo ubica el jugador activo** en un lugar legal; camino si no hay lugar legal para poblado; si no hay lugar para ninguno, no se da nada). Ciudades y cartas no dan nada a los neutrales. Los neutrales no reciben recursos, pero pueden tener la Gran Ruta Comercial.
  - **Decisiones de la app:** un **poblado neutral** se puede ubicar en cualquier vértice libre que cumpla la regla de distancia (no necesita tocar un camino neutral); un **camino neutral** debe conectarse a un camino o poblado de **ese mismo neutral**. El reglamento dice que *comprar* una carta no da nada, pero no aclara los caminos gratis de *Construcción de carreteras*; en la app cuentan como cualquier camino, así que cada uno le da un camino a un neutral. Cada neutral tiene 5 poblados y 15 caminos: si a los dos se les acaban los poblados va un camino, y si no queda ninguna pieza que se pueda poner, no se da nada.
- **Fichas de comercio:** hay 20 en total y cada jugador arranca con 5. Se puede hacer **una acción por turno**, en cualquier momento del turno propio: antes de tirar, entre las dos tiradas o después. No se puede mientras se resuelve un 7 ni con otra acción a medias. Por la acción se paga 1 ficha si tenés igual o menos puntos **visibles** que el rival, o 2 si tenés más. Acciones:
  - **Comercio forzado:** primero sacás 2 cartas al azar al rival (o las que tenga si tiene menos de 2) y después le das 2 tuyas a elección (requiere tener al menos 2 cartas después de robar).
  - **Mover el ladrón** al desierto. No se puede pagar por esta acción si ya está ahí.
- Se ganan fichas: 2 por descartar un Caballero jugado (una vez por turno, en los mismos momentos que las acciones; **recalcula el Gran Ejército al instante**: si el rival tiene 3 o más Caballeros jugados y supera al dueño, pasa al rival; si empatan, o si nadie llega a 3, **queda afuera** hasta que alguien tenga más que el otro, con 3 como mínimo); al construir un poblado pegado al desierto 2, en la costa 1, ambos 3 (**también con los dos poblados iniciales**). Si no quedan suficientes de las 20, se cobran las que queden.
- Se gana con 10 puntos, como en el base.

## 2. Cartas de eventos (reemplazan a los dados)
- Mazo de 36 cartas con números del 2 al 12 en la misma proporción que los dados, más una carta de Año Nuevo.
- Se arma: 5 cartas abajo, el Año Nuevo encima y el resto arriba. Cada turno se da vuelta una carta: primero su evento y después producción con su número. Al salir el Año Nuevo se mezcla todo de nuevo.
- 16 cartas sin evento y 20 con evento: Ataque del ladrón 6 (es el 7), Epidemia 2, Terremoto 1, Buenos vecinos 1, Torneo 1, Ventaja comercial 1, Mar en calma 2, Huye el ladrón 2, Ayuda vecinal 2, Conflicto 1, Año de abundancia 1.
- Efectos resumidos: epidemia (las ciudades producen 1), terremoto (cada uno pone un camino "roto" que se arregla con 1 madera + 1 arcilla), buenos vecinos (cada uno da 1 recurso al de la izquierda), torneo (el que más Caballeros jugados tiene recibe 1 recurso), ventaja comercial (el de la Gran Ruta roba 1), mar en calma (el que más puertos tiene recibe 1), huye el ladrón (vuelve al desierto), ayuda vecinal (el que más puntos tiene da 1 recurso a otro), conflicto (el que más Caballeros tiene roba 1), año de abundancia (todos reciben 1).

## 3. Capitán de puerto (variante)
- Carta especial de 2 puntos. Puntos de puerto: poblado en puerto = 1, ciudad en puerto = 2.
- La gana el primero con 3 puntos de puerto; se la saca quien tenga más.
- Se juega a 11 puntos (1 más de lo normal).

## 4. Ladrón amigable (variante)
- El ladrón no puede ponerse al lado de poblados de un jugador que tenga **2 puntos visibles o menos** (no cuenta cartas de Punto de Victoria ocultas, para no delatarlas), y no se le puede robar. Si no hay lugar posible, va o se queda en el desierto.
- El descarte por el 7 sigue igual.
- En la app, de a dos protege solo a los dos jugadores, no a los neutrales.

## 5. Escenario: Los pescadores de Catán (10 puntos)
- Bancos de pesca en la costa (números 4, 5, 6, 8, 9, 10) y un lago en lugar del desierto (2, 3, 11, 12). Poblado 1 pescado, ciudad 2.
- Fichas de pescado con valores de 1 a 3; máximo 7 fichas por jugador. No son recursos y no se comercian.
- La **bota vieja**: quien la tiene necesita 1 punto más para ganar; se pasa a un jugador con igual o más puntos.
- Usos (pagando pescado): 2 sacar al ladrón, 3 robar 1 recurso, 4 tomar 1 recurso de la banca, 5 construir 1 camino gratis, 7 tomar 1 carta de desarrollo.

## 6. Escenario: Los ríos de Catán (10 puntos)
- 3 ríos atraviesan la isla. Puentes (2 arcilla + 1 madera, máximo 3 por jugador) cuentan como caminos.
- Monedas de oro: 1 por poblado pegado a un río, 1 por camino a orillas del río, 3 por puente.
- El más rico tiene +1 punto; los más pobres (incluido empate en el mínimo) tienen −2.
- Hasta 2 veces por turno, 2 monedas = 1 recurso (y al revés).

## 7. Escenario: Las caravanas (12 puntos)
- Un oasis en lugar del desierto; el ladrón empieza afuera.
- Después de cada turno en que alguien construyó poblado o ciudad, se pone un camello. Se vota dónde pagando lana y/o cereal.
- Los caminos bajo camellos valen doble para la Gran Ruta; un poblado o ciudad entre dos camellos da 1 punto extra.

## 8. Escenario: Ataque de los bárbaros (12 puntos)
- Los bárbaros desembarcan en hexágonos de costa cuando alguien construye; 3 bárbaros conquistan un hexágono (deja de producir).
- Mazo de desarrollo propio: Caballería 14, Caballero veloz 4, Traición 4, Intriga 4. No hay ladrón ni Gran Ejército.
- Los caballeros se mueven por caminos y vencen a los bárbaros si los superan en número; 2 prisioneros = 1 punto.

## 9. Escenario: Mercaderes y Bárbaros (13 puntos)
- Un castillo, una cantera y una vidriería en el mapa; cada jugador tiene una carreta que lleva mercancías (herramientas, arena, mármol, vidrio) de un lugar a otro.
- Cada entrega da 1 punto y oro.
- Movimiento por caminos, con costo según de quién es el camino y si hay bárbaros. Se mejora la carreta con cartas de caravana.
- No hay Gran Ruta Comercial en este escenario.

## 10. Notas para programar
- Cada variante y escenario debería ser un "módulo" que se activa al crear la partida.
- Catán para dos es la única forma oficial de jugar el base de a 2; los neutrales no deciden nada (no hace falta IA para ellos).
- Las cartas de eventos reemplazan el generador de dados: conviene que el "origen del número" sea intercambiable.

## Pendiente de verificar contra el reglamento
- Mapas y componentes exactos de cada escenario.
- Valores de las cartas de caravana y detalles de movimiento del escenario principal.
- Diferencias en la cantidad de bárbaros y cartas (el reglamento tiene cifras distintas en lugares distintos).
- Nombres oficiales en castellano.
