package ovejasyladrillos.core

import ovejasyladrillos.core.BotPlans.Companion.pips

/**
 * La compu. Decide mirando solo lo que ve su jugador y no guarda nada: con la misma vista hace siempre
 * la misma jugada, así que una partida guardada sigue igual.
 */
public object Bot {
    /** Los rivales de la compu para elegir al armar la partida. No se repiten, así que hay tres como máximo. */
    public val NAMES: List<String> = listOf("Yorch", "Turco", "Gushtavo")

    /** La próxima jugada de [PlayerGameView.player], o nada si no le toca a él. */
    public fun nextCommand(view: PlayerGameView): GameCommand? = nextCommand(view, BotWeights())

    /** Lo mismo, pero solo les ofrece intercambios a los de [partners]: a los demás habría que esperarlos demasiado. */
    public fun nextCommand(view: PlayerGameView, partners: Set<Int>): GameCommand? = nextCommand(view, BotWeights(), partners)

    internal fun nextCommand(view: PlayerGameView, weights: BotWeights, partners: Set<Int> = view.players.indices.toSet()): GameCommand? =
        BotTurn(view, BotPlans(view, weights), weights, partners).command()
}

private class BotTurn(private val view: PlayerGameView, private val plans: BotPlans, private val weights: BotWeights, private val partners: Set<Int>) {
    private val me = view.player
    private val hand = view.hand
    private val rivals = view.players.indices - me

    fun command(): GameCommand? {
        val phase = view.phase
        if (phase is Phase.Discard) return phase.pending[me]?.let(::discard)
        view.tradeOffer?.takeIf { phase == Phase.Turn }?.let { return answer(it) }
        if (view.activePlayer != me) return null
        return when (phase) {
            is Phase.SetupSettlement -> GameCommand.BuildSettlement(me, bestStart(phase.step))
            is Phase.SetupRoad -> GameCommand.BuildRoad(me, bestStartRoad(phase.settlement))
            is Phase.RoadBuilding -> GameCommand.BuildRoad(me, freeRoad())
            Phase.MoveRobber -> moveRobber()
            Phase.Turn -> turn()
            is Phase.PlaceNeutral -> placeNeutral(phase.piece)
            Phase.ForcedTrade -> GameCommand.GiveCards(me, leastUseful(Rules.FORCED_TRADE_CARDS))
            is Phase.Discard, is Phase.GameOver -> null
        }
    }

    // Colocación inicial

    private fun bestStart(step: Int): VertexId = view.settlementSpots(me).maxBy { vertex ->
        val tiles = view.board.tilesAt(vertex)
        val variety = tiles.mapNotNull { it.terrain.resource }.distinct().size
        // El segundo poblado además reparte la mano inicial.
        val missing = if (step < view.players.size) 0 else tiles.count { it.terrain.resource in setOf(Resource.WOOD, Resource.BRICK) }
        plans.incomeValue(vertex) + 0.6 * variety + 1.5 * plans.portValue(vertex) + 0.3 * missing
    }

    /** Hacia el mejor lugar libre a dos caminos. */
    private fun bestStartRoad(settlement: VertexId): EdgeId = view.roadSpots(me).maxBy { edge ->
        val next = edge.endpoints.first { it != settlement }
        view.board.neighborsOf(next).filter { it != settlement && isOpen(it) }.maxOfOrNull(plans::spotValue) ?: 0.0
    }

    private fun isOpen(vertex: VertexId): Boolean =
        vertex !in view.buildings && view.board.neighborsOf(vertex).none { it in view.buildings }

    // Turno

    private fun turn(): GameCommand {
        if (view.isDuel) freeFromRobber()?.let { return it }
        devCardToPlay()?.let { return it }
        if (!view.hasRolled) return GameCommand.RollDice(me)
        val goal = plans.best(hand) ?: return GameCommand.EndTurn(me)
        build(goal)?.let { return it }
        tradeWithBank(goal)?.let { return it }
        if (view.isDuel) forceTrade(goal)?.let { return it }
        offer(goal)?.let { return it }
        // Con lo que sobra se puede hacer otra cosa, si no demora lo principal.
        val delayAllowed = if (hand.total > Rules.HAND_LIMIT) 6 else 1
        val wait = plans.rollsToAfford(hand, goal.cost)
        for (other in plans.all.sortedByDescending { it.value }) {
            if (other == goal || !hand.covers(other.cost)) continue
            if (plans.rollsToAfford(hand - other.cost, goal.cost) > wait + delayAllowed) continue
            build(other)?.let { return it }
        }
        return GameCommand.EndTurn(me)
    }

