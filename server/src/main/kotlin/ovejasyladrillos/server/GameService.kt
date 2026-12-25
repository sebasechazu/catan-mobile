package ovejasyladrillos.server

import java.security.SecureRandom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.CommandResult
import ovejasyladrillos.core.GameBreak
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEngine
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.Notice
import ovejasyladrillos.core.NumberedEvent
import ovejasyladrillos.core.OnlineChange
import ovejasyladrillos.core.OnlineStep
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PauseResult
import ovejasyladrillos.core.PauseVote
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.Presence
import ovejasyladrillos.core.RejectReason
import ovejasyladrillos.core.Rng
import ovejasyladrillos.core.SkipVote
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
    private val presence: PresenceStore = NoPresence,
    /** Los plazos de las partidas por turnos. */
    private val slowTimes: TurnTimes = TurnTimes.BY_TURNS,
    private val notices: NoticeService? = null,
) {
    private val log = LoggerFactory.getLogger(GameService::class.java)

    /** Empieza una partida entre las personas de [people], por uid, y los rivales de la compu de [bots]. */
    suspend fun create(gameId: String, config: GameConfig, people: Map<String, LobbySeat>, bots: List<LobbySeat>, isByTurns: Boolean = false) =
        check(createOnce(gameId, config, people, bots, isByTurns)) { "La partida $gameId ya existe" }

    /** Lo mismo, pero si ya existe la deja como está y devuelve false. */
    suspend fun createOnce(gameId: String, config: GameConfig, people: Map<String, LobbySeat>, bots: List<LobbySeat>, isByTurns: Boolean = false): Boolean {
        require(people.size >= 2) { "Una partida online necesita al menos 2 personas" }
        return change(gameId) { existing, moment ->
            if (existing != null) return@change Decision(false)
            val state = GameEngine.newGame(config, people.keys.toList() + bots.map { it.name }, rng)
            val botSeats = state.players.indices.filterTo(mutableSetOf()) { state.players[it].id !in people }
            val game = OnlineGame(gameId, state, people + bots.associateBy { it.name }, botSeats, isByTurns = isByTurns)
            Decision(true, Progress(game, moment, isNew = true).apply { playBots() }.toChange())
        }
    }

    suspend fun find(gameId: String): OnlineGame? = store.transact(gameId) { Decision(it) }

    /** Si [uid] está jugando [gameId] en vivo. */
    suspend fun isLive(gameId: String, uid: String): Boolean = store.transact(gameId) { Decision(it?.isLiveFor(uid) == true) }

    /** Si [uid] puede terminar [gameId] con una versión vencida de la app: solo si es en vivo y no está en pausa. */
    suspend fun canFinish(gameId: String, uid: String): Boolean = GAME_ID.matches(gameId) &&
        store.transact(gameId) { Decision(it != null && !it.isByTurns && it.pause.rest == null && uid in it.people) }

    /** Si a [uid] ya no lo espera nadie: la partida terminó, se cerró o la compu juega en su lugar. */
    suspend fun canLeave(gameId: String, uid: String): Boolean =
        store.transact(gameId) { Decision(it != null && (it.state.winner != null || it.isClosed || it.seatOf(uid) == null)) }

    /** [uid] deja la partida para siempre y la sigue la compu. */
    suspend fun abandon(gameId: String, uid: String): PlayResult = change(gameId, uid) { game, moment ->
        val progress = game?.let { Progress(it, moment) } ?: return@change Decision(PlayResult.NotPlaying)
        progress.expire()
        val seat = game.seatOf(uid)?.takeIf { !progress.state.players[it].isReplaced && progress.state.winner == null }
            ?: return@change Decision(PlayResult.NotPlaying, progress.toChange().takeIf { progress.hasChanged })
        progress.abandon(seat)
        val version = progress.state.stateVersion
        progress.playBots()
        Decision(PlayResult.Accepted(version), progress.toChange())
    }

    /** [uid] pide una pausa, la vota o quiere seguir una partida que está en pausa. */
    suspend fun pause(gameId: String, uid: String, action: PauseAction): PauseResult {
        val people = if (action == PauseAction.ACCEPT || action == PauseAction.REFUSE) null else presenceOf(gameId)
        return change(gameId, uid) { game, moment ->
            val progress = game?.let { Progress(it, moment) } ?: return@change Decision(PauseResult.NOT_PLAYING)
            progress.expire()
            val seat = progress.seatOf(uid)
            val result = if (seat == null) PauseResult.NOT_PLAYING else progress.pause(seat, action, people)
            Decision(result, progress.toChange().takeIf { progress.hasChanged })
        }
    }

    /** Si no se puede consultar, se toma como que están todos: para pausar igual tienen que votar. */
    private suspend fun presenceOf(gameId: String): Map<String, Presence>? = try {
        presence.read(gameId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("No se pudo usar la presencia", e)
        null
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
        change(gameId, uid) { game, moment ->
            val seat = game?.seatOf(uid) ?: return@change Decision(PlayResult.NotPlaying)
            game.processed.find { it.uid == uid && it.commandId == commandId }
                ?.let { return@change Decision(PlayResult.Accepted(it.stateVersion)) }
            if (command.player != seat) return@change Decision(PlayResult.Rejected(RejectReason.NOT_YOUR_TURN))

            val progress = Progress(game, moment)
            // El despertador puede llegar un instante después que la jugada: primero vale lo que ya venció.
            val isLate = progress.expire()
            val problem = when {
                isLate -> RejectReason.TIME_OVER
                progress.isStopped -> RejectReason.WRONG_PHASE
                else -> progress.apply(command)
            }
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
     * Una transacción que después pone el despertador, si cambió la hora en que tiene que sonar, y avisa a los celulares.
     * [actor] es quien la pidió, si fue una persona.
     * Las caídas del servidor se buscan solo si algo venció: es otra lectura, y casi nunca hace falta.
     */
    private suspend fun <T> change(gameId: String, actor: String? = null, decide: (OnlineGame?, Moment) -> Decision<T>): T {
        var outages: List<Outage>? = if (pulses == null) emptyList() else null
        while (true) {
            var next: Long? = null
            var news = emptyMap<String, Notice>()
            var names = emptyMap<String, String>()
            val done = store.transact(gameId) { game ->
                val now = clock()
                val known = outages
                val isDue = game?.clock?.nextAt?.let { it <= now } == true
                if (known == null && isDue) return@transact Decision(null)
                val decision = decide(game, Moment(now, known.orEmpty()))
                // Una pausa dura más de lo que acepta el despertador: de cerrarla se ocupa el barrido.
                next = decision.change?.game?.takeIf { it.pause.rest == null }?.clock?.nextAt?.takeIf { it != game?.clock?.nextAt }
                news = decision.change?.game?.let { noticesFor(game, it, actor) }.orEmpty()
                names = news.keys.associateWith { decision.change!!.game.seats.getValue(it).name }
                Decision(Done(decision.result), decision.change)
            }
            if (done != null) {
                coroutineScope {
                    next?.let { launch { setAlarm(gameId, it) } }
                    if (notices != null && news.isNotEmpty()) launch { notices.send(news - presentAt(gameId, news, names)) }
                }
                return done.result
            }
            outages = pulses?.read()?.outagesAt(clock()).orEmpty()
        }
    }

    /** En vivo, casi siempre están todos mirando la mesa: a esos no hace falta. */
    private suspend fun presentAt(gameId: String, notices: Map<String, Notice>, names: Map<String, String>): Set<String> {
        if (notices.values.first().isByTurns) return emptySet()
        val people = presenceOf(gameId) ?: return emptySet()
        return names.filterValues { !people[it]?.connections.isNullOrEmpty() }.keys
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
    private inner class Progress(private val game: OnlineGame, private val moment: Moment, private val isNew: Boolean = false) {
        private val now = moment.now
        private val times = if (game.isByTurns) slowTimes else this@GameService.times
        var state: GameState = game.state
            private set
        private val happened = mutableListOf<Played>()
        private var clock = game.clock
        private var pause = game.pause

        val isStopped: Boolean
            get() = pause.isStopped

        /** Cambia si en el medio reemplaza a alguien. */
        private val computers: Set<Int>
            get() = game.bots + state.replaced

        private val isClosed: Boolean
            get() = game.copy(state = state, pause = pause).isClosed

        private fun nextClock() = if (isClosed) GameClock() else clock.after(state, computers, times, now)

        /** El lugar de [uid], si todavía juega. */
        fun seatOf(uid: String): Int? = if (state.winner != null) null else game.copy(state = state, pause = pause).seatOf(uid)

        fun abandon(seat: Int) {
            if (pause.vote != null) cancelVote(isNobodysFault = true)
            take(GameEngine.abandon(state, seat, rng))?.let { error("No se pudo abandonar: $it") }
        }

        val hasChanged: Boolean
            get() = happened.isNotEmpty() || clock != game.clock || pause != game.pause

        /** [people] dice quiénes están conectados, por nombre. Falta si no se sabe. */
        fun pause(seat: Int, action: PauseAction, people: Map<String, Presence>?): PauseResult {
            val persons = state.players.indices.filter { it !in computers }
            fun presenceOf(other: Int) = people?.let { it[game.seats.getValue(state.players[other].id).name] ?: Presence() }
            val vote = pause.vote
            val rest = pause.rest
            when (action) {
                PauseAction.ASK -> {
                    if (game.isByTurns || isStopped || state.phase != Phase.Turn || state.turnExpired) return PauseResult.NOT_NOW
                    if (seat in pause.asked) return PauseResult.ALREADY_ASKED
                    // Quien la pide está: lo acaba de hacer.
                    val voters = persons.filterTo(mutableSetOf()) { it == seat || presenceOf(it)?.isAway(now) != true }
                    if (voters.size < 2) return PauseResult.ALONE
                    pause = pause.copy(vote = PauseVote(seat, now + times.vote, voters, setOf(seat)), asked = pause.asked + seat)
                    clock = clock.copy(freeze = Freeze(now, now + times.vote))
                }
                PauseAction.ACCEPT -> {
                    if (vote == null) return if (rest != null) PauseResult.OK else PauseResult.NOT_NOW
                    if (seat !in vote.voters) return PauseResult.NOT_NOW
                    val yes = vote.yes + seat
                    if (yes.containsAll(vote.voters)) stop() else pause = pause.copy(vote = vote.copy(yes = yes))
                }
                PauseAction.REFUSE -> {
                    if (vote == null || seat !in vote.voters) return PauseResult.NOT_NOW
                    cancelVote()
                }
                PauseAction.RESUME -> {
                    // Ya la siguieron.
                    if (rest == null) return PauseResult.OK
                    val isNew = game.pausedFor(seat)?.isProposed(now) != true
                    val arrived = rest.arrived + seat
                    // A todos los demás les sale un aviso.
                    val warned = if (isNew && rest.isNoticeValid(now)) (persons - seat).associateWith { now } + rest.warned else rest.warned
                    pause = pause.copy(rest = if (isNew) rest.copy(arrived = arrived, proposer = seat, proposedAt = now, warned = warned) else rest.copy(arrived = arrived))
                    // Quien entró hace un rato pudo haberse ido.
                    if (persons.all { it == seat || it in arrived && presenceOf(it)?.connections?.isEmpty() != true }) resume()
                }
                PauseAction.SKIP -> {
                    if (rest == null) return PauseResult.OK
                    // Al que reemplaza la compu le cuesta puntos: sin saber quién está, no.
                    if (seat !in rest.arrived || people == null) return PauseResult.NOT_NOW
                    val missing = persons.filterTo(mutableSetOf()) { it != seat && presenceOf(it)!!.isAway(now) }
                    if (missing.isEmpty() || missing.any { other -> rest.skippableAt(other).let { it == null || now < it } }) return PauseResult.NOT_NOW
                    val yes = rest.skip?.takeIf { it.missing == missing }?.yes.orEmpty() + seat
                    pause = pause.copy(rest = rest.copy(skip = SkipVote(missing, yes)))
                    if (persons.all { it in missing || it in yes }) {
                        missing.forEach(::abandon)
                        resume()
                    }
                }
            }
            playBots()
            return PauseResult.OK
        }

        /** Todos votaron que sí. */
        private fun stop() {
            state.tradeOffer?.let { force(GameCommand.WithdrawTrade(state.activePlayer, it.id)) }
            val closesAt = now + times.rest
            pause = pause.copy(vote = null, rest = GameBreak(closesAt))
            clock = clock.copy(freeze = clock.freeze!!.copy(until = closesAt))
        }

        /** Termina la pausa. */
        private fun resume() {
            pause = pause.copy(rest = null)
            clock = clock.thaw(now, minOf(times.minimum, times.turn))
        }

        /** La partida sigue. Si [isNobodysFault], quien la pidió puede volver a hacerlo. */
        private fun cancelVote(isNobodysFault: Boolean = false) {
            val by = pause.vote!!.by
            pause = pause.copy(vote = null, asked = if (isNobodysFault) pause.asked - by else pause.asked)
            clock = clock.thaw(now)
        }

        fun apply(command: GameCommand): RejectReason? = take(GameEngine.apply(state, command, rng))

        private fun take(result: CommandResult): RejectReason? =
            when (result) {
                is CommandResult.Rejected -> result.reason
                is CommandResult.Accepted -> {
                    happened += Played(state.activePlayer, result.events, result.state)
                    if (result.state.turnId != state.turnId) pause = pause.copy(asked = pause.asked - result.state.activePlayer)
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
                    pause.vote != null -> {
                        cancelVote(isNobodysFault = now > due + LATE || moment.outages.any { it.within(due - times.vote, due) > 0 })
                        playBots()
                    }
                    pause.rest != null -> pause = pause.copy(rest = null, hasLapsed = true)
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
            val left = maxOf(outages.sumOf { it.within(start, due) }, minOf(times.minimum, times.turn))
            clock = clock.copy(
                wait = wait?.copy(endsAt = now + times.discardAgain),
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
         * ellas primero, salvo que no tengan lo que se les pide: ahí se rechaza solo. Por turnos no las espera.
         * La oferta [answering] la compu la contesta sin esperarlas más.
         */
        fun playBots(answering: Int? = null) {
            while (!isClosed && !isStopped) {
                val waiting = state.waitingFor
                val refusal = waiting.filter { it !in computers }.firstNotNullOfOrNull { state.viewFor(it).refusal() }
                if (refusal != null) {
                    force(refusal)
                    continue
                }
                val offer = state.tradeOffer
                if (!game.isByTurns && offer != null && offer.id != answering && waiting.any { it !in computers }) return
                val command = waiting.filter { it in computers }
                    .firstNotNullOfOrNull { seat ->
                        val view = state.viewFor(seat)
                        if (game.isByTurns) Bot.nextCommand(view, partners = computers) else Bot.nextCommand(view)
                    } ?: return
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
                pause = pause,
            )
            val old = game.pause
            val isPauseNew = pause.copy(asked = old.asked) != old
            val updates = state.players.indices.filter { it !in game.bots && state.players[it].id !in game.deleted }.associate { seat ->
                val steps = happened.mapIndexedNotNull { i, played ->
                    val seen = played.events.visibleTo(seat.takeIf { !played.state.players[seat].isReplaced }, played.active).map { NumberedEvent(++counts[seat], it) }
                    // Lo que no puede saber no se manda, salvo la última, que dice cómo quedó todo.
                    if (seen.isEmpty() && i < happened.lastIndex) null
                    else OnlineStep(played.active, seen, played.state.namedViewFor(seat, game.seats))
                }
                val table = after.tableFor(seat)
                state.players[seat].id to PlayerUpdate(table, OnlineChange(steps, table.end, table.clock).takeIf { happened.isNotEmpty() }, after.pauseFor(seat).takeIf { isPauseNew })
            }
            val paused = state.players.indices.filter { state.players[it].id in updates && after.pausedFor(it) != game.pausedFor(it) }
            val turns = buildMap {
                for ((seat, player) in state.players.withIndex()) {
                    val turn = after.turnFor(seat) ?: continue
                    if (player.id in updates && (isNew || turn != game.turnFor(seat))) put(player.id, turn)
                }
            }
            return GameChange(after.copy(eventCounts = counts), updates, paused.associate { state.players[it].id to after.pausedFor(it) }, turns)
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
    }
}
