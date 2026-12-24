package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Duelo en la isla: los jugadores son 0 y 1, y los neutrales 2 y 3. */
class DuelTest {
    private val start = GameEngine.newGame(GameConfig(BoardType.BEGINNER), listOf("a", "b"), SeededRng(1))
    private val duel = midGame(2)
    private val board = duel.board

    /** Un hexágono lejos de los dos poblados neutrales. */
    private val home = Hex(-1, 0)
    private val inland = home.vertices.first { v ->
        !board.isCoastal(v) && board.desert !in v.hexes && v !in duel.buildings && board.neighborsOf(v).none { it in duel.buildings }
    }

    private fun GameState.tokens(player: Int) = players[player].tokens

    private fun GameState.withTokens(player: Int, count: Int) = changePlayer(player) { it.copy(tokens = count) }

    private fun GameState.knights(player: Int, count: Int) = changePlayer(player) { it.copy(playedKnights = count) }

    private fun GameState.hexAwayFromDesert() = board.tiles.first { it.hex != board.desert && it.number != null }.hex

    // M33

    @Test
    fun `M33 los neutrales empiezan en los lugares del reglamento y cuentan para la distancia`() {
        for (type in BoardType.entries) {
            val state = GameEngine.newGame(GameConfig(type), listOf("a", "b"), SeededRng(7))
            val hexes = state.buildings.map { (vertex, building) -> building to vertex.hexes.toSet() }.toMap()
            val expected = mapOf(
                Building(2) to setOf(Hex(1, -2), Hex(0, -1), Hex(1, -1)),
                Building(3) to setOf(Hex(-1, 2), Hex(-1, 1), Hex(0, 1)),
            )
            assertEquals(expected, hexes)
            assertEquals(Phase.SetupSettlement(0), state.phase)
        }
        val neutral = start.buildings.keys.first()
        for (vertex in board.neighborsOf(neutral) + neutral) {
            start.assertRejected(RejectReason.INVALID_PLACE, GameCommand.BuildSettlement(0, vertex))
        }
    }

    @Test
    fun `M33 un camino propio da uno neutral, conectado a ese mismo neutral`() {
        val built = duel.settlement(0, inland).give(0, Rules.ROAD_COST)
            .play(GameCommand.BuildRoad(0, board.edgesAt(inland).first()))
        assertEquals(Phase.PlaceNeutral(NeutralPiece.ROAD), built.phase)
        assertEquals(setOf(0), built.waitingFor)
        val (second, third) = built.neutrals.map { n -> built.buildings.entries.first { it.value.owner == n }.key }
        val edge = board.edgesAt(second).first()
        built.assertRejected(RejectReason.INVALID_PLACE, GameCommand.PlaceNeutralRoad(0, 2, board.edgesAt(third).first()))
        built.assertRejected(RejectReason.INVALID_RECIPIENT, GameCommand.PlaceNeutralRoad(0, 1, edge))
        built.assertRejected(RejectReason.NOT_YOUR_TURN, GameCommand.PlaceNeutralRoad(1, 2, edge))
        built.assertRejected(RejectReason.WRONG_PHASE, GameCommand.PlaceNeutralSettlement(0, 2, home.vertices[0]))
        built.assertRejected(RejectReason.WRONG_PHASE, GameCommand.EndTurn(0))

        val placed = built.play(GameCommand.PlaceNeutralRoad(0, 2, edge))
        assertEquals(2, placed.roads[edge])
        assertEquals(Phase.Turn, placed.phase)
        assertEquals(ResourceCounts.NONE, placed.hand(0))
    }

    private fun GameState.buildInland() = road(0, board.edgesAt(inland).first()).give(0, Rules.SETTLEMENT_COST)
        .play(GameCommand.BuildSettlement(0, inland))

    @Test
    fun `M33 un poblado propio da uno neutral en cualquier lugar libre`() {
        val built = duel.buildInland()
        assertEquals(Phase.PlaceNeutral(NeutralPiece.SETTLEMENT), built.phase)
        built.assertRejected(RejectReason.INVALID_PLACE, GameCommand.PlaceNeutralSettlement(0, 3, board.neighborsOf(inland).first()))
        val spot = built.neutralSettlementSpots(3).first { v -> board.edgesAt(v).none { it in built.roads } }
        val placed = built.play(GameCommand.PlaceNeutralSettlement(0, 3, spot))
        assertEquals(Building(3), placed.buildings[spot])
        assertEquals(Phase.Turn, placed.phase)
        assertEquals(listOf(5, 5), placed.players.map { it.tokens })
    }

