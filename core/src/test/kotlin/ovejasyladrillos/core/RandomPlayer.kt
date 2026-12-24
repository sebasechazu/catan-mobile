package ovejasyladrillos.core

/** Elige al azar una jugada válida de quien tenga que actuar. */
class RandomPlayer(private val rng: Rng) {
    fun nextCommand(state: GameState): GameCommand {
        val me = state.activePlayer
        return when (val phase = state.phase) {
            is Phase.SetupSettlement -> GameCommand.BuildSettlement(me, pick(state.settlementSpots(me)))
            is Phase.SetupRoad, is Phase.RoadBuilding -> GameCommand.BuildRoad(me, pick(state.roadSpots(me)))
            is Phase.Discard -> pick(phase.pending.entries.toList()).let { (player, count) ->
                GameCommand.Discard(player, randomCards(state.players[player].hand, count))
            }
            Phase.MoveRobber -> {
                val hex = pick(state.robberSpots())
                val victims = state.robberVictims(me, hex).filterNot { state.players[it].hand.isEmpty }
                GameCommand.MoveRobber(me, hex, if (victims.isEmpty()) null else pick(victims))
            }
            is Phase.PlaceNeutral -> placeNeutral(state, me, phase.piece)
            Phase.ForcedTrade -> GameCommand.GiveCards(me, randomCards(state.players[me].hand, Rules.FORCED_TRADE_CARDS))
            Phase.Turn -> state.tradeOffer?.let { answer(state, it) } ?: turnCommand(state, me)
            is Phase.GameOver -> error("La partida ya terminó")
        }
    }

    private fun turnCommand(state: GameState, me: Int): GameCommand {
        val hand = state.players[me].hand
        val options = mutableListOf<GameCommand>()
        if (!state.hasPlayedDevCard) state.players[me].devCards.mapNotNullTo(options) { devCommand(state, me, it) }
        if (state.isDuel) options += duelCommands(state, me)
        if (!state.hasRolled) return pick(options + GameCommand.RollDice(me))

        if (hand.covers(Rules.CITY_COST) && state.citiesLeft(me) > 0) {
            state.citySpots(me).mapTo(options) { GameCommand.BuildCity(me, it) }
        }
        if (hand.covers(Rules.SETTLEMENT_COST) && state.settlementsLeft(me) > 0) {
            state.settlementSpots(me).mapTo(options) { GameCommand.BuildSettlement(me, it) }
        }
        if (hand.covers(Rules.ROAD_COST) && state.roadsLeft(me) > 0) {
            state.roadSpots(me).mapTo(options) { GameCommand.BuildRoad(me, it) }
        }
        if (hand.covers(Rules.DEV_CARD_COST) && state.devDeck.isNotEmpty()) options += GameCommand.BuyDevCard(me)
        for (give in Resource.entries) {
            val rate = state.bankRate(me, give)
            if (hand[give] < rate) continue
            Resource.entries.filter { it != give && state.bank[it] > 0 }
                .mapTo(options) { GameCommand.TradeWithBank(me, give, rate, it) }
        }
        randomTerms(hand)?.let { (give, get) ->
            val rivals = state.players.indices.filter { it != me && rng.nextInt(2) == 0 }.toSet()
            if (rivals.isNotEmpty()) options += GameCommand.OfferTrade(me, give, get, rivals)
        }
        return pick(options + GameCommand.EndTurn(me))
    }

    private fun placeNeutral(state: GameState, me: Int, piece: NeutralPiece): GameCommand = when (piece) {
        NeutralPiece.SETTLEMENT -> pick(
            state.neutrals.flatMap { n -> state.neutralSettlementSpots(n).map { GameCommand.PlaceNeutralSettlement(me, n, it) } },
        )
        NeutralPiece.ROAD -> pick(
            state.neutrals.flatMap { n -> state.neutralRoadSpots(n).map { GameCommand.PlaceNeutralRoad(me, n, it) } },
        )
    }

    private fun duelCommands(state: GameState, me: Int): List<GameCommand> = buildList {
        val player = state.players[me]
        if (player.playedKnights > 0 && !state.hasDiscardedKnight) add(GameCommand.DiscardKnight(me))
        if (state.hasUsedTokens || player.tokens < state.tokenActionCost(me)) return@buildList
        if (state.robber != state.board.desert) add(GameCommand.SendRobberToDesert(me))
        if (player.hand.total + minOf(2, state.players[1 - me].hand.total) >= 2) add(GameCommand.ForceTrade(me))
    }

    private fun devCommand(state: GameState, me: Int, card: DevCard): GameCommand? = when (card) {
        DevCard.KNIGHT -> if (state.robberActive) GameCommand.PlayKnight(me) else null
        DevCard.ROAD_BUILDING -> GameCommand.PlayRoadBuilding(me)
        DevCard.MONOPOLY -> GameCommand.PlayMonopoly(me, pick(Resource.entries))
        DevCard.YEAR_OF_PLENTY ->
            if (state.bank.total < 2) null else GameCommand.PlayYearOfPlenty(me, randomCards(state.bank, 2))
        DevCard.VICTORY_POINT -> null
    }

    private fun answer(state: GameState, offer: TradeOffer): GameCommand {
        val (rival, thread) = pick(offer.threads.entries.toList())
        val player = if (thread.waitingForActive) state.activePlayer else rival
        val counter = randomTerms(state.players[player].hand)
        return when (rng.nextInt(3)) {
            0 -> GameCommand.AcceptTrade(player, offer.id, rival)
            1 if counter != null && thread.counterOffers < Rules.MAX_COUNTER_OFFERS ->
                GameCommand.CounterTrade(player, offer.id, rival, counter.first, counter.second)
            else -> GameCommand.RejectTrade(player, offer.id, rival)
        }
    }

    private fun randomTerms(hand: ResourceCounts): Pair<ResourceCounts, ResourceCounts>? {
        val give = pick(hand.toCards().ifEmpty { return null })
        return ResourceCounts.of(give) to ResourceCounts.of(pick(Resource.entries - give))
    }

    private fun randomCards(from: ResourceCounts, count: Int): ResourceCounts {
        val chosen = rng.shuffled(from.toCards()).take(count)
        return ResourceCounts.build { resource -> chosen.count { it == resource } }
    }

    private fun <T> pick(items: List<T>): T = items[rng.nextInt(items.size)]
}
