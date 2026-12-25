package ovejasyladrillos.core

/** El nivel de un jugador: le faltan [needed] - [xp] puntos de experiencia para el próximo. */
public data class Level(val number: Int, val xp: Int, val needed: Int) {
    public companion object {
        private const val STEP = 100

        /** Subir del nivel 1 cuesta 100, del 2 cuesta 200, y así. */
        public fun of(totalXp: Int): Level {
            var number = 1
            var rest = totalXp
            while (rest >= STEP * number) rest -= STEP * number++
            return Level(number, rest, STEP * number)
        }
    }
}

private const val XP_FINISHED = 50
private const val XP_WON = 50
private const val XP_ONLINE = 25

/** La experiencia que da una partida: por terminarla, por ganarla y por jugarla online. */
public val FinishedGame.xp: Int
    get() = XP_FINISHED + (if (won) XP_WON else 0) + if (online) XP_ONLINE else 0

/** Toda la experiencia ganada. */
public val PlayerHistory.xp: Int
    get() = games.sumOf { it.xp }

public val PlayerHistory.level: Level
    get() = Level.of(xp)

/** Los logros. [goal] es cuánto hay que juntar. */
public enum class Achievement(public val goal: Int, private val count: (PlayerHistory) -> Int) {
    /** Ganar la primera partida. */
    FIRST_COLONY(1, { it.wins }),

    /** Ganar sin construir ninguna ciudad. */
    MINIMALIST(1, { history -> history.games.count { it.won && it.stats.cities == 0 } }),

    /** Robar cartas con el ladrón, entre todas las partidas. */
    THIEF(10, { it.totals.stolen }),

    /** Conseguir la Gran Ruta Comercial. */
    ROAD_LORD(3, { it.totals.longestRoads }),

    /** Conseguir el Gran Ejército. */
    COMMANDER(3, { it.totals.largestArmies }),

    /** Intercambios con otros jugadores, entre todas las partidas. */
    TRADER(10, { it.totals.trades }),

    /** Intercambios con la banca en una sola partida. */
    BANK_KING(5, { history -> history.games.maxOfOrNull { it.stats.bankTrades } ?: 0 }),

    /** Ganar con 2 o más cartas de Punto de Victoria. */
    HIDDEN_STRATEGIST(1, { history -> history.games.count { it.won && it.victoryCards >= 2 } }),

    /** Ganar una partida de a dos. */
    DUELIST(1, { history -> history.games.count { it.won && it.playerCount == 2 } }),

    /** Terminar partidas. */
    MARATHON(10, { it.games.size }),
    ;

    /** Cuánto lleva juntado, hasta [goal]. */
    public fun progress(history: PlayerHistory): Int = count(history).coerceAtMost(goal)
}

/** Los que ya consiguió. El historial solo crece, así que ninguno se pierde. */
public val PlayerHistory.achievements: Set<Achievement>
    get() = Achievement.entries.filterTo(LinkedHashSet()) { it.progress(this) == it.goal }