    @Test
    fun `M33 una ciudad y comprar una carta no dan nada`() {
        val city = duel.settlement(0, inland).give(0, Rules.CITY_COST).play(GameCommand.BuildCity(0, inland))
        assertEquals(Phase.Turn, city.phase)
        assertEquals(Phase.Turn, city.give(0, Rules.DEV_CARD_COST).play(GameCommand.BuyDevCard(0)).phase)
    }

    @Test
    fun `M33 sin poblados neutrales va un camino, y sin nada el turno sigue`() {
        // Fuera de la isla: solo importa que las piezas ya están usadas.
        fun far(i: Int) = VertexId(100 + i * 5, 0, VertexId.Tip.N)
        val noSettlements = duel.settlement(2, *Array(4) { far(it) }).settlement(3, *Array(4) { far(10 + it) })
        val road = noSettlements.buildInland()
        assertEquals(Phase.PlaceNeutral(NeutralPiece.ROAD), road.phase)

        val used = List(30) { EdgeId(100 + it, 50, EdgeId.Side.E) }
        val nothing = noSettlements.road(2, used.take(15)).road(3, used.drop(15)).buildInland()
        assertEquals(Phase.Turn, nothing.phase)
    }

    @Test
    fun `M33 cada camino de Construccion de carreteras da uno neutral`() {
        var state = duel.settlement(0, inland).giveDev(0, DevCard.ROAD_BUILDING).play(GameCommand.PlayRoadBuilding(0))
        for (left in listOf(1, 0)) {
            state = state.play(GameCommand.BuildRoad(0, state.roadSpots(0).first()))
            assertEquals(Phase.PlaceNeutral(NeutralPiece.ROAD, freeRoads = left), state.phase)
            state = state.play(GameCommand.PlaceNeutralRoad(0, 3, state.neutralRoadSpots(3).first()))
        }
        assertEquals(Phase.Turn, state.phase)
        assertEquals(listOf(2, 2), listOf(0, 3).map { p -> state.roads.values.count { it == p } })
    }

    @Test
    fun `M33 un neutral puede tener la Gran Ruta y nunca cobra`() {
        val from = duel.buildings.entries.first { it.value.owner == 2 }.key
        val path = board.path(from, 5)
        val state = duel.road(2, path.take(4)).copy(phase = Phase.PlaceNeutral(NeutralPiece.ROAD))
            .play(GameCommand.PlaceNeutralRoad(0, 2, path[4]))
        assertEquals(2, state.longestRoadHolder)
        assertEquals(0, state.visiblePoints(0))

        // En los tres hexágonos de un neutral no cobra nadie.
        val tile = board.tilesAt(from).first { it.number != null }
        val first = (1..6).first { tile.number!! - it in 1..6 }
        val produced = duel.beforeRoll().playFull(GameCommand.RollDice(0), dice(first, tile.number!! - first))
        assertEquals(emptyMap(), produced.events.filterIsInstance<GameEvent.ResourcesProduced>().single().gains)
        assertEquals(duel.bank, produced.state.bank)
    }

    @Test
    fun `M33 a un neutral no se le puede robar`() {
        val hex = duel.buildings.entries.first { it.value.owner == 2 }.key.hexes.first { it != board.desert }
        val state = duel.copy(phase = Phase.MoveRobber)
        assertEquals(emptySet(), state.robberVictims(0, hex))
        state.assertRejected(RejectReason.INVALID_VICTIM, GameCommand.MoveRobber(0, hex, 2))
        assertEquals(Phase.Turn, state.play(GameCommand.MoveRobber(0, hex)).phase)
    }

    // M34