    /** El primer paso de [plan] que ya se puede pagar. */
    private fun build(plan: Plan): GameCommand? = when (plan) {
        is Plan.City -> if (hand.covers(Rules.CITY_COST)) GameCommand.BuildCity(me, plan.vertex) else null
        is Plan.Card -> if (hand.covers(Rules.DEV_CARD_COST)) GameCommand.BuyDevCard(me) else null
        is Plan.Road -> road(plan.path)
        is Plan.Settlement -> when {
            plan.path.isNotEmpty() -> road(plan.path)
            hand.covers(Rules.SETTLEMENT_COST) -> GameCommand.BuildSettlement(me, plan.vertex)
            else -> null
        }
    }

    private fun road(path: List<EdgeId>): GameCommand? =
        path.firstOrNull()?.takeIf { hand.covers(Rules.ROAD_COST) }?.let { GameCommand.BuildRoad(me, it) }

    /** Cambia solo si con eso ya puede pagar [goal], o si tiene tantas cartas que un 7 le sacaría la mitad. */
    private fun tradeWithBank(goal: Plan): GameCommand? {
        val wait = plans.rollsToAfford(hand, goal.cost)
        if (wait > 0 && hand.total <= Rules.HAND_LIMIT) return null
        val get = Resource.entries
            .filter { hand[it] < goal.cost[it] && view.bank[it] > 0 }
            .maxByOrNull { goal.cost[it] - hand[it] } ?: return null
        val give = Resource.entries
            .filter { it != get && hand[it] - goal.cost[it] >= view.bankRate(me, it) }
            .maxByOrNull { (hand[it] - goal.cost[it]).toDouble() / view.bankRate(me, it) } ?: return null
        return GameCommand.TradeWithBank(me, give, view.bankRate(me, give), get)
    }

    // Duelo en la isla

    private val canPayTokens: Boolean
        get() = !view.hasUsedTokens && view.players[me].tokens >= view.tokenActionCost(me)

    /** Antes de tirar, si el ladrón le bloquea algo, lo manda al desierto. Si no le alcanza, primero cambia un Caballero. */
    private fun freeFromRobber(): GameCommand? {
        if (view.hasRolled || view.robber == view.board.desert || !isRobberOnMe()) return null
        if (canPayTokens) return GameCommand.SendRobberToDesert(me)
        val wouldPay = !view.hasUsedTokens &&
            view.players[me].tokens + Rules.TOKENS_FOR_KNIGHT >= view.tokenActionCost(me)
        return if (wouldPay && !view.hasDiscardedKnight && hasSpareKnight()) GameCommand.DiscardKnight(me) else null
    }

    private fun isRobberOnMe(): Boolean = view.robber.vertices.any { view.buildings[it]?.owner == me }

    /** Si descartar un Caballero no le cuesta ni le regala el Gran Ejército a nadie. */
    private fun hasSpareKnight(): Boolean {
        val own = view.players[me].playedKnights
        val theirs = view.players[1 - me].playedKnights
        return own > 0 && when (view.largestArmyHolder) {
            me -> own - 1 >= Rules.MIN_LARGEST_ARMY && own - 1 > theirs
            null -> theirs < Rules.MIN_LARGEST_ARMY
            else -> true
        }
    }

    /** Si las dos cartas que menos sirven no hacen falta para [goal], las cambia por dos al azar del rival. */
    private fun forceTrade(goal: Plan): GameCommand? {
        val count = Rules.FORCED_TRADE_CARDS
        if (!canPayTokens || hand.total < count || view.players[1 - me].handSize < count) return null
        val wait = plans.rollsToAfford(hand, goal.cost)
        val kept = hand - leastUseful(count)
        return if (wait > 0 && plans.rollsToAfford(kept, goal.cost) <= wait) GameCommand.ForceTrade(me) else null
    }

    /** Donde más le saque lugar al rival y menos a ella, sin entregarle a un neutral la Gran Ruta propia. */
    private fun placeNeutral(piece: NeutralPiece): GameCommand {
        val rival = 1 - me
        val holder = view.longestRoadHolder
        fun score(after: PlayerGameView, neutral: Int): Double {
            val room = 1.5 * plans.roomToGrow(me, after) - plans.roomToGrow(rival, after)
            if (holder != me && holder != rival) return room
            val losesRoad = after.longestRoad(neutral) > maxOf(after.longestRoad(holder), Rules.MIN_LONGEST_ROAD - 1)
            return room + if (!losesRoad) 0.0 else if (holder == me) -LONGEST_ROAD_WEIGHT else LONGEST_ROAD_WEIGHT
        }
        return when (piece) {
            NeutralPiece.SETTLEMENT -> view.neutrals
                .flatMap { neutral -> view.neutralSettlementSpots(neutral).map { neutral to it } }
                .maxBy { (neutral, vertex) ->
                    score(view.copy(buildings = view.buildings + (vertex to Building(neutral))), neutral)
                }
                .let { (neutral, vertex) -> GameCommand.PlaceNeutralSettlement(me, neutral, vertex) }
            NeutralPiece.ROAD -> view.neutrals
                .flatMap { neutral -> view.neutralRoadSpots(neutral).map { neutral to it } }
                .maxBy { (neutral, edge) -> score(view.copy(roads = view.roads + (edge to neutral)), neutral) }
                .let { (neutral, edge) -> GameCommand.PlaceNeutralRoad(me, neutral, edge) }
        }
    }

