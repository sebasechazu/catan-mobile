package ovejasyladrillos.app.partida

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import ovejasyladrillos.app.version.OutdatedException
import ovejasyladrillos.app.version.explain
import ovejasyladrillos.core.ChatLog
import ovejasyladrillos.core.ChatRequest
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameFacts
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.OnlineChange
import ovejasyladrillos.core.OnlineStep
import ovejasyladrillos.core.OnlineTable
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PauseResult
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayRequest
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.RejectReason
import ovejasyladrillos.core.TableClock
import ovejasyladrillos.core.TablePause

/** Las jugadas en el servidor. Si no se puede consultar, tira un error de red. */
interface PlayApi {
    fun play(token: String, game: String, request: PlayRequest): PlayResult

    /** Deja la partida para siempre: la sigue la compu. */
    fun abandon(token: String, game: String): PlayResult

    /** Manda un mensaje al chat. Devuelve false si mandó muchos seguidos. */
    fun say(token: String, game: String, request: ChatRequest): Boolean

    /** Pide una pausa, la vota o quiere seguir una partida en pausa. */
    fun pause(token: String, game: String, action: PauseAction): PauseResult
}

/** Lo que el servidor le deja ver de una partida a [uid][table]. */
interface GameFeed {
    /** Cómo está la mesa ahora, o nada si la partida todavía no existe. */
    suspend fun table(uid: String, game: String): OnlineTable?

    /** Todo lo que pasó después de [version], en orden, y lo que vaya pasando. */
    fun changes(uid: String, game: String, version: Long): Flow<OnlineChange>

    /** Las últimas [count] cosas que pasaron hasta [version], en orden. */
    suspend fun past(uid: String, game: String, version: Long, count: Int): List<OnlineChange>

    /** Los últimos mensajes del chat, cada vez que cambian. */
    fun chat(uid: String, game: String): Flow<ChatLog>

    /** La votación o la pausa, cada vez que cambia. Nada si nunca hubo. */
    fun pause(uid: String, game: String): Flow<TablePause>
}

/**
 * Una partida online. Las jugadas van al servidor con [send], y lo que pasa llega por [receive] y espera en fila a que
 * la pantalla lo muestre con [showNext].
 */
