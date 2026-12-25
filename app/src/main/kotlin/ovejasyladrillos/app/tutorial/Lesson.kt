package ovejasyladrillos.app.tutorial

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import ovejasyladrillos.app.partida.LocalMatch
import ovejasyladrillos.app.partida.Match
import ovejasyladrillos.app.partida.describe
import ovejasyladrillos.app.partida.label
import ovejasyladrillos.app.tablero.BoardTarget
import ovejasyladrillos.core.BoardType
import ovejasyladrillos.core.CommandResult
import ovejasyladrillos.core.EdgeId
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEngine
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.Hex
import ovejasyladrillos.core.PlayerState
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.Rng
import ovejasyladrillos.core.Rules
import ovejasyladrillos.core.VertexId

/** El botón de la barra que hay que tocar en un paso. */
enum class LessonButton { ROLL, BUILD, TRADE, END }

/** El cambio que hay que ofrecer: una carta de [give] por una de [get]. */
data class LessonOffer(val give: Resource, val get: Resource) {
    val text: String get() = "Doy 1 ${give.label} y pido 1 ${get.label}"
}

/** Un paso del tutorial, con lo que explica. */
sealed interface LessonStep {
    val title: String
    val text: String

    /** Solo se lee: la partida espera a que la persona siga. */
    data class Read(
        override val title: String,
        override val text: String,
        /** Si habla de las cartas propias, para señalar su pestaña. */
        val showsCards: Boolean = false,
    ) : LessonStep

    /** La persona tiene que hacer una jugada, y solo esa. */
    data class Do(
        override val title: String,
        override val text: String,
        val button: LessonButton? = null,
        /** El único lugar del tablero que se puede tocar. */
        val target: BoardTarget? = null,
        /** El cambio que hay que armar en la ventana que abre el botón. */
        val offer: LessonOffer? = null,
        val isDone: (GameCommand) -> Boolean,
    ) : LessonStep {
        constructor(title: String, text: String, command: GameCommand, button: LessonButton? = null, target: BoardTarget? = null) :
            this(title, text, button, target, isDone = { it == command })
    }

    /** Juegan los demás, hasta [last]. */
    data class Watch(override val title: String, override val text: String, val last: GameCommand) : LessonStep
}

/** El tutorial: una partida corta ya armada, con los dados arreglados, que se juega de a un paso. */
class Lesson {
    val match = LocalMatch(startState(), FixedRng(ROLLS), script = ::rivalCommand)

    private var index by mutableIntStateOf(0)

    val steps: List<LessonStep> = STEPS

    /** Falta cuando ya se terminó. */
    val step: LessonStep?
        get() = steps.getOrNull(index)

    /** Mientras se lee, los demás no juegan. */
    val isReading: Boolean
        get() = step !is LessonStep.Do && step !is LessonStep.Watch

    /** Si la persona puede hacer [command] en este paso. */
    fun allows(command: GameCommand): Boolean = (step as? LessonStep.Do)?.isDone?.invoke(command) == true

    /** Pasa al paso siguiente, si este es de leer. */
    fun next() {
        if (step is LessonStep.Read) index++
    }

    /** Hay que avisar de cada jugada hecha, de quien sea. */
    fun played(command: GameCommand) {
        when (val step = step) {
            // La oferta termina recién cuando alguien la acepta.
            is LessonStep.Do -> if (if (step.button == LessonButton.TRADE) command is GameCommand.AcceptTrade else step.isDone(command)) index++
            is LessonStep.Watch -> if (command == step.last) index++
            is LessonStep.Read, null -> Unit
        }
    }
}

internal const val TURCO = 1
internal const val YORCH = 2
private const val ME = 0

private val MY_FIRST = VertexId(0, 1, VertexId.Tip.S)
private val MY_SECOND = VertexId(2, -1, VertexId.Tip.S)
private val MY_THIRD = VertexId(1, 0, VertexId.Tip.S)
private val START_ROAD = EdgeId(1, 0, EdgeId.Side.E)
private val NEXT_ROAD = EdgeId(1, 0, EdgeId.Side.SE)
private val ROBBER = Hex(0, -1)

