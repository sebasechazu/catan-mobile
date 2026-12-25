package ovejasyladrillos.core

import kotlinx.serialization.Serializable

public sealed interface CommandResult {
    public data class Accepted(val state: GameState, val events: List<GameEvent>) : CommandResult

    /** La partida quedó como estaba. */
    public data class Rejected(val reason: RejectReason) : CommandResult
}

@Serializable
public enum class RejectReason {
    GAME_OVER,
    UNKNOWN_PLAYER,

    /** Online: la jugada llegó después de que se le venciera el turno. */
    TIME_OVER,
    NOT_YOUR_TURN,
    WRONG_PHASE,
    MUST_ROLL_FIRST,
    ALREADY_ROLLED,
    INVALID_PLACE,
    NOT_ENOUGH_CARDS,
    NO_PIECES_LEFT,
    DECK_EMPTY,
    BANK_EMPTY,
    WRONG_AMOUNT,
    NOTHING_TO_DISCARD,
    ROBBER_MUST_MOVE,
    INVALID_VICTIM,
    MUST_CHOOSE_VICTIM,
    DEV_CARD_NOT_PLAYABLE,
    DEV_CARD_ALREADY_PLAYED,
    INVALID_TRADE,
    INVALID_RECIPIENT,
    OFFER_CLOSED,
    NOT_YOUR_ANSWER,
    TOO_MANY_COUNTER_OFFERS,

    /** Con "sin ladrón al principio", los Caballeros no se juegan hasta que el ladrón actúa. */
    ROBBER_NOT_ACTIVE,
    ONLY_IN_DUEL,
    NOT_ENOUGH_TOKENS,
    TOKENS_ALREADY_USED,
    KNIGHT_ALREADY_DISCARDED,
    NO_PLAYED_KNIGHT,
}
