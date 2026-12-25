package ovejasyladrillos.server

import kotlinx.serialization.Serializable
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.GameBreak
import ovejasyladrillos.core.TableClock

/** Cuánto se espera cada cosa, en milisegundos. Si no se dice otra cosa, en una partida en vivo. */
data class TurnTimes(
    val turn: Long = 5 * 60_000,
    val discard: Long = 60_000,
    /** Lo que espera la compu a que le contesten una oferta. */
    val botOffer: Long = 30_000,
    /** Lo que tarda la compu en contestar una oferta que también es para personas, para no ganarles siempre de mano. */
    val botAnswer: Long = 10_000,
    /** Lo que dura la votación de una pausa. */
    val vote: Long = 60_000,
    /** Lo que puede estar en pausa antes de cerrarse sola. */
    val rest: Long = GameBreak.LIFE,
    /** Lo mínimo que le queda al turno después de una pausa, o si venció durante una caída. */
    val minimum: Long = 2 * 60_000,
    /** Lo mínimo que le queda al turno después de los descartes. */
    val afterDiscard: Long = 0,
    /** Lo que se da para descartar si el plazo venció durante una caída. */
    val discardAgain: Long = discard,
) {
    companion object {
        private const val HOUR = 60 * 60_000L

        /** Las de una partida por turnos. La compu contesta en el momento y no les ofrece nada a las personas. */
        val BY_TURNS = TurnTimes(turn = 24 * HOUR, discard = 12 * HOUR, minimum = 4 * HOUR, afterDiscard = 4 * HOUR, discardAgain = 4 * HOUR)
    }
}

enum class WaitKind { DISCARD, BOT_OFFER, BOT_ANSWER }

/** Algo que hay que contestar en medio de un turno. */
@Serializable
data class Wait(val kind: WaitKind, val offerId: Int?, val endsAt: Long)

/** La partida está frenada desde [at] por una votación o una pausa, que vence en [until]. */
@Serializable
data class Freeze(val at: Long, val until: Long)

/** Los plazos de una partida. Van guardados con ella, así vencen aunque nadie tenga la app abierta. */
@Serializable
data class GameClock(
    /** De qué turno es. La colocación inicial tiene uno por poblado. */
    val turn: Int? = null,
    /** Falta si juega la compu o si está frenado. */
    val turnEndsAt: Long? = null,
    /** Lo que quedaba al frenarlo. */
    val turnLeft: Long? = null,
    val wait: Wait? = null,
    /** Cuándo empezó el turno. */
    val turnStartedAt: Long? = null,
    /** Las caídas que ya se compensaron en este turno, por su [Outage.from]. */
    val compensated: Set<Long> = emptySet(),
    /** La última vez en este turno que el servidor no pudo con una jugada, por jugador. */
    val errors: Map<Int, Long> = emptyMap(),
    /** A quiénes ya se les dio más tiempo por eso. Una vez por turno: si no, un error que se repite trabaría la partida. */
    val forgiven: Set<Int> = emptySet(),
    /** Con esto los demás plazos no corren: siguen siendo los de cuando se frenó. */
    val freeze: Freeze? = null,
) {
    /** Cuándo hay que volver a mirar la partida. */
    val nextAt: Long?
        get() = if (freeze != null) freeze.until else listOfNotNull(turnEndsAt, wait?.endsAt).minOrNull()

    /** Los plazos que corresponden ahora que la partida quedó en [state]. Lo que ya venía corriendo sigue igual. */
    fun after(state: GameState, bots: Set<Int>, times: TurnTimes, now: Long): GameClock {
        if (state.winner != null) return GameClock()
        if (freeze != null) return copy(freeze = null).after(state, bots, times, freeze.at).copy(freeze = freeze)
        val current = state.turnKey
        val old = if (turn == current) this else GameClock(turnStartedAt = now)
        val kind = state.waitKind(bots)
        val left = when {
            // Vencido y a la espera de los descartes: ya no lo retoma.
            state.activePlayer in bots || state.turnExpired -> null
            turn != current -> times.turn
            turnLeft != null -> if (kind == WaitKind.DISCARD) turnLeft else maxOf(turnLeft, times.afterDiscard)
            else -> turnEndsAt?.minus(now)
        }
        val offerId = state.tradeOffer?.id
        val same = wait?.takeIf { turn == current && it.kind == kind && it.offerId == offerId }
        val isFrozen = kind == WaitKind.DISCARD
        return GameClock(
            turn = current,
            turnEndsAt = left?.plus(now)?.takeIf { !isFrozen },
            turnLeft = left?.takeIf { isFrozen },
            wait = same ?: kind?.let { Wait(it, offerId, now + times.of(it)) },
            turnStartedAt = old.turnStartedAt,
            compensated = old.compensated,
            errors = old.errors,
            forgiven = old.forgiven,
        )
    }

    /** Vuelven a correr los plazos, con lo que les quedaba. Al turno le quedan al menos [minimum]. */
    fun thaw(now: Long, minimum: Long = 0): GameClock {
        val stopped = now - (freeze ?: return this).at
        return copy(
            turnEndsAt = turnEndsAt?.let { maxOf(it + stopped, now + minimum) },
            wait = wait?.let { it.copy(endsAt = it.endsAt + stopped) },
            turnStartedAt = turnStartedAt?.plus(stopped),
            freeze = null,
        )
    }

    fun seenBy(seat: Int, state: GameState): TableClock {
        if (freeze != null) return TableClock(turnLeft = turnEndsAt?.minus(freeze.at))
        val mustAnswer = seat in state.waitingFor && wait != null && wait.kind != WaitKind.BOT_ANSWER
        return TableClock(turnEndsAt, turnLeft, wait?.endsAt?.takeIf { mustAnswer })
    }
}

fun TurnTimes.of(kind: WaitKind): Long = when (kind) {
    WaitKind.DISCARD -> discard
    WaitKind.BOT_OFFER -> botOffer
    WaitKind.BOT_ANSWER -> botAnswer
}

private val GameState.turnKey: Int
    get() = when (val phase = phase) {
        is Phase.SetupSettlement -> -1 - phase.step
        is Phase.SetupRoad -> -1 - phase.step
        else -> turnId
    }

private fun GameState.waitKind(bots: Set<Int>): WaitKind? = when {
    phase is Phase.Discard -> WaitKind.DISCARD
    tradeOffer == null -> null
    activePlayer in bots -> WaitKind.BOT_OFFER
    waitingFor.any { it in bots } -> WaitKind.BOT_ANSWER
    else -> null
}
