package ovejasyladrillos.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

public object BoardFactory {
    private const val RADIUS = 2

    /** Fichas de número en el orden de sus letras, de la A a la R. */
    private val NUMBERS = listOf(5, 2, 6, 3, 8, 10, 9, 12, 11, 4, 8, 10, 9, 4, 5, 6, 3, 11)

    private val json = Json { ignoreUnknownKeys = true }

    private val beginner: Board by lazy(::loadBeginner)

    /** Tablero fijo para principiantes, leído de `beginner_board.json`. */
    public fun beginner(): Board = beginner

    /** Terrenos y puertos al azar, con los números en la espiral oficial. */
    public fun random(rng: Rng): Board {
        val terrains = rng.shuffled(beginner.tiles.map { it.terrain })
        val portTypes = rng.shuffled(beginner.ports.map { it.resource })
        return arrange(terrains, portTypes, HexSide.entries[rng.nextInt(HexSide.entries.size)])
    }

    /** [terrains] va en el orden de la espiral que empieza en la esquina [corner]. */
    internal fun arrange(terrains: List<Terrain>, portTypes: List<Resource?>, corner: HexSide): Board {
        val numbers = NUMBERS.iterator()
        val tiles = spiral(corner).zip(terrains) { hex, terrain ->
            HexTile(hex, terrain, if (terrain == Terrain.DESERT) null else numbers.next())
        }
        val ports = beginner.ports.zip(portTypes) { port, type -> port.copy(resource = type) }
        return Board(tiles, ports)
    }

    /** Del borde al centro, en sentido antihorario. */
    internal fun spiral(corner: HexSide): List<Hex> = buildList {
        val sides = HexSide.entries
        for (ring in RADIUS downTo 1) {
            var hex = Hex(corner.dq * ring, corner.dr * ring)
            for (turn in 0 until 6) {
                val step = sides[(corner.ordinal + turn + 2) % 6]
                repeat(ring) {
                    add(hex)
                    hex = hex.neighbor(step)
                }
            }
        }
        add(Hex(0, 0))
    }

    private fun loadBeginner(): Board {
        val text = checkNotNull(BoardFactory::class.java.getResource("/beginner_board.json")) {
            "Falta beginner_board.json"
        }.readText()
        val file = json.decodeFromString<BoardFile>(text)
        return Board(
            tiles = file.hexes.map { HexTile(Hex(it.q, it.r), it.terrain, it.number) },
            ports = file.ports.map { port ->
                val resource = if (port.type == "GENERIC") null else Resource.valueOf(port.type)
                Port(port.landHex, port.side, resource).also { check(it.rate == port.ratio) }
            },
        )
    }

    @Serializable
    private class BoardFile(val hexes: List<HexEntry>, val ports: List<PortEntry>)

    @Serializable
    private class HexEntry(val q: Int, val r: Int, val terrain: Terrain, val number: Int?)

    @Serializable
    private class PortEntry(val landHex: Hex, val side: HexSide, val type: String, val ratio: Int)
}
