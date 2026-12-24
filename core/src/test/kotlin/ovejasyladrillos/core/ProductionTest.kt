package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals

class ProductionTest {
    // Con 4 producen el pasto (1,-1) y el campo (0,1); con 3, el bosque (1,0) y la montaña (-1,1).
    private val wool = Hex(1, -1)
    private val grain = Hex(0, 1)

    @Test
    fun `M07 cobran todos segun sus edificios aunque no sea su turno`() {
        val state = midGame().beforeRoll()
            .settlement(0, wool.vertices[0])
            .city(1, wool.vertices[2])
            .settlement(1, wool.vertices[4])
            .play(GameCommand.RollDice(0), dice(1, 3))
        assertEquals(cards(wool = 1), state.hand(0))
        assertEquals(cards(wool = 3), state.hand(1))
        assertEquals(ResourceCounts.NONE, state.hand(2))
        assertEquals(15, state.bank.wool)
    }

    @Test
    fun `M08 el ladron frena su hexagono y ningun otro`() {
        val state = midGame().beforeRoll().copy(robber = Hex(1, 0))
            .city(0, Hex(1, 0).vertices[1])
            .settlement(1, Hex(-1, 1).vertices[4])
            .play(GameCommand.RollDice(0), dice(1, 2))
        assertEquals(ResourceCounts.NONE, state.hand(0))
        assertEquals(cards(ore = 1), state.hand(1))
    }

    @Test
    fun `M09 si la banca no alcanza para varios nadie cobra ese recurso`() {
        val result = midGame().beforeRoll()
            .give(2, cards(wool = 18))
            .settlement(0, wool.vertices[0], grain.vertices[3])
            .settlement(1, wool.vertices[2])
            .playFull(GameCommand.RollDice(0), dice(2, 2))
        assertEquals(cards(grain = 1), result.state.hand(0))
        assertEquals(ResourceCounts.NONE, result.state.hand(1))
        assertEquals(1, result.state.bank.wool)
        assertEquals(
            GameEvent.ResourcesProduced(
                mapOf(0 to cards(grain = 1)),
                setOf(Resource.WOOL),
                result.state.board.tiles.map { it.hex }.filter { it == wool || it == grain }.map { hex -> HexProduction(hex, if (hex == grain) mapOf(0 to cards(grain = 1)) else emptyMap()) },
            ),
            result.events.last(),
        )
    }

    @Test
    fun `M09 si cobra uno solo se lleva lo que queda`() {
        val state = midGame().beforeRoll()
            .give(2, cards(wool = 18))
            .city(1, wool.vertices[2])
            .settlement(1, wool.vertices[4])
            .play(GameCommand.RollDice(0), dice(2, 2))
        assertEquals(cards(wool = 1), state.hand(1))
        assertEquals(0, state.bank.wool)
    }

    @Test
    fun `el cobro dice de que hexagono sale cada carta`() {
        val result = midGame().beforeRoll()
            .city(0, wool.vertices[0])
            .settlement(0, grain.vertices[3])
            .settlement(1, wool.vertices[2])
            .playFull(GameCommand.RollDice(0), dice(2, 2))
        assertEquals(
            mapOf(wool to mapOf(0 to cards(wool = 2), 1 to cards(wool = 1)), grain to mapOf(0 to cards(grain = 1))),
            result.sources(),
        )
    }

    @Test
    fun `si la banca no alcanza salen solo las cartas que se pagan`() {
        val result = midGame().beforeRoll()
            .give(2, cards(wool = 18))
            .city(1, wool.vertices[2])
            .playFull(GameCommand.RollDice(0), dice(2, 2))
        assertEquals(mapOf(1 to cards(wool = 1)), result.sources()[wool])
    }

    @Test
    fun `el hexagono del ladron no figura y los que no le dan a nadie si`() {
        val result = midGame().beforeRoll().copy(robber = wool).playFull(GameCommand.RollDice(0), dice(2, 2))
        assertEquals(mapOf(grain to emptyMap()), result.sources())
    }

    private fun CommandResult.Accepted.sources() =
        events.filterIsInstance<GameEvent.ResourcesProduced>().single().sources.associate { it.hex to it.gains }

    @Test
    fun `M10 el mazo de dados tiene las 36 combinaciones`() {
        val deck = GameEngine.newGame(GameConfig(diceMode = DiceMode.DECK), listOf("a", "b", "c"), SeededRng(3)).diceDeck
        assertEquals(36, deck.distinct().size)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 5, 4, 3, 2, 1), (2..12).map { sum -> deck.count { it.sum == sum } })
    }

    @Test
    fun `M10 el mazo se vuelve a mezclar cuando quedan 5`() {
        val config = GameConfig(BoardType.BEGINNER, DiceMode.DECK)
        val six = midGame().beforeRoll().copy(config = config, diceDeck = List(6) { DiceRoll(1, 1) })
        val five = six.play(GameCommand.RollDice(0))
        assertEquals(5, five.diceDeck.size)

        val reshuffled = five.beforeRoll().play(GameCommand.RollDice(0), SeededRng(5))
        assertEquals(35, reshuffled.diceDeck.size)
        assertEquals(35, reshuffled.diceDeck.distinct().size)
    }

    @Test
    fun `se tira una sola vez por turno`() {
        midGame().assertRejected(RejectReason.ALREADY_ROLLED, GameCommand.RollDice(0))
        midGame().beforeRoll().assertRejected(RejectReason.MUST_ROLL_FIRST, GameCommand.EndTurn(0))
    }
}
