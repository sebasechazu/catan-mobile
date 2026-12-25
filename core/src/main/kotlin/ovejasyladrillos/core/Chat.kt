package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** Lo que se puede decir en una partida online. La app lo controla mientras se escribe y el servidor al recibirlo. */
public object Chat {
    public const val MAX_LENGTH: Int = 120

    /** Cuántos mensajes se guardan por partida: los últimos. */
    public const val MAX_KEPT: Int = 50

    /** Cuántos puede mandar una persona en [WINDOW] milisegundos. */
    public const val MAX_IN_WINDOW: Int = 5
    public const val WINDOW: Long = 10_000

    /** Las que se mandan con un toque. */
    public val PHRASES: List<String> = listOf(
        "¡Buena jugada!", "¿Quién cambia?", "Dale, te toca.", "¡Qué suerte!",
        "¡A mí no me robes!", "Ya vuelvo.", "¡Otra vez el siete!", "¡Buena partida!",
    )

    private val BLANKS = Regex("""[\s\p{Cc}]+""")

    /** [text] en un solo renglón y sin espacios de más, o nada si está vacío o es muy largo. */
    public fun clean(text: String): String? = text.replace(BLANKS, " ").trim().takeIf { it.length in 1..MAX_LENGTH }
}

/** Un mensaje de quien está en [seat]. [id] lo inventa su app y lo repite si lo reenvía. [at] es la hora del servidor. */
@Serializable
public data class ChatMessage(val id: String, val seat: Int, val text: String, val at: Long)

/** Los últimos mensajes de una partida, del más viejo al más nuevo. */
@Serializable
public data class ChatLog(val messages: List<ChatMessage> = emptyList())

@Serializable
public data class ChatRequest(val id: String, val text: String)
