package ovejasyladrillos.core

/**
 * Un comando en curso. Cada función valida todo antes de usar el azar, así un rechazo tampoco
 * gasta dados ni cartas.
 */
internal class CommandStep(initial: GameState, private val rng: Rng) {
    var state: GameState = initial
        private set
    val events = mutableListOf<GameEvent>()

    private val active: Int
        get() = state.activePlayer

    fun run(command: GameCommand) {
        check(state.phase !is Phase.GameOver, RejectReason.GAME_OVER)
        check(command.player in state.players.indices, RejectReason.UNKNOWN_PLAYER)
        if (!command.isAllowedOutOfTurn) check(command.player == active, RejectReason.NOT_YOUR_TURN)
        when (command) {
            is GameCommand.RollDice -> rollDice()
            is GameCommand.EndTurn -> {
                playedOnTime()
                endTurn()
            }
            is GameCommand.BuildSettlement -> buildSettlement(command.vertex)
            is GameCommand.BuildRoad -> {
                if (state.phase is Phase.SetupRoad) playedOnTime()
                buildRoad(command.edge)
            }
            is GameCommand.BuildCity -> buildCity(command.vertex)
            is GameCommand.BuyDevCard -> buyDevCard()
            is GameCommand.Discard -> discard(command.player, command.cards)
            is GameCommand.MoveRobber -> moveRobber(command.hex, command.victim)
            is GameCommand.PlayKnight -> playKnight()
            is GameCommand.PlayRoadBuilding -> playRoadBuilding()
            is GameCommand.PlayYearOfPlenty -> playYearOfPlenty(command.cards)
            is GameCommand.PlayMonopoly -> playMonopoly(command.resource)
            is GameCommand.TradeWithBank -> tradeWithBank(command.give, command.rate, command.get)
            is GameCommand.OfferTrade -> offerTrade(command.give, command.get, command.to)
            is GameCommand.AcceptTrade -> acceptTrade(command)
            is GameCommand.RejectTrade -> rejectTrade(command)
            is GameCommand.CounterTrade -> counterTrade(command)
            is GameCommand.WithdrawTrade -> withdrawTrade(command.offerId)
            is GameCommand.PlaceNeutralSettlement -> placeNeutralSettlement(command.neutral, command.vertex)
            is GameCommand.PlaceNeutralRoad -> placeNeutralRoad(command.neutral, command.edge)
            is GameCommand.ForceTrade -> forceTrade()
            is GameCommand.GiveCards -> giveCards(command.cards)
            is GameCommand.SendRobberToDesert -> sendRobberToDesert()
            is GameCommand.DiscardKnight -> discardKnight()
        }
        if (state.turnExpired) finishExpiredTurn()
        activateRobber()
        checkVictory()
    }

    // Tiempo vencido

    fun expire() {
        when (val phase = state.phase) {
            is Phase.GameOver -> reject(RejectReason.GAME_OVER)
            is Phase.Discard -> {
                phase.pending.keys.forEach(::discardAtRandom)
                if (state.turnExpired) finishExpiredTurn()
            }
            is Phase.SetupSettlement -> {
                missTurn()
                buildSettlement(pickLow(state.settlementSpots(active), ::pipsAt))
                expireSetupRoad()
            }
            is Phase.SetupRoad -> {
                missTurn()
                expireSetupRoad()
            }
            else -> {
                missTurn()
                state = state.copy(turnExpired = true)
                finishExpiredTurn()
            }
        }
        activateRobber()
        checkVictory()
    }

    private fun playedOnTime() = updatePlayer(active) { it.copy(missedTurns = 0) }

    private fun missTurn() {
        events += GameEvent.TurnExpired(active)
        updatePlayer(active) { it.copy(missedTurns = it.missedTurns + 1) }
        if (state.players[active].missedTurns >= Rules.MAX_MISSED_TURNS) replace(active, abandoned = false)
    }

    fun abandon(player: Int) {
        check(state.phase !is Phase.GameOver, RejectReason.GAME_OVER)
        check(player in state.players.indices && !state.players[player].isReplaced, RejectReason.UNKNOWN_PLAYER)
        replace(player, abandoned = true)
    }

    private fun replace(player: Int, abandoned: Boolean) {
        updatePlayer(player) { it.copy(isReplaced = true) }
        events += GameEvent.PlayerReplaced(player, abandoned)
    }

    private fun expireSetupRoad() {
        val settlement = (state.phase as Phase.SetupRoad).settlement
        buildRoad(pickLow(state.roadSpots(active)) { edge -> pipsAt(edge.endpoints.first { it != settlement }) })
    }