    @Test
    fun `M34 se tira dos veces y las dos producen`() {
        val sheep = board.tiles.first { it.number == 4 && it.terrain == Terrain.WOOL }.hex
        val ten = board.tiles.first { it.number == 10 }
        val base = duel.beforeRoll().copy(buildings = emptyMap())
            .settlement(0, sheep.vertices[0]).settlement(1, ten.hex.vertices[3])
        val once = base.play(GameCommand.RollDice(0), dice(1, 3))
        assertEquals(4, once.firstRoll)
        assertEquals(1, once.hand(0).wool)
        once.assertRejected(RejectReason.MUST_ROLL_FIRST, GameCommand.EndTurn(0))

        val twice = once.play(GameCommand.RollDice(0), dice(5, 5))
        assertTrue(twice.hasRolled)
        assertEquals(once.hand(1).total + 1, twice.hand(1).total)
        twice.assertRejected(RejectReason.ALREADY_ROLLED, GameCommand.RollDice(0))
        val next = twice.play(GameCommand.EndTurn(0))
        assertNull(next.firstRoll)
        assertEquals(false, next.hasRolled)
    }

    @Test
    fun `M34 un 7 en la primera se resuelve antes de la segunda`() {
        val seven = duel.beforeRoll().give(1, cards(ore = 8)).play(GameCommand.RollDice(0), dice(3, 4))
        seven.assertRejected(RejectReason.WRONG_PHASE, GameCommand.RollDice(0))
        val moving = seven.play(GameCommand.Discard(1, cards(ore = 4)))
        moving.assertRejected(RejectReason.WRONG_PHASE, GameCommand.RollDice(0))
        val moved = moving.play(GameCommand.MoveRobber(0, home))
        assertTrue(moved.play(GameCommand.RollDice(0), dice(1, 1)).hasRolled)
    }

    @Test
    fun `M34 un numero repetido se tira de nuevo y no produce`() {
        val sheep = board.tiles.first { it.number == 4 && it.terrain == Terrain.WOOL }.hex
        val once = duel.beforeRoll().settlement(0, sheep.vertices[0]).play(GameCommand.RollDice(0), dice(1, 3))
        // Sale otro 4, distinto, y después un 12.
        val result = once.playFull(GameCommand.RollDice(0), ScriptedRng(1, 1, 5, 5))
        assertEquals(once.hand(0).wool, result.state.hand(0).wool)
        assertEquals(listOf(GameEvent.RollRepeated(0, DiceRoll(2, 2)), GameEvent.DiceRolled(0, DiceRoll(6, 6))), result.events.take(2))
    }

    @Test
    fun `M34 con mazo la carta repetida queda usada y cuenta para volver a mezclar`() {
        val deck = List(6) { DiceRoll(1, 1) } + DiceRoll(1, 2)
        val state = duel.beforeRoll().copy(config = GameConfig(BoardType.BEGINNER, DiceMode.DECK), diceDeck = deck)
        val once = state.play(GameCommand.RollDice(0))
        assertEquals(6, once.diceDeck.size)
        // Se aparta un 2, quedan 5 y hay que mezclar las 36 antes de sacar otra.
        val twice = once.playFull(GameCommand.RollDice(0), SeededRng(5))
        val repeated = twice.events.count { it is GameEvent.RollRepeated }
        assertTrue(repeated >= 1)
        assertEquals(36 - repeated, twice.state.diceDeck.size)
    }

    // M35

    @Test
    fun `M35 se arranca con 5 y los poblados en la costa o el desierto dan mas`() {
        assertEquals(listOf(5, 5), start.players.map { it.tokens })
        assertEquals(10, start.tokensLeft)
        assertEquals(listOf(0, 0, 0), midGame(3).players.map { it.tokens })

        val free = start.settlementSpots(0)
        fun tokensAt(state: GameState, vertex: VertexId) = state.play(GameCommand.BuildSettlement(0, vertex)).tokens(0)
        val desert = board.desert
        assertEquals(5, tokensAt(start, inland))
        assertEquals(6, tokensAt(start, free.first { board.isCoastal(it) && desert !in it.hexes }))
        assertEquals(7, tokensAt(start, free.first { !board.isCoastal(it) && desert in it.hexes }))

        // El desierto en una esquina: hay vértices que tocan las dos cosas.
        val corner = board.copy(tiles = board.tiles.map { tile ->
            when (tile.hex) {
                desert -> HexTile(desert, Terrain.ORE, 3)
                Hex(-2, 0) -> HexTile(tile.hex, Terrain.DESERT, null)
                else -> tile
            }
        })
        val both = start.copy(board = corner)
        val vertex = both.settlementSpots(0).first { corner.isCoastal(it) && corner.desert in it.hexes }
        assertEquals(8, tokensAt(both, vertex))
        assertEquals(6, tokensAt(both.withTokens(1, 14), vertex), "quedaba 1 sola")
    }