/** Lo que ya está puesto al empezar: todo menos el segundo poblado de la persona. */
private val SETUP: List<Triple<Int, VertexId, EdgeId>> = listOf(
    Triple(ME, MY_FIRST, EdgeId(-1, 2, EdgeId.Side.E)),
    Triple(TURCO, VertexId(1, -2, VertexId.Tip.S), EdgeId(0, -1, EdgeId.Side.E)),
    Triple(YORCH, VertexId(2, -2, VertexId.Tip.S), EdgeId(1, -1, EdgeId.Side.NE)),
    Triple(YORCH, VertexId(-2, 1, VertexId.Tip.S), EdgeId(-2, 1, EdgeId.Side.SE)),
    Triple(TURCO, VertexId(-1, -1, VertexId.Tip.S), EdgeId(-2, 0, EdgeId.Side.E)),
)

/** Las tiradas, en orden: la persona, Turco, Yorch y otra vez la persona. */
private val ROLLS = listOf(5 to 6, 1 to 2, 2 to 4, 3 to 4)

/** Da los dados de [rolls] y después siempre lo primero que haya. */
private class FixedRng(rolls: List<Pair<Int, Int>>) : Rng {
    private val next = ArrayDeque(rolls.flatMap { (a, b) -> listOf(a - 1, b - 1) })
    override fun nextInt(bound: Int): Int = next.removeFirstOrNull() ?: 0
}

private fun startState(): GameState {
    val names = listOf(Match.HUMAN, "Turco", "Yorch")
    val rng = FixedRng(emptyList())
    // El orden no se sortea: la persona coloca al final y juega primero.
    val empty = GameEngine.newGame(GameConfig(BoardType.BEGINNER), names, rng).copy(players = names.map { PlayerState(it) })
    return SETUP.flatMap { (player, vertex, edge) ->
        listOf(GameCommand.BuildSettlement(player, vertex), GameCommand.BuildRoad(player, edge))
    }.fold(empty) { state, command ->
        val result = GameEngine.apply(state, command, rng)
        check(result is CommandResult.Accepted) { "El tutorial arranca con una jugada inválida: $command" }
        result.state
    }
}

/** Los rivales solo tiran y terminan. Yorch acepta el cambio y Turco no. */
private fun rivalCommand(state: GameState): GameCommand? {
    val player = state.waitingFor.firstOrNull { it != ME } ?: return null
    val offer = state.tradeOffer
    return when {
        offer != null && player == YORCH -> GameCommand.AcceptTrade(player, offer.id, player)
        offer != null -> GameCommand.RejectTrade(player, offer.id, player)
        !state.hasRolled -> GameCommand.RollDice(player)
        else -> GameCommand.EndTurn(player)
    }
}

/** "2 cereal y 3 mineral". */
private fun ResourceCounts.inWords(): String {
    val text = describe()
    val last = text.lastIndexOf(", ")
    return if (last < 0) text else text.replaceRange(last, last + 2, " y ")
}