    /** Hace lo mínimo para terminar el turno. Si otros tienen que descartar, sigue cuando terminan. */
    private fun finishExpiredTurn() {
        while (true) {
            when (val phase = state.phase) {
                is Phase.Discard -> {
                    if (active !in phase.pending) return
                    discardAtRandom(active)
                }
                Phase.MoveRobber -> {
                    placeRobber(state.board.desert)
                    state = state.copy(phase = Phase.Turn)
                }
                is Phase.RoadBuilding -> state = state.copy(phase = Phase.Turn)
                is Phase.PlaceNeutral -> {
                    placeNeutralAtRandom(phase.piece)
                    // Con la pieza neutral, la Gran Ruta puede pasar al activo y darle la partida.
                    checkVictory()
                }
                Phase.ForcedTrade -> giveCards(randomCards(active, Rules.FORCED_TRADE_CARDS))
                Phase.Turn -> {
                    if (state.hasRolled) {
                        loseCard()
                        endTurn()
                        return
                    }
                    rollDice()
                }
                is Phase.GameOver -> return
                is Phase.SetupSettlement, is Phase.SetupRoad -> error("La colocación inicial se vence aparte")
            }
        }
    }

    private fun discardAtRandom(player: Int) {
        val amount = (state.phase as Phase.Discard).pending.getValue(player)
        discard(player, randomCards(player, amount))
    }

    private fun placeNeutralAtRandom(piece: NeutralPiece) {
        when (piece) {
            NeutralPiece.SETTLEMENT -> {
                val spots = state.neutrals.flatMap { n -> state.neutralSettlementSpots(n).map { n to it } }
                val (neutral, vertex) = spots[rng.nextInt(spots.size)]
                placeNeutralSettlement(neutral, vertex)
            }
            NeutralPiece.ROAD -> {
                val spots = state.neutrals.flatMap { n -> state.neutralRoadSpots(n).map { n to it } }
                val (neutral, edge) = spots[rng.nextInt(spots.size)]
                placeNeutralRoad(neutral, edge)
            }
        }
    }

    private fun loseCard() {
        if (state.players[active].hand.isEmpty) return
        val card = randomCards(active, 1)
        payToBank(active, card)
        events += GameEvent.CardLost(active, card.toCards().single())
    }

    private fun randomCards(player: Int, count: Int): ResourceCounts {
        val left = state.players[player].hand.toCards().toMutableList()
        return List(count) { left.removeAt(rng.nextInt(left.size)) }
            .fold(ResourceCounts.NONE) { sum, resource -> sum + ResourceCounts.of(resource) }
    }

    /** Uno al azar entre el tercio de [spots] con menos puntaje. */
    private fun <T> pickLow(spots: List<T>, score: (T) -> Int): T {
        val limit = spots.map(score).sorted()[(spots.size - 1) / 3]
        val low = spots.filter { score(it) <= limit }
        return low[rng.nextInt(low.size)]
    }

    /** Qué tan seguido producen los terrenos que tocan [vertex]. */
    private fun pipsAt(vertex: VertexId): Int = state.board.tilesAt(vertex).sumOf { BotPlans.pips(it.number) }

    private val GameCommand.isAllowedOutOfTurn: Boolean
        get() = this is GameCommand.Discard ||
            this is GameCommand.AcceptTrade ||
            this is GameCommand.RejectTrade ||
            this is GameCommand.CounterTrade

    // Turno y dados

    private fun rollDice() {
        requireTurnPhase()
        check(!state.hasRolled, RejectReason.ALREADY_ROLLED)
        var roll = nextRoll()
        val first = state.firstRoll
        while (roll.sum == first) {
            events += GameEvent.RollRepeated(active, roll)
            roll = nextRoll()
        }
        val isFirstOfTwo = state.isDuel && first == null
        state = state.copy(hasRolled = !isFirstOfTwo, firstRoll = if (isFirstOfTwo) roll.sum else first)
        events += GameEvent.DiceRolled(active, roll)
        if (roll.sum == 7) startSeven() else produce(roll.sum)
    }

    private fun nextRoll(): DiceRoll {
        if (state.config.diceMode == DiceMode.RANDOM) return DiceRoll(rng.nextInt(6) + 1, rng.nextInt(6) + 1)
        val deck =
            if (state.diceDeck.size <= Rules.DICE_DECK_RESHUFFLE_AT) rng.shuffled(Rules.DICE_DECK) else state.diceDeck
        state = state.copy(diceDeck = deck.drop(1))
        return deck.first()
    }

