# Ideas para la interfaz

Última actualización: 2026-12-24

Lo que fue notando el dueño del proyecto al ver jugar la primera versión. **Son ideas para conversar, no decisiones:** antes de programar una hay que definirla con él, y lo que se decida pasa a [diseno.md](diseno.md) y [pantallas.md](pantallas.md).

## Las ideas

| | Idea | Cómo es hoy | Falta definir |
|---|---|---|---|
| 1 | **Jugadores alrededor del tablero**, como mirando la partida | Los rivales son una lista en el panel de la izquierda | Dónde va cada uno con 3 y con 4 jugadores, y dónde vas vos. Si tus cartas pasan a la derecha, qué pasa con el panel de jugadas |
| 2 | **Rivales personalizados:** Yorch, Turco y Gushtavo, cada uno con lo suyo | Los tres usan el mismo robot | La imagen de cada uno, y si también juegan distinto |
| 3 | **Animar los dados** al tirarlos | Aparecen directamente en la barra de arriba | Dónde ruedan y cuánto dura |
| 4 | **Animar lo que se cobra:** se destaca el número que salió y las cartas van hacia quien las cobra | Solo cambian las cantidades | Depende de la 1, porque las cartas necesitan un destino |
| 5 | **Que se note qué hay que colocar**, casa o camino | Una línea de texto arriba y marcas blancas en el tablero | Si va un cartel con la pieza, marcas con forma de pieza, que laten, o todo junto |
| 6 | **Mostrar al ladrón:** que camine, que la carta robada vuele y un aviso corto | Salta de golpe, y el robo solo figura en el panel de jugadas, que empieza cerrado | Cómo es el aviso. El recurso robado lo ven solo el que roba y el robado. La mecánica no se toca |
| 7 | **Puertos con vida:** un comerciante o un barquito con un cartel de lo que cambia | Un círculo con texto chico, como "2:1 Lana" | Comerciante, barquito o los dos |
| 8 | **Más animaciones en general** | Casi no hay | Revisar jugada por jugada cuáles faltan |

## Orden sugerido

1. **Definir los lugares de los jugadores (1).** De eso dependen las cartas que vuelan, el robo y el tamaño de las imágenes de los rivales.
2. **Dados y cobro (3 y 4)**, que van en la misma secuencia.
3. **Qué colocar (5) y ladrón (6).**
4. **Rivales (2)**, cuando estén las imágenes.
5. **Puertos (7) y el repaso general (8).**

## A tener en cuenta

- Los turnos de la compu animados (RF-22) son parte de la [etapa 1](etapas.md#etapa-1-primera-partida) y están pendientes.
- En la partida no hay scroll y los paneles no tapan el tablero ([pantallas.md](pantallas.md)).
- Las animaciones que se repiten en todos los turnos tienen que ser cortas.
- El tablero tiene que seguir a 30 cuadros por segundo o más (RNF-11).
- El tablero, las piezas y los barquitos se arman por código ([decisión 0002](decisiones/0002-motor-3d.md)): para los puertos no hace falta generar imágenes, salvo que se quiera un retrato del comerciante.
- Las imágenes que faltan están en [assets/README.md](../assets/README.md#avatares).