    // Cartas de desarrollo

    private fun devCardToPlay(): GameCommand? {
        if (view.hasPlayedDevCard) return null
        val cards = view.devCards.toSet()
        if (DevCard.KNIGHT in cards && view.robberActive && knightHelps()) return GameCommand.PlayKnight(me)
        if (!view.hasRolled) return null
        val goal = plans.best(hand) ?: return null
        if (DevCard.ROAD_BUILDING in cards && view.roadsLeft(me) > 0 && usefulRoads().isNotEmpty()) {
            return GameCommand.PlayRoadBuilding(me)
        }
        if (DevCard.YEAR_OF_PLENTY in cards) yearOfPlenty(goal)?.let { return it }
        if (DevCard.MONOPOLY in cards) monopoly(goal)?.let { return it }
        return null
    }

    /** Antes de tirar, solo para sacarse el ladrón de encima. Después, siempre: roba y suma para el Gran Ejército. */
    private fun knightHelps(): Boolean =
        view.hasRolled || isRobberOnMe()

    private fun yearOfPlenty(goal: Plan): GameCommand? {
        val missing = ResourceCounts.build { (goal.cost[it] - hand[it]).coerceAtLeast(0) }
        if (missing.total !in 1L..2L) return null
        var cards = missing
        while (cards.total < 2) {
            val extra = Resource.entries.filter { view.bank[it] > cards[it] }
                .maxByOrNull { plans.handValue(hand + cards + ResourceCounts.of(it)) } ?: return null
            cards += ResourceCounts.of(extra)
        }
        return if (view.bank.covers(cards)) GameCommand.PlayYearOfPlenty(me, cards) else null
    }

    /** Lo que no está en la banca ni en la mano propia lo tienen los rivales. */
    private fun monopoly(goal: Plan): GameCommand? {
        fun taken(resource: Resource) = Rules.CARDS_PER_RESOURCE - view.bank[resource] - hand[resource]
        val best = Resource.entries.maxBy { plans.handValue(hand + ResourceCounts.of(it, taken(it))) }
        val pays = plans.rollsToAfford(hand, goal.cost) > 0 &&
            plans.rollsToAfford(hand + ResourceCounts.of(best, taken(best)), goal.cost) == 0
        return if (taken(best) >= 4 || (pays && taken(best) >= 2)) GameCommand.PlayMonopoly(me, best) else null
    }

    private fun usefulRoads(): List<EdgeId> = plans.all
        .filter { (it is Plan.Settlement && it.path.isNotEmpty()) || it is Plan.Road }
        .maxByOrNull { it.value }
        ?.let { if (it is Plan.Settlement) it.path else (it as Plan.Road).path }
        .orEmpty()

    private fun freeRoad(): EdgeId = usefulRoads().firstOrNull() ?: view.roadSpots(me).maxBy { edge ->
        edge.endpoints.maxOf { if (isOpen(it)) plans.spotValue(it) else 0.0 }
    }

    // Ladrón y descarte

    private fun moveRobber(): GameCommand {
        fun damage(hex: Hex): Double {
            val number = pips(view.board.tile(hex)?.number)
            return hex.vertices.sumOf { vertex ->
                val building = view.buildings[vertex]?.takeIf { it.owner !in view.neutrals } ?: return@sumOf 0.0
                val yields = number * if (building.isCity) 2 else 1
                if (building.owner == me) -yields * 2.0 else yields * threat(building.owner)
            }
        }
        fun victim(hex: Hex): Int? = view.robberVictims(me, hex)
            .filter { view.players[it].handSize > 0 }
            .maxByOrNull { threat(it) * (3 + minOf(view.players[it].handSize, 7)) }
        val hex = view.robberSpots().maxBy { damage(it) + if (victim(it) != null) 3.0 else 0.0 }
        return GameCommand.MoveRobber(me, hex, victim(hex))
    }

    /** Cuánto conviene frenar a [player]: crece rápido cuando se acerca a ganar. */
    private fun threat(player: Int): Double {
        val points = view.visiblePoints(player) + 0.3 * view.players[player].devCardCount
        return 0.5 + points * points / 40
    }

    private fun discard(count: Int): GameCommand = GameCommand.Discard(me, leastUseful(count))