    private fun produce(number: Int) {
        val claims = List(state.players.size) { IntArray(Resource.entries.size) }
        // Lo que da cada hexágono, si la banca alcanza.
        val producing = state.board.tiles.filter { it.terrain.resource != null && it.number == number && it.hex != state.robber }
        val due = producing.map { tile ->
            val amounts = IntArray(state.players.size)
            for (vertex in tile.hex.vertices) {
                val building = state.buildings[vertex]?.takeIf { it.owner !in state.neutrals } ?: continue
                amounts[building.owner] += if (building.isCity) 2 else 1
            }
            amounts.forEachIndexed { player, amount -> claims[player][tile.terrain.resource!!.ordinal] += amount }
            amounts
        }
        val unpaid = mutableSetOf<Resource>()
        for (resource in Resource.entries) {
            val i = resource.ordinal
            if (claims.sumOf { it[i] } <= state.bank[resource]) continue
            val claimants = claims.filter { it[i] > 0 }
            if (claimants.size == 1) {
                claimants.single()[i] = state.bank[resource]
            } else {
                claimants.forEach { it[i] = 0 }
            }
            if (state.bank[resource] == 0 || claimants.size > 1) unpaid += resource
        }
        val gains = claims
            .mapIndexed { player, claim -> player to ResourceCounts.build { claim[it.ordinal] } }
            .filterNot { it.second.isEmpty }
            .toMap()
        gains.forEach { (player, cards) -> takeFromBank(player, cards) }
        // Si la banca no llega a pagarle todo a uno, las cartas salen de los primeros hexágonos.
        val left = claims.map(IntArray::copyOf)
        val sources = producing.mapIndexed { i, tile ->
            val resource = tile.terrain.resource!!
            val given = left.mapIndexed { player, claim ->
                val amount = minOf(due[i][player], claim[resource.ordinal])
                claim[resource.ordinal] -= amount
                player to ResourceCounts.of(resource, amount)
            }
            HexProduction(tile.hex, given.filterNot { it.second.isEmpty }.toMap())
        }
        events += GameEvent.ResourcesProduced(gains, unpaid, sources)
    }

    private fun endTurn() {
        requireRolledTurn()
        closeOffer(TradeCloseReason.TURN_ENDED)
        updatePlayer(active) { it.copy(devCards = it.allDevCards, newDevCards = emptyList()) }
        startTurn((active + 1) % state.players.size)
    }

    private fun startTurn(player: Int) {
        state = state.copy(
            phase = Phase.Turn,
            activePlayer = player,
            turnId = state.turnId + 1,
            hasRolled = false,
            firstRoll = null,
            hasPlayedDevCard = false,
            hasUsedTokens = false,
            hasDiscardedKnight = false,
            offersThisTurn = emptyList(),
            turnExpired = false,
        )
        events += GameEvent.TurnStarted(player, state.turnId)
    }

    // El 7 y el ladrón

    private fun startSeven() {
        if (!state.robberActive) {
            events += GameEvent.SevenIgnored(active)
            return
        }
        val pending = state.players
            .mapIndexed { player, p -> player to p.hand.total.toInt() }
            .filter { it.second > Rules.HAND_LIMIT }
            .associate { (player, cards) -> player to cards / 2 }
        if (pending.isEmpty()) {
            state = state.copy(phase = Phase.MoveRobber)
        } else {
            state = state.copy(phase = Phase.Discard(pending))
            events += GameEvent.DiscardRequired(pending)
        }
    }

    private fun discard(player: Int, cards: ResourceCounts) {
        val phase = state.phase as? Phase.Discard ?: reject(RejectReason.WRONG_PHASE)
        val amount = phase.pending[player] ?: reject(RejectReason.NOTHING_TO_DISCARD)
        check(cards.total == amount.toLong(), RejectReason.WRONG_AMOUNT)
        payToBank(player, cards)
        events += GameEvent.CardsDiscarded(player, cards)
        val pending = phase.pending - player
        state = state.copy(phase = if (pending.isEmpty()) Phase.MoveRobber else Phase.Discard(pending))
    }

