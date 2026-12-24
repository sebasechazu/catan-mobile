package ovejasyladrillos.core

import kotlinx.serialization.Serializable

@Serializable
public enum class Resource { WOOD, BRICK, WOOL, GRAIN, ORE }

@Serializable
public enum class Terrain(public val resource: Resource?) {
    WOOD(Resource.WOOD),
    BRICK(Resource.BRICK),
    WOOL(Resource.WOOL),
    GRAIN(Resource.GRAIN),
    ORE(Resource.ORE),
    DESERT(null),
}

/** Cantidad de cartas de cada recurso. Nunca hay cantidades negativas. */
@Serializable
public data class ResourceCounts(
    val wood: Int = 0,
    val brick: Int = 0,
    val wool: Int = 0,
    val grain: Int = 0,
    val ore: Int = 0,
) {
    init {
        require(wood >= 0 && brick >= 0 && wool >= 0 && grain >= 0 && ore >= 0) {
            "Cantidad de recursos negativa: $wood, $brick, $wool, $grain, $ore"
        }
    }

    // En Long: un comando armado a mano no puede dar la vuelta con números enormes.
    public val total: Long
        get() = wood.toLong() + brick + wool + grain + ore

    public val isEmpty: Boolean
        get() = total == 0L

    public operator fun get(resource: Resource): Int = when (resource) {
        Resource.WOOD -> wood
        Resource.BRICK -> brick
        Resource.WOOL -> wool
        Resource.GRAIN -> grain
        Resource.ORE -> ore
    }

    public operator fun plus(other: ResourceCounts): ResourceCounts = ResourceCounts(
        wood + other.wood,
        brick + other.brick,
        wool + other.wool,
        grain + other.grain,
        ore + other.ore,
    )

    public operator fun minus(other: ResourceCounts): ResourceCounts = ResourceCounts(
        wood - other.wood,
        brick - other.brick,
        wool - other.wool,
        grain - other.grain,
        ore - other.ore,
    )

    public fun covers(cost: ResourceCounts): Boolean = Resource.entries.all { this[it] >= cost[it] }

    public fun sharesResourceWith(other: ResourceCounts): Boolean =
        Resource.entries.any { this[it] > 0 && other[it] > 0 }

    /** Las cartas una por una, en orden fijo. Sirve para elegir una al azar. */
    public fun toCards(): List<Resource> = Resource.entries.flatMap { r -> List(this[r]) { r } }

    public companion object {
        public val NONE: ResourceCounts = ResourceCounts()

        public fun of(resource: Resource, count: Int = 1): ResourceCounts = build { if (it == resource) count else 0 }

        public fun build(count: (Resource) -> Int): ResourceCounts = ResourceCounts(
            count(Resource.WOOD),
            count(Resource.BRICK),
            count(Resource.WOOL),
            count(Resource.GRAIN),
            count(Resource.ORE),
        )
    }
}
