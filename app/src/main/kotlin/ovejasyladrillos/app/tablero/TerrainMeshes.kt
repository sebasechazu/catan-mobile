package ovejasyladrillos.app.tablero

import dev.romainguy.kotlin.math.Float3
import ovejasyladrillos.core.HexTile
import ovejasyladrillos.core.Terrain
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// Lo alto va atrás y lo bajo adelante, para que nada tape el número, y ni tan alto ni tan atrás como para
// tapar los caminos del fondo. Todo queda a menos de 0,75 del
// centro, así los vértices y las aristas están libres para las piezas.

internal fun ColoredMeshes.addTerrain(tile: HexTile) {
    val scene = ColoredMeshes()
    val scenery = Scenery(scene, tile.hex.center, Random(tile.hex.q * 31 + tile.hex.r * 17 + 100))
    when (tile.terrain) {
        Terrain.WOOD -> scenery.forest()
        Terrain.BRICK -> scenery.clayPit()
        Terrain.WOOL -> scenery.pasture()
        Terrain.GRAIN -> scenery.field()
        Terrain.ORE -> scenery.mountains()
        Terrain.DESERT -> scenery.desert()
    }
    val shade = this[tile.terrain.shadeColor]
    for (mesh in scene.byColor.values) mesh.shadowOn(shade, GROUND + 0.002f, tile.hex.center, 0.74f)
    append(scene)
}

private class Scenery(private val meshes: ColoredMeshes, private val center: Point, private val random: Random) {
    private fun at(x: Float, z: Float) = center + Point(x, z)

    private fun vary(amount: Float) = 1 + (random.nextFloat() - 0.5f) * amount

    fun forest() {
        for (p in random.around(12, 0.6f, 0.1f)) {
            val height = if (p.z > 0.2f) 0.34f else 0.42f
            pine(center + Point(p.x, maxOf(p.z, -0.44f)), height * vary(0.3f))
        }
        for ((x, z) in listOf(-0.22f to -0.32f, 0.02f to -0.5f, 0.24f to -0.3f)) pine(at(x, z), 0.44f * vary(0.25f))
        roundTree(at(-0.44f, 0.02f), 0.3f)
        roundTree(at(0.45f, 0.06f), 0.34f)
        // Troncos cortados.
        for ((x, y) in listOf(-0.06f to 0f, 0.06f to 0f, 0f to 0.07f)) {
            meshes[Palette.WOOD_LIGHT].softBox(at(0.02f, 0.58f + x), 0.24f, 0.07f, GROUND + y, GROUND + y + 0.07f, 0.1f, 0.02f)
        }
    }

    private fun pine(p: Point, h: Float) {
        val color = Palette.PINES[random.nextInt(Palette.PINES.size)]
        val y = GROUND
        meshes[Palette.WOOD_DARK].cylinder(p, 0.035f, y, y + h * 0.3f, sides = 6)
        for ((i, r) in listOf(0.17f, 0.135f, 0.095f).withIndex()) {
            val base = y + h * (0.18f + i * 0.24f)
            meshes[color].lathe(p, listOf(r * 0.55f to base + 0.012f, r to base, 0.002f to base + h * 0.4f), sides = 8)
        }
    }

    private fun roundTree(p: Point, h: Float) {
        meshes[Palette.WOOD_DARK].cylinder(p, 0.03f, GROUND, GROUND + h * 0.5f, sides = 6)
        meshes[Palette.LEAVES].ball(p, GROUND + h * 0.68f, 0.13f, h * 0.36f)
        meshes[Palette.LEAVES].ball(p + Point(0.07f, 0.04f), GROUND + h * 0.55f, 0.085f)
    }

