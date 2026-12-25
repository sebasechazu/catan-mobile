package ovejasyladrillos.server

import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.HomeTurn
import ovejasyladrillos.core.PausedGame
import ovejasyladrillos.core.Score

/**
 * Lo que hay que guardar junto: la partida nueva y lo que recibe cada persona, por uid. En [paused], a quiénes les cambia
 * en el inicio que esté en pausa; null la saca. En [turns], a quiénes les cambia ahí cómo está una partida por turnos.
 */
data class GameChange(val game: OnlineGame, val updates: Map<String, PlayerUpdate>, val paused: Map<String, PausedGame?> = emptyMap(), val turns: Map<String, HomeTurn> = emptyMap()) {
    /**
     * Cómo le fue a cada persona, si la partida terminó ahora. Se anota junto con la jugada que la termina, así que no se
     * puede perder ni contar dos veces.
     */
    val results: Map<String, FinishedGame>
        get() = buildMap { for ((uid, update) in updates) update.change?.end?.result?.let { put(uid, it) } }

    /** Lo que suma cada persona al ranking, también en el momento en que termina. */
    val scores: Map<String, Score>
        get() = if (updates.values.any { it.change?.end != null }) game.scores else emptyMap()
}

/** Lo que decide una transacción: [result] para quien la pidió y [change] para guardar, si cambió algo. */
data class Decision<T>(val result: T, val change: GameChange? = null)

interface GameStore {
    /**
     * Lee la partida, llama a [decide] y guarda todo junto, o nada. Si otro la cambió en el medio, la vuelve a leer
     * y llama de nuevo a [decide], que por eso no puede tener efectos propios.
     */
    suspend fun <T> transact(gameId: String, decide: (OnlineGame?) -> Decision<T>): T

    /** Todas las partidas en las que juega o jugó [uid]. */
    suspend fun playedBy(uid: String): List<String>

    /** Borra lo que veía [uid] de una partida. */
    suspend fun deleteView(gameId: String, uid: String)

    /** Las partidas con un plazo vencido antes de [time]. Pueden no venir todas juntas. */
    suspend fun overdue(time: Long): List<String>
}
