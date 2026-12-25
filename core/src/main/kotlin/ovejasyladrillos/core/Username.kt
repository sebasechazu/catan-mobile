package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** El nombre con el que te encuentran tus amigos. La app lo controla mientras se escribe y el servidor al guardarlo. */
public object Username {
    public const val MAX_LENGTH: Int = 15

    /** Cómo figura en sus partidas quien eliminó la cuenta. Tiene un espacio, así que nadie lo puede elegir. */
    public const val DELETED: String = "Jugador eliminado"
    private val VALID = Regex("[A-Za-z0-9_]{3,$MAX_LENGTH}")

    public fun isValid(name: String): Boolean = VALID.matches(name)

    /** Dos nombres con la misma clave son el mismo: no se distinguen mayúsculas. */
    public fun key(name: String): String = name.lowercase()
}

/** La cuenta de quien pregunta. Sin [username] todavía no lo eligió. */
@Serializable
public data class Account(val username: String? = null)