    fun mountains() {
        peak(at(-0.4f, -0.3f), 0.3f, 0.5f, 1)
        peak(at(0.42f, -0.28f), 0.29f, 0.42f, 2)
        peak(at(0.02f, -0.42f), 0.33f, 0.66f, 0)
        peak(at(-0.55f, 0.08f), 0.17f, 0.24f, 2, snow = false)
        peak(at(0.57f, 0.12f), 0.16f, 0.2f, 1, snow = false)
        for (p in listOf(at(-0.36f, 0.48f), at(-0.22f, 0.6f), at(0.42f, 0.46f))) boulder(p, 0.075f * vary(0.5f))
        // Vetas de mineral.
        for ((x, z, h) in listOf(Triple(0.24f, 0.58f, 0.17f), Triple(0.31f, 0.55f, 0.11f), Triple(0.19f, 0.52f, 0.1f))) {
            meshes[Palette.CRYSTAL].cylinder(at(x, z), 0.032f, GROUND, GROUND + h * 0.7f, sides = 5)
            meshes[Palette.CRYSTAL].cone(at(x, z), 0.032f, GROUND + h * 0.7f, GROUND + h, sides = 5)
        }
    }

    private fun peak(p: Point, radius: Float, h: Float, tone: Int, snow: Boolean = true) {
        val sides = 8
        val ridges = List(sides) { if (it % 2 == 0) 1.12f * vary(0.15f) else 0.86f * vary(0.15f) }
        fun ring(r: Float, y: Float) = List(sides) {
            val a = 2 * PI * it / sides + p.x
            val k = r * ridges[it]
            Float3(p.x + (cos(a) * k).toFloat(), y, p.z + (sin(a) * k).toFloat())
        }
        val tip = List(sides) { Float3(p.x, GROUND + h, p.z) }
        val inside = Float3(p.x, GROUND + h * 0.2f, p.z)
        val upper = ring(radius * 0.3f, GROUND + h * 0.66f)
        meshes[Palette.ROCKS[tone]].crag(
            listOf(ring(radius, GROUND - 0.02f), ring(radius * 0.62f, GROUND + h * 0.34f), upper, tip),
            inside,
        )
        if (snow) {
            // El borde de la nieve sube y baja, como si chorreara.
            val edge = ring(radius * 0.4f, 0f).mapIndexed { i, v ->
                v.copy(y = GROUND + h * if (i % 2 == 0) 0.55f else 0.66f)
            }
            val top = List(sides) { Float3(p.x, GROUND + h * 1.04f, p.z) }
            meshes[Palette.WHITE].crag(listOf(edge, ring(radius * 0.2f, GROUND + h * 0.84f), top), inside)
        }
    }

    private fun boulder(p: Point, r: Float) {
        meshes[Palette.ROCKS[random.nextInt(3)]].cylinder(p, r, GROUND, GROUND + r * 1.1f, sides = 6, topRadius = r * 0.6f)
    }

    fun pasture() {
        meshes[Palette.HILL].dome(at(-0.42f, -0.36f), 0.3f, GROUND - 0.02f, GROUND + 0.13f)
        meshes[Palette.HILL].dome(at(0.3f, -0.46f), 0.32f, GROUND - 0.02f, GROUND + 0.17f)
        sheep(at(-0.4f, -0.3f), GROUND + 0.1f, 0.5f)
        sheep(at(0.26f, -0.42f), GROUND + 0.13f, -0.3f)
        sheep(at(0.52f, 0.12f), GROUND, 2.6f)
        sheep(at(-0.48f, 0.3f), GROUND, 0.2f)
        // Cerca de madera adelante.
        for (i in -2..2) meshes[Palette.WOOD].softBox(at(i * 0.15f, 0.66f), 0.035f, 0.035f, GROUND, GROUND + 0.14f, bevel = 0.01f)
        for (y in listOf(0.04f, 0.09f)) {
            meshes[Palette.WOOD_LIGHT].box(at(0f, 0.66f), 0.66f, 0.018f, GROUND + y, GROUND + y + 0.025f)
        }
        roundTree(at(-0.08f, -0.5f), 0.34f)
        for (p in random.around(11, 0.56f, 0.22f)) {
            meshes[Palette.FLOWERS[random.nextInt(3)]].dome(center + p, 0.022f, GROUND, GROUND + 0.035f, sides = 6)
        }
    }

