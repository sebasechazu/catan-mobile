package ovejasyladrillos.core

import kotlin.math.abs

/** Algo a lo que la compu puede apuntar. */
internal sealed interface Plan {
    val cost: ResourceCounts

    /** Cuánto suma, medido en puntos de victoria. */
    val value: Double

    data class Settlement(val vertex: VertexId, val path: List<EdgeId>, override val value: Double) : Plan {
        override val cost = Rules.SETTLEMENT_COST + roads(path.size)
    }

    data class City(val vertex: VertexId, override val value: Double) : Plan {
        override val cost get() = Rules.CITY_COST
    }

    data class Road(val path: List<EdgeId>, override val value: Double) : Plan {
        override val cost = roads(path.size)
    }

    data class Card(override val value: Double) : Plan {
        override val cost get() = Rules.DEV_CARD_COST
    }

    companion object {
        fun roads(count: Int) = ResourceCounts(wood = count, brick = count)
    }
}

/** Cuánto pesa cada cosa al decidir. Los valores salen de probarla en miles de partidas. */
internal data class BotWeights(
    /** Lo que vale, en puntos, cada forma de 36 de cobrar una carta por tirada, al empezar la partida. */
    val pip: Double = 0.2,
    /** Cuánto menos vale cobrar más de lo que ya se cobra. */
    val saturation: Double = 0.08,
    /** Tiradas que se le suman a toda espera: cuanto más alto, menos apuro. */
    val patience: Double = 6.0,
    val card: Double = 1.1,
    val army: Double = 0.5,
    val longestRoad: Double = 1.6,
    /** Lo que se descuenta por cada camino que falta para llegar a un lugar. */
    val distance: Double = 0.85,
    val port: Double = 0.5,
    /** Con una juega igual de bien que con dos, y molesta menos a quien tiene que contestar. */
    val offersPerTurn: Int = 1,
    /** Si acepta los cambios que no la acercan ni la alejan de su plan, para que comerciar con ella valga la pena. */
    val acceptsEvenTrades: Boolean = true,
)

/** Los planes posibles y cuánto falta para cada uno, según lo que ve la compu. */
internal class BotPlans(private val view: PlayerGameView, private val weights: BotWeights) {
    private val me = view.player

    /** Formas de 36 de cobrar cada recurso. El hexágono del ladrón cuenta la mitad, porque se va a ir. */
    private val income = DoubleArray(Resource.entries.size).also { income ->
        for (tile in view.board.tiles) {
            val resource = tile.terrain.resource ?: continue
            val yields = tile.hex.vertices.sumOf { v ->
                val building = view.buildings[v]
                if (building?.owner != me) 0 else if (building.isCity) 2 else 1
            }
            val blocked = if (tile.hex == view.robber) 0.5 else 1.0
            income[resource.ordinal] += yields * pips(tile.number) * blocked
        }
    }

    private val rates = IntArray(income.size) { view.bankRate(me, Resource.entries[it]) }

    /** Cuánto de la partida queda: baja a medida que alguien se acerca a ganar. */
    private val remaining: Double =
        1 - (view.players.indices.maxOf { if (it == me) view.totalPoints else view.visiblePoints(it) } - 2).coerceAtLeast(0) / 9.0

    val all: List<Plan> by lazy {
        buildList {
            if (view.settlementsLeft(me) > 0) addAll(settlements())
            if (view.citiesLeft(me) > 0) {
                view.citySpots(me).mapTo(this) { Plan.City(it, 1 + incomeValue(it) * weights.pip * remaining) }
            }
            longestRoadPlan()?.let(::add)
            if (view.devCardsLeft > 0) add(Plan.Card(cardValue()))
        }
    }

    /** Tiradas que faltan para pagar [cost] con [hand], cobrando lo esperado y cambiando con la banca lo que sobra. */
    fun rollsToAfford(hand: ResourceCounts, cost: ResourceCounts): Int {
        if (canAfford(hand, cost, 0)) return 0
        // Con más tiradas siempre se está más cerca, así que alcanza con buscar por mitades.
        var low = 1
        var high = MAX_ROLLS
        while (low < high) {
            val middle = (low + high) / 2
            if (canAfford(hand, cost, middle)) high = middle else low = middle + 1
        }
        return low
    }

    private fun canAfford(hand: ResourceCounts, cost: ResourceCounts, rolls: Int): Boolean {
        var missing = 0.0
        var spare = 0.0
        for (resource in Resource.entries) {
            val i = resource.ordinal
            val left = hand[resource] + income[i] * rolls / 36 - cost[resource]
            when {
                left < 0 -> missing -= left
                rolls == 0 -> spare += left.toInt() / rates[i]
                else -> spare += left / rates[i]
            }
        }
        return missing <= spare
    }

    fun score(plan: Plan, hand: ResourceCounts): Double {
        val rolls = rollsToAfford(hand, plan.cost)
        val wins = view.totalPoints + pointsOf(plan) >= Rules.POINTS_TO_WIN
        return plan.value * (if (wins) 4 else 1) / (rolls + weights.patience)
    }

    fun best(hand: ResourceCounts): Plan? = all.maxByOrNull { score(it, hand) }

    /** Qué tan bien parada deja esta mano: el mejor plan, y algo del segundo por si el primero se cae. */
    fun handValue(hand: ResourceCounts): Double {
        val scores = all.map { score(it, hand) }.sortedDescending()
        return (scores.getOrNull(0) ?: 0.0) + 0.3 * (scores.getOrNull(1) ?: 0.0)
    }

    private fun pointsOf(plan: Plan): Int = when (plan) {
        is Plan.Settlement, is Plan.City -> 1
        is Plan.Road -> 2
        is Plan.Card -> 0
    }

