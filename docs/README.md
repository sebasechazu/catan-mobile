# Documentación

Índice de todo lo que hay en `docs/`.

| Documento | Para qué sirve |
|---|---|
| [diseno.md](diseno.md) | Documento de diseño del juego: lo decidido y lo pendiente |
| [requisitos.md](requisitos.md) | Qué tiene que hacer la app (requisitos funcionales y no funcionales) |
| [arquitectura.md](arquitectura.md) | Cómo se va a construir (todavía sin decidir) |
| [decisiones/](decisiones/) | Registro de decisiones importantes (una por archivo) |
| [reglas/](reglas/) | Reglas del juego, como especificación para programar |

## Reglas
| Archivo | Contenido |
|---|---|
| [reglas/base.md](reglas/base.md) | Juego base, 3-4 jugadores |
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