    private fun moveRobber(hex: Hex, victim: Int?) {
        check(state.phase == Phase.MoveRobber, RejectReason.WRONG_PHASE)
        check(state.board.tile(hex) != null, RejectReason.INVALID_PLACE)
        val spots = state.robberSpots()
        check(hex != state.robber || hex in spots, RejectReason.ROBBER_MUST_MOVE)
        check(hex in spots, RejectReason.INVALID_PLACE)
        val victims = state.robberVictims(active, hex)
        if (victim == null) {
            check(victims.all { state.players[it].hand.isEmpty }, RejectReason.MUST_CHOOSE_VICTIM)
        } else {
            check(victim in victims, RejectReason.INVALID_VICTIM)
        }
        placeRobber(hex)
        state = state.copy(phase = Phase.Turn)
        if (victim != null) steal(victim)
    }

    private fun placeRobber(hex: Hex) {
        // El amigable se puede quedar en el desierto.
        if (hex == state.robber) return
        events += GameEvent.RobberMoved(active, state.robber, hex)
        state = state.copy(robber = hex)
    }

    /** Con "sin ladrón al principio": una vez que todos llegan a los puntos, ya no se vuelve atrás. */
    private fun activateRobber() {
        if (state.robberActive) return
        if (state.players.indices.any { state.visiblePoints(it) < Rules.DELAYED_ROBBER_POINTS }) return
        state = state.copy(robberActive = true)
        events += GameEvent.RobberActivated
    }

    private fun steal(victim: Int) {
        val cards = state.players[victim].hand.toCards()
        if (cards.isEmpty()) return
        val resource = cards[rng.nextInt(cards.size)]
        transfer(victim, active, ResourceCounts.of(resource))
        events += GameEvent.CardStolen(active, victim, resource)
    }

    // Construcción

    private fun buildSettlement(vertex: VertexId) {
        val phase = state.phase
        if (phase is Phase.SetupSettlement) {
            check(state.canPlaceSettlement(active, vertex), RejectReason.INVALID_PLACE)
            placeSettlement(vertex)
            gainTokensAt(vertex)
            if (phase.step >= state.players.size) collectInitialResources(vertex)
            state = state.copy(phase = Phase.SetupRoad(phase.step, vertex))
            return
        }
        requireRolledTurn()
        check(state.settlementsLeft(active) > 0, RejectReason.NO_PIECES_LEFT)
        check(state.canPlaceSettlement(active, vertex), RejectReason.INVALID_PLACE)
        payToBank(active, Rules.SETTLEMENT_COST)
        placeSettlement(vertex)
        gainTokensAt(vertex)
        updateLongestRoad()
        startNeutralPiece(NeutralPiece.SETTLEMENT)
    }

    private fun placeSettlement(vertex: VertexId) {
        state = state.copy(buildings = state.buildings + (vertex to Building(active)))
        events += GameEvent.SettlementBuilt(active, vertex)
    }

    private fun collectInitialResources(vertex: VertexId) {
        val sources = state.board.tilesAt(vertex).mapNotNull { tile ->
            tile.terrain.resource?.let { HexProduction(tile.hex, mapOf(active to ResourceCounts.of(it))) }
        }
        val cards = sources.fold(ResourceCounts.NONE) { sum, source -> sum + source.gains.getValue(active) }
        takeFromBank(active, cards)
        events += GameEvent.ResourcesProduced(mapOf(active to cards), sources = sources)
    }

    private fun buildRoad(edge: EdgeId) {
        when (val phase = state.phase) {
            is Phase.SetupRoad -> {
                check(state.canPlaceRoad(active, edge), RejectReason.INVALID_PLACE)
                placeRoad(edge)
                advanceSetup(phase.step + 1)
            }
            is Phase.RoadBuilding -> {
                check(state.canPlaceRoad(active, edge), RejectReason.INVALID_PLACE)
                placeRoad(edge)
                updateLongestRoad()
                startNeutralPiece(NeutralPiece.ROAD, freeRoads = phase.remaining - 1)
            }
            else -> {
                requireRolledTurn()
                check(state.roadsLeft(active) > 0, RejectReason.NO_PIECES_LEFT)
                check(state.canPlaceRoad(active, edge), RejectReason.INVALID_PLACE)
                payToBank(active, Rules.ROAD_COST)
                placeRoad(edge)
                updateLongestRoad()
                startNeutralPiece(NeutralPiece.ROAD)
            }
        }
    }

    private fun placeRoad(edge: EdgeId) {
        state = state.copy(roads = state.roads + (edge to active))
        events += GameEvent.RoadBuilt(active, edge)
    }

    /** En serpiente: 1-2-3-4-4-3-2-1. Después juega el que colocó primero. */
    private fun advanceSetup(step: Int) {
        val count = state.players.size
        if (step == count * 2) {
            startTurn(0)
        } else {
            val player = if (step < count) step else count * 2 - 1 - step
            state = state.copy(phase = Phase.SetupSettlement(step), activePlayer = player)
        }
    }

