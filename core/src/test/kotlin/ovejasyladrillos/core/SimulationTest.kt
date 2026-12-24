package ovejasyladrillos.core

import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Partidas enteras con jugadores al azar. Si algo falla, el mensaje trae la semilla para repetirla. */
class SimulationTest {
    @ParameterizedTest
    @ValueSource(ints = [0, 1, 2, 3, 4, 5, 6, 7])
    fun `mil partidas terminan sin jugadas rechazadas y con las cuentas en orden`(group: Int) {
        for (seed in group * 125L until (group + 1) * 125L) {
            var (state, rng) = mixedGame(seed)
            val player = RandomPlayer(SeededRng(seed + 1_000_000))
            while (state.winner == null) {
                val command = player.nextCommand(state)
                val result = GameEngine.apply(state, command, rng)
                assertIs<CommandResult.Accepted>(result, "Semilla $seed, turno ${state.turnId}: $command -> $result")
                val message = "Semilla $seed, turno ${state.turnId}, $command"
                assertCardsAddUp(result.state, message)
                if (result.state.roads != state.roads || result.state.buildings != state.buildings) {
                    assertBoardIsValid(result.state, message)
                }
                state = result.state
                // De a dos, jugando al azar, alguna pasa los 10.000 turnos. Entre compus no llegan a 100.
                assertTrue(state.turnId < 50_000, "Semilla $seed: la partida no termina")
            }
            assertEquals(state.activePlayer, state.winner)
        }
    }

    @Test
    fun `una jugada rechazada no gasta azar`() {
        var rejected = 0
        for (seed in 0L until 40L) {
            var (state, rng) = mixedGame(seed)
            val player = RandomPlayer(SeededRng(seed))
            var previous: GameCommand? = null
            while (state.winner == null) {
                val command = player.nextCommand(state)
                // Repetir la jugada anterior, o hacerla en nombre de otro, casi nunca vale.
                listOfNotNull(previous, GameCommand.RollDice((state.activePlayer + 1) % 3)).forEach { bad ->
                    val probe = SeededRng(rng.state)
                    if (GameEngine.apply(state, bad, probe) is CommandResult.Rejected) {
                        rejected++
                        assertEquals(rng.state, probe.state, "Semilla $seed: $bad")
                    }
                }
                state = assertIs<CommandResult.Accepted>(GameEngine.apply(state, command, rng)).state
                previous = command
            }
        }
        assertTrue(rejected > 1_000)
    }

    @Test
    fun `una partida guardada y retomada en cada jugada termina igual`() {
        for (seed in 0L until 8L) {
            var (state, rng) = mixedGame(seed)
            var saved = SavedGame(state, rng.state).toJson()
            val player = RandomPlayer(SeededRng(seed))
            while (state.winner == null) {
                val command = player.nextCommand(state)
                state = assertIs<CommandResult.Accepted>(GameEngine.apply(state, command, rng)).state

                val loaded = SavedGame.fromJson(saved)
                val loadedRng = SeededRng(loaded.rngState)
                val resumed = assertIs<CommandResult.Accepted>(GameEngine.apply(loaded.state, command, loadedRng)).state
                saved = SavedGame(resumed, loadedRng.state).toJson()
                assertEquals(state, resumed, "Semilla $seed")
            }
        }
    }
}

fun assertCardsAddUp(state: GameState, message: String) {
    val total = state.players.fold(state.bank) { sum, player -> sum + player.hand }
    assertEquals(ResourceCounts.build { Rules.CARDS_PER_RESOURCE }, total, message)

    assertTrue(state.tokensLeft >= 0 && state.players.all { it.tokens >= 0 }, message)

    val devCards = state.devDeck + state.usedProgressCards + state.players.flatMap { player ->
        player.allDevCards + List(player.playedKnights) { DevCard.KNIGHT }
    }
    assertEquals(Rules.DEV_DECK.sorted(), devCards.sorted(), message)
}

fun assertBoardIsValid(state: GameState, message: String) {
    for (player in state.owners) {
        assertTrue(state.settlementsLeft(player) >= 0, message)
        assertTrue(state.citiesLeft(player) >= 0, message)
        assertTrue(state.roadsLeft(player) >= 0, message)
    }
    assertTrue(state.buildings.keys.none { v -> state.board.neighborsOf(v).any { it in state.buildings } }, message)
    state.longestRoadHolder?.let { holder ->
        val lengths = state.owners.map(state::longestRoad)
        assertTrue(lengths[holder] >= 5 && lengths[holder] == lengths.max(), message)
    }
}

/** Mezcla los dos tableros, los dos tipos de dados, de 2 a 4 jugadores y las reglas caseras. */
fun mixedGame(seed: Long): Pair<GameState, SeededRng> {
    val rng = SeededRng(seed)
    val config = GameConfig(
        BoardType.entries[(seed % 2).toInt()],
        DiceMode.entries[(seed / 2 % 2).toInt()],
        friendlyRobber = seed / 12 % 2 == 1L,
        delayedRobber = seed / 24 % 2 == 1L,
    )
    val players = 2 + (seed / 4 % 3).toInt()
    return GameEngine.newGame(config, List(players) { "j$it" }, rng) to rng
}