    /** Lo que se cobra en [vertex], pesado por cuánto sirve cada recurso. */
    fun incomeValue(vertex: VertexId): Double = view.board.tilesAt(vertex).sumOf { tile ->
        val resource = tile.terrain.resource ?: return@sumOf 0.0
        pips(tile.number) * usefulness(resource) / (1 + weights.saturation * income[resource.ordinal])
    }

    private fun usefulness(resource: Resource): Double = when (resource) {
        Resource.WOOD, Resource.BRICK -> 1.0
        Resource.WOOL -> 0.8
        Resource.GRAIN, Resource.ORE -> 1.1
    }

    fun portValue(vertex: VertexId): Double {
        val port = view.board.portAt(vertex) ?: return 0.0
        val resource = port.resource
        if (resource == null) return if (rates.all { it == Rules.BANK_RATE }) weights.port else weights.port / 3
        if (rates[resource.ordinal] == port.rate) return 0.0
        val here = view.board.tilesAt(vertex).filter { it.terrain.resource == resource }.sumOf { pips(it.number) }
        return weights.port * ((income[resource.ordinal] + here) / 6).coerceAtMost(2.0)
    }

    fun spotValue(vertex: VertexId): Double =
        1 + (incomeValue(vertex) * weights.pip + portValue(vertex)) * remaining

    private fun settlements(): List<Plan.Settlement> = paths(MAX_PATH).mapNotNull { (vertex, path) ->
        if (vertex in view.buildings || view.board.neighborsOf(vertex).any { it in view.buildings }) return@mapNotNull null
        if (path.size > view.roadsLeft(me)) return@mapNotNull null
        // Si un rival ya llegó, puede ganar el lugar de mano.
        val contested = view.board.edgesAt(vertex).any { edge -> view.roads[edge].let { it != null && it != me } }
        val risk = if (contested && path.isNotEmpty()) 0.6 else 1.0
        var value = spotValue(vertex) * risk
        repeat(path.size) { value *= weights.distance }
        Plan.Settlement(vertex, path, value)
    }

    /** Los vértices a los que llega [player] con hasta [limit] caminos más, y por dónde. */
    fun paths(limit: Int, player: Int = me, state: PublicState = view): Map<VertexId, List<EdgeId>> {
        val found = LinkedHashMap<VertexId, List<EdgeId>>()
        state.roads.filterValues { it == player }.keys.flatMap { it.endpoints }.forEach { found[it] = emptyList() }
        state.buildings.filterValues { it.owner == player }.keys.forEach { found[it] = emptyList() }
        val queue = ArrayDeque(found.keys)
        while (queue.isNotEmpty()) {
            val vertex = queue.removeFirst()
            val path = found.getValue(vertex)
            val owner = state.buildings[vertex]?.owner
            if (path.size == limit || (owner != null && owner != player)) continue
            for (edge in state.board.edgesAt(vertex)) {
                if (edge in state.roads) continue
                val next = edge.endpoints.first { it != vertex }
                if (next in found) continue
                found[next] = path + edge
                queue += next
            }
        }
        return found
    }

    /** Cuánto lugar para crecer le queda a [player] en [state]: los poblados que tiene cerca, pesados por lo que cobran. */
    fun roomToGrow(player: Int, state: PublicState): Double = paths(NEAR, player, state).entries.sumOf { (vertex, path) ->
        val isOpen = vertex !in state.buildings && state.board.neighborsOf(vertex).none { it in state.buildings }
        if (isOpen) state.board.tilesAt(vertex).sumOf { pips(it.number) }.toDouble() / (1 + path.size) else 0.0
    }

    /** El menor agregado de caminos que da la Gran Ruta, si está a mano. */
    private fun longestRoadPlan(): Plan.Road? {
        if (view.longestRoadHolder == me) return null
        val toBeat = maxOf(
            Rules.MIN_LONGEST_ROAD - 1,
            view.longestRoadHolder?.let(view::longestRoad) ?: 0,
        )
        val own = view.longestRoad(me)
        val limit = minOf(MAX_PATH, view.roadsLeft(me))
        if (own + limit <= toBeat) return null
        var beam = listOf(emptyList<EdgeId>() to view)
        repeat(limit) {
            val extended = beam.flatMap { (path, state) ->
                state.roadSpots(me).map { edge ->
                    val next = state.copy(roads = state.roads + (edge to me))
                    Triple(path + edge, next, next.longestRoad(me))
                }
            }.sortedByDescending { it.third }
            val winner = extended.firstOrNull() ?: return null
            if (winner.third > toBeat) {
                val fromRival = if (view.longestRoadHolder != null) 0.5 else 0.0
                return Plan.Road(winner.first, weights.longestRoad + fromRival)
            }
            beam = extended.take(3).map { it.first to it.second }
        }
        return null
    }

    private fun cardValue(): Double {
        val knights = view.players[me].playedKnights + (view.devCards + view.newDevCards).count { it == DevCard.KNIGHT }
        val holder = view.largestArmyHolder
        val needed = when (holder) {
            me -> return weights.card
            null -> Rules.MIN_LARGEST_ARMY - knights
            else -> view.players[holder].playedKnights + 1 - knights
        }
        return weights.card + if (needed <= 0) 0.0 else weights.army / needed
    }

    companion object {
        private const val MAX_ROLLS = 60
        private const val MAX_PATH = 3

        /** Hasta cuántos caminos se mira al calcular el lugar para crecer. */
        private const val NEAR = 2

        /** De las 36 combinaciones de dos dados, cuántas dan [number]. */
        fun pips(number: Int?): Int = if (number == null) 0 else 6 - abs(7 - number)
    }
}