    private fun buildCity(vertex: VertexId) {
        requireRolledTurn()
        check(state.citiesLeft(active) > 0, RejectReason.NO_PIECES_LEFT)
        check(state.canPlaceCity(active, vertex), RejectReason.INVALID_PLACE)
        payToBank(active, Rules.CITY_COST)
        state = state.copy(buildings = state.buildings + (vertex to Building(active, isCity = true)))
        events += GameEvent.CityBuilt(active, vertex)
    }

    // Cartas de desarrollo

    private fun buyDevCard() {
        requireRolledTurn()
        val card = state.devDeck.firstOrNull() ?: reject(RejectReason.DECK_EMPTY)
        payToBank(active, Rules.DEV_CARD_COST)
        state = state.copy(devDeck = state.devDeck.drop(1))
        updatePlayer(active) { it.copy(newDevCards = it.newDevCards + card) }
        events += GameEvent.DevCardBought(active, card)
    }

    private fun playKnight() {
        requirePlayable(DevCard.KNIGHT)
        check(state.robberActive, RejectReason.ROBBER_NOT_ACTIVE)
        useDevCard(DevCard.KNIGHT)
        updatePlayer(active) { it.copy(playedKnights = it.playedKnights + 1) }
        state = state.copy(phase = Phase.MoveRobber)
        updateLargestArmy()
    }

    private fun playRoadBuilding() {
        requirePlayable(DevCard.ROAD_BUILDING)
        useDevCard(DevCard.ROAD_BUILDING)
        continueRoadBuilding(2)
    }

    /** Sigue mientras queden caminos gratis, piezas y algún lugar donde ponerlos. */
    private fun continueRoadBuilding(remaining: Int) {
        val roads = minOf(remaining, state.roadsLeft(active))
        val canContinue = roads > 0 && state.roadSpots(active).isNotEmpty()
        state = state.copy(phase = if (canContinue) Phase.RoadBuilding(roads) else Phase.Turn)
    }

    private fun playYearOfPlenty(cards: ResourceCounts) {
        requirePlayable(DevCard.YEAR_OF_PLENTY)
        check(cards.total == 2L, RejectReason.WRONG_AMOUNT)
        check(state.bank.covers(cards), RejectReason.BANK_EMPTY)
        useDevCard(DevCard.YEAR_OF_PLENTY)
        takeFromBank(active, cards)
        events += GameEvent.YearOfPlentyTaken(active, cards)
    }

    private fun playMonopoly(resource: Resource) {
        requirePlayable(DevCard.MONOPOLY)
        useDevCard(DevCard.MONOPOLY)
        val taken = state.players
            .mapIndexed { player, p -> player to p.hand[resource] }
            .filter { (player, count) -> player != active && count > 0 }
            .toMap()
        taken.forEach { (player, count) -> transfer(player, active, ResourceCounts.of(resource, count)) }
        events += GameEvent.MonopolyTaken(active, resource, taken)
    }

    private fun requirePlayable(card: DevCard) {
        requireTurnPhase()
        check(!state.hasPlayedDevCard, RejectReason.DEV_CARD_ALREADY_PLAYED)
        check(card in state.players[active].devCards, RejectReason.DEV_CARD_NOT_PLAYABLE)
    }

    private fun useDevCard(card: DevCard) {
        updatePlayer(active) { it.copy(devCards = it.devCards - card) }
        state = state.copy(
            hasPlayedDevCard = true,
            usedProgressCards =
                if (card == DevCard.KNIGHT) state.usedProgressCards else state.usedProgressCards + card,
        )
        events += GameEvent.DevCardPlayed(active, card)
    }

    // Comercio

    private fun tradeWithBank(give: Resource, rate: Int, get: Resource) {
        requireRolledTurn()
        check(give != get && rate == state.bankRate(active, give), RejectReason.INVALID_TRADE)
        check(state.bank[get] > 0, RejectReason.BANK_EMPTY)
        val gave = ResourceCounts.of(give, rate)
        val got = ResourceCounts.of(get)
        payToBank(active, gave)
        takeFromBank(active, got)
        events += GameEvent.BankTraded(active, gave, got)
    }