    @Test
    fun `M35 un poblado durante la partida tambien da fichas`() {
        val coast = home.neighbors.flatMap { it.vertices }.first { it in duel.settlementSpots(2) && board.isCoastal(it) && board.desert !in it.hexes }
        val state = duel.road(0, board.edgesAt(coast).first()).give(0, Rules.SETTLEMENT_COST)
            .play(GameCommand.BuildSettlement(0, coast))
        assertEquals(6, state.tokens(0))
    }

    @Test
    fun `M35 mandar el ladron al desierto cuesta 1, o 2 si va ganando`() {
        val away = duel.copy(robber = duel.hexAwayFromDesert())
        val even = away.play(GameCommand.SendRobberToDesert(0))
        assertEquals(4, even.tokens(0))
        assertEquals(board.desert, even.robber)
        assertEquals(4, away.settlement(1, inland).play(GameCommand.SendRobberToDesert(0)).tokens(0))

        val winning = away.settlement(0, inland)
        assertEquals(3, winning.play(GameCommand.SendRobberToDesert(0)).tokens(0))
        winning.withTokens(0, 1).assertRejected(RejectReason.NOT_ENOUGH_TOKENS, GameCommand.SendRobberToDesert(0))
        // Las cartas de punto ocultas no cuentan.
        assertEquals(4, away.giveDev(0, DevCard.VICTORY_POINT).play(GameCommand.SendRobberToDesert(0)).tokens(0))
    }

    @Test
    fun `M35 antes de tirar libera el hexagono y ya produce`() {
        val sheep = board.tiles.first { it.number == 4 && it.terrain == Terrain.WOOL }.hex
        val state = duel.beforeRoll().copy(robber = sheep, buildings = emptyMap()).settlement(0, sheep.vertices[0])
        assertEquals(0, state.play(GameCommand.RollDice(0), dice(2, 2)).hand(0).wool)
        val freed = state.play(GameCommand.SendRobberToDesert(0))
        assertEquals(1, freed.play(GameCommand.RollDice(0), dice(2, 2)).hand(0).wool)
    }

    @Test
    fun `M35 el comercio forzado saca 2 al azar y da 2 a eleccion`() {
        val state = duel.beforeRoll().give(0, cards(wood = 1)).give(1, cards(ore = 2, grain = 1))
        // Las del rival, en orden: cereal, mineral, mineral.
        val taken = state.play(GameCommand.ForceTrade(0), ScriptedRng(0, 1))
        assertEquals(cards(wood = 1, grain = 1, ore = 1), taken.hand(0))
        assertEquals(Phase.ForcedTrade, taken.phase)
        assertEquals(setOf(0), taken.waitingFor)
        taken.assertRejected(RejectReason.WRONG_PHASE, GameCommand.RollDice(0))
        taken.assertRejected(RejectReason.WRONG_AMOUNT, GameCommand.GiveCards(0, cards(wood = 1)))
        taken.assertRejected(RejectReason.NOT_ENOUGH_CARDS, GameCommand.GiveCards(0, cards(wood = 2)))

        val done = taken.play(GameCommand.GiveCards(0, cards(wood = 1, grain = 1)))
        assertEquals(cards(ore = 1), done.hand(0))
        assertEquals(cards(wood = 1, grain = 1, ore = 1), done.hand(1))
        assertEquals(4, done.tokens(0))
        // Una acción por turno; en el próximo se puede de nuevo.
        done.assertRejected(RejectReason.TOKENS_ALREADY_USED, GameCommand.ForceTrade(0))
        done.copy(robber = home).assertRejected(RejectReason.TOKENS_ALREADY_USED, GameCommand.SendRobberToDesert(0))
        assertEquals(false, done.copy(hasRolled = true).play(GameCommand.EndTurn(0)).hasUsedTokens)
    }

