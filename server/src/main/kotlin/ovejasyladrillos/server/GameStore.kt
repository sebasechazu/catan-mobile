package ovejasyladrillos.server

import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.PlayerHistory

/** Lo que hay que guardar junto: la partida nueva y lo que recibe cada persona, por uid. */
data class GameChange(val game: OnlineGame, val updates: Map<String, PlayerUpdate>) {
    /** Cómo le fue a cada persona, si la partida terminó ahora. */
    val results: Map<String, FinishedGame>
        get() = buildMap { for ((uid, update) in updates) update.change?.end?.result?.let { put(uid, it) } }
}

/** Lo que decide una transacción: [result] para quien la pidió y [change] para guardar, si cambió algo. */
data class Decision<T>(val result: T, val change: GameChange? = null)

interface GameStore {
    /**
     * Lee la partida, llama a [decide] y guarda todo junto, o nada. Si otro la cambió en el medio, la vuelve a leer
     * y llama de nuevo a [decide], que por eso no puede tener efectos propios.
     */
    suspend fun <T> transact(gameId: String, decide: (OnlineGame?) -> Decision<T>): T

    /**
     * Las partidas que terminó [uid]. Cada una se anota junto con la jugada que la termina, así que no se puede perder ni
     * contar dos veces.
     */
    suspend fun history(uid: String): PlayerHistory

    /** Las partidas con un plazo vencido antes de [time]. Pueden no venir todas juntas. */
    suspend fun overdue(time: Long): List<String>
}
