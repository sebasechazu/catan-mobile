package ovejasyladrillos.core

/**
 * La estrategia simple del diseño §6, para comparar: coloca donde más se cobra, construye lo más valioso
 * que puede pagar, cambia solo con la banca y pone el ladrón donde más le duele al que va ganando.
 */
object SimplePlayer {
    fun nextCommand(view: PlayerGameView): GameCommand? {
        val me = view.player
        val phase = view.phase
        if (phase is Phase.Discard) return phase.pending[me]?.let { GameCommand.Discard(me, largestPiles(view.hand, it)) }
        view.tradeOffer?.let { offer ->
            return if (view.activePlayer == me) null else GameCommand.RejectTrade(me, offer.id, me)
        }
        if (view.activePlayer != me) return null
        return when (phase) {
            is Phase.SetupSettlement -> GameCommand.BuildSettlement(me, view.settlementSpots(me).maxBy { pips(view, it) })
            is Phase.SetupRoad, is Phase.RoadBuilding -> GameCommand.BuildRoad(me, bestRoad(view))
            Phase.MoveRobber -> robber(view)
            Phase.Turn -> turn(view)
            is Phase.PlaceNeutral, Phase.ForcedTrade -> error("No juega a Duelo en la isla")
            is Phase.Discard, is Phase.GameOver -> null
        }
    }

    private fun turn(view: PlayerGameView): GameCommand {
        val me = view.player
        val hand = view.hand
        if (!view.hasPlayedDevCard) {
            if (DevCard.KNIGHT in view.devCards) return GameCommand.PlayKnight(me)
            if (DevCard.ROAD_BUILDING in view.devCards) return GameCommand.PlayRoadBuilding(me)
            if (DevCard.MONOPOLY in view.devCards) {
                return GameCommand.PlayMonopoly(me, Resource.entries.minBy { view.bank[it] + hand[it] })
            }
            if (DevCard.YEAR_OF_PLENTY in view.devCards) {
                val scarce = Resource.entries.filter { view.bank[it] > 0 }.sortedBy { hand[it] }.take(2)
                if (scarce.size == 2) {
                    return GameCommand.PlayYearOfPlenty(me, ResourceCounts.build { if (it in scarce) 1 else 0 })
                }
            }
        }
        if (!view.hasRolled) return GameCommand.RollDice(me)
        val cities = if (view.citiesLeft(me) > 0) view.citySpots(me) else emptyList()
        val settlements = if (view.settlementsLeft(me) > 0) view.settlementSpots(me) else emptyList()
        if (cities.isNotEmpty()) {
            if (hand.covers(Rules.CITY_COST)) return GameCommand.BuildCity(me, cities.maxBy { pips(view, it) })
            bankTrade(view, Rules.CITY_COST)?.let { return it }
        }
        if (settlements.isNotEmpty()) {
            if (hand.covers(Rules.SETTLEMENT_COST)) {
                return GameCommand.BuildSettlement(me, settlements.maxBy { pips(view, it) })
            }
            bankTrade(view, Rules.SETTLEMENT_COST)?.let { return it }
        }
        if (view.devCardsLeft > 0 && hand.covers(Rules.DEV_CARD_COST)) return GameCommand.BuyDevCard(me)
        if (view.roadsLeft(me) > 0 && hand.covers(Rules.ROAD_COST) && view.roadSpots(me).isNotEmpty()) {
            return GameCommand.BuildRoad(me, bestRoad(view))
        }
        return GameCommand.EndTurn(me)
    }

    /** Solo si con los cambios alcanza para pagar [cost]. */
    private fun bankTrade(view: PlayerGameView, cost: ResourceCounts): GameCommand? {
        val hand = view.hand
        fun rate(resource: Resource) = view.bankRate(view.player, resource)
        val missing = Resource.entries.filter { hand[it] < cost[it] }
        val spare = Resource.entries.filter { hand[it] - cost[it] >= rate(it) }
        if (missing.sumOf { cost[it] - hand[it] } > spare.sumOf { (hand[it] - cost[it]) / rate(it) }) return null
        val get = missing.firstOrNull { view.bank[it] > 0 } ?: return null
        return GameCommand.TradeWithBank(view.player, spare.first(), rate(spare.first()), get)
    }

    private fun bestRoad(view: PlayerGameView): EdgeId = view.roadSpots(view.player).maxBy { edge ->
        edge.endpoints.maxOf { v ->
            val open = v !in view.buildings && view.board.neighborsOf(v).none { it in view.buildings }
            if (open) pips(view, v) else 0
        }
    }

    private fun robber(view: PlayerGameView): GameCommand {
        val me = view.player
        val leader = (view.players.indices - me).maxBy { view.visiblePoints(it) }
        val hex = view.robberSpots().maxBy { hex ->
            val number = BotPlans.pips(view.board.tile(hex)?.number)
            hex.vertices.sumOf { v ->
                val building = view.buildings[v]
                val size = if (building?.isCity == true) 2 else 1
                when (building?.owner) {
                    leader -> number * size
                    me -> -number * size
                    else -> 0
                }
            }
        }
        val victims = view.robberVictims(me, hex).filter { view.players[it].handSize > 0 }
        return GameCommand.MoveRobber(me, hex, if (leader in victims) leader else victims.firstOrNull())
    }

    private fun largestPiles(hand: ResourceCounts, count: Int): ResourceCounts {
        var kept = hand
        repeat(count) { kept -= ResourceCounts.of(Resource.entries.maxBy { kept[it] }) }
        return hand - kept
    }

    private fun pips(view: PlayerGameView, vertex: VertexId): Int =
        view.board.tilesAt(vertex).sumOf { BotPlans.pips(it.number) }
}
