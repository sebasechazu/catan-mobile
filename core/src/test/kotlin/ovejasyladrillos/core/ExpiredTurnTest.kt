package ovejasyladrillos.core

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ExpiredTurnTest {
    private val away = Hex(1, 0)

    private fun GameState.expire(rng: Rng = ScriptedRng()) =
        assertIs<CommandResult.Accepted>(GameEngine.expire(this, rng), "No se pudo vencer en $phase")

    private inline fun <reified T : GameEvent> CommandResult.Accepted.count() = events.count { it is T }

    @Test
    fun `M40 si no tiro, la compu tira, se pierde una carta y sigue el proximo`() {
        // Alcanza para un poblado, pero la compu no construye.
        val hand = cards(wood = 1, brick = 1, wool = 1, grain = 1)
        val done = midGame().beforeRoll().give(0, hand).expire(ScriptedRng(0, 1, 2))
        assertEquals(
            listOf(
                GameEvent.TurnExpired(0),
                GameEvent.DiceRolled(0, DiceRoll(1, 2)),
                GameEvent.ResourcesProduced(emptyMap(), sources = done.events.filterIsInstance<GameEvent.ResourcesProduced>().single().sources),
                GameEvent.CardLost(0, Resource.WOOL),
                GameEvent.TurnStarted(1, 2),
            ),
            done.events,
        )
        assertEquals(hand - cards(wool = 1), done.state.hand(0))
        assertEquals(1, done.state.activePlayer)
        assertFalse(done.state.turnExpired)
        assertCardsAddUp(done.state, "Turno vencido")
    }

    @Test
    fun `M40 si ya habia tirado no se tira de nuevo y sin cartas no se pierde nada`() {
        val withCard = midGame().give(0, cards(ore = 1)).expire(ScriptedRng(0))
        assertEquals(0, withCard.count<GameEvent.DiceRolled>())
        assertEquals(ResourceCounts.NONE, withCard.state.hand(0))

        val empty = midGame().expire()
        assertEquals(0, empty.count<GameEvent.CardLost>())
        assertEquals(1, empty.state.activePlayer)
    }

    @Test
    fun `M40 una oferta abierta se cierra con el turno`() {
        val offered = midGame().give(0, cards(ore = 1))
            .play(GameCommand.OfferTrade(0, cards(ore = 1), cards(wood = 1), setOf(1, 2)))
        val done = offered.expire(ScriptedRng(0))
        assertEquals(null, done.state.tradeOffer)
        assertTrue(GameEvent.TradeClosed(1, TradeCloseReason.TURN_ENDED) in done.events)
    }

    @Test
    fun `M40 con un 7 el turno termina recien cuando descartan los demas`() {
        val start = midGame().beforeRoll().copy(robber = away)
            .settlement(1, away.vertices[0])
            .give(0, cards(wood = 8))
            .give(1, cards(brick = 9))
        // El activo descarta 4 al azar en el momento.
        val rolled = start.expire(ScriptedRng(2, 3, 0, 0, 0, 0)).state
        assertEquals(Phase.Discard(mapOf(1 to 4)), rolled.phase)
        assertEquals(cards(wood = 4), rolled.hand(0))
        assertEquals(setOf(1), rolled.waitingFor)
        assertEquals(0, rolled.activePlayer)

        val done = rolled.playFull(GameCommand.Discard(1, cards(brick = 4)), ScriptedRng(0))
        assertEquals(done.state.board.desert, done.state.robber)
        assertEquals(0, done.count<GameEvent.CardStolen>())
        assertEquals(cards(wood = 3), done.state.hand(0))
        assertEquals(cards(brick = 5), done.state.hand(1))
        assertEquals(1, done.state.activePlayer)
        assertEquals(Phase.Turn, done.state.phase)

        // Si tampoco descartan a tiempo, se descarta al azar y termina igual.
        val both = rolled.expire(SeededRng(1))
        assertEquals(cards(brick = 5), both.state.hand(1))
        assertEquals(1, both.state.activePlayer)
        assertEquals(0, both.count<GameEvent.TurnExpired>())
    }

    @Test
    fun `M40 si vence solo el descarte, el activo sigue con su turno`() {
        val rolled = midGame().beforeRoll().give(1, cards(brick = 9)).give(0, cards(wood = 2))
            .play(GameCommand.RollDice(0), dice(3, 4))
        val done = rolled.expire(SeededRng(1)).state
        assertEquals(Phase.MoveRobber, done.phase)
        assertEquals(0, done.activePlayer)
        assertEquals(cards(wood = 2), done.hand(0))
        assertEquals(5, done.hand(1).total)
    }

    @Test
    fun `M40 el ladron pendiente va al desierto sin robar, o se queda ahi`() {
        val state = midGame().copy(robber = away, phase = Phase.MoveRobber)
            .settlement(1, midGame().board.desert.vertices[0]).give(1, cards(ore = 1))
        val done = state.expire()
        assertEquals(state.board.desert, done.state.robber)
        assertEquals(cards(ore = 1), done.state.hand(1))
        assertEquals(1, done.count<GameEvent.RobberMoved>())

        assertEquals(0, state.copy(robber = state.board.desert).expire().count<GameEvent.RobberMoved>())
    }

    @Test
    fun `M40 un Caballero o unas carreteras a medias antes de tirar se cierran y despues se tira`() {
        for (phase in listOf(Phase.MoveRobber, Phase.RoadBuilding(2))) {
            val done = midGame().beforeRoll().copy(robber = away, phase = phase).expire(dice(1, 2))
            assertEquals(1, done.count<GameEvent.DiceRolled>())
            assertEquals(0, done.count<GameEvent.RoadBuilt>())
            assertEquals(1, done.state.activePlayer)
        }
    }

    @Test
    fun `M40 de a dos se hacen las tiradas que faltan`() {
        val none = midGame(2).beforeRoll().expire(ScriptedRng(0, 1, 1, 1))
        assertEquals(2, none.count<GameEvent.DiceRolled>())
        assertEquals(1, none.state.activePlayer)

        val one = midGame(2).beforeRoll().copy(firstRoll = 3).expire(ScriptedRng(1, 1))
        assertEquals(1, one.count<GameEvent.DiceRolled>())

        // Un 7 en la primera, con descarte ajeno: al terminar falta la segunda.
        val seven = midGame(2).beforeRoll().give(1, cards(wood = 8)).expire(ScriptedRng(2, 3)).state
        assertEquals(Phase.Discard(mapOf(1 to 4)), seven.phase)
        val done = seven.playFull(GameCommand.Discard(1, cards(wood = 4)), ScriptedRng(1, 1))
        assertEquals(1, done.count<GameEvent.DiceRolled>())
        assertEquals(1, done.state.activePlayer)
    }

    @Test
    fun `M40 de a dos se cierran la pieza neutral y el comercio forzado`() {
        val road = midGame(2).copy(phase = Phase.PlaceNeutral(NeutralPiece.ROAD, freeRoads = 1)).expire(SeededRng(3))
        assertEquals(1, road.count<GameEvent.NeutralRoadPlaced>())
        assertEquals(0, road.count<GameEvent.RoadBuilt>())
        assertEquals(1, road.state.activePlayer)

        val settlement = midGame(2).copy(phase = Phase.PlaceNeutral(NeutralPiece.SETTLEMENT)).expire(SeededRng(3))
        assertEquals(1, settlement.count<GameEvent.NeutralSettlementPlaced>())
        assertBoardIsValid(settlement.state, "Poblado neutral al azar")

        val trade = midGame(2).give(0, cards(ore = 3)).copy(phase = Phase.ForcedTrade).expire(ScriptedRng(0, 0, 0))
        assertEquals(cards(ore = 2), trade.state.hand(1))
        // Quedaba una, y es la que se pierde por el vencimiento.
        assertEquals(ResourceCounts.NONE, trade.state.hand(0))
    }

    @Test
    fun `M41 la colocacion vencida va a un lugar valido de bajo puntaje`() {
        for (seed in 0L until 60L) {
            var (state, rng) = mixedGame(seed)
            while (state.phase is Phase.SetupSettlement) {
                val pips = { v: VertexId -> state.board.tilesAt(v).sumOf { BotPlans.pips(it.number) } }
                val spots = state.settlementSpots(state.activePlayer).map(pips).sorted()
                val done = state.expire(rng)
                val placed = done.events.filterIsInstance<GameEvent.SettlementBuilt>().single()
                assertEquals(state.activePlayer, placed.player)
                assertTrue(pips(placed.vertex) <= spots[spots.size / 2], "Semilla $seed")
                assertEquals(1, done.count<GameEvent.RoadBuilt>())
                assertEquals(0, done.count<GameEvent.CardLost>())
                state = done.state
                assertBoardIsValid(state, "Semilla $seed")
                assertCardsAddUp(state, "Semilla $seed")
            }
            assertEquals(Phase.Turn, state.phase)
            assertEquals(0, state.activePlayer)
        }
    }

    @Test
    fun `M41 si ya puso el poblado, la compu pone solo el camino`() {
        val start = GameEngine.newGame(GameConfig(), listOf("a", "b", "c"), SeededRng(5))
        val placed = start.play(GameCommand.BuildSettlement(0, start.settlementSpots(0).first()))
        val done = placed.expire(SeededRng(1))
        assertEquals(0, done.count<GameEvent.SettlementBuilt>())
        assertEquals(1, done.count<GameEvent.RoadBuilt>())
        assertEquals(1, done.state.activePlayer)
    }

    @Test
    fun `una partida terminada no vence`() {
        assertEquals<CommandResult>(
            CommandResult.Rejected(RejectReason.GAME_OVER),
            GameEngine.expire(midGame().copy(phase = Phase.GameOver(0)), ScriptedRng()),
        )
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 1, 2, 3, 4, 5, 6, 7])
    fun `los vencimientos en cualquier momento no rompen la partida`(group: Int) {
        val phases = mutableSetOf<String>()
        for (seed in group * 25L until (group + 1) * 25L) {
            var (state, rng) = mixedGame(seed)
            val chance = SeededRng(seed + 7)
            val player = RandomPlayer(SeededRng(seed + 1_000_000))
            var steps = 0
            while (state.winner == null && steps++ < 1_500) {
                val expires = chance.nextInt(8) == 0
                val result = if (expires) {
                    phases += state.phase::class.simpleName!!
                    GameEngine.expire(state, rng)
                } else {
                    GameEngine.apply(state, player.nextCommand(state), rng)
                }
                val message = "Semilla $seed, ${state.phase}, vence: $expires"
                val next = assertIs<CommandResult.Accepted>(result, message)
                assertTrue(next.count<GameEvent.GameWon>() <= 1, message)
                assertCardsAddUp(next.state, message)
                if (next.state.roads != state.roads || next.state.buildings != state.buildings) {
                    assertBoardIsValid(next.state, message)
                }
                assertFalse(next.state.turnExpired && next.state.phase !is Phase.Discard, message)
                state = next.state
            }
        }
        assertEquals(
            setOf("SetupSettlement", "SetupRoad", "Turn", "Discard", "MoveRobber", "RoadBuilding", "PlaceNeutral", "ForcedTrade"),
            phases,
        )
    }

    @Test
    fun `M42 a la tercera vez seguida lo reemplaza la compu`() {
        var state = midGame()
        fun missed() = state.players[0].missedTurns
        fun again() { state = state.copy(activePlayer = 0, phase = Phase.Turn, hasRolled = true) }
        repeat(2) { i ->
            val done = state.expire()
            assertEquals(0, done.count<GameEvent.PlayerReplaced>())
            state = done.state
            assertEquals(i + 1, missed())
            again()
        }
        // Terminar a tiempo vuelve la cuenta a cero.
        state = state.play(GameCommand.EndTurn(0))
        assertEquals(0, missed())
        repeat(2) { again(); state = state.expire().state }
        again()
        val last = state.expire()
        assertEquals(listOf(GameEvent.PlayerReplaced(0, abandoned = false)), last.events.filterIsInstance<GameEvent.PlayerReplaced>())
        assertTrue(last.state.players[0].isReplaced)
        assertEquals(1, last.state.activePlayer)
    }

    @Test
    fun `M42 no contestar un descarte ajeno no suma, y colocar a tiempo vuelve a cero`() {
        val discarding = midGame().give(1, cards(brick = 9)).copy(phase = Phase.Discard(mapOf(1 to 4)))
        assertEquals(0, discarding.expire(ScriptedRng(0, 0, 0, 0)).state.players[1].missedTurns)

        val start = GameEngine.newGame(GameConfig(), listOf("a", "b", "c"), SeededRng(1))
        val late = start.copy(players = start.players.map { it.copy(missedTurns = 2) })
        val settled = late.play(GameCommand.BuildSettlement(0, late.settlementSpots(0).first()))
        assertEquals(2, settled.players[0].missedTurns)
        assertEquals(0, settled.play(GameCommand.BuildRoad(0, settled.roadSpots(0).first())).players[0].missedTurns)
        assertTrue(late.expire(SeededRng(1)).state.players[0].isReplaced)
    }

    @Test
    fun `abandonar deja el lugar como estaba, una sola vez`() {
        val state = midGame().give(1, cards(ore = 2))
        val gone = assertIs<CommandResult.Accepted>(GameEngine.abandon(state, 1, ScriptedRng()))
        assertEquals(listOf<GameEvent>(GameEvent.PlayerReplaced(1, abandoned = true)), gone.events)
        assertEquals(cards(ore = 2), gone.state.hand(1))
        assertEquals(state.stateVersion + 1, gone.state.stateVersion)
        assertIs<CommandResult.Rejected>(GameEngine.abandon(gone.state, 1, ScriptedRng()))
        // La compu lo juega viendo sus cartas; quien se fue no las ve más.
        assertEquals(cards(ore = 2), gone.state.viewFor(1).hand)
        assertEquals(ResourceCounts.NONE, gone.state.spectatorViewFrom(1).hand)
        assertEquals(2, gone.state.spectatorViewFrom(1).players[1].handSize)
    }
}