    private fun sheep(p: Point, y: Float, turn: Float) {
        fun part(along: Float, across: Float) =
            p + Point(cos(turn) * along - sin(turn) * across, sin(turn) * along + cos(turn) * across)
        for (a in listOf(-0.06f, 0.06f)) for (b in listOf(-0.04f, 0.04f)) {
            meshes[Palette.DARK].cylinder(part(a, b), 0.018f, y, y + 0.08f, sides = 5)
        }
        val wool = meshes[Palette.WHITE]
        wool.ball(p, y + 0.13f, 0.115f, 0.085f)
        for (a in listOf(-0.075f, 0f, 0.075f)) for (b in listOf(-0.05f, 0.05f)) {
            wool.ball(part(a, b), y + 0.155f, 0.06f, 0.055f, sides = 7)
        }
        meshes[Palette.DARK].ball(part(0.145f, 0f), y + 0.16f, 0.05f, 0.055f, sides = 8)
        for (b in listOf(-0.05f, 0.05f)) meshes[Palette.DARK].ball(part(0.13f, b), y + 0.185f, 0.022f, 0.014f, sides = 5)
        wool.ball(part(0.125f, 0f), y + 0.215f, 0.035f, 0.025f, sides = 7)
    }

    fun field() {
        // Surcos de tierra con espigas, y un molino al fondo.
        for (row in -4..4) {
            val z = row * 0.14f
            val half = minOf(0.66f, 1.15f - kotlin.math.abs(z) * 1.1f)
            meshes[Palette.SOIL].softBox(at(0f, z), half * 2, 0.07f, GROUND - 0.02f, GROUND + 0.025f, bevel = 0.02f)
            var x = -half + 0.05f
            while (x < half) {
                val onToken = kotlin.math.hypot(x, z - 0.12f) < 0.4f
                val onMill = kotlin.math.hypot(x, z + 0.42f) < 0.2f
                if (!onToken && !onMill) wheat(at(x, z + (random.nextFloat() - 0.5f) * 0.03f), if (z > 0.3f) 0.17f else 0.25f)
                x += 0.105f
            }
        }
        windmill(at(0f, -0.42f))
    }

    private fun wheat(p: Point, h: Float) {
        val top = GROUND + h * vary(0.3f)
        meshes[Palette.STALK].cylinder(p, 0.012f, GROUND, top - 0.08f, sides = 4)
        meshes[Palette.WHEAT].lathe(
            p,
            listOf(0.006f to top - 0.11f, 0.034f to top - 0.07f, 0.028f to top - 0.03f, 0.002f to top + 0.02f),
            sides = 6,
        )
    }

    private fun windmill(p: Point) {
        meshes[Palette.TOKEN].cylinder(p, 0.15f, GROUND, GROUND + 0.42f, sides = 10, topRadius = 0.105f)
        meshes[Palette.WOOD].cone(p, 0.14f, GROUND + 0.42f, GROUND + 0.6f, sides = 10)
        meshes[Palette.WOOD_DARK].box(p + Point(0f, 0.135f), 0.075f, 0.03f, GROUND, GROUND + 0.13f)
        val hub = p + Point(0f, 0.15f)
        val y = GROUND + 0.4f
        meshes[Palette.WOOD_DARK].ball(hub, y, 0.03f, sides = 8)
        meshes[Palette.WOOD].box(hub, 0.52f, 0.015f, y - 0.01f, y + 0.01f)
        meshes[Palette.WOOD].box(hub, 0.02f, 0.015f, y - 0.26f, y + 0.26f)
        val sail = meshes[Palette.WHITE]
        sail.box(hub + Point(0.16f, 0.005f), 0.19f, 0.012f, y, y + 0.075f)
        sail.box(hub + Point(-0.16f, 0.005f), 0.19f, 0.012f, y - 0.075f, y)
        sail.box(hub + Point(-0.037f, 0.005f), 0.075f, 0.012f, y + 0.065f, y + 0.255f)
        sail.box(hub + Point(0.037f, 0.005f), 0.075f, 0.012f, y - 0.255f, y - 0.065f)
    }

    fun clayPit() {
        mesa(at(-0.36f, -0.34f), 0.32f, 3)
        mesa(at(0.12f, -0.5f), 0.26f, 2)
        kiln(at(0.47f, -0.2f))
        bricks(at(-0.5f, 0.22f), 0.5f)
        bricks(at(0.44f, 0.4f), -0.5f)
        for (p in listOf(at(-0.14f, 0.6f), at(0.08f, 0.64f), at(-0.62f, -0.02f))) {
            meshes[Palette.CLAYS[2]].cylinder(p, 0.055f, GROUND, GROUND + 0.05f, sides = 6, topRadius = 0.03f)
        }
    }