    @Test
    fun `M35 si al rival le queda una sola saca esa`() {
        val state = duel.give(0, cards(wood = 1)).give(1, cards(ore = 1))
        assertEquals(cards(wood = 1, ore = 1), state.play(GameCommand.ForceTrade(0), ScriptedRng(0)).hand(0))
        // Sin 2 cartas para dar después, no se puede.
        duel.give(1, cards(ore = 1)).assertRejected(RejectReason.NOT_ENOUGH_CARDS, GameCommand.ForceTrade(0))
        duel.give(0, cards(ore = 1)).assertRejected(RejectReason.NOT_ENOUGH_CARDS, GameCommand.ForceTrade(0))
    }

    @Test
    fun `M35 lo que no vale se rechaza`() {
        val rich = duel.give(0, cards(wood = 2)).give(1, cards(ore = 2))
        rich.assertRejected(RejectReason.NOT_YOUR_TURN, GameCommand.ForceTrade(1))
        rich.copy(phase = Phase.MoveRobber).assertRejected(RejectReason.WRONG_PHASE, GameCommand.ForceTrade(0))
        rich.copy(phase = Phase.Discard(mapOf(1 to 4))).assertRejected(RejectReason.WRONG_PHASE, GameCommand.ForceTrade(0))
        rich.withTokens(0, 0).assertRejected(RejectReason.NOT_ENOUGH_TOKENS, GameCommand.ForceTrade(0))
        rich.assertRejected(RejectReason.ROBBER_MUST_MOVE, GameCommand.SendRobberToDesert(0))
        midGame(3).assertRejected(RejectReason.ONLY_IN_DUEL, GameCommand.ForceTrade(0))
        midGame(3).knights(0, 1).assertRejected(RejectReason.ONLY_IN_DUEL, GameCommand.DiscardKnight(0))
    }

    @Test
    fun `una oferta abierta no traba el comercio forzado`() {
        val state = duel.give(0, cards(wood = 2)).give(1, cards(ore = 2))
            .play(GameCommand.OfferTrade(0, cards(wood = 1), cards(ore = 1), setOf(1)))
            .play(GameCommand.ForceTrade(0), ScriptedRng(0, 0))
        assertEquals(setOf(0), state.waitingFor)
        assertNull(Bot.nextCommand(state.viewFor(1)))
        assertIs<GameCommand.GiveCards>(Bot.nextCommand(state.viewFor(0)))
    }

    // M36

    @Test
    fun `M36 descartar un Caballero da 2 fichas, tambien antes de tirar`() {
        val state = duel.beforeRoll().knights(0, 2).play(GameCommand.DiscardKnight(0))
        assertEquals(7, state.tokens(0))
        assertEquals(1, state.players[0].playedKnights)
        state.assertRejected(RejectReason.KNIGHT_ALREADY_DISCARDED, GameCommand.DiscardKnight(0))
        duel.giveDev(0, DevCard.KNIGHT).assertRejected(RejectReason.NO_PLAYED_KNIGHT, GameCommand.DiscardKnight(0))
        duel.knights(1, 1).assertRejected(RejectReason.NOT_YOUR_TURN, GameCommand.DiscardKnight(1))
        duel.knights(0, 1).copy(phase = Phase.MoveRobber).assertRejected(RejectReason.WRONG_PHASE, GameCommand.DiscardKnight(0))
        assertEquals(6, duel.knights(0, 1).withTokens(0, 5).withTokens(1, 14).play(GameCommand.DiscardKnight(0)).tokens(0))
    }

    private fun armyAfterDiscard(own: Int, theirs: Int, holder: Int?) =
        duel.knights(0, own).knights(1, theirs).copy(largestArmyHolder = holder).play(GameCommand.DiscardKnight(0))

    @Test
    fun `M36 el Gran Ejercito se recalcula en el momento`() {
        assertEquals(0, armyAfterDiscard(5, 3, holder = 0).largestArmyHolder, "sigue primero")
        assertEquals(1, armyAfterDiscard(3, 3, holder = 0).largestArmyHolder, "pasa al rival")
        assertNull(armyAfterDiscard(3, 2, holder = 0).largestArmyHolder, "nadie llega a 3")
        assertEquals(1, armyAfterDiscard(3, 3, holder = 1).largestArmyHolder, "la tiene el rival")

        val tied = armyAfterDiscard(4, 3, holder = 0)
        assertNull(tied.largestArmyHolder, "empatan")
        val broken = tied.giveDev(0, DevCard.KNIGHT).play(GameCommand.PlayKnight(0))
        assertEquals(0, broken.largestArmyHolder, "se desempata")
    }
}
