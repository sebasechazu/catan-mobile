package ovejasyladrillos.core

// Dónde se puede poner cada cosa. Lo usan el motor para validar y la app para marcar los lugares.
// Miran solo el tablero: que alcancen las cartas o las piezas se revisa aparte.

public fun PublicState.canPlaceSettlement(player: Int, vertex: VertexId): Boolean {
    if (vertex !in board.vertices || vertex in buildings) return false
    if (board.neighborsOf(vertex).any { it in buildings }) return false
    // Un poblado neutral no necesita un camino.
    return phase is Phase.SetupSettlement || player in neutrals || board.edgesAt(vertex).any { roads[it] == player }
}

public fun PublicState.canPlaceCity(player: Int, vertex: VertexId): Boolean =
    buildings[vertex] == Building(player, isCity = false)

public fun PublicState.canPlaceRoad(player: Int, edge: EdgeId): Boolean {
    if (edge !in board.edges || edge in roads) return false
    val phase = phase
    if (phase is Phase.SetupRoad) return phase.settlement in edge.endpoints
    return edge.endpoints.any { vertex ->
        when (buildings[vertex]?.owner) {
            player -> true
            null -> board.edgesAt(vertex).any { roads[it] == player }
            else -> false
        }
    }
}

public fun PublicState.settlementSpots(player: Int): List<VertexId> =
    board.vertices.filter { canPlaceSettlement(player, it) }

public fun PublicState.citySpots(player: Int): List<VertexId> =
    board.vertices.filter { canPlaceCity(player, it) }

public fun PublicState.roadSpots(player: Int): List<EdgeId> =
    board.edges.filter { canPlaceRoad(player, it) }

/** Los lugares para el poblado que le toca a [neutral]. Ninguno si no le quedan. */
public fun PublicState.neutralSettlementSpots(neutral: Int): List<VertexId> =
    if (settlementsLeft(neutral) > 0) settlementSpots(neutral) else emptyList()

/** Los lugares para el camino que le toca a [neutral]. Ninguno si no le quedan. */
public fun PublicState.neutralRoadSpots(neutral: Int): List<EdgeId> =
    if (roadsLeft(neutral) > 0) roadSpots(neutral) else emptyList()

/** A dónde puede ir el ladrón. Si el amigable no tiene lugar, va al desierto o se queda ahí. */
public fun PublicState.robberSpots(): List<Hex> = board.tiles.map { it.hex }
    .filter { hex -> hex != robber && hex.vertices.none { v -> buildings[v]?.let { isProtectedFromRobber(it.owner) } == true } }
    .ifEmpty { listOf(board.desert) }

/** Rivales de [player] a los que se les puede robar desde [hex], tengan cartas o no. */
public fun PublicState.robberVictims(player: Int, hex: Hex): Set<Int> =
    hex.vertices.mapNotNullTo(LinkedHashSet()) { buildings[it]?.owner }
        .apply { removeAll { it == player || it in neutrals || isProtectedFromRobber(it) } }

/** Cuántas cartas iguales de [resource] pide la banca por una, según los puertos de [player]. */
public fun PublicState.bankRate(player: Int, resource: Resource): Int =
    board.ports
        .filter { it.resource == null || it.resource == resource }
        .filter { port -> port.vertices.any { buildings[it]?.owner == player } }
        .minOfOrNull { it.rate }
        ?: Rules.BANK_RATE

/** Largo del camino continuo más largo: no repite aristas ni atraviesa edificios de otros. */
public fun PublicState.longestRoad(player: Int): Int {
    // La compu la calcula miles de veces por partida: primero se arma la red propia y después se recorre.
    val exits = HashMap<VertexId, MutableList<Pair<Int, VertexId>>>()
    var count = 0
    for ((edge, owner) in roads) {
        if (owner != player) continue
        val (a, b) = edge.endpoints.toList()
        exits.getOrPut(a) { ArrayList(3) } += count to b
        exits.getOrPut(b) { ArrayList(3) } += count to a
        count++
    }
    val used = BooleanArray(count)
    val blocked = exits.keys.filterTo(HashSet()) { vertex -> buildings[vertex].let { it != null && it.owner != player } }

    fun longestFrom(vertex: VertexId): Int {
        var best = 0
        for ((road, next) in exits.getValue(vertex)) {
            if (used[road]) continue
            used[road] = true
            best = maxOf(best, 1 + if (next in blocked) 0 else longestFrom(next))
            used[road] = false
        }
        return best
    }

    return exits.keys.maxOfOrNull(::longestFrom) ?: 0
}
