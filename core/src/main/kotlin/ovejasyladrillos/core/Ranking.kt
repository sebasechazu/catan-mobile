package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** El puesto de cada uno al terminar. Dos con los mismos puntos comparten el más alto, pero primero está solo quien ganó. */
public fun places(points: List<Int>, winner: Int): List<Int> =
    points.indices.map { player -> if (player == winner) 1 else 2 + points.indices.count { it != winner && points[it] > points[player] } }

/**
 * Los puntos de ranking de cada lugar, o nada si la partida no suma: no terminó, o en [bots] hubo compu desde el
 * principio. A quien reemplazó la compu le toca 0, pero su lugar ocupa el puesto que consiguió.
 */
public fun GameState.rankingPoints(bots: Set<Int>): List<Int>? {
    val winner = winner
    if (winner == null || bots.isNotEmpty()) return null
    val table = RANKING_POINTS.getValue(playerCount)
    return places(players.indices.map(::totalPoints), winner).mapIndexed { player, place -> if (players[player].isReplaced) 0 else table[place - 1] }
}

/** Por cantidad de jugadores, lo que suma cada puesto. */
public val RANKING_POINTS: Map<Int, List<Int>> = mapOf(2 to listOf(3, 0), 3 to listOf(3, 1, 0), 4 to listOf(3, 2, 1, 0))

/** Lo que juntó una persona en las partidas que suman. [games] cuenta también las que abandonó. */
@Serializable
public data class Score(val points: Int = 0, val wins: Int = 0, val games: Int = 0, val avatar: String? = null)

@Serializable
public data class RankingEntry(val name: String, val place: Int, val score: Score, val isYou: Boolean = false)

/** Una persona y sus amigos, del primero al último. */
@Serializable
public data class Ranking(val entries: List<RankingEntry> = emptyList()) {
    public companion object {
        /** Ordena [scores], que va por nombre. Con los mismos puntos comparten el puesto. Quien no jugó ninguna no figura. */
        public fun of(scores: Map<String, Score>, you: String?): Ranking {
            val played = scores.filterValues { it.games > 0 }
            return Ranking(
                played.entries.sortedWith(compareByDescending<Map.Entry<String, Score>> { it.value.points }.thenByDescending { it.value.wins }.thenBy { it.key.lowercase() })
                    .map { (name, score) -> RankingEntry(name, 1 + played.values.count { it.points > score.points }, score, name == you) },
            )
        }
    }
}