    /** De a una, la carta que menos duele perder. */
    private fun leastUseful(count: Int): ResourceCounts {
        var kept = hand
        repeat(count) {
            val drop = Resource.entries.filter { kept[it] > 0 }.maxBy { resource ->
                plans.handValue(kept - ResourceCounts.of(resource)) + 0.0001 * kept[resource]
            }
            kept -= ResourceCounts.of(drop)
        }
        return hand - kept
    }

    // Comercio

    private fun isCloseToWinning(player: Int): Boolean = view.visiblePoints(player) >= Rules.POINTS_TO_WIN - 2

    /** Pide una carta que falta para [goal] por otra que sobra; la segunda vez ofrece algo mejor o distinto. */
    private fun offer(goal: Plan): GameCommand? {
        if (view.offersThisTurn.size >= weights.offersPerTurn) return null
        val to = rivals.filterTo(LinkedHashSet()) { it in partners && view.players[it].handSize > 0 && !isCloseToWinning(it) }
        if (to.isEmpty()) return null
        val now = plans.handValue(hand)
        val candidates = Resource.entries.filter { hand[it] < goal.cost[it] }.flatMap { get ->
            Resource.entries.filter { it != get && hand[it] > goal.cost[it] }.flatMap { give ->
                (1..minOf(2, hand[give] - goal.cost[give])).map { count ->
                    TradeTerms(ResourceCounts.of(give, count), ResourceCounts.of(get))
                }
            }
        }
        return candidates
            .filter { terms -> view.offersThisTurn.none { it == terms } && rivalsHave(terms.activeGets) }
            .map { it to plans.handValue(hand - it.activeGives + it.activeGets) }
            .filter { it.second > now * MIN_GAIN }
            .maxByOrNull { it.second }
            ?.let { (terms, _) -> GameCommand.OfferTrade(me, terms.activeGives, terms.activeGets, to) }
    }

    private fun rivalsHave(cards: ResourceCounts): Boolean =
        Resource.entries.all { Rules.CARDS_PER_RESOURCE - view.bank[it] - hand[it] >= cards[it] }

    /**
     * Recibe al menos tantas cartas como da, y todas de algo que tiene menos: la mano le queda más pareja.
     * A quien le va ganando no le hace el favor.
     */
    private fun isEvenTrade(other: Int, gives: ResourceCounts, gets: ResourceCounts): Boolean {
        if (!weights.acceptsEvenTrades || gets.total < gives.total) return false
        if (view.visiblePoints(other) > view.visiblePoints(me)) return false
        val given = Resource.entries.filter { gives[it] > 0 }.minOf { hand[it] }
        return Resource.entries.filter { gets[it] > 0 }.all { hand[it] < given }
    }

    private fun answer(offer: TradeOffer): GameCommand? {
        val mine = offer.threads.entries.firstOrNull { (_, thread) -> thread.waitingForActive == (view.activePlayer == me) }
            ?: return null
        val (rival, thread) = mine
        val isActive = view.activePlayer == me
        val other = if (isActive) rival else view.activePlayer
        val gives = if (isActive) thread.terms.activeGives else thread.terms.activeGets
        val gets = if (isActive) thread.terms.activeGets else thread.terms.activeGives
        val reject = GameCommand.RejectTrade(me, offer.id, rival)
        // Por apurada que esté, no regala cartas: como mucho da una más de las que recibe.
        val isFair = gives.total <= gets.total + 1
        if (!hand.covers(gives) || isCloseToWinning(other)) return reject
        val now = plans.handValue(hand)
        val after = plans.handValue(hand - gives + gets)
        if (isFair && after > now * MIN_GAIN) return GameCommand.AcceptTrade(me, offer.id, rival)
        if (isActive) return reject
        val otherwise = if (after >= now && isEvenTrade(other, gives, gets)) GameCommand.AcceptTrade(me, offer.id, rival) else reject
        if (thread.counterOffers > 0 || gives.total > 2) return otherwise
        // Le da lo que pide, pero a cambio de algo que sí le sirva.
        return Resource.entries
            .filter { gives[it] == 0 && gets[it] == 0 && rivalsHave(ResourceCounts.of(it)) }
            .map { it to plans.handValue(hand - gives + ResourceCounts.of(it)) }
            .filter { it.second > now * MIN_GAIN }
            .maxByOrNull { it.second }
            ?.let { (get, _) -> GameCommand.CounterTrade(me, offer.id, rival, gives, ResourceCounts.of(get)) }
            ?: otherwise
    }

    private companion object {
        /** Un cambio tiene que mejorar la mano por lo menos esto. */
        const val MIN_GAIN = 1.03

        /** Lo que pesa la Gran Ruta al ubicar una pieza neutral, comparado con el lugar para crecer. */
        const val LONGEST_ROAD_WEIGHT = 100.0
    }
}
