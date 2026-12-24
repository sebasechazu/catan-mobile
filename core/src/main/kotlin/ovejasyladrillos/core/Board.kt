package ovejasyladrillos.core

import kotlinx.serialization.Serializable

@Serializable
public data class HexTile(val hex: Hex, val terrain: Terrain, val number: Int?)

/** Puerto en el lado de mar de un hexágono. Sin [resource] es genérico (3:1); con él, 2:1. */
@Serializable
public data class Port(val landHex: Hex, val side: HexSide, val resource: Resource?) {
    public val rate: Int
        get() = if (resource == null) 3 else 2

    public val vertices: List<VertexId>
        get() = landHex.edge(side).endpoints
}

@Serializable
public data class Board(val tiles: List<HexTile>, val ports: List<Port>) {
    private val tileByHex: Map<Hex, HexTile> by lazy { tiles.associateBy { it.hex } }

    private val tilesByVertex: Map<VertexId, List<HexTile>> by lazy {
        vertices.associateWith { v -> v.hexes.mapNotNull(tileByHex::get) }
    }

    private val portByVertex: Map<VertexId, Port> by lazy {
        ports.flatMap { port -> port.vertices.map { it to port } }.toMap()
    }

    private val edgesByVertex: Map<VertexId, List<EdgeId>> by lazy {
        edges.flatMap { e -> e.endpoints.map { it to e } }.groupBy({ it.first }, { it.second })
    }

    public val vertices: Set<VertexId> by lazy { tiles.flatMapTo(LinkedHashSet()) { it.hex.vertices } }

    public val edges: Set<EdgeId> by lazy {
        tiles.flatMapTo(LinkedHashSet()) { tile -> HexSide.entries.map(tile.hex::edge) }
    }

    public val desert: Hex
        get() = tiles.first { it.terrain == Terrain.DESERT }.hex

    public fun tile(hex: Hex): HexTile? = tileByHex[hex]

    public fun tilesAt(vertex: VertexId): List<HexTile> = tilesByVertex[vertex].orEmpty()

    public fun portAt(vertex: VertexId): Port? = portByVertex[vertex]

    /** Si [vertex] toca el mar. */
    public fun isCoastal(vertex: VertexId): Boolean = tilesAt(vertex).size < vertex.hexes.size

    public fun edgesAt(vertex: VertexId): List<EdgeId> = edgesByVertex[vertex].orEmpty()

    /** Vértices a un camino de distancia. */
    public fun neighborsOf(vertex: VertexId): List<VertexId> =
        edgesAt(vertex).map { edge -> edge.endpoints.first { it != vertex } }
}
