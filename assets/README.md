# Assets gráficos y sonidos (v1)

Qué hay, qué hay que rehacer y qué falta generar para la v1. Auditoría del 2026-12-22, contra el [diseño](../docs/diseno.md), los [requisitos](../docs/requisitos.md), las [pantallas](../docs/pantallas.md), las reglas de la v1 y la maqueta.

## Guía para la IA que genera los assets

Esta guía alcanza para hacer el trabajo sin conocer el proyecto. *Ovejas y Ladrillos* es un juego de mesa para celular Android, en horizontal: se coloniza una isla, se juntan cinco recursos (madera, arcilla, lana, cereal y mineral) y se construyen caminos, poblados y ciudades. Lo juegan amigos de unos 40 años, y también tienen que entenderlo chicos.

**El trabajo:** hacer los archivos de las tablas "Para rehacer" y "Faltan", guardarlos en su carpeta y marcarlos en la lista. Nada más: no agregar assets que no estén en las tablas, no tocar los que figuran en "Sirven" y no escribir código.

### 1. Qué leer
1. Este archivo entero.
2. Las "Reglas de oro" de [AGENTS.md](../AGENTS.md).

Con eso alcanza. Los enlaces a otros documentos dicen de dónde sale cada pedido y no hace falta abrirlos. La maqueta es solo una idea: no copiar sus dibujos.

### 2. En qué orden
Lo primero de cada grupo fija el estilo y después sirve de referencia para el resto.

| Orden | Qué | Imagen de referencia para adjuntar |
|---|---|---|
| 1 | Recursos: `ladrillo.png`, `mineral.png`, `oveja.png` | `recursos/madera.png` y la versión actual del mismo archivo |
| 2 | Piezas: `ciudad.png`, `ladron.png` | `piezas/poblado.png` para la ciudad; la versión actual para el ladrón |
| 3 | `carta_caballero.png` | La versión actual, por el marco y el personaje, sin copiar los agujeros |
| 4 | Las otras 6 cartas con marco | `carta_caballero.png` ya rehecha, para que el marco sea idéntico |
| 5 | `carta_desarrollo_dorso.png` | La versión actual |
| 6 | `avatar_barba.png` y después los otros 13 avatares | `piezas/ladron.png` ya rehecho para el primero; `avatar_barba.png` para los demás. Para `avatar_oveja.png`, sumar `recursos/oveja.png` |
| 7 | `icono_app.png` y después `icono_notificacion.svg` | `recursos/oveja.png` y `recursos/ladrillo.png` ya rehechos |
| 8 | Sonidos, empezando por `click.ogg` y `dados.ogg` | No llevan imagen. Comparar cada uno con los anteriores |

### 3. Cómo armar cada pedido
1. Copiar el **texto base** del grupo.
2. Pegarle atrás la **descripción** de la fila.
3. En recursos y piezas, cambiar `[FONDO]` por el color de la columna Fondo.
4. Adjuntar la imagen de referencia y pedir el mismo estilo.
5. Hacer un archivo por pedido, nunca varios en una sola imagen.

Ejemplo completo, para `mineral.png`:

> Un solo objeto 3D estilo juguete de vinilo, formas redondeadas, materiales mate, colores vivos, luz suave de estudio, visto de frente y un poco desde arriba, entero y centrado, sobre un fondo liso verde #00ff00, sin sombra en el piso. Sin texto, sin logos ni marcas de agua. Objeto: una pila de piedras grises facetadas de distintos tamaños, con brillos plateados y la base entera y pareja.

Si el generador entiende mejor el inglés, traducir el pedido sin agregar ni sacar nada. No nombrar CATAN, otros juegos, marcas ni artistas en el pedido. Usar un generador que permita usar el resultado en una app.

