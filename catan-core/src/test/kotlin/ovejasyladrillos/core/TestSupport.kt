package ovejasyladrillos.core

import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Azar escrito a mano. Falla si el motor pide un número de más. */
class ScriptedRng(vararg values: Int) : Rng {
    private val queue = ArrayDeque(values.toList())

    override fun nextInt(bound: Int): Int {
        val value = queue.removeFirstOrNull() ?: error("El motor usó azar y la prueba no lo esperaba")
        require(value in 0 until bound) { "$value no entra en 0 hasta $bound" }
        return value
    }
}

fun dice(first: Int, second: Int): Rng = ScriptedRng(first - 1, second - 1)

fun cards(wood: Int = 0, brick: Int = 0, wool: Int = 0, grain: Int = 0, ore: Int = 0) =
    ResourceCounts(wood, brick, wool, grain, ore)

/** Turno del jugador 0, que ya tiró, en el tablero de principiantes y sin piezas. */
fun midGame(players: Int = 3): GameState = GameEngine
    .newGame(GameConfig(BoardType.BEGINNER), List(players) { "j$it" }, SeededRng(1))
    .copy(phase = Phase.Turn, turnId = 1, hasRolled = true)

fun GameState.beforeRoll() = copy(hasRolled = false)

/** Le da cartas de la banca, para que la cuenta total siga cerrando. */
fun GameState.give(player: Int, cards: ResourceCounts) =
    copy(bank = bank - cards).changePlayer(player) { it.copy(hand = it.hand + cards) }

fun GameState.giveDev(player: Int, vararg cards: DevCard) =
    changePlayer(player) { it.copy(devCards = it.devCards + cards) }

fun GameState.changePlayer(player: Int, change: (PlayerState) -> PlayerState) =
    copy(players = players.mapIndexed { i, p -> if (i == player) change(p) else p })

fun GameState.settlement(player: Int, vararg at: VertexId) =
    copy(buildings = buildings + at.associateWith { Building(player) })

fun GameState.city(player: Int, vararg at: VertexId) =
    copy(buildings = buildings + at.associateWith { Building(player, isCity = true) })

fun GameState.road(player: Int, at: Collection<EdgeId>) = copy(roads = roads + at.associateWith { player })

fun GameState.road(player: Int, vararg at: EdgeId) = road(player, at.toList())

/** Las 6 aristas en sentido horario: la número i une los vértices i e i+1. */
val Hex.ring: List<EdgeId>
    get() = listOf(HexSide.NE, HexSide.E, HexSide.SE, HexSide.SW, HexSide.W, HexSide.NW).map(::edge)

fun GameState.hand(player: Int) = players[player].hand

/** Aristas que siguen desde [start] sin repetir vértices, pasando solo por [allowed]. */
fun Board.path(start: VertexId, length: Int, allowed: (EdgeId) -> Boolean = { true }): List<EdgeId> {
    fun extend(at: VertexId, seen: Set<VertexId>, left: Int): List<EdgeId>? {
        if (left == 0) return emptyList()
        for (edge in edgesAt(at).filter(allowed)) {
            val next = edge.endpoints.first { it != at }
            if (next in seen) continue
            extend(next, seen + next, left - 1)?.let { return listOf(edge) + it }
        }
        return null
    }
    return checkNotNull(extend(start, setOf(start), length)) { "No hay camino de $length" }
}

fun GameState.play(command: GameCommand, rng: Rng = ScriptedRng()): GameState = playFull(command, rng).state

fun GameState.playFull(command: GameCommand, rng: Rng = ScriptedRng()): CommandResult.Accepted =
    assertIs<CommandResult.Accepted>(GameEngine.apply(this, command, rng), "Se rechazó $command")

/** Los estados no se pueden modificar y el azar vacío falla si se usa: un rechazo no cambia nada. */
fun GameState.assertRejected(reason: RejectReason, command: GameCommand) =
    assertEquals<CommandResult>(CommandResult.Rejected(reason), GameEngine.apply(this, command, ScriptedRng()))
