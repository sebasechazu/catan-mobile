package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** Los que más hicieron algo, con cuánto. Son varios si empataron. */
@Serializable
public data class Leaders(val players: List<Int>, val count: Int)

/** Los datos curiosos de una partida, para mostrar al terminar. */
@Serializable
public data class GameFacts(
    /** Cuántas veces salió cada suma, de 2 a 12. */
    val rolls: Map<Int, Int>,
    /** Todo lo que cobraron los jugadores de los terrenos. */
    val produced: ResourceCounts,
    /** Falta si nadie robó. */
    val thieves: Leaders?,
    /** Quién terminó con el camino más largo, tenga o no la carta. */
    val roads: Leaders?,
) {
    public companion object {
        public fun of(state: GameState, rolls: Map<Int, Int>, stats: List<PlayerStats>): GameFacts = GameFacts(
            rolls = (2..12).associateWith { rolls[it] ?: 0 },
            produced = stats.fold(ResourceCounts.NONE) { sum, it -> sum + it.produced },
            thieves = leaders(stats.map { it.stolen }),
            roads = leaders(state.players.indices.map(state::longestRoad)),
        )

        private fun leaders(counts: List<Int>): Leaders? {
            val most = counts.max()
            return if (most == 0) null else Leaders(counts.indices.filter { counts[it] == most }, most)
        }
    }
}

/** Suma las tiradas de una jugada a las veces que salió cada número. */
public fun Map<Int, Int>.afterRolls(events: List<GameEvent>): Map<Int, Int> =
    events.filterIsInstance<GameEvent.DiceRolled>().fold(this) { counts, it -> counts + (it.roll.sum to (counts[it.roll.sum] ?: 0) + 1) }
