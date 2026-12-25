package ovejasyladrillos.server

/** Lo que hay que guardar junto: la partida nueva y lo que recibe cada persona, por uid. */
data class GameChange(val game: OnlineGame, val updates: Map<String, PlayerUpdate>)

/** Lo que decide una transacción: [result] para quien la pidió y [change] para guardar, si cambió algo. */
data class Decision<T>(val result: T, val change: GameChange? = null)

interface GameStore {
    /**
     * Lee la partida, llama a [decide] y guarda todo junto, o nada. Si otro la cambió en el medio, la vuelve a leer
     * y llama de nuevo a [decide], que por eso no puede tener efectos propios.
     */
    suspend fun <T> transact(gameId: String, decide: (OnlineGame?) -> Decision<T>): T

    /** Las partidas con un plazo vencido antes de [time]. Pueden no venir todas juntas. */
    suspend fun overdue(time: Long): List<String>
}
