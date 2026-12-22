# Assets gráficos y sonidos (v1)

Qué hay, qué hay que rehacer y qué falta generar para la v1. Auditoría del 2026-12-22, contra el [diseño](../docs/diseno.md), los [requisitos](../docs/requisitos.md), las [pantallas](../docs/pantallas.md), las reglas de la v1 y la maqueta.

## Resumen

| Tipo | Sirven | Para rehacer | Faltan |
|---|---|---|---|
| [Cartas](#cartas) | 0 | 3 | 5 |
| [Recursos](#recursos) | 2 | 3 | 0 |
| [Piezas en imagen](#piezas-en-imagen) | 3 | 2 | 0 |
| [Modelos 3D del tablero](#modelos-3d-del-tablero) | 0 | 0 | 12 |
| [Avatares](#avatares) | 0 | 0 | 17 |
| [Icono de la app y de las notificaciones](#icono-de-la-app-y-de-las-notificaciones) | 0 | 0 | 2 |
| [Efectos de sonido](#efectos-de-sonido) | 0 | 0 | 13 |
| [Iconos propios](#iconos-propios) | 3 | 0 | 0 |
| **Total** | **8** | **8** | **49** |

**Por confirmar**
- **Avatares:** el diseño no dice cuántos son ni qué premia cada logro. Los 17 son una propuesta.
- **Modelos 3D:** el diseño pide un tablero 3D, pero ningún documento dice si los modelos se generan o se arman por código con formas simples, como en la maqueta. Esta lista supone que se generan.
- **Sonidos:** el diseño nombra 8 y pide efectos "para todas las acciones". Los otros 5 salen de las reglas.

## Estilo

**3D tipo juguete (vinyl-toy)**, proporciones redondeadas, iluminación suave de estudio, sin texto, sin marcas de agua ni logos. Nada que copie el arte de CATAN.

### Cómo usar las descripciones
Copiar el **texto base** del grupo y pegarle atrás la **descripción** de la fila. Conviene adjuntar una imagen que ya sirve (por ejemplo `recursos/madera.png`) como referencia de estilo.

### Fondo y tamaño
- **Generar grande:** las imágenes actuales miden entre 94 y 280 píxeles por lado. Alcanza para la mano (unos 144 píxeles), pero no para la portada (hasta 448) ni para una carta abierta.
- **Fondo:** si el generador da fondo transparente, usar eso. Si no, fondo liso para recortar: celeste `#0ea5e9` en general, y **verde `#00ff00` para lo blanco, gris o azulado** (oveja, mineral, ladrón, ciudad). Con el celeste, el recorte se comió partes de esas imágenes.
- **Sin sombra en el piso:** al recortar queda como una mancha.
- **Si están los originales** con fondo y en tamaño grande, para la oveja, el ladrillo, el mineral, el ladrón y la ciudad alcanza con recortarlos de nuevo.

## Cartas

En `assets/cartas/`. PNG vertical, proporción `3:4`, 768 × 1024 como mínimo. La carta llena toda la imagen, **sin fondo y con las esquinas rectas**: la app las redondea y así no hay nada que recortar.

**Texto base (frentes):** *Carta de juego de mesa vertical, proporción 3:4, que ocupa toda la imagen. Marco crema con doble línea dorada y esquinas decoradas, interior color pergamino claro. En el centro, una ilustración 3D estilo juguete de vinilo, formas redondeadas, colores vivos, luz suave de estudio. Sin texto, sin números, sin logos ni marcas de agua. Ilustración:*

### Para rehacer (3)
| Archivo | Para qué | Qué tiene mal | Descripción |
|---|---|---|---|
| `carta_caballero.png` | Carta Caballero ([base §10](../docs/reglas/base.md#10-cartas-de-desarrollo)) | Agujeros en el penacho, el escudo y debajo de la armadura | *un caballero cabezón y simpático con armadura plateada de bordes dorados, penacho rojo en el casco, espada de madera en una mano y escudo redondo de madera maciza en la otra, parado sobre una base redonda crema.* |
| `carta_carreteras.png` | Carta Construcción de carreteras (base §10) | Apaisada (259 × 212) y sin el marco | *una lomada verde con un camino de adoquines que serpentea, un puentecito de tablas, flores chicas y un cartel de madera con dos flechas sin texto.* |
| `carta_desarrollo_dorso.png` | Dorso de las cartas de desarrollo: mano y mazo ([pantallas §5](../docs/pantallas.md)) | Es la más chica (130 × 143) y no tiene la proporción de los frentes | Sin el texto base: *Dorso de carta de juego de mesa vertical, proporción 3:4, que ocupa toda la imagen. Fondo violeta con arabescos en relieve, marco dorado con esquinas ornamentadas y una rosa de los vientos dorada en el centro. Estilo 3D juguete, simétrico, sin texto ni logos.* |

### Faltan (5)
| Archivo | Para qué | Descripción |
|---|---|---|
| `carta_abundancia.png` | Carta Año de abundancia (base §10) | *un cuerno de la abundancia dorado del que salen troncos, ladrillos, un ovillo de lana, espigas y piedras grises.* |
| `carta_monopolio.png` | Carta Monopolio (base §10) | *un cofre dorado abierto y desbordado de fichas de madera, ladrillo, lana, trigo y piedra, con una corona dorada apoyada encima.* |
| `carta_punto_victoria.png` | Carta Punto de victoria (base §10) | *un trofeo dorado con una estrella en relieve, sobre un pedestal chico, con hojas de laurel a los costados.* |
| `gran_ruta.png` | Carta especial Gran Ruta Comercial ([base §11](../docs/reglas/base.md#11-gran-ruta-comercial-2-puntos)): resumen de rivales y fin de partida | *un camino largo de adoquines que cruza un bosque, un campo y una montaña hasta una bandera dorada, visto desde arriba en diagonal.* |
| `gran_ejercito.png` | Carta especial Gran Ejército ([base §12](../docs/reglas/base.md#12-gran-ejército-2-puntos)): resumen de rivales y fin de partida | *tres caballeros de juguete con armadura plateada y penacho rojo, en formación, con un estandarte dorado liso detrás.* |

Las dos cartas especiales están en los componentes de las reglas. La maqueta las muestra solo con texto.

## Recursos

En `assets/recursos/`. PNG cuadrado con fondo transparente, 1024 × 1024, con el objeto centrado y un margen chico.

**Sirven:** `madera.png` y `cereal.png`.

**Texto base (también para las piezas en imagen):** *Un solo objeto 3D estilo juguete de vinilo, formas redondeadas, materiales mate, colores vivos, luz suave de estudio, visto de frente y un poco desde arriba, entero y centrado, fondo liso sin sombra en el piso. Sin texto, sin logos ni marcas de agua. Objeto:*

### Para rehacer (3)
| Archivo | Para qué | Qué tiene mal | Descripción |
|---|---|---|---|
| `oveja.png` | Lana: mano, comercio, descarte, puertos y portada | Le falta la parte de abajo del cuerpo: las patas quedaron sueltas. Es chica para la portada | *una oveja regordeta y sonriente, lana blanca en bolitas, cara y orejas color crema, cachetes rosados, cuatro patas cortas bien unidas al cuerpo.* |
| `mineral.png` | Mineral: mano, comercio, descarte y puertos | Base mordida, con restos de sombra sueltos | *una pila de piedras grises facetadas de distintos tamaños, con brillos plateados y la base entera y pareja.* |
| `ladrillo.png` | Arcilla: mano, comercio, descarte, puertos y portada | El recorte está bien, pero es chico para la portada (156 × 156) | *dos ladrillos de arcilla naranja apilados y un poco girados, con un hueco rectangular en cada cara y bordes gastados.* |

## Piezas en imagen

En `assets/piezas/`. Para el menú Construir, el reglamento y el tutorial, y como referencia para los modelos 3D. Mismo formato y mismo texto base que los recursos.

**Sirven:** `poblado.png`, `camino.png` y `dados.png`. En los dados, las caras no respetan un dado real (el rojo repite el 3), algo a corregir en el modelo 3D.

### Para rehacer (2)
| Archivo | Para qué | Qué tiene mal | Descripción |
|---|---|---|---|
| `ladron.png` | Ladrón ([base §7](../docs/reglas/base.md#7-el-7-y-el-ladrón)) | Recorte roto en las botas y en la base | *un ladrón cabezón y simpático con capucha y capa gris oscuro, antifaz negro, una bolsita de arpillera en la mano, botas negras completas, parado sobre una base redonda gris.* |
| `ciudad.png` | Ciudad ([base §9](../docs/reglas/base.md#9-construcción-y-costos)) | Agujeros en ventanas y puerta, y mucho más detallada que el poblado | *una ciudad chica con una torre y una casa pegadas, paredes crema lisas, techos rojos simples, pocas ventanas oscuras y una puerta de madera, con el mismo nivel de detalle que una casita de juguete.* |

## Modelos 3D del tablero

En `assets/modelos/`. Las imágenes de arriba son planas y no se pueden poner en un tablero 3D ([decisión 0002](../docs/decisiones/0002-motor-3d.md)), pero sirven como referencia para un generador que pase de imagen a modelo.

**Formato:** `.glb`, un archivo por modelo, apoyado en el piso y centrado. Livianos, porque hay muchos a la vez: como orientación, hasta 5.000 triángulos y texturas de hasta 1024 × 1024.

**Color de jugador:** un solo modelo por pieza. La parte que cambia de color va en **blanco liso y como material aparte**; la app la pinta con la paleta estándar o la daltónica. Los neutrales de *Duelo en la isla* usan las mismas piezas. Los símbolos `● ▲ ■ ◆` los agrega la app.

**Texto base:** *Modelo 3D low-poly estilo juguete de vinilo, formas redondeadas, colores planos y vivos, base plana, sin texto ni logos. Objeto:*

### Faltan (12)
| Archivo | Para qué | Descripción |
|---|---|---|
| `poblado.glb` | Poblado, 5 por jugador | *una casita simple con paredes crema, puerta de madera y techo a dos aguas blanco liso.* (techo: color de jugador) |
| `ciudad.glb` | Ciudad, 4 por jugador | *una casa con una torre pegada, paredes crema y techos blancos lisos, más alta que el poblado.* (techos: color de jugador) |
| `camino.glb` | Camino, 15 por jugador | *un tramo recto y corto de camino, como una barra baja de bordes redondeados con adoquines apenas marcados, todo blanco.* (todo: color de jugador) |
| `ladron.glb` | Ladrón | *un ladrón encapuchado con capa gris oscuro, antifaz y bolsita, sobre una base redonda.* |
| `dado.glb` | Los dos dados: un modelo, que la app pinta de rojo y de amarillo | *un dado blanco de esquinas redondeadas con puntos hundidos del 1 al 6, donde las caras opuestas suman 7.* |
| `terreno_bosque.glb` | Bosque (madera), 4 en el tablero | *una ficha hexagonal gruesa de pasto verde oscuro con pinos redondeados.* |
| `terreno_pastos.glb` | Pastos (lana), 4 | *una ficha hexagonal gruesa de pasto verde claro con dos ovejas chicas y una cerca de madera.* |
| `terreno_campos.glb` | Campos (cereal), 4 | *una ficha hexagonal gruesa amarilla con hileras de trigo y un fardo.* |
| `terreno_colinas.glb` | Colinas (arcilla), 3 | *una ficha hexagonal gruesa de tierra naranja con lomas bajas y una pila de ladrillos.* |
| `terreno_montanas.glb` | Montañas (mineral), 3 | *una ficha hexagonal gruesa gris con montañas facetadas de punta nevada.* |
| `terreno_desierto.glb` | Desierto, 1 | *una ficha hexagonal gruesa de arena con dunas suaves, un cactus y una piedra.* |
| `puerto.glb` | Puerto, 9 en el tablero | *un muelle corto de madera con dos postes, un botecito amarrado y un cartel de madera liso.* (la app pone encima 3:1, o 2:1 con el recurso) |

En los 6 terrenos, agregar a la descripción: *hexágono regular con una punta hacia arriba, el centro libre y plano, los bordes y las puntas despejados, decoración baja.* En el centro van la ficha de número y el ladrón, y en los bordes los caminos y poblados. Los 6 tienen que medir lo mismo.

## Avatares

En `assets/avatares/`. Perfil, lobby, podio y ranking ([RF-31](../docs/requisitos.md#cuentas-amigos-y-comunicación)). Hoy solo hay 4 dibujos dentro de la maqueta, que no están en esta carpeta.

**Formato:** PNG cuadrado, 512 × 512 como mínimo, **con fondo** (no se recorta). La app lo muestra en un círculo con el borde del color del jugador, así que la cara va centrada y lejos de las esquinas.

**Texto base:** *Retrato de un personaje 3D estilo juguete de vinilo, cabezón y simpático, de los hombros para arriba, mirando de frente, centrado, luz suave de estudio, fondo liso azul grisáceo. Formato cuadrado, sin texto ni logos. Personaje:*

### Faltan: para la compu (1)
| Archivo | Descripción |
|---|---|
| `avatar_compu.png` | *un robot gris de pantalla redonda con dos ojos luminosos y una antena ámbar.* |

### Faltan: para elegir desde el principio (6)
| Archivo | Descripción |
|---|---|
| `avatar_barba.png` | *un hombre de pelo corto oscuro y barba, con buzo.* |
| `avatar_gorra.png` | *un hombre con gorra y anteojos, con campera.* |
| `avatar_ondas.png` | *una mujer de pelo castaño ondulado, con buzo con capucha.* |
| `avatar_canas.png` | *una mujer de pelo corto canoso y anteojos redondos.* |
| `avatar_trenza.png` | *una colona con trenza y pañuelo en la cabeza.* |
| `avatar_oveja.png` | *una oveja con auriculares grandes de jugador de videojuegos.* |

### Faltan: premios (10)
Uno por cada logro del [diseño §10](../docs/diseno.md#10-progreso-estadísticas-ranking-y-logros) (RF-39). El diseño pide "avatares o skins de piezas": acá son todos avatares, porque cada diseño de piezas sumaría 3 modelos 3D más.

| Archivo | Logro | Descripción |
|---|---|---|
| `avatar_colono.png` | Primera colonia | *un colono con sombrero de paja y un banderín en la mano.* |
| `avatar_minimalista.png` | Minimalista | *una persona serena con túnica lisa, que sostiene una sola casita.* |
| `avatar_mapache.png` | Ladrón profesional | *un mapache con capucha oscura y una bolsita.* |
| `avatar_constructora.png` | Señor de los caminos | *una constructora con casco amarillo y una pala al hombro.* |
| `avatar_comandante.png` | Comandante | *un caballero con casco abierto y penacho dorado.* |
| `avatar_mercader.png` | Mercader nato | *un mercader con sombrero de ala ancha y una balanza chica.* |
| `avatar_rey.png` | Rey de la banca | *un rey con corona, capa y una moneda dorada en la mano.* |
| `avatar_buho.png` | Estratega oculto | *un búho con antifaz elegante y mirada pícara.* |
| `avatar_duelista.png` | Duelo en la isla | *una duelista con parche en el ojo y dos espadas de madera cruzadas detrás.* |
| `avatar_tortuga.png` | Maratonista | *una tortuga con vincha deportiva y una medalla.* |

## Icono de la app y de las notificaciones

En `assets/app/`. Ningún documento nombra el icono de la app, pero Android lo necesita para instalarla. El de las notificaciones sale de RF-33 y RF-34.

### Faltan (2)
| Archivo | Para qué | Formato | Descripción |
|---|---|---|---|
| `icono_app.png` | Icono en el celular | PNG cuadrado transparente, 1024 × 1024, con el dibujo dentro del 60 % del centro, porque cada celular lo recorta con otra forma. El fondo celeste liso lo pone la app | *Icono de juego para celular, 3D estilo juguete de vinilo: la cabeza de una oveja blanca sonriente asomada detrás de un ladrillo naranja. Muy simple, se tiene que entender en chico. Fondo liso, sin texto ni logos.* |
| `icono_notificacion.svg` | Avisos de "es tu turno", descarte e invitaciones | SVG de 24 × 24, **silueta de un solo color blanco**, sin grises, fondo transparente | *Silueta plana y muy simple de la cabeza de una oveja de frente, un solo color, formas gruesas, sin detalles finos.* |

## Efectos de sonido

En `assets/sonidos/`. [Diseño §8](../docs/diseno.md#8-estilo-visual-zoom-sonido-y-accesibilidad) y RNF-05: retro de los 90, **sin música**.

**Formato:** `.ogg`, mono, con el mismo volumen y sin silencio al principio. Si salen de un banco de sonidos, revisar que la licencia permita usarlos en una app.

**Texto base:** *Efecto de sonido corto estilo videojuego retro de los 90 (16 bits), limpio, sin música de fondo y sin voces:*

### Faltan: los que nombra el diseño (8)
| Archivo | Cuándo suena | Duración | Descripción |
|---|---|---|---|
| `dados.ogg` | Tirar los dados | 1 s | *dos dados que ruedan y golpean una mesa.* |
| `construir_madera.ogg` | Camino o poblado | 0,5 s | *dos martillazos sobre madera y un tono ascendente.* |
| `construir_piedra.ogg` | Ciudad | 0,8 s | *bloque de piedra que se apoya, con un brillo al final.* |
| `comercio.ogg` | Intercambio cerrado | 0,5 s | *dos monedas que chocan y un tono alegre.* |
| `robo.ogg` | Robo de una carta | 0,5 s | *tirón rápido y un tono pícaro descendente.* |
| `siete.ogg` | Sale un 7 | 1 s | *alerta grave de tres notas descendentes.* |
| `victoria.ogg` | Fin de partida | 2 s | *fanfarria corta y brillante de triunfo.* |
| `click.ogg` | Botones del menú | 0,1 s | *clic suave y seco.* |

### Faltan: las demás acciones de las reglas (5)
| Archivo | Cuándo suena | Duración | Descripción |
|---|---|---|---|
| `cobrar_recursos.ogg` | Producción después de tirar | 0,5 s | *tres notas rápidas ascendentes, como juntar objetos.* |
| `carta_desarrollo.ogg` | Comprar o jugar una carta | 0,4 s | *carta que se da vuelta con un destello.* |
| `descarte.ogg` | Descartar por un 7 | 0,4 s | *varias cartas que caen sobre una mesa.* |
| `mover_ladron.ogg` | Mover el ladrón | 0,6 s | *pasos sigilosos y un golpe apagado.* |
| `terminar_turno.ogg` | Terminar el turno | 0,4 s | *campanita de dos notas.* |

## Iconos propios

En `assets/iconos/`. Los 3 sirven: `jugadores_2.svg`, `jugadores_3.svg` y `jugadores_4.svg`. Se usan en Crear partida.

## No hace falta generar

- **Iconos de botones y menús:** salen de una librería. Revisé que Lucide (1.95.0) tenga lo que muestra la maqueta: perfil, trofeo, libro, campana, engranaje, reloj, calendario, robot, dados, escudo, lupa, volumen, pausa, salir, martillo, intercambio, monedas, bandera, ojo, candado, medalla y compartir. También espadas y ruta, para los Caballeros y caminos de los rivales. Logros y fichas de comercio usan estos iconos, como en la maqueta.
- **Se arma al programar:** mar, fichas de número con sus puntos, carteles 3:1 y 2:1, símbolos `● ▲ ■ ◆`, colores de jugador, marcas de dónde construir, cartas del mazo de dados, tabla de costos, gráficos del final, fondos de pantalla y animaciones.
- **Título del juego:** es texto con la tipografía retro.
- **Tipografías:** se eligen, no se generan. El diseño pide dos (una retro para títulos y una muy legible para el resto) y todavía no dice cuáles. Las dos tienen que tener ñ y tildes, y una licencia que permita usarlas en la app.
- **Botón de Google:** se usa el logo oficial, con sus reglas de uso.
- **Emojis del chat:** son los del celular.
- **Expansiones y 5-6 jugadores:** quedan fuera de la v1.