### 4. Estilo, tamaño y fondo
- **Estilo:** 3D tipo juguete de vinilo (*vinyl-toy*), proporciones redondeadas, iluminación suave de estudio.
- **Tamaño:** el que dice cada grupo, generado así de grande. No agrandar una imagen chica.
- **Fondo de recursos, piezas e icono de la app:** el archivo final es transparente. Si el generador da transparencia real, usarla. Si no, generar sobre el color de la columna Fondo y recortarlo. El verde es para lo blanco, gris o azulado: con celeste, el recorte se comió partes de esas imágenes.
- **Cartas y avatares:** ocupan toda la imagen y no se recortan.
- **Si aparecen los originales grandes** de la oveja, el ladrillo, el mineral, el ladrón o la ciudad, alcanza con recortarlos de nuevo. Los tendría el dueño del proyecto: no están en el repositorio.

### 5. Dónde guardar
Cada grupo dice su carpeta. El nombre es **exactamente** el de la tabla: minúsculas, sin tildes ni espacios y con la misma extensión. Si la carpeta no existe, crearla. Lo que se rehace reemplaza al archivo viejo con el mismo nombre. No subir pruebas, versiones descartadas ni originales sin recortar.

### 6. Qué revisar antes de darlo por bueno
**Imágenes**
- [ ] Tiene el formato, el tamaño y la proporción de su grupo, sin estirar.
- [ ] Muestra todo lo que dice la descripción y nada que no diga.
- [ ] No hay texto, letras, números, logos ni marcas de agua, tampoco en carteles, monedas o estandartes.
- [ ] No se parece al arte de CATAN ni a un personaje conocido.
- [ ] No tiene partes deformadas, repetidas o cortadas (manos, patas, ojos).
- [ ] Si es transparente: mirarla sobre un fondo magenta y sobre uno oscuro. No hay agujeros, borde de color, restos sueltos ni sombra en el piso.
- [ ] Achicada a 100 píxeles se sigue entendiendo.
- [ ] Al lado de las otras de su grupo parece del mismo juego: misma luz, ángulo, nivel de detalle y tamaño del objeto. En las cartas, el marco es idéntico.

**Sonidos**
- [ ] Es `.ogg`, mono, y dura lo que dice la tabla, con un 20 % de margen.
- [ ] Empieza enseguida y no termina cortado.
- [ ] No tiene voces ni música de fondo. En `victoria.ogg`, la fanfarria corta sí va.
- [ ] Se oye al mismo volumen que los demás y se distingue de ellos con los ojos cerrados.

### 7. Si no pasa
1. Generarlo de nuevo con el mismo pedido y una frase que corrija el problema, por ejemplo *"el escudo es macizo, sin huecos"*. No tapar errores dibujando encima.
2. Si falla el recorte, cambiar el color de fondo por uno que no esté en el objeto.
3. Si después de 3 intentos sigue mal, no guardar el archivo. Poner `Con problema: ` y el motivo en la columna Estado, seguir con el próximo y avisarle al dueño del proyecto.

Si algo de la lista no se entiende o se contradice, preguntar antes de inventar.

### 8. Cómo marcar lo que está listo
En el mismo cambio en que se sube el archivo:

1. En su fila, pasar **Estado** de `Pendiente` a `Listo`.
2. En el [resumen](#resumen), restar 1 en "Para rehacer" o en "Faltan" y sumar 1 en "Sirven", en la fila del grupo y en el total.
3. Comprobar la cuenta: el total de las tres columnas siempre da **53**, y las filas en `Pendiente` o `Con problema` son "Para rehacer" más "Faltan".

Los números de los títulos, como "Faltan (5)", no se cambian: dicen cuántas filas tiene la tabla. Está terminado cuando "Para rehacer" y "Faltan" quedan en 0.

## Resumen

**Pendientes al 2026-12-24 (0):** todos los assets de la v1 están listos.

| Tipo | Sirven | Para rehacer | Faltan |
|---|---|---|---|
| [Cartas](#cartas) | 8 | 0 | 0 |
| [Recursos](#recursos) | 5 | 0 | 0 |
| [Piezas en imagen](#piezas-en-imagen) | 5 | 0 | 0 |
| [Avatares](#avatares) | 17 | 0 | 0 |
| [Icono de la app y de las notificaciones](#icono-de-la-app-y-de-las-notificaciones) | 2 | 0 | 0 |
| [Efectos de sonido](#efectos-de-sonido) | 13 | 0 | 0 |
| [Iconos propios](#iconos-propios) | 3 | 0 | 0 |
| **Total** | **53** | **0** | **0** |

**A tener en cuenta**
- **Modelos 3D:** no se generan. Las piezas y los terrenos se arman por código ([más abajo](#se-arma-al-programar)).
- **Sonidos:** el diseño nombra 8 y pide efectos "para todas las acciones". Los otros 5 salen de las reglas.
- **Estado de la generación (2026-12-24):** se completaron y verificaron los **53 de 53 assets** de la v1 (incluyendo `avatar_rey.png` y los 3 rivales personalizados `avatar_yorch.png`, `avatar_turco.png` y `avatar_gushtavo.png`).

## Cartas

En `assets/cartas/`. PNG vertical, proporción `3:4`, 768 × 1024 píxeles como mínimo. La carta llena toda la imagen, de borde a borde, **sin nada alrededor y con las esquinas exteriores rectas**: la app las redondea y así no hay nada que recortar.

**Texto base (frentes):** *Carta de juego de mesa vertical, proporción 3:4, que ocupa toda la imagen de borde a borde, con las esquinas exteriores rectas. Marco crema con doble línea dorada y adornos dorados en las esquinas de adentro, interior color pergamino claro. En el centro, una ilustración 3D estilo juguete de vinilo, formas redondeadas, colores vivos, luz suave de estudio. Sin texto, sin números, sin logos ni marcas de agua. Ilustración:*

### Para rehacer (3)
| Archivo | Para qué | Qué tiene mal | Descripción | Estado |
|---|---|---|---|---|
| `carta_caballero.png` | Carta Caballero ([base §10](../docs/reglas/base.md#10-cartas-de-desarrollo)) | Agujeros en el penacho, el escudo y debajo de la armadura | *un caballero cabezón y simpático con armadura plateada de bordes dorados, penacho rojo en el casco, espada de madera en una mano y escudo redondo de madera maciza en la otra, parado sobre una base redonda crema.* | Listo |
| `carta_carreteras.png` | Carta Construcción de carreteras (base §10) | Apaisada (259 × 212) y sin el marco | *una colina baja y verde con un camino de adoquines que serpentea, un puente chico de tablas, flores chicas y un cartel de madera con dos flechas lisas.* | Listo |
| `carta_desarrollo_dorso.png` | Dorso de las cartas de desarrollo: mano y mazo ([pantallas §5](../docs/pantallas.md)) | Es la más chica (130 × 143) y no tiene la proporción de los frentes | Este no lleva el texto base, es el pedido completo: *Dorso de carta de juego de mesa vertical, proporción 3:4, que ocupa toda la imagen de borde a borde, con las esquinas exteriores rectas. Fondo violeta con arabescos en relieve, marco dorado con esquinas ornamentadas y una rosa de los vientos dorada en el centro. Estilo 3D juguete, simétrico, sin texto ni logos.* | Listo |

### Faltan (5)
| Archivo | Para qué | Descripción | Estado |
|---|---|---|---|
| `carta_abundancia.png` | Carta Año de abundancia (base §10) | *un cuerno de la abundancia dorado del que salen troncos, ladrillos, un ovillo de lana blanca, espigas de trigo y piedras grises.* | Listo |
| `carta_monopolio.png` | Carta Monopolio (base §10) | *un cofre dorado abierto y desbordado de troncos, ladrillos, ovillos de lana, espigas de trigo y piedras grises, con una corona dorada apoyada encima.* | Listo |
| `carta_punto_victoria.png` | Carta Punto de victoria (base §10) | *un trofeo dorado con una estrella en relieve, sobre un pedestal chico, con hojas de laurel a los costados.* | Listo |
| `gran_ruta.png` | Carta especial Gran Ruta Comercial ([base §11](../docs/reglas/base.md#11-gran-ruta-comercial-2-puntos)): resumen de rivales y fin de partida | *un camino largo de adoquines que cruza un bosque, un campo y una montaña hasta una bandera dorada, visto desde arriba en diagonal.* | Listo |
| `gran_ejercito.png` | Carta especial Gran Ejército ([base §12](../docs/reglas/base.md#12-gran-ejército-2-puntos)): resumen de rivales y fin de partida | *tres caballeros cabezones y simpáticos con armadura plateada de bordes dorados y penacho rojo, parados en fila, con un estandarte dorado liso detrás.* | Listo |

Las dos cartas especiales están en los componentes de las reglas. La maqueta las muestra solo con texto.

## Recursos

En `assets/recursos/`. PNG cuadrado con fondo transparente, 1024 × 1024 píxeles, con el objeto centrado y un margen de alrededor del 5 % por lado.

**Sirven:** `madera.png` y `cereal.png`.

**Texto base (también para las piezas en imagen):** *Un solo objeto 3D estilo juguete de vinilo, formas redondeadas, materiales mate, colores vivos, luz suave de estudio, visto de frente y un poco desde arriba, entero y centrado, sobre un fondo liso [FONDO], sin sombra en el piso. Sin texto, sin logos ni marcas de agua. Objeto:*

### Para rehacer (3)
| Archivo | Para qué | Qué tiene mal | Descripción | Fondo | Estado |
|---|---|---|---|---|---|
| `oveja.png` | Lana: mano, comercio, descarte, puertos y portada | Le falta la parte de abajo del cuerpo: las patas quedaron sueltas. Es chica para la portada | *una oveja regordeta y sonriente, lana blanca en bolitas, cara y orejas color crema, cachetes rosados, cuatro patas cortas bien unidas al cuerpo.* | verde `#00ff00` | Listo |
| `mineral.png` | Mineral: mano, comercio, descarte y puertos | Base mordida, con restos de sombra sueltos | *una pila de piedras grises facetadas de distintos tamaños, con brillos plateados y la base entera y pareja.* | verde `#00ff00` | Listo |
| `ladrillo.png` | Arcilla: mano, comercio, descarte, puertos y portada | El recorte está bien, pero es chico para la portada (156 × 156) | *dos ladrillos macizos de arcilla naranja, uno encima del otro y un poco girado, con un rectángulo hundido en cada cara y bordes gastados.* | celeste `#0ea5e9` | Listo |

## Piezas en imagen

En `assets/piezas/`. Para el menú Construir, el reglamento y el tutorial, y como referencia para armar las piezas 3D. PNG cuadrado con fondo transparente, 1024 × 1024 píxeles, con el mismo margen y el mismo **texto base** que los [recursos](#recursos).

**Sirven:** `poblado.png`, `camino.png` y `dados.png`. En los dados, las caras no respetan un dado real (el rojo repite el 3), algo a corregir en el dado 3D.

### Para rehacer (2)
| Archivo | Para qué | Qué tiene mal | Descripción | Fondo | Estado |
|---|---|---|---|---|---|
| `ladron.png` | Ladrón ([base §7](../docs/reglas/base.md#7-el-7-y-el-ladrón)) | Recorte roto en las botas y en la base | *un ladrón cabezón y simpático con capucha y capa gris oscuro, antifaz negro, una bolsita de arpillera en la mano, botas negras completas, parado sobre una base redonda gris.* | verde `#00ff00` | Listo |
| `ciudad.png` | Ciudad ([base §9](../docs/reglas/base.md#9-construcción-y-costos)) | Agujeros en ventanas y puerta, y mucho más detallada que el poblado | *una torre y una casa pegadas, que juntas representan una ciudad chica, con paredes crema lisas, techos rojos simples, pocas ventanas oscuras y una puerta de madera, con el mismo nivel de detalle que una casita de juguete.* | verde `#00ff00` | Listo |

## Avatares

En `assets/avatares/`. Perfil, lobby, podio y ranking ([RF-31](../docs/requisitos.md#cuentas-amigos-y-comunicación)). Hoy solo hay 4 dibujos dentro de la maqueta, que no están en esta carpeta.

**Formato:** PNG cuadrado, 512 × 512 píxeles como mínimo, **con fondo** (no se recorta). La app lo muestra en un círculo con el borde del color del jugador, así que la cara va grande y centrada, y nada importante queda en las esquinas.

**Texto base:** *Retrato de un personaje 3D estilo juguete de vinilo, cabezón y simpático, del pecho para arriba, mirando de frente, con la cara grande y centrada, luz suave de estudio, fondo liso azul grisáceo. Formato cuadrado, sin texto ni logos. Personaje:*

Son personajes inventados: no tienen que parecerse a nadie real.

### Faltan: para la compu (1)
| Archivo | Descripción | Estado |
|---|---|---|
| `avatar_compu.png` | *un robot gris simpático, con una pantalla redonda por cara, dos ojos luminosos y una antena con punta ámbar.* | Listo |

### Faltan: rivales de la compu (3)
Uno por cada rival, para que no compartan el robot. **La descripción la da el dueño del proyecto: preguntársela antes de generar, sin inventarla,** y escribirla en la fila. Llevan el mismo formato y texto base que los demás avatares, con `avatar_barba.png` como referencia.

| Archivo | Rival | Descripción | Estado |
|---|---|---|---|
| `avatar_yorch.png` | Yorch | *variante humorística del robot de `avatar_compu.png`: notablemente más alto y delgado, en tonalidad azul vivo con sutiles detalles luminosos celestes, cuello alargado y torso estilizado; la cabeza queda bien arriba en el encuadre (incluso saliendo la antena o la parte superior fuera del borde) para que se note su altura.* | Listo |
| `avatar_turco.png` | Turco | *variante humorística del robot de `avatar_compu.png`: con gorro fez rojo ladeado con borla negra y antena asomando por un costado, bigote grande y enrulado pegado debajo de la pantalla, ojos luminosos pícaros guiñando, chaleco rojo con bordes dorados y un vasito de té turco humeante a la altura del pecho.* | Listo |
| `avatar_gushtavo.png` | Gushtavo | *variante humorística del robot de `avatar_compu.png` con onda de programador: barba corta de 3 o 4 días, anteojos de marco oscuro, buzo con capucha y auriculares colgados al cuello, sosteniendo una notebook abierta con líneas de colores abstractas de código a la altura del pecho.* | Listo |

### Faltan: para elegir desde el principio (6)
| Archivo | Descripción | Estado |
|---|---|---|
| `avatar_barba.png` | *un hombre de pelo corto oscuro y barba corta, con un suéter liso.* | Listo |
| `avatar_gorra.png` | *un hombre con gorra y anteojos, con una chaqueta lisa.* | Listo |
| `avatar_ondas.png` | *una mujer de pelo castaño ondulado, con una sudadera con capucha.* | Listo |
| `avatar_canas.png` | *una mujer mayor de pelo corto canoso y anteojos redondos, con un suéter liso.* | Listo |
| `avatar_trenza.png` | *una campesina de época con una trenza larga y un pañuelo en la cabeza.* | Listo |
| `avatar_oveja.png` | *una oveja con auriculares grandes de jugador de videojuegos.* | Listo |

### Faltan: premios (7)
Siete de los 10 logros del [diseño §10](../docs/diseno.md#10-progreso-estadísticas-ranking-y-logros) dan un avatar (RF-39). Los otros tres dan [piezas especiales](#piezas-especiales-por-logros), que se arman por código.

| Archivo | Logro | Descripción | Estado |
|---|---|---|---|
| `avatar_colono.png` | Primera colonia | *un campesino de época con sombrero de paja, que levanta un banderín liso a la altura del pecho.* | Listo |
| `avatar_mapache.png` | Ladrón profesional | *un mapache con capucha oscura, que sostiene una bolsita de arpillera a la altura del pecho.* | Listo |
| `avatar_comandante.png` | Comandante | *un caballero con armadura plateada y casco abierto con penacho dorado, que deja ver la cara.* | Listo |
| `avatar_mercader.png` | Mercader nato | *un mercader con sombrero de ala ancha que sostiene una balanza dorada chica a la altura del pecho.* | Listo |
| `avatar_rey.png` | Rey de la banca | *un rey con corona y capa roja, que muestra una moneda dorada lisa a la altura del pecho.* | Listo |
| `avatar_buho.png` | Estratega oculto | *un búho marrón con un antifaz violeta y mirada pícara.* | Listo |
| `avatar_duelista.png` | Duelo en la isla | *una duelista con parche en el ojo y dos espadas de madera cruzadas detrás de la espalda.* | Listo |

## Icono de la app y de las notificaciones

En `assets/app/`. Cada fila trae el pedido completo, sin texto base. Ningún documento nombra el icono de la app, pero Android lo necesita para instalarla. El de las notificaciones sale de RF-33 y RF-34.

### Faltan (2)
| Archivo | Para qué | Formato | Descripción | Estado |
|---|---|---|---|---|
| `icono_app.png` | Icono en el celular | PNG cuadrado con fondo transparente, 1024 × 1024 píxeles. El dibujo entra en un círculo central de 610 píxeles de diámetro, porque cada celular lo recorta con otra forma. Detrás, la app pone un fondo celeste liso | *Icono de juego para celular, 3D estilo juguete de vinilo: la cabeza de una oveja blanca sonriente asomada detrás de un ladrillo naranja. Muy simple, se tiene que entender en chico. Sobre un fondo liso verde #00ff00, sin sombra en el piso, sin texto ni logos.* | Listo |
| `icono_notificacion.svg` | Avisos de "es tu turno", descarte e invitaciones | SVG con `viewBox="0 0 24 24"`, **relleno de un solo color, blanco**, sin grises ni degradados, sin imágenes adentro. Los ojos y el fondo son transparentes | *Silueta plana y muy simple de la cabeza de una oveja de frente, un solo color, formas gruesas, sin detalles finos.* | Listo |

## Efectos de sonido

En `assets/sonidos/`. [Diseño §8](../docs/diseno.md#8-estilo-visual-zoom-sonido-y-accesibilidad) y RNF-05: retro de los 90, **sin música**.

**Formato:** `.ogg` (Vorbis), mono, 44,1 kHz, todos con el mismo volumen y sin silencio al principio. Agregar al pedido la duración de la tabla. Si salen de un banco de sonidos, revisar que la licencia permita usarlos en una app.

**Texto base:** *Efecto de sonido corto estilo videojuego retro de los 90 (16 bits), limpio, sin música de fondo y sin voces:*

### Faltan: los que nombra el diseño (8)
| Archivo | Cuándo suena | Duración | Descripción | Estado |
|---|---|---|---|---|
| `dados.ogg` | Tirar los dados | 1 s | *dos dados que ruedan y golpean una mesa.* | Listo |
| `construir_madera.ogg` | Camino o poblado | 0,5 s | *dos martillazos sobre madera y un tono ascendente.* | Listo |
| `construir_piedra.ogg` | Ciudad | 0,8 s | *bloque de piedra que se apoya, con un destello agudo al final.* | Listo |
| `comercio.ogg` | Intercambio cerrado | 0,5 s | *dos monedas que chocan y un tono alegre.* | Listo |
| `robo.ogg` | Robo de una carta | 0,5 s | *un soplido rápido, como un tirón de tela, y un tono pícaro descendente.* | Listo |
| `siete.ogg` | Sale un 7 | 1 s | *alerta grave de tres notas descendentes.* | Listo |
| `victoria.ogg` | Fin de partida | 2 s | *fanfarria corta y brillante de triunfo.* | Listo |
| `click.ogg` | Botones del menú | 0,1 s | *clic suave y seco.* | Listo |

### Faltan: las demás acciones de las reglas (5)
| Archivo | Cuándo suena | Duración | Descripción | Estado |
|---|---|---|---|---|
| `cobrar_recursos.ogg` | Producción después de tirar | 0,5 s | *tres notas rápidas ascendentes, como juntar objetos.* | Listo |
| `carta_desarrollo.ogg` | Comprar o jugar una carta | 0,4 s | *carta que se da vuelta con un destello.* | Listo |
| `descarte.ogg` | Descartar por un 7 | 0,4 s | *varias cartas que caen sobre una mesa.* | Listo |
| `mover_ladron.ogg` | Mover el ladrón | 0,6 s | *pasos sigilosos y un golpe apagado.* | Listo |
| `terminar_turno.ogg` | Terminar el turno | 0,4 s | *campanita de dos notas.* | Listo |

## Iconos propios

En `assets/iconos/`. Los 3 sirven: `jugadores_2.svg`, `jugadores_3.svg` y `jugadores_4.svg`. Se usan en Crear partida.

## No hace falta generar

- **Iconos de botones y menús:** salen de una librería. Revisé que Lucide (1.95.0) tenga lo que muestra la maqueta: perfil, trofeo, libro, campana, engranaje, reloj, calendario, robot, dados, escudo, lupa, volumen, pausa, salir, martillo, intercambio, monedas, bandera, ojo, candado, medalla y compartir. También espadas y ruta, para los Caballeros y caminos de los rivales. Logros y fichas de comercio usan estos iconos, como en la maqueta.
- **Título del juego:** es texto con la tipografía retro.
- **Tipografías:** ya están elegidas ([diseño §8](../docs/diseno.md#8-estilo-visual-zoom-sonido-y-accesibilidad)): Pixelify Sans para los títulos y Nunito para el resto. Son gratuitas, están en Google Fonts y tienen ñ y tildes. Ya están en la app (`app/src/main/res/font/`).
- **Botón de Google:** se usa el logo oficial, con sus reglas de uso.
- **Emojis del chat:** son los del celular.
- **Expansiones y 5-6 jugadores:** quedan fuera de la v1.

## Se arma al programar

### Tablero y piezas 3D
Con formas simples y SceneView ([decisión 0002](../docs/decisiones/0002-motor-3d.md)). La maqueta es solo una idea de cómo se ve.

- **Color de jugador:** cada pieza es una sola, y la parte que cambia de color se pinta con la paleta estándar o la daltónica. Los neutrales de *Duelo en la isla* usan las mismas piezas. Los símbolos `● ▲ ■ ◆` van encima.
- **Terrenos:** los 6 miden lo mismo y tienen una punta hacia arriba. El centro queda libre para la ficha de número y el ladrón, y los bordes y las puntas para caminos y poblados.

| Pieza | Cómo es |
|---|---|
| Poblado | Casita con paredes crema, puerta de madera y techo a dos aguas del color del jugador |
| Ciudad | Casa con una torre pegada, más alta que el poblado, con los techos del color del jugador |
| Camino | Barra baja de bordes redondeados, toda del color del jugador |
| Ladrón | Encapuchado gris oscuro con antifaz y bolsita, sobre una base redonda |
| Dados | Uno rojo y uno amarillo, con esquinas redondeadas y las caras opuestas sumando 7 |
| Bosque | Pasto verde oscuro con pinos redondeados |
| Pastos | Pasto verde claro con dos ovejas chicas y una cerca |
| Campos | Hileras de trigo y un fardo |
| Colinas | Tierra naranja con lomas bajas y una pila de ladrillos |
| Montañas | Gris, con montañas facetadas de punta nevada |
| Desierto | Arena con dunas suaves, un cactus y una piedra |
| Puerto | Muelle corto de madera con un botecito y un cartel con 3:1, o 2:1 y el recurso |

### Piezas especiales por logros
Cambian el aspecto, pero el color del jugador se sigue viendo.

| Logro | Premio |
|---|---|
| Señor de los caminos | Caminos de piedra |
| Minimalista | Poblados rústicos de madera |
| Maratonista | Todas las piezas doradas |

### Lo demás
Mar, fichas de número con sus puntos, marcas de dónde construir, cartas del mazo de dados, tabla de costos, gráficos del final, fondos de pantalla y animaciones.