    private fun offerTrade(give: ResourceCounts, get: ResourceCounts, to: Set<Int>) {
        requireRolledTurn()
        check(to.isNotEmpty() && active !in to && to.all { it in state.players.indices }, RejectReason.INVALID_RECIPIENT)
        requireValidTrade(active, give, get)
        closeOffer(TradeCloseReason.REPLACED)
        val terms = TradeTerms(give, get)
        val id = state.nextOfferId
        state = state.copy(
            tradeOffer = TradeOffer(id, to.associateWith { TradeThread(terms) }),
            nextOfferId = id + 1,
            offersThisTurn = state.offersThisTurn + terms,
        )
        events += GameEvent.TradeOffered(id, terms, to)
    }

    private fun acceptTrade(command: GameCommand.AcceptTrade) {
        val thread = requireAnswer(command.player, command.offerId, command.rival)
        val (gives, gets) = thread.terms
        val bothCanPay = state.players[active].hand.covers(gives) && state.players[command.rival].hand.covers(gets)
        if (!bothCanPay) {
            closeOffer(TradeCloseReason.NOT_ENOUGH_CARDS)
            return
        }
        transfer(active, command.rival, gives)
        transfer(command.rival, active, gets)
        state = state.copy(tradeOffer = null)
        events += GameEvent.TradeCompleted(command.offerId, active, command.rival, thread.terms)
    }

    private fun rejectTrade(command: GameCommand.RejectTrade) {
        requireAnswer(command.player, command.offerId, command.rival)
        events += GameEvent.TradeRejected(command.offerId, command.player, command.rival)
        val offer = checkNotNull(state.tradeOffer)
        val threads = offer.threads - command.rival
        if (threads.isEmpty()) {
            closeOffer(TradeCloseReason.ALL_REJECTED)
        } else {
            state = state.copy(tradeOffer = offer.copy(threads = threads))
        }
    }

    private fun counterTrade(command: GameCommand.CounterTrade) {
        val thread = requireAnswer(command.player, command.offerId, command.rival)
        check(thread.counterOffers < Rules.MAX_COUNTER_OFFERS, RejectReason.TOO_MANY_COUNTER_OFFERS)
        requireValidTrade(command.player, command.give, command.get)
        val terms =
            if (command.player == active) TradeTerms(command.give, command.get) else TradeTerms(command.get, command.give)
        val countered = TradeThread(terms, thread.counterOffers + 1, waitingForActive = !thread.waitingForActive)
        val offer = checkNotNull(state.tradeOffer)
        state = state.copy(tradeOffer = offer.copy(threads = offer.threads + (command.rival to countered)))
        events += GameEvent.TradeCountered(command.offerId, command.player, command.rival, terms)
    }

    private fun withdrawTrade(offerId: Int) {
        check(state.tradeOffer?.id == offerId, RejectReason.OFFER_CLOSED)
        closeOffer(TradeCloseReason.WITHDRAWN)
    }

    /** El hilo de [rival], si sigue abierto y le toca contestar a [player]. */
    private fun requireAnswer(player: Int, offerId: Int, rival: Int): TradeThread {
        requireRolledTurn()
        check(player == active || player == rival, RejectReason.NOT_YOUR_ANSWER)
        val thread = state.tradeOffer?.takeIf { it.id == offerId }?.threads?.get(rival)
            ?: reject(RejectReason.OFFER_CLOSED)
        check(player == if (thread.waitingForActive) active else rival, RejectReason.NOT_YOUR_ANSWER)
        return thread
    }

    private fun requireValidTrade(player: Int, give: ResourceCounts, get: ResourceCounts) {
        check(!give.isEmpty && !get.isEmpty && !give.sharesResourceWith(get), RejectReason.INVALID_TRADE)
        // Nadie puede tener más cartas de un recurso que las que existen.
        check(Resource.entries.all { get[it] <= Rules.CARDS_PER_RESOURCE }, RejectReason.INVALID_TRADE)
        check(state.players[player].hand.covers(give), RejectReason.NOT_ENOUGH_CARDS)
    }

    private fun closeOffer(reason: TradeCloseReason) {
        val offer = state.tradeOffer ?: return
        state = state.copy(tradeOffer = null)
        events += GameEvent.TradeClosed(offer.id, reason)
    }

    // Duelo en la isla

