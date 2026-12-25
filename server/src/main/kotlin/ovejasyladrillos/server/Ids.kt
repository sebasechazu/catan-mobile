package ovejasyladrillos.server

import java.security.MessageDigest
import java.security.SecureRandom

private val random = SecureRandom()

/** Para lo que va en un link. Sin letras que se confundan entre sí. */
internal fun secretId(): String = List(ID_LENGTH) { ID_LETTERS[random.nextInt(ID_LETTERS.length)] }.joinToString("")

/**
 * La sala de la revancha de [gameId]. Sale siempre la misma, así si dos la piden a la vez se encuentran.
 * Tampoco se puede adivinar sin saber [gameId].
 */
internal fun rematchId(gameId: String): String =
    MessageDigest.getInstance("SHA-256").digest("revancha/$gameId".toByteArray())
        .take(ID_LENGTH).joinToString("") { ID_LETTERS[(it.toInt() and 0xFF) % ID_LETTERS.length].toString() }

private const val ID_LENGTH = 16
private const val ID_LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
