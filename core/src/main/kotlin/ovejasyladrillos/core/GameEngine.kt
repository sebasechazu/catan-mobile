package ovejasyladrillos.core

import ovejasyladrillos.core.CommandResult.Accepted
import ovejasyladrillos.core.CommandResult.Rejected

/**
 * Las reglas del juego. No guarda nada: recibe un estado y un comando, y devuelve el estado nuevo
 * con lo que pasó. Con el mismo estado, comando y azar, el resultado es siempre el mismo.
 */
public object GameEngine {
    /** Empieza una partida. El orden de juego se sortea. */
    public fun newGame(config: GameConfig, playerIds: List<String>, rng: Rng): GameState {
        require(playerIds.size in Rules.PLAYER_COUNTS) { "Cantidad de jugadores inválida: ${playerIds.size}" }
        require(playerIds.distinct().size == playerIds.size) { "Hay jugadores repetidos" }
        val board = when (config.boardType) {
            BoardType.RANDOM -> BoardFactory.random(rng)
            BoardType.BEGINNER -> BoardFactory.beginner()
        }
        val isDuel = playerIds.size == 2
        val tokens = if (isDuel) Rules.STARTING_TOKENS else 0
        val neutralSettlements = Rules.NEUTRAL_STARTS
            .mapIndexed { i, vertex -> vertex to Building(playerIds.size + i) }
            .toMap()
        return GameState(
            config = config,
            board = board,
            players = rng.shuffled(playerIds).map { PlayerState(it, tokens = tokens) },
            bank = ResourceCounts.build { Rules.CARDS_PER_RESOURCE },
            devDeck = rng.shuffled(Rules.DEV_DECK),
            diceDeck = if (config.diceMode == DiceMode.DECK) rng.shuffled(Rules.DICE_DECK) else emptyList(),
            robber = board.desert,
            buildings = if (isDuel) neutralSettlements else emptyMap(),
            robberActive = !config.delayedRobber,
        )
    }

    public fun apply(state: GameState, command: GameCommand, rng: Rng): CommandResult = try {
        val step = CommandStep(state, rng)
        step.run(command)
        Accepted(step.state.copy(stateVersion = state.stateVersion + 1), step.events)
    } catch (e: RejectedCommand) {
        Rejected(e.reason)
    }
}

/** Solo viaja dentro del motor. Sin traza, porque un rechazo es algo normal. */
internal class RejectedCommand(val reason: RejectReason) : RuntimeException(null, null, false, false)