    /**
     * Por cada camino o poblado propio va uno de un neutral. Si no hay lugar para un poblado va un camino, y si
     * tampoco, nada. Después siguen los [freeRoads] que queden de Construcción de carreteras.
     */
    private fun startNeutralPiece(piece: NeutralPiece, freeRoads: Int = 0) {
        val fits = when (piece) {
            NeutralPiece.SETTLEMENT -> state.neutrals.any { state.neutralSettlementSpots(it).isNotEmpty() }
            NeutralPiece.ROAD -> state.neutrals.any { state.neutralRoadSpots(it).isNotEmpty() }
        }
        when {
            fits -> state = state.copy(phase = Phase.PlaceNeutral(piece, freeRoads))
            piece == NeutralPiece.SETTLEMENT -> startNeutralPiece(NeutralPiece.ROAD, freeRoads)
            else -> continueRoadBuilding(freeRoads)
        }
    }

    private fun placeNeutralSettlement(neutral: Int, vertex: VertexId) {
        val phase = requireNeutralPiece(NeutralPiece.SETTLEMENT, neutral)
        check(state.settlementsLeft(neutral) > 0, RejectReason.NO_PIECES_LEFT)
        check(state.canPlaceSettlement(neutral, vertex), RejectReason.INVALID_PLACE)
        state = state.copy(buildings = state.buildings + (vertex to Building(neutral)))
        events += GameEvent.NeutralSettlementPlaced(active, neutral, vertex)
        updateLongestRoad()
        continueRoadBuilding(phase.freeRoads)
    }

    private fun placeNeutralRoad(neutral: Int, edge: EdgeId) {
        val phase = requireNeutralPiece(NeutralPiece.ROAD, neutral)
        check(state.roadsLeft(neutral) > 0, RejectReason.NO_PIECES_LEFT)
        check(state.canPlaceRoad(neutral, edge), RejectReason.INVALID_PLACE)
        state = state.copy(roads = state.roads + (edge to neutral))
        events += GameEvent.NeutralRoadPlaced(active, neutral, edge)
        updateLongestRoad()
        continueRoadBuilding(phase.freeRoads)
    }

    private fun requireNeutralPiece(piece: NeutralPiece, neutral: Int): Phase.PlaceNeutral {
        val phase = state.phase as? Phase.PlaceNeutral ?: reject(RejectReason.WRONG_PHASE)
        check(phase.piece == piece, RejectReason.WRONG_PHASE)
        check(neutral in state.neutrals, RejectReason.INVALID_RECIPIENT)
        return phase
    }

    private fun forceTrade() {
        requireTokenAction()
        val rival = 1 - active
        val count = minOf(Rules.FORCED_TRADE_CARDS.toLong(), state.players[rival].hand.total).toInt()
        check(state.players[active].hand.total + count >= Rules.FORCED_TRADE_CARDS, RejectReason.NOT_ENOUGH_CARDS)
        payTokenAction()
        val taken = randomCards(rival, count)
        transfer(rival, active, taken)
        state = state.copy(phase = Phase.ForcedTrade)
        events += GameEvent.ForcedTradeTaken(active, rival, taken)
    }

    private fun giveCards(cards: ResourceCounts) {
        check(state.phase == Phase.ForcedTrade, RejectReason.WRONG_PHASE)
        check(cards.total == Rules.FORCED_TRADE_CARDS.toLong(), RejectReason.WRONG_AMOUNT)
        check(state.players[active].hand.covers(cards), RejectReason.NOT_ENOUGH_CARDS)
        val rival = 1 - active
        transfer(active, rival, cards)
        state = state.copy(phase = Phase.Turn)
        events += GameEvent.ForcedTradeGiven(active, rival, cards)
    }

    private fun sendRobberToDesert() {
        requireTokenAction()
        check(state.robber != state.board.desert, RejectReason.ROBBER_MUST_MOVE)
        payTokenAction()
        placeRobber(state.board.desert)
    }

    private fun discardKnight() {
        requireDuelTurn()
        check(!state.hasDiscardedKnight, RejectReason.KNIGHT_ALREADY_DISCARDED)
        check(state.players[active].playedKnights > 0, RejectReason.NO_PLAYED_KNIGHT)
        updatePlayer(active) { it.copy(playedKnights = it.playedKnights - 1) }
        state = state.copy(hasDiscardedKnight = true, usedProgressCards = state.usedProgressCards + DevCard.KNIGHT)
        events += GameEvent.KnightDiscarded(active)
        gainTokens(Rules.TOKENS_FOR_KNIGHT)
        recountLargestArmy()
    }

    /** Un poblado propio da fichas si toca el desierto o la costa. */
    private fun gainTokensAt(vertex: VertexId) {
        if (!state.isDuel) return
        val desert = state.board.tilesAt(vertex).any { it.terrain == Terrain.DESERT }
        gainTokens(
            (if (desert) Rules.TOKENS_FOR_DESERT else 0) +
                (if (state.board.isCoastal(vertex)) Rules.TOKENS_FOR_COAST else 0),
        )
    }

