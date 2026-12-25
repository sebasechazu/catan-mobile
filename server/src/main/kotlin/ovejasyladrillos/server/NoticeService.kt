package ovejasyladrillos.server

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.slf4j.LoggerFactory
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.Notice
import ovejasyladrillos.core.NoticeKind
import ovejasyladrillos.core.Phase

/** Los celulares de cada persona. Uno es de una sola a la vez: la última que entró en él. */
interface DeviceStore {
    suspend fun add(uid: String, token: String)

    /** Si [token] ahora es de otra persona, no hace nada. */
    suspend fun remove(uid: String, token: String)

    suspend fun of(uid: String): List<String>

    suspend fun forget(uid: String)
}

fun interface NoticeSender {
    /** Devuelve false si en ese celular ya no está la app. */
    suspend fun send(token: String, notice: Notice, seconds: Long): Boolean
}

/** Los avisos a los celulares. Si algo falla, el juego sigue: nunca tira un error. */
class NoticeService(private val devices: DeviceStore, private val sender: NoticeSender, private val clock: () -> Long = System::currentTimeMillis) {
    private val log = LoggerFactory.getLogger(NoticeService::class.java)

    suspend fun register(uid: String, token: String, isActive: Boolean) = if (isActive) devices.add(uid, token) else devices.remove(uid, token)

    suspend fun forget(uid: String) = devices.forget(uid)

    /** Manda [notices], por uid. Termina cuando salieron todos: después de contestar, Cloud Run frena el procesador. */
    suspend fun send(notices: Map<String, Notice>) = coroutineScope {
        for ((uid, notice) in notices) launch { attempt { send(uid, notice) } }
    }

    private suspend fun send(uid: String, notice: Notice) = coroutineScope {
        val seconds = notice.endsAt?.let { (it - clock()) / 1_000 } ?: MAX_LIFE
        if (seconds <= 0) return@coroutineScope
        for (token in devices.of(uid)) launch { attempt { if (!sender.send(token, notice, minOf(seconds, MAX_LIFE))) devices.remove(uid, token) } }
    }

    private suspend fun attempt(action: suspend () -> Unit) = try {
        withTimeout(LIMIT) { action() }
    } catch (e: TimeoutCancellationException) {
        log.warn("Un aviso tardó demasiado")
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("No se pudo mandar un aviso", e)
    }

    private companion object {
        /** Quien jugó espera a que salgan. */
        val LIMIT = 3.seconds
        val MAX_LIFE = 2.days.inWholeSeconds
    }
}

/**
 * A quién hay que avisarle, por uid, cuando la partida pasa de [before] a [after]. A [actor], que es quien lo hizo, no.
 * Las ofertas se avisan solo por turnos: en vivo duran segundos.
 */
internal fun noticesFor(before: OnlineGame?, after: OnlineGame, actor: String?): Map<String, Notice> {
    val old = before?.state
    val new = after.state
    if (new.winner != null || after.isClosed) return emptyMap()
    fun nameOf(seat: Int) = after.seats.getValue(new.players[seat].id).name

    fun noticeFor(seat: Int): Notice? {
        fun notice(kind: NoticeKind, who: Int? = null, endsAt: Long? = null) =
            Notice(kind, after.id, who?.let(::nameOf), new.players.indices.filter { it != seat }.map(::nameOf), after.isByTurns, endsAt)

        val rest = after.pause.rest
        if (rest != null) {
            val proposer = rest.proposer?.takeIf { it != seat && rest.proposedAt != before?.pause?.rest?.proposedAt } ?: return null
            return notice(NoticeKind.RESUME, proposer, rest.closesAt)
        }
        if (after.pause.isStopped) return null
        val phase = new.phase
        if (phase is Phase.Discard) {
            val wasPending = (old?.phase as? Phase.Discard)?.pending.orEmpty()
            return if (seat in phase.pending && seat !in wasPending) notice(NoticeKind.DISCARD, endsAt = after.clock.wait?.endsAt) else null
        }
        if (after.isByTurns) {
            // Los hilos en los que ahora le toca contestar a él, y antes no.
            fun waiting(state: GameState?): Set<Pair<Int, Int>> = state?.tradeOffer?.let { offer ->
                offer.threads.filter { (rival, thread) -> if (thread.waitingForActive) state.activePlayer == seat else rival == seat }.keys.mapTo(mutableSetOf()) { offer.id to it }
            }.orEmpty()
            val rival = (waiting(new) - waiting(old)).firstOrNull()?.second
            if (rival != null) return notice(NoticeKind.OFFER, if (rival == seat) new.activePlayer else rival, after.clock.turnEndsAt)
        }
        val isNewTurn = old == null || old.turnId != new.turnId || old.activePlayer != new.activePlayer || old.phase is Phase.Discard
        return if (seat == new.activePlayer && isNewTurn) notice(NoticeKind.TURN, endsAt = after.clock.turnEndsAt) else null
    }

    return buildMap {
        for ((seat, player) in new.players.withIndex()) {
            if (seat in after.computers || player.id in after.deleted || player.id == actor) continue
            noticeFor(seat)?.let { put(player.id, it) }
        }
    }
}