private val STEPS: List<LessonStep> = listOf(
    LessonStep.Read(
        "Te damos la bienvenida",
        "Vas a jugar una partida corta contra Turco y Yorch. Ya hay piezas puestas: solo falta tu segundo poblado.",
    ),
    LessonStep.Do(
        "Tu segundo poblado",
        "Va en un cruce y cobra de los terrenos que toca. Este toca arcilla, madera y mineral. Tocá donde señala la flecha y después “Poner acá”.",
        GameCommand.BuildSettlement(ME, MY_SECOND), target = BoardTarget.OnVertex(MY_SECOND),
    ),
    LessonStep.Do(
        "Su camino",
        "Al empezar, cada poblado lleva un camino pegado. Sirve para llegar a otros cruces. Tocá donde señala la flecha y confirmá.",
        GameCommand.BuildRoad(ME, START_ROAD), target = BoardTarget.OnEdge(START_ROAD),
    ),
    LessonStep.Read(
        "Tus primeras cartas",
        "Cobraste una carta por cada terreno que toca tu segundo poblado. Las ves en la pestaña que señala la flecha.",
        showsCards = true,
    ),
    LessonStep.Do(
        "Empieza tu turno",
        "Primero se tiran los dados. Los terrenos con el número que sale dan cartas a todos los que los tocan. Tocá “Tirar”.",
        GameCommand.RollDice(ME), LessonButton.ROLL,
    ),
    LessonStep.Do(
        "Construí un camino",
        "Salió 11: tu otro poblado cobró 1 lana. Un camino cuesta ${Rules.ROAD_COST.inWords()}. Tocá “Construir” y después donde señala la flecha.",
        GameCommand.BuildRoad(ME, NEXT_ROAD), LessonButton.BUILD, BoardTarget.OnEdge(NEXT_ROAD),
    ),
    LessonStep.Do(
        "Terminá el turno",
        "Por ahora no te alcanza para más. Tocá “Terminar” y juegan los demás.",
        GameCommand.EndTurn(ME), LessonButton.END,
    ),
    LessonStep.Watch(
        "Juegan los demás",
        "Mirá los dados: con las tiradas de ellos también cobrás.",
        GameCommand.EndTurn(YORCH),
    ),
    LessonStep.Do(
        "Otra vez tu turno",
        "Con el 3 cobraste 1 madera y con el 6, 1 cereal. Tocá “Tirar”.",
        GameCommand.RollDice(ME), LessonButton.ROLL,
    ),
    LessonStep.Do(
        "Salió un 7",
        "Nadie cobra, y quien tiene más de ${Rules.HAND_LIMIT} cartas descarta la mitad. Vos movés al ladrón: " +
            "el terreno donde está no da cartas. Llevalo por las flechas hasta la marca, al lado de Turco.",
        GameCommand.MoveRobber(ME, ROBBER, TURCO), target = BoardTarget.OnHex(ROBBER),
    ),
    LessonStep.Do(
        "Comerciá",
        "El ladrón te dio 1 madera de Turco. Para otro poblado te falta arcilla, y tenés mineral para cambiar. " +
            "Tocá “Comerciar” y ofrecé 1 mineral por 1 arcilla.",
        LessonButton.TRADE, offer = LessonOffer(give = Resource.ORE, get = Resource.BRICK),
        isDone = {
            it is GameCommand.OfferTrade && it.give == ResourceCounts.of(Resource.ORE) &&
                it.get == ResourceCounts.of(Resource.BRICK) && YORCH in it.to
        },
    ),
    LessonStep.Do(
        "Construí un poblado",
        "Yorch aceptó. Un poblado cuesta ${Rules.SETTLEMENT_COST.inWords()}: ya tenés todo. Tocá “Construir” y después donde señala la flecha.",
        GameCommand.BuildSettlement(ME, MY_THIRD), LessonButton.BUILD, BoardTarget.OnVertex(MY_THIRD),
    ),
    LessonStep.Read(
        "Ya tenés 3 puntos",
        "Cada poblado vale 1. Si lo mejorás a ciudad vale 2 y cobra el doble. Cuesta ${Rules.CITY_COST.inWords()}.",
    ),
    LessonStep.Read(
        "Cartas de desarrollo",
        "Se compran con ${Rules.DEV_CARD_COST.inWords()}. Pueden mover al ladrón, darte recursos o caminos, o sumar 1 punto.",
    ),
    LessonStep.Read(
        "Cómo se gana",
        "Con ${Rules.POINTS_TO_WIN} puntos en tu turno. También dan 2 puntos la ruta más larga, desde ${Rules.MIN_LONGEST_ROAD} caminos, " +
            "y el ejército más grande, desde ${Rules.MIN_LARGEST_ARMY} Caballeros.",
    ),
)
