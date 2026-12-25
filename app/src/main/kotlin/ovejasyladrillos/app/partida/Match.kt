package ovejasyladrillos.app.partida

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ovejasyladrillos.core.DiceRoll
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.GameFacts
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.RejectReason
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.TableClock

/**
 * Una partida como la muestra la pantalla: cómo está la mesa y lo que se acaba de mover. La de [LocalMatch] vive en el
 * celular y la de [OnlineMatch], en el servidor. [bots] son los nombres de los que hablan, por lugar.
 */
abstract class Match(start: PlayerGameView, val id: String, bots: List<String?>) {
    val human: Int = start.player

    /** El lugar de la persona. Si la reemplazó la compu, lo que pase ahí ya no es suyo. */
    val self: Int
        get() = if (view.isWatching) NOBODY else human

    /** La partida como la ve la persona. */
    var view: PlayerGameView by mutableStateOf(start)
        private set

    /** Lo que salió en este turno. En Duelo en la isla son dos tiradas. */
    var rolls by mutableStateOf(emptyList<DiceRoll>())
        private set

    /** Lo que la persona sacó en el último comercio forzado. Falta si la partida se retomó en ese momento. */
    var forcedCards by mutableStateOf<ResourceCounts?>(null)
        private set

    /** Lo que suena con la última jugada. */
    var lastSounds: List<Sound> = emptyList()
        private set

    private val banter = Banter(bots, human)

    /** Lo último que dijo un rival. */
    var said by mutableStateOf<Said?>(null)
        private set

    /** El último robo. */
    var theft by mutableStateOf<Theft?>(null)
        private set

    /** Lo que se movió sobre la mesa en la última jugada que movió algo. */
    var moves by mutableStateOf<TableMoves?>(null)
        private set

    /** El último premio que cambió de manos. */
    var award by mutableStateOf<Award?>(null)
        private set

    /** Lo que fue pasando, de lo más viejo a lo más nuevo. */
    val log = mutableStateListOf<LogLine>()

    /** Los puntos de cada uno con las cartas ocultas. Solo se muestran al terminar. */
    abstract val finalPoints: List<Int>?

    /** Cómo le fue a la persona, cuando la partida ya terminó. Falta si se anota en otro lado. */
    abstract val result: FinishedGame?

    /** Lo que suma cada uno al ranking, cuando la partida ya terminó. Falta si no cuenta. */
    open val ranking: List<Int>? get() = null

    /** Los datos curiosos, cuando la partida ya terminó. */
    abstract val facts: GameFacts?

    /** Hay una jugada en camino: hasta que vuelva no se puede hacer otra. */
    open val isBusy: Boolean get() = false

    /** Algo que la persona tiene que saber, como que no hay conexión. */
    open val problem: String? get() = null

    /** Los plazos que corren. Contra la compu no hay. */
    open val clock: TableClock get() = TableClock()

    /** La hora con la que se comparan. */
    open fun time(): Long = System.currentTimeMillis()

    /** Hace la jugada, o devuelve por qué no se puede. */
    abstract fun play(command: GameCommand): RejectReason?

    protected fun hush() {
        lastSounds = emptyList()
    }

    /** Muestra cómo quedó la mesa con [events]. Con [quietly] solo los anota, sin nada que se mueva. */
    protected fun show(events: List<GameEvent>, active: Int, view: PlayerGameView, points: List<Int>, quietly: Boolean = false) {
        this.view = view
        val names = view.players.map { it.id }
        for (event in events) {
            if (event is GameEvent.TurnStarted) rolls = emptyList()
            if (event is GameEvent.DiceRolled) rolls += event.roll
            if (event is GameEvent.ForcedTradeTaken) forcedCards = event.cards
            event.describe(names, self, active)?.let(log::add)
            if (quietly) continue
            if (event is GameEvent.CardStolen) theft = event.seenBy(self, names, id = (theft?.id ?: 0) + 1)
            event.award(self, names, id = (award?.id ?: 0) + 1)?.let { award = it }
        }
        if (log.size > MAX_LOG) log.removeRange(0, log.size - MAX_LOG)
        if (quietly) return
        val steps = events.tableSteps(self)
        if (steps.isNotEmpty()) moves = TableMoves((moves?.id ?: 0) + 1, steps)
        banter.after(events, active, points)?.let { said = it }
        lastSounds = events.flatMap { it.sounds }.distinct()
    }

    companion object {
        const val HUMAN = "Vos"
        private const val NOBODY = -1
        private const val MAX_LOG = 60
    }
}
