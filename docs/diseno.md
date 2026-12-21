# Documento de diseño del juego

Plantilla para ir completando. Lo marcado como **Decidido** lo definió Sebas; lo marcado como **Pendiente** está por decidir.

Última actualización: 2026-12-21

---

## 1. Visión
**Decidido:** un juego de Catán para Android, con el juego base y todas las expansiones oficiales, para jugar contra la computadora y contra amigos.

Pendiente: frase corta que resuma la experiencia que buscamos.

## 2. Plataforma y tecnología
- **Decidido:** Android, en Kotlin.
- Pendiente: versión mínima de Android, tablets, orientación de pantalla.

## 3. Público
Pendiente: a quién está dirigido (jugadores que ya conocen Catán, nuevos, ambos).

## 4. Modos de juego
- **Decidido:** contra la computadora.
- **Decidido:** contra amigos.
- **Decidido:** partidas por turnos asincrónicos (cada uno juega cuando puede) o en vivo online.
- Pendiente: ¿varios jugadores en el mismo teléfono (pasar el teléfono)?
- Pendiente: plazos por turno en asincrónico y qué pasa si vencen.
- Pendiente: qué pasa si alguien abandona o se desconecta.

Reglas que complican cada modo: ver [reglas/modos-de-juego.md](reglas/modos-de-juego.md).

## 5. Crear una partida
- **Decidido:** al crear la partida se elige cuántos juegan (2 a 6) y la app muestra solo las versiones que sirven para esa cantidad. Tabla en [README.md](README.md#cantidad-de-jugadores-por-versión).
- Pendiente: tablero fijo, variable o ambos.
- Pendiente: qué variantes opcionales se ofrecen (comerciar y construir combinados, ladrón amigable, cartas de eventos, etc.).
- Pendiente: puntos para ganar configurables o fijos.

## 6. Contenido
- **Decidido:** juego base y todas las expansiones: Navegantes, Ciudades y Caballeros, Mercaderes y Bárbaros, Exploradores y Piratas, y sus ampliaciones 5-6.
- Pendiente: en qué orden se implementan.
- Pendiente: combinaciones entre expansiones.

## 7. Inteligencia artificial
- Pendiente: niveles de dificultad.
- Pendiente: si la IA puede comerciar con humanos.

## 8. Pantallas y flujo
Pendiente:
- Inicio
- Crear partida
- Lobby / invitar amigos
- Tablero y turno
- Comercio
- Fin de partida
- Configuración
- Tutorial / reglas dentro de la app

## 9. Estilo visual y sonido
Pendiente: estilo gráfico, paleta, tipografía, animaciones, música y sonidos.

Nota: el nombre, logo y arte de CATAN tienen dueño. El arte y la identidad visual tienen que ser propios.

## 10. Online y cuentas
Pendiente: cuentas de usuario, cómo se invita a amigos, emparejamiento con desconocidos, chat, notificaciones de "es tu turno".

## 11. Negocio
- **Decidido:** por ahora la app es gratis.
- Pendiente: publicación en Google Play y temas de licencia/marca.

## 12. Arquitectura
Pendiente. Ver [arquitectura.md](arquitectura.md).

## 13. Preguntas abiertas
- (agregar acá)