    /** Si no quedan tantas, se cobran las que haya. */
    private fun gainTokens(count: Int) {
        val gained = minOf(count, state.tokensLeft)
        if (gained == 0) return
        updatePlayer(active) { it.copy(tokens = it.tokens + gained) }
        events += GameEvent.TokensGained(active, gained)
    }

    private fun requireDuelTurn() {
        check(state.isDuel, RejectReason.ONLY_IN_DUEL)
        requireTurnPhase()
    }

    private fun requireTokenAction() {
        requireDuelTurn()
        check(!state.hasUsedTokens, RejectReason.TOKENS_ALREADY_USED)
        check(state.players[active].tokens >= state.tokenActionCost(active), RejectReason.NOT_ENOUGH_TOKENS)
    }

    private fun payTokenAction() {
        val cost = state.tokenActionCost(active)
        updatePlayer(active) { it.copy(tokens = it.tokens - cost) }
        state = state.copy(hasUsedTokens = true)
        events += GameEvent.TokensPaid(active, cost)
    }

    // Cartas especiales y final

    private fun updateLongestRoad() {
        val lengths = state.owners.map(state::longestRoad)
        val best = lengths.max()
        val holder = state.longestRoadHolder
        val leaders = lengths.indices.filter { lengths[it] == best }
        val next = when {
            best < Rules.MIN_LONGEST_ROAD -> null
            holder in leaders -> holder
            else -> leaders.singleOrNull()
        }
        if (next == holder) return
        state = state.copy(longestRoadHolder = next)
        events += GameEvent.LongestRoadChanged(holder, next)
    }

    private fun updateLargestArmy() {
        val holder = state.largestArmyHolder
        val knights = state.players[active].playedKnights
        val toBeat = holder?.let { state.players[it].playedKnights } ?: (Rules.MIN_LARGEST_ARMY - 1)
        if (holder == active || knights <= toBeat) return
        state = state.copy(largestArmyHolder = active)
        events += GameEvent.LargestArmyChanged(holder, active)
    }

    /** Al descartar un Caballero la tiene quien tenga más, con 3 como mínimo. Si empatan, queda afuera. */
    private fun recountLargestArmy() {
        val holder = state.largestArmyHolder
        val best = state.players.maxOf { it.playedKnights }
        val next = state.players.indices.singleOrNull { state.players[it].playedKnights == best }
            ?.takeIf { best >= Rules.MIN_LARGEST_ARMY }
        if (next == holder) return
        state = state.copy(largestArmyHolder = next)
        events += GameEvent.LargestArmyChanged(holder, next)
    }

    private fun checkVictory() {
        if (state.phase is Phase.SetupSettlement || state.phase is Phase.SetupRoad || state.phase is Phase.GameOver) return
        if (state.totalPoints(active) < Rules.POINTS_TO_WIN) return
        state = state.copy(phase = Phase.GameOver(active), tradeOffer = null)
        events += GameEvent.GameWon(active)
    }

    // Ayudas

    private fun requireTurnPhase() = check(state.phase == Phase.Turn, RejectReason.WRONG_PHASE)

    private fun requireRolledTurn() {
        requireTurnPhase()
        check(state.hasRolled, RejectReason.MUST_ROLL_FIRST)
    }

    private fun updatePlayer(player: Int, change: (PlayerState) -> PlayerState) {
        state = state.copy(players = state.players.mapIndexed { i, p -> if (i == player) change(p) else p })
    }

    private fun takeFromBank(player: Int, cards: ResourceCounts) {
        state = state.copy(bank = state.bank - cards)
        updatePlayer(player) { it.copy(hand = it.hand + cards) }
    }

    private fun payToBank(player: Int, cards: ResourceCounts) {
        check(state.players[player].hand.covers(cards), RejectReason.NOT_ENOUGH_CARDS)
        updatePlayer(player) { it.copy(hand = it.hand - cards) }
        state = state.copy(bank = state.bank + cards)
    }

    private fun transfer(from: Int, to: Int, cards: ResourceCounts) {
        updatePlayer(from) { it.copy(hand = it.hand - cards) }
        updatePlayer(to) { it.copy(hand = it.hand + cards) }
    }

    private fun check(condition: Boolean, reason: RejectReason) {
        if (!condition) reject(reason)
    }

    private fun reject(reason: RejectReason): Nothing = throw RejectedCommand(reason)
}
