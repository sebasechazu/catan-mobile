package ovejasyladrillos.server

import java.security.SecureRandom

private val random = SecureRandom()

/** Para lo que va en un link. Sin letras que se confundan entre sí. */
internal fun secretId(): String = List(ID_LENGTH) { ID_LETTERS[random.nextInt(ID_LETTERS.length)] }.joinToString("")

private const val ID_LENGTH = 16
private const val ID_LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
