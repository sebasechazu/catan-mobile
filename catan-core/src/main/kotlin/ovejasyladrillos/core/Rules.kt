package ovejasyladrillos.core

/** Cantidades y costos del juego base. */
public object Rules {
    public val PLAYER_COUNTS: IntRange = 3..4
    public const val POINTS_TO_WIN: Int = 10

    public const val SETTLEMENTS: Int = 5
    public const val CITIES: Int = 4
    public const val ROADS: Int = 15

    public const val CARDS_PER_RESOURCE: Int = 19
    public const val HAND_LIMIT: Int = 7
    public const val BANK_RATE: Int = 4
    public const val MIN_LONGEST_ROAD: Int = 5
    public const val MIN_LARGEST_ARMY: Int = 3
    public const val MAX_COUNTER_OFFERS: Int = 2
    public const val DICE_DECK_RESHUFFLE_AT: Int = 5

    public val ROAD_COST: ResourceCounts = ResourceCounts(wood = 1, brick = 1)
    public val SETTLEMENT_COST: ResourceCounts = ResourceCounts(wood = 1, brick = 1, wool = 1, grain = 1)
    public val CITY_COST: ResourceCounts = ResourceCounts(ore = 3, grain = 2)
    public val DEV_CARD_COST: ResourceCounts = ResourceCounts(ore = 1, wool = 1, grain = 1)

    internal val DEV_DECK: List<DevCard> =
        List(14) { DevCard.KNIGHT } +
            List(2) { DevCard.ROAD_BUILDING } +
            List(2) { DevCard.YEAR_OF_PLENTY } +
            List(2) { DevCard.MONOPOLY } +
            List(5) { DevCard.VICTORY_POINT }

    internal val DICE_DECK: List<DiceRoll> = (1..6).flatMap { a -> (1..6).map { b -> DiceRoll(a, b) } }
}
