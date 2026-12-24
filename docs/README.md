# Documentación

Índice de todo lo que hay en `docs/`.

| Documento | Para qué sirve |
|---|---|
| [diseno.md](diseno.md) | Especificación de diseño del juego (v1 cerrada) |
| [requisitos.md](requisitos.md) | Requisitos funcionales y no funcionales por versión |
| [arquitectura.md](arquitectura.md) | Arquitectura decidida, componentes y modelo de datos |
| [pantallas.md](pantallas.md) | Flujo detallado de las 8 pantallas v1 (celular horizontal) |
| [maqueta-ovejas-y-ladrillos.html](maqueta-ovejas-y-ladrillos.html) | Maqueta interactiva de referencia de las 8 pantallas |
| [plan-de-tests.md](plan-de-tests.md) | Qué hay que probar: reglas, compu contra compu, online y a mano |
| [etapas.md](etapas.md) | Las 7 etapas de la v1 (de la 0 a la 5, con la 1.5 para la interfaz de la partida), con sus requisitos, pantallas y pruebas |
| [decisiones/](decisiones/) | Registro de decisiones aceptadas (ADRs 0001–0003) |
| [reglas/](reglas/) | Reglas del juego, como especificación para programar |

> **Alcance v1:** para desarrollar la primera versión solo hacen falta [base.md](reglas/base.md), [beginner_board.json](reglas/beginner_board.json), las secciones 1 (*Catán para dos*) y 4 (*Ladrón amigable*) de [mercaderes-y-barbaros.md](reglas/mercaderes-y-barbaros.md) y [modos-de-juego.md](reglas/modos-de-juego.md). Las demás expansiones y las ampliaciones 5-6 son para versiones posteriores.

## Reglas
| Archivo | Contenido |
|---|---|
| [reglas/base.md](reglas/base.md) | Juego base, 3-4 jugadores |
| [reglas/beginner_board.json](reglas/beginner_board.json) | Mapa fijo para principiantes (coordenadas axiales `(q, r)`) |
| [reglas/ampliacion-5-6.md](reglas/ampliacion-5-6.md) | Ampliaciones para 5-6 jugadores (base y expansiones) |
| [reglas/navegantes.md](reglas/navegantes.md) | Navegantes de Catán |
| [reglas/ciudades-y-caballeros.md](reglas/ciudades-y-caballeros.md) | Ciudades y Caballeros |
| [reglas/mercaderes-y-barbaros.md](reglas/mercaderes-y-barbaros.md) | Mercaderes y Bárbaros (incluye Catán para dos) |
| [reglas/exploradores-y-piratas.md](reglas/exploradores-y-piratas.md) | Exploradores y Piratas |
| [reglas/modos-de-juego.md](reglas/modos-de-juego.md) | Qué reglas pesan al jugar online, por turnos o contra la compu |

Los reglamentos oficiales no se suben al repo (tienen derechos de autor). Cada archivo tiene el link a su reglamento en catan.com.

## Cantidad de jugadores por versión
Para que la app, al elegir cuántos juegan, ofrezca solo las versiones posibles.

| Versión | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|
| Base | Sí, con "Catán para dos" (de Mercaderes y Bárbaros) | Sí | Sí | Con ampliación 5-6 | Con ampliación 5-6 |
| Navegantes | Sin confirmar | Sí | Sí | Con ampliación 5-6 | Con ampliación 5-6 |
| Ciudades y Caballeros | Sí, variante oficial en PDF aparte | Sí | Sí | Con ampliación 5-6 | Con ampliación 5-6 |
| Mercaderes y Bárbaros | Sí ("Catán para dos") | Sí | Sí | Con ampliación 5-6 | Con ampliación 5-6 |
| Exploradores y Piratas | Sí, variante en el reglamento | Sí | Sí | Con ampliación 5-6 | Con ampliación 5-6 |

"Sin confirmar" significa que no encontré una variante oficial de 2 jugadores para esa expansión; hay que revisarlo antes de ofrecerla.

Las expansiones se pueden combinar entre sí (por ejemplo Navegantes con Ciudades y Caballeros). catan.com publica las reglas de cada combinación; no están resumidas acá.