class OnlineMatch(
    id: String,
    table: OnlineTable,
    private val scope: CoroutineScope,
    private val serverTime: () -> Long = System::currentTimeMillis,
    private val quit: suspend () -> PlayResult = { PlayResult.NotPlaying },
    private val sendPause: suspend (PauseAction) -> PauseResult = { PauseResult.NOT_PLAYING },
    private val send: suspend (PlayRequest) -> PlayResult,
) : Match(table.view.withMe(), id, table.seats.map { seat -> seat.name.takeIf { seat.isBot } }) {
    val seats: List<LobbySeat> = table.seats
    val isByTurns: Boolean = table.isByTurns

    private val queue = mutableStateListOf<OnlineStep>()
    private var end by mutableStateOf(table.end)

    /** Hasta dónde llegó, se haya mostrado o no. */
    var version: Long = table.view.stateVersion
        private set

    /** El que se ve. Mientras faltan jugadas por mostrar no se adelanta el que viene. */
    override var clock: TableClock by mutableStateOf(table.clock)
        private set
    private var lastClock = table.clock

    override fun time(): Long = serverTime()

    /** La versión que hay que esperar para volver a jugar. */
    private var awaited by mutableStateOf<Long?>(null)

    override val isBusy: Boolean
        get() = awaited.let { it != null && view.stateVersion < it }

    override var problem: String? by mutableStateOf(null)
        private set

    /** La próxima jugada sin mostrar. */
    val next: OnlineStep?
        get() = queue.firstOrNull()

    /** La votación o la pausa. */
    var pause by mutableStateOf<TablePause?>(null)
        private set

    /** Lo que hay que saber de la última pausa que se pidió. */
    var note by mutableStateOf<String?>(null)
        private set

    /** Hay algo de la pausa en camino. */
    var isAnswering by mutableStateOf(false)
        private set

    /** No queda ninguna persona jugando, o estuvo en pausa demasiado tiempo: ya no sigue. */
    val isClosed: Boolean
        get() = pause?.hasLapsed == true || view.winner == null && seats.indices.all { seats[it].isBot || view.players[it].isReplaced }

    override val finalPoints: List<Int>?
        get() = end?.points?.takeIf { view.winner != null }

    override val ranking: List<Int>?
        get() = end?.ranking?.takeIf { view.winner != null }

    override val facts: GameFacts?
        get() = end?.facts?.takeIf { view.winner != null }

    override val result: FinishedGame?
        get() = end?.result?.takeIf { view.winner != null }

    /** Lo que pasó desde el último turno de la persona, mientras lo está leyendo. */
    var recap by mutableStateOf<List<RecapRow>?>(null)
        private set

    /** Muestra lo que pasó antes. La primera vez lo suma a las jugadas. */
    internal fun recall(past: Past) {
        if (log.isEmpty()) {
            val names = view.players.map { it.id }
            log += past.steps.flatMap { step -> step.events.mapNotNull { it.event.describe(names, self, step.active) } }.takeLast(MAX_RECALLED)
        }
        recap = past.rows
    }

    fun closeRecap() {
        recap = null
    }

    fun receive(change: OnlineChange) {
        val new = change.steps.filter { it.view.stateVersion > version }
        queue += new
        new.lastOrNull()?.let { version = it.view.stateVersion }
        change.end?.let { end = it }
        if (new.isNotEmpty()) lastClock = change.clock
        // Después de un rato afuera no se miran todas: alcanza con las últimas.
        if (queue.size > MAX_QUEUE) while (queue.size > SHOWN_AFTER_SKIP) show(queue.removeAt(0), quietly = true)
    }

    fun showNext() {
        if (queue.isEmpty()) return
        val active = view.activePlayer
        show(queue.removeAt(0), quietly = false)
        if (queue.isEmpty()) clock = lastClock
        else if (view.activePlayer != active) clock = TableClock()
    }

    /** Vuelve a mirar los plazos: si el servidor estuvo caído los corre, sin que haya pasado nada en la mesa. */
    fun refresh(table: OnlineTable) {
        if (table.view.stateVersion != version) return
        lastClock = table.clock
        if (queue.isEmpty()) clock = lastClock
    }

    fun receive(new: TablePause) {
        val old = pause
        pause = new
        if (old != null && new.rest == null && !new.hasLapsed) {
            if (old.vote != null && new.vote == null) note = "No se pausó: la partida sigue"
            if (old.rest != null) note = "La partida sigue"
        } else note = null
        // Si además pasó algo en la mesa, los plazos llegan con eso.
        if (new.stateVersion != version) return
        lastClock = new.clock
        if (queue.isEmpty()) clock = lastClock
    }

    fun clearNote() {
        note = null
    }

    /** Con [quietly], si no sale no avisa: se va a repetir. */
    fun pause(action: PauseAction, quietly: Boolean = false) {
        if (isAnswering) return
        isAnswering = true
        if (!quietly) note = null
        scope.launch {
            try {
                val problem = sendPause(action).explain(action)
                if (!quietly && problem != null) note = problem
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Partida", "No se pudo mandar lo de la pausa", e)
                if (!quietly) note = e.explain("No se pudo conectar. Probá de nuevo.")
            } finally {
                isAnswering = false
            }
        }
    }

    private fun PauseResult.explain(action: PauseAction): String? = when (this) {
        PauseResult.OK -> null
        // La votación terminó justo antes: el resultado llega solo.
        PauseResult.NOT_NOW -> when {
            action == PauseAction.SKIP -> "Todavía no se puede seguir sin los que faltan. Probá en un rato."
            action != PauseAction.ASK -> null
            view.phase is Phase.SetupSettlement || view.phase is Phase.SetupRoad -> "Se puede pausar cuando todos terminen de colocar"
            else -> "Ahora no se puede pausar: esperá a que termine la jugada"
        }
        PauseResult.ALONE -> "No hay nadie más conectado para votar la pausa"
        PauseResult.ALREADY_ASKED -> "Ya pediste una pausa: podés de nuevo en tu próximo turno"
        PauseResult.NOT_PLAYING -> "Ya no jugás esta partida"
        PauseResult.BUSY -> "Ya estás jugando otra en vivo: terminala o pausala"
    }

    private fun show(step: OnlineStep, quietly: Boolean) {
        val points = end?.points ?: step.view.players.indices.map(step.view::visiblePoints)
        show(step.events.map { it.event }, step.active, step.view.withMe(), points, quietly)
    }

    /** Lo que se ve cambia recién cuando vuelve del servidor. */
    override fun play(command: GameCommand): RejectReason? {
        // Siempre el mismo: si la respuesta se pierde, reenviarla no juega dos veces.
        val request = PlayRequest(UUID.randomUUID().toString(), command)
        submit { send(request) }
        return null
    }

    /** La compu sigue en su lugar, y la persona puede quedarse mirando. */
    fun abandon() = submit(quit)

    private fun submit(request: suspend () -> PlayResult) {
        if (isBusy) return
        hush()
        awaited = Long.MAX_VALUE
        problem = null
        scope.launch {
            awaited = try {
                // Un toque que llegó tarde no espera nada: lo que pasó en el medio ya está por llegar.
                (sendWithRetries(request) as? PlayResult.Accepted)?.stateVersion
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Partida", "No se pudo mandar la jugada", e)
                problem = e.explain("No se pudo conectar. Probá de nuevo.")
                null
            }
        }
    }

    /** Insiste solo si se cortó la conexión. */
    private suspend fun sendWithRetries(request: suspend () -> PlayResult): PlayResult {
        repeat(TRIES - 1) {
            try {
                return request()
            } catch (e: OutdatedException) {
                throw e
            } catch (e: IOException) {
                Log.w("Partida", "Se prueba de nuevo", e)
            }
            delay(RETRY_PAUSE)
        }
        return request()
    }

    private companion object {
        const val TRIES = 3
        const val RETRY_PAUSE = 1_000L
        const val MAX_QUEUE = 25
        const val SHOWN_AFTER_SKIP = 5
        const val MAX_RECALLED = 40

        /** En la pantalla, la persona es siempre "Vos", mientras juega. */
        fun PlayerGameView.withMe(): PlayerGameView =
            copy(players = players.mapIndexed { i, other -> if (i == player && !other.isReplaced) other.copy(id = HUMAN) else other })
    }
}
