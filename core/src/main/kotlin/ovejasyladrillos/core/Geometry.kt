package ovejasyladrillos.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** Lados de un hexágono con la punta hacia arriba, en sentido antihorario desde el este. */
@Serializable
public enum class HexSide(internal val dq: Int, internal val dr: Int) {
    E(1, 0),
    NE(1, -1),
    NW(0, -1),
    W(-1, 0),
    SW(-1, 1),
    SE(0, 1),
}

/** Hexágono en coordenadas axiales, con `r` creciendo hacia abajo. */
@Serializable
public data class Hex(val q: Int, val r: Int) {
    public fun neighbor(side: HexSide): Hex = Hex(q + side.dq, r + side.dr)

    public val neighbors: List<Hex>
        get() = HexSide.entries.map(::neighbor)

    /** Los 6 vértices, en sentido horario desde la punta de arriba. */
    public val vertices: List<VertexId>
        get() = listOf(
            VertexId(q, r, VertexId.Tip.N),
            VertexId(q + 1, r - 1, VertexId.Tip.S),
            VertexId(q, r + 1, VertexId.Tip.N),
            VertexId(q, r, VertexId.Tip.S),
            VertexId(q - 1, r + 1, VertexId.Tip.N),
            VertexId(q, r - 1, VertexId.Tip.S),
        )

    public fun edge(side: HexSide): EdgeId = when (side) {
        HexSide.NE -> EdgeId(q, r, EdgeId.Side.NE)
        HexSide.E -> EdgeId(q, r, EdgeId.Side.E)
        HexSide.SE -> EdgeId(q, r, EdgeId.Side.SE)
        HexSide.SW -> EdgeId(q - 1, r + 1, EdgeId.Side.NE)
        HexSide.W -> EdgeId(q - 1, r, EdgeId.Side.E)
        HexSide.NW -> EdgeId(q, r - 1, EdgeId.Side.SE)
    }
}

/**
 * Vértice con un único nombre posible: la punta de arriba (N) o de abajo (S) de un hexágono.
 * Todo vértice es punta de exactamente un hexágono, que puede ser de mar.
 */
@Serializable(with = VertexIdSerializer::class)
public data class VertexId(val q: Int, val r: Int, val tip: Tip) {
    public enum class Tip { N, S }

    /** Los 3 hexágonos que se tocan acá, contando los de mar. */
    public val hexes: List<Hex>
        get() = when (tip) {
            Tip.N -> listOf(Hex(q, r), Hex(q, r - 1), Hex(q + 1, r - 1))
            Tip.S -> listOf(Hex(q, r), Hex(q - 1, r + 1), Hex(q, r + 1))
        }

    override fun toString(): String = "$q,$r,$tip"
}

/** Arista con un único nombre posible: el lado NE, E o SE de un hexágono, que puede ser de mar. */
@Serializable(with = EdgeIdSerializer::class)
public data class EdgeId(val q: Int, val r: Int, val side: Side) {
    public enum class Side { NE, E, SE }

    public val endpoints: List<VertexId>
        get() {
            val corners = Hex(q, r).vertices
            return listOf(corners[side.ordinal], corners[side.ordinal + 1])
        }

    override fun toString(): String = "$q,$r,$side"
}

// Como texto ("q,r,lado") para poder usarlos de clave en los mapas de JSON.
internal object VertexIdSerializer : KSerializer<VertexId> by textSerializer(
    "VertexId",
    { q, r, s -> VertexId(q, r, VertexId.Tip.valueOf(s)) },
)

internal object EdgeIdSerializer : KSerializer<EdgeId> by textSerializer(
    "EdgeId",
    { q, r, s -> EdgeId(q, r, EdgeId.Side.valueOf(s)) },
)

private fun <T : Any> textSerializer(name: String, create: (Int, Int, String) -> T): KSerializer<T> =
    object : KSerializer<T> {
        override val descriptor: SerialDescriptor =
            PrimitiveSerialDescriptor("ovejasyladrillos.core.$name", PrimitiveKind.STRING)

        override fun serialize(encoder: Encoder, value: T) = encoder.encodeString(value.toString())

        override fun deserialize(decoder: Decoder): T {
            val text = decoder.decodeString()
            return try {
                val (q, r, s) = text.split(',').also { require(it.size == 3) }
                create(q.toInt(), r.toInt(), s)
            } catch (e: IllegalArgumentException) {
                throw SerializationException("$name inválido: $text", e)
            }
        }
    }
