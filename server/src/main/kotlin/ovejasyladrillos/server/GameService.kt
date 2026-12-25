package ovejasyladrillos.server

import java.security.SecureRandom
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.CommandResult
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEngine
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.NumberedEvent
import ovejasyladrillos.core.OnlineChange
import ovejasyladrillos.core.OnlineStep
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.RejectReason
import ovejasyladrillos.core.Rng
import ovejasyladrillos.core.after
import ovejasyladrillos.core.afterRolls
import ovejasyladrillos.core.refusal
import ovejasyladrillos.core.viewFor
import ovejasyladrillos.core.visibleTo

/** El azar de las partidas online: no se puede predecir. */
class SecureRng : Rng {
    private val random = SecureRandom()

    override fun nextInt(bound: Int): Int = random.nextInt(bound)
}

/** Las partidas online. Es el único lugar donde se aplican jugadas y se sortea. */
class GameService(
    private val store: GameStore,
    private val rng: Rng = SecureRng(),
    private val times: TurnTimes = TurnTimes(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val alarm: Alarm = Alarm { _, _ -> },
    private val pulses: PulseStore? = null,
) {
    private val log = LoggerFactory.getLogger(GameService::class.java)

    /** Empieza una partida entre las personas de [people], por uid, y los rivales de la compu de [bots]. */
    suspend fun create(gameId: String, config: GameConfig, people: Map<String, LobbySeat>, bots: List<LobbySeat>) =
        check(createOnce(gameId, config, people, bots)) { "La partida $gameId ya existe" }

    /** Lo mismo, pero si ya existe la deja como está y devuelve false. */
    suspend fun createOnce(gameId: String, config: GameConfig, people: Map<String, LobbySeat>, bots: List<LobbySeat>): Boolean {
        require(people.size >= 2) { "Una partida online necesita al menos 2 personas" }
        return change(gameId) { existing, moment ->
            if (existing != null) return@change Decision(false)
            val state = GameEngine.newGame(config, people.keys.toList() + bots.map { it.name }, rng)
            val botSeats = state.players.indices.filterTo(mutableSetOf()) { state.players[it].id !in people }
            Decision(true, Progress(OnlineGame(gameId, state, people + bots.associateBy { it.name }, botSeats), moment).apply { playBots() }.toChange())
        }
    }

    suspend fun find(gameId: String): OnlineGame? = store.transact(gameId) { Decision(it) }

    /** Si a [uid] ya no lo espera nadie: la partida terminó, se cerró o la compu juega en su lugar. */
    suspend fun canLeave(gameId: String, uid: String): Boolean =
        store.transact(gameId) { Decision(it != null && (it.state.winner != null || it.seatOf(uid) == null)) }

    /** [uid] deja la partida para siempre y la sigue la compu. */
    suspend fun abandon(gameId: String, uid: String): PlayResult = change(gameId) { game, moment ->
        val progress = game?.let { Progress(it, moment) } ?: return@change Decision(PlayResult.NotPlaying)
        progress.expire()
        val seat = game.seatOf(uid)?.takeIf { !progress.state.players[it].isReplaced && progress.state.winner == null }
            ?: return@change Decision(PlayResult.NotPlaying, progress.toChange().takeIf { progress.hasChanged })
        progress.abandon(seat)
        val version = progress.state.stateVersion
        progress.playBots()
        Decision(PlayResult.Accepted(version), progress.toChange())
    }

    /** [uid] eliminó su cuenta: en las partidas abiertas la sigue la compu, y en todas deja de figurar su nombre. */
    suspend fun forget(uid: String) {
        for (id in store.playedBy(uid)) {
            change(id) { game, moment ->
                if (game == null || uid in game.deleted) return@change Decision(Unit)
                val progress = Progress(game.without(uid), moment)
                progress.expire()
                game.seatOf(uid)?.takeIf { !progress.state.players[it].isReplaced && progress.state.winner == null }?.let {
                    progress.abandon(it)
                    progress.playBots()
                }
                Decision(Unit, progress.toChange())
            }
            store.deleteView(id, uid)
        }
    }

    /** Aplica una jugada de [uid]. Si [commandId] ya se había aceptado, contesta lo mismo y no hace nada. */
    suspend fun play(gameId: String, uid: String, commandId: String, command: GameCommand): PlayResult =
        try {
            decidePlay(gameId, uid, commandId, command)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            noteError(gameId, uid)
            throw e
        }

    /** Anota que el servidor no pudo con una jugada de [uid], para no castigarlo si se le vence el turno. */
    private suspend fun noteError(gameId: String, uid: String) {
        try {
            change(gameId) { game, moment ->
                val seat = game?.seatOf(uid) ?: return@change Decision(Unit)
                val clock = game.clock.copy(errors = game.clock.errors + (seat to moment.now))
                Decision(Unit, GameChange(game.copy(clock = clock), emptyMap()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Si no contesta la base, la caída se va a ver en la señal de vida.
            log.error("No se pudo anotar el error de $gameId", e)
        }
    }

    private suspend fun decidePlay(gameId: String, uid: String, commandId: String, command: GameCommand): PlayResult =
        change(gameId) { game, moment ->
            val seat = game?.seatOf(uid) ?: return@change Decision(PlayResult.NotPlaying)
            game.processed.find { it.uid == uid && it.commandId == commandId }
                ?.let { return@change Decision(PlayResult.Accepted(it.stateVersion)) }
            if (command.player != seat) return@change Decision(PlayResult.Rejected(RejectReason.NOT_YOUR_TURN))

            val progress = Progress(game, moment)
            // El despertador puede llegar un instante después que la jugada: primero vale lo que ya venció.
            val isLate = progress.expire()
            val problem = if (isLate) RejectReason.TIME_OVER else progress.apply(command)
            if (problem != null) return@change Decision(PlayResult.Rejected(problem), progress.toChange().takeIf { progress.hasChanged })
            val version = progress.state.stateVersion
            progress.playBots()
            val change = progress.toChange(ProcessedCommand(uid, commandId, version))
            Decision(PlayResult.Accepted(version), change)
        }

    /** Cierra lo que se haya vencido en la partida. Si no venció nada, no hace nada. */
    suspend fun expire(gameId: String) = change(gameId) { game, moment ->
        val progress = game?.let { Progress(it, moment) } ?: return@change Decision(Unit)
        progress.expire()
        Decision(Unit, progress.toChange().takeIf { progress.hasChanged })
    }

    /** Atiende las partidas a las que no les sonó el despertador. */
    suspend fun sweep() {
        for (id in store.overdue(clock() - LATE)) {
            try {
                expire(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.error("No se pudo cerrar lo vencido de $id", e)
            }
        }
    }

    /**
     * Una transacción que después pone el despertador, si cambió la hora en que tiene que sonar.
     * Las caídas del servidor se buscan solo si algo venció: es otra lectura, y casi nunca hace falta.
     */
    private suspend fun <T> change(gameId: String, decide: (OnlineGame?, Moment) -> Decision<T>): T {
        var outages: List<Outage>? = if (pulses == null) emptyList() else null
        while (true) {
            var next: Long? = null
            val done = store.transact(gameId) { game ->
                val now = clock()
                val known = outages
                val isDue = game?.clock?.nextAt?.let { it <= now } == true
                if (known == null && isDue) return@transact Decision(null)
                val decision = decide(game, Moment(now, known.orEmpty()))
                next = decision.change?.game?.clock?.nextAt?.takeIf { it != game?.clock?.nextAt }
                Decision(Done(decision.result), decision.change)
            }
            if (done != null) {
                next?.let { setAlarm(gameId, it) }
                return done.result
            }
            outages = pulses?.read()?.outagesAt(clock()).orEmpty()
        }
    }

    private class Done<T>(val result: T)

    /** Cuándo se decide algo y qué caídas del servidor se conocen, que solo se buscan si venció un plazo. */
    private class Moment(val now: Long, val outages: List<Outage>)

    private suspend fun setAlarm(gameId: String, at: Long) {
        try {
            alarm.set(gameId, at)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // La jugada ya está guardada: del plazo se ocupa el barrido.
            log.error("No se pudo poner el despertador de $gameId", e)
        }
    }

    /** Una partida que avanza una o más jugadas dentro de la misma transacción. */
    private inner class Progress(private val game: OnlineGame, private val moment: Moment) {
        private val now = moment.now
        var state: GameState = game.state
            private set
        private val happened = mutableListOf<Played>()
        private var clock = game.clock

        /** Cambia si en el medio reemplaza a alguien. */
        private val computers: Set<Int>
            get() = game.bots + state.replaced

        private val isClosed: Boolean
            get() = game.copy(state = state).isClosed

        private fun nextClock() = if (isClosed) GameClock() else clock.after(state, computers, times, now)

        fun abandon(seat: Int) {
            take(GameEngine.abandon(state, seat, rng))?.let { error("No se pudo abandonar: $it") }
        }

        val hasChanged: Boolean
            get() = happened.isNotEmpty() || clock != game.clock

        fun apply(command: GameCommand): RejectReason? = take(GameEngine.apply(state, command, rng))

        private fun take(result: CommandResult): RejectReason? =
            when (result) {
                is CommandResult.Rejected -> result.reason
                is CommandResult.Accepted -> {
                    happened += Played(state.activePlayer, result.events, result.state)
                    state = result.state
                    null
                }
            }

        /** Hace valer todo lo que ya venció. Devuelve si se le terminó el turno a alguien. */
        fun expire(): Boolean {
            var turnEnded = false
            while (true) {
                val due = clock.nextAt?.takeIf { it <= now } ?: return turnEnded
                val wait = clock.wait?.takeIf { it.endsAt <= now }
                when {
                    wait?.kind == WaitKind.BOT_ANSWER -> {
                        playBots(answering = wait.offerId)
                        clock = clock.copy(wait = null)
                    }
                    wait?.kind == WaitKind.BOT_OFFER -> {
                        val offer = state.tradeOffer!!
                        for (person in state.waitingFor.filter { it !in computers }) force(GameCommand.RejectTrade(person, offer.id, person))
                        playBots()
                    }
                    giveMoreTime(due, wait) -> Unit
                    else -> {
                        if (wait == null) turnEnded = true
                        take(GameEngine.expire(state, rng))?.let { error("No se pudo cerrar lo vencido: $it") }
                        playBots()
                    }
                }
                clock = nextClock()
            }
        }

        /** Si el servidor estuvo caído nadie tiene la culpa de lo que venció en [due]. Devuelve si por eso se le dio más tiempo. */
        private fun giveMoreTime(due: Long, wait: Wait?): Boolean {
            val start = if (wait != null) due - times.discard else clock.turnStartedAt ?: (due - times.turn)
            val outages = moment.outages.filter { it.from !in clock.compensated && it.within(start, due) > 0 }
            val late = if (wait != null) state.waitingFor.filter { it !in computers } else listOf(state.activePlayer)
            val failed = late.filter { seat -> seat !in clock.forgiven && clock.errors[seat]?.let { it >= due - ERROR_WINDOW } == true }
            // Tan tarde solo puede ser una caída, aunque no haya quedado anotada.
            if (now <= due + LATE && outages.isEmpty() && failed.isEmpty()) return false
            val left = maxOf(outages.sumOf { it.within(start, due) }, minOf(MIN_AFTER_OUTAGE, times.turn))
            clock = clock.copy(
                wait = wait?.copy(endsAt = now + times.discard),
                turnEndsAt = if (wait != null) clock.turnEndsAt else now + left,
                compensated = clock.compensated + outages.map { it.from },
                forgiven = clock.forgiven + failed,
            )
            return true
        }

        private fun force(command: GameCommand) {
            apply(command)?.let { error("Una jugada automática que no vale: $command, $it") }
        }

        /**
         * La compu juega hasta que haya que esperar a una persona. Si una oferta también es para personas, contestan
         * ellas primero, salvo que no tengan lo que se les pide: ahí se rechaza solo.
         * La oferta [answering] la compu la contesta sin esperarlas más.
         */
        fun playBots(answering: Int? = null) {
            while (!isClosed) {
                val waiting = state.waitingFor
                val refusal = waiting.filter { it !in computers }.firstNotNullOfOrNull { state.viewFor(it).refusal() }
                if (refusal != null) {
                    force(refusal)
                    continue
                }
                val offer = state.tradeOffer
                if (offer != null && offer.id != answering && waiting.any { it !in computers }) return
                val command = waiting.filter { it in computers }
                    .firstNotNullOfOrNull { Bot.nextCommand(state.viewFor(it)) } ?: return
                force(command)
            }
        }

        fun toChange(command: ProcessedCommand? = null): GameChange {
            val counts = game.eventCounts.toMutableList()
            val events = happened.flatMap { it.events }
            val after = game.copy(
                state = state,
                stats = game.stats.after(events),
                rolls = game.rolls.afterRolls(events),
                processed = (game.processed + listOfNotNull(command)).takeLast(MAX_PROCESSED),
                clock = nextClock(),
            )
            val updates = state.players.indices.filter { it !in game.bots && state.players[it].id !in game.deleted }.associate { seat ->
                val steps = happened.mapIndexedNotNull { i, played ->
                    val seen = played.events.visibleTo(seat.takeIf { !played.state.players[seat].isReplaced }, played.active).map { NumberedEvent(++counts[seat], it) }
                    // Lo que no puede saber no se manda, salvo la última, que dice cómo quedó todo.
                    if (seen.isEmpty() && i < happened.lastIndex) null
                    else OnlineStep(played.active, seen, played.state.namedViewFor(seat, game.seats))
                }
                val table = after.tableFor(seat)
                state.players[seat].id to PlayerUpdate(table, OnlineChange(steps, table.end, table.clock).takeIf { happened.isNotEmpty() })
            }
            return GameChange(after.copy(eventCounts = counts), updates)
        }
    }

    private class Played(val active: Int, val events: List<GameEvent>, val state: GameState)

    private companion object {
        /** Cuántas jugadas se recuerdan para reconocer un reenvío. */
        const val MAX_PROCESSED = 100

        /** Con esta demora en atender un plazo, en milisegundos, se considera que el servidor estuvo caído. */
        const val LATE = 60_000L

        /** Cuánto antes del vencimiento cuenta que el servidor no haya podido con una jugada. */
        const val ERROR_WINDOW = 2 * 60_000L

        /** Lo mínimo que recibe para jugar aquel cuyo turno venció durante una caída. */
        const val MIN_AFTER_OUTAGE = 2 * 60_000L
    }
}
