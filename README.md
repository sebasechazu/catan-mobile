# Ovejas y Ladrillos

Juego de colonizar una isla, comerciar y construir, basado en las reglas de Catán, para Android.

**[Ver la maqueta online](https://sebasechazu.github.io/ovejas-y-ladrillos/maqueta-ovejas-y-ladrillos.html)**

## Estado
En desarrollo. Ya se puede jugar una partida entera de 3 o 4 jugadores contra la compu, sin internet: el motor de reglas y la compu están en `catan-core`, y las pantallas, en `app`. Faltan el modo de a dos, las reglas caseras, las cuentas y lo online. Las pruebas se corren con `./gradlew :catan-core:test` (hace falta Java 17 o más nuevo).

## Primera versión
- **Contenido:** solo el juego base, de 2 a 4 jugadores (de a 2 con la variante oficial "Catán para dos"). Las expansiones y el juego para 5 y 6 vienen después.
- **Modos:** contra la compu (también sin internet), contra amigos o mezclados; partidas en vivo o por turnos.
- **Plataforma:** Android, celular en horizontal, en Kotlin nativo (Jetpack Compose + SceneView/Filament para 3D). Backend online: Firebase Blaze + Cloud Run en Kotlin.
- **Estilo:** 3D tipo juguete, colorido, con guiños retro a los juegos de los 90.
- **Idioma:** solo español.
- **Distribución:** gratis, para jugar entre amigos. Se instala con un APK desde los [releases de GitHub](https://github.com/sebasechazu/ovejas-y-ladrillos/releases); no se publica en tiendas.

## Documentación
| Documento | Qué tiene |
|---|---|
| [Diseño](docs/diseno.md) | Especificación funcional del juego (v1 cerrada) |
| [Requisitos](docs/requisitos.md) | Lista verificable de requisitos por versión (v1 / más adelante) |
| [Arquitectura](docs/arquitectura.md) | Stack, módulos, modelo de datos y flujo cliente-servidor |
| [Pantallas](docs/pantallas.md) | Flujo de las 8 pantallas de la v1, con una [maqueta interactiva online](https://sebasechazu.github.io/ovejas-y-ladrillos/maqueta-ovejas-y-ladrillos.html) ([archivo](docs/maqueta-ovejas-y-ladrillos.html)) |
| [Plan de tests](docs/plan-de-tests.md) | Qué hay que probar, por partes |
| [Etapas](docs/etapas.md) | En qué orden se construye la v1 y qué se puede jugar en cada etapa |
| [Ideas para la interfaz](docs/ideas-interfaz.md) | Mejoras visuales para conversar, todavía sin decidir |
| [Decisiones](docs/decisiones/) | Registro de decisiones de arquitectura (ADRs) |
| [Reglas](docs/reglas/) | Reglas del juego base, expansiones y ampliaciones 5-6 |
| [Assets](assets/README.md) | Imágenes e iconos propios, y los que faltan |
| [Índice de docs](docs/README.md) | Índice, alcance v1 y tabla de jugadores por versión |

## Aviso
CATAN es una marca de CATAN GmbH. Este es un proyecto personal, sin relación con sus dueños. Las reglas de `docs/reglas/` son resúmenes propios; los reglamentos oficiales están en https://www.catan.com/understand-catan/game-rules

## Licencia
Todos los derechos reservados. Se puede ver el proyecto, pero no usarlo, copiarlo, modificarlo ni distribuirlo sin permiso escrito del autor. Ver [LICENSE](LICENSE).