    /** Loma de arcilla en escalones, cada uno de otro tono. */
    private fun mesa(p: Point, radius: Float, steps: Int) {
        for (i in 0 until steps) {
            val r = radius * (1 - i * 0.27f)
            val y = GROUND - 0.02f + i * 0.13f
            meshes[Palette.CLAYS[i % 3]].cylinder(p + Point(i * 0.02f, -i * 0.02f), r, y, y + 0.14f, sides = 9, topRadius = r * 0.86f)
        }
    }

    private fun kiln(p: Point) {
        meshes[Palette.BRICK].lathe(
            p,
            listOf(0.17f to GROUND, 0.17f to GROUND + 0.1f, 0.13f to GROUND + 0.22f, 0.06f to GROUND + 0.29f, 0.055f to GROUND + 0.42f, 0.001f to GROUND + 0.42f),
        )
        meshes[Palette.DARK].dome(p + Point(-0.03f, 0.13f), 0.065f, GROUND, GROUND + 0.12f, sides = 8)
        for ((x, y, r) in listOf(Triple(0f, 0.5f, 0.05f), Triple(0.05f, 0.6f, 0.065f))) {
            meshes[Palette.WHITE].ball(p + Point(x, 0f), GROUND + y, r, sides = 8)
        }
    }

    /** Pila de ladrillos trabados. */
    private fun bricks(p: Point, turn: Float) {
        val along = Point(cos(turn), sin(turn))
        val across = Point(-sin(turn), cos(turn))
        for (layer in 0..2) for (i in 0 until 3 - layer) for (j in 0..1) {
            val offset = along * ((i - (2 - layer) / 2f) * 0.12f) + across * ((j - 0.5f) * 0.075f)
            val color = if ((i + j + layer) % 2 == 0) Palette.BRICK else Palette.CLAYS[2]
            meshes[color].softBox(p + offset, 0.11f, 0.066f, GROUND + layer * 0.06f, GROUND + layer * 0.06f + 0.055f, turn, 0.01f)
        }
    }

    fun desert() {
        for ((x, z, r) in listOf(Triple(-0.36f, -0.4f, 0.32f), Triple(0.24f, -0.5f, 0.28f), Triple(-0.4f, 0.42f, 0.26f), Triple(0.1f, 0.3f, 0.3f))) {
            meshes[Palette.DUNE].dome(at(x, z), r, GROUND - 0.02f, GROUND + r * 0.32f)
        }
        cactus(at(-0.46f, -0.06f), 0.46f)
        cactus(at(0.02f, -0.56f), 0.34f)
        for (p in listOf(at(0.5f, 0.42f), at(0.6f, 0.34f), at(-0.12f, 0.62f))) boulder(p, 0.07f * vary(0.4f))
        // Huesos al sol.
        for (i in 0..3) meshes[Palette.WHITE].dome(at(-0.14f + i * 0.06f, 0.1f), 0.022f, GROUND + 0.04f, GROUND + 0.14f, sides = 6)
    }

    private fun cactus(p: Point, h: Float) {
        val mesh = meshes[Palette.CACTUS]
        fun column(at: Point, r: Float, y0: Float, y1: Float) =
            mesh.lathe(at, listOf(r to y0, r to y1 - r, r * 0.75f to y1 - r * 0.35f, 0.001f to y1), sides = 9)
        column(p, 0.06f, GROUND, GROUND + h)
        column(p + Point(0.13f, 0f), 0.035f, GROUND + h * 0.42f, GROUND + h * 0.82f)
        column(p - Point(0.12f, 0f), 0.033f, GROUND + h * 0.3f, GROUND + h * 0.66f)
        mesh.box(p + Point(0.07f, 0f), 0.12f, 0.05f, GROUND + h * 0.42f, GROUND + h * 0.42f + 0.05f)
        mesh.box(p - Point(0.07f, 0f), 0.12f, 0.05f, GROUND + h * 0.3f, GROUND + h * 0.3f + 0.05f)
        meshes[Palette.FLOWERS[0]].dome(p, 0.03f, GROUND + h - 0.01f, GROUND + h + 0.025f, sides = 7)
    }
}
