package ovejasyladrillos.core

/** Fuente de azar del motor. El motor no usa ninguna otra. */
public interface Rng {
    /** Entero entre 0 y [bound] - 1. */
    public fun nextInt(bound: Int): Int
}

/**
 * Azar repetible (SplitMix64): la misma semilla da siempre la misma partida, y guardando [state]
 * se puede seguir después. Es predecible, así que sirve para el celular y las pruebas;
 * el servidor necesita uno seguro.
 */
public class SeededRng(seed: Long) : Rng {
    public var state: Long = seed
        private set

    override fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound tiene que ser mayor que 0" }
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        z = z xor (z ushr 31)
        return (((z ushr 32) * bound) ushr 32).toInt()
    }
}

internal fun <T> Rng.shuffled(items: List<T>): List<T> {
    val result = items.toMutableList()
    for (i in result.lastIndex downTo 1) {
        val j = nextInt(i + 1)
        result[i] = result[j].also { result[j] = result[i] }
    }
    return result
}
