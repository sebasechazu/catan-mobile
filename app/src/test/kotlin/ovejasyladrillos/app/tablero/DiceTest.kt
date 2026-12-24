package ovejasyladrillos.app.tablero

import dev.romainguy.kotlin.math.Float3
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiceTest {
    private val faces = mapOf(
        1 to Float3(0f, 1f, 0f), 6 to Float3(0f, -1f, 0f), 2 to Float3(0f, 0f, 1f),
        5 to Float3(0f, 0f, -1f), 3 to Float3(1f, 0f, 0f), 4 to Float3(-1f, 0f, 0f),
    )
    private val exit = Point(8f, -7f)

    @Test
    fun `al frenar queda para arriba lo que salio`() {
        for (index in 0..1) for (value in 1..6) for (progress in listOf(DICE_STOP, DICE_RISE)) {
            val turn = diePose(index, value, progress, exit).turn
            assertEquals(value, faces.maxBy { (_, out) -> (turn * out).y }.key)
            assertTrue((turn * faces.getValue(value)).y > 0.999f)
        }
    }

    @Test
    fun `frenan apoyados, separados y en el medio`() {
        val (a, b) = List(2) { diePose(it, 1, DICE_STOP, exit) }
        assertTrue(a.height < 0.001f && b.height < 0.001f)
        // Ni torcidos se tocan.
        assertTrue(a.at.distanceTo(b.at) > DIE_HALF * 2 * 1.25f)
        assertTrue(abs((a.at.x + b.at.x) / 2 - TRAY_AT.x) < 0.1f)
    }

    @Test
    fun `nunca se tocan mientras ruedan ni bajan del piso`() {
        for (step in 0..100) {
            val (a, b) = List(2) { diePose(it, 3, step / 100f, exit) }
            assertTrue(a.height >= 0f && b.height >= 0f)
            if (step / 100f < DICE_RISE) assertTrue(a.at.distanceTo(b.at) > DIE_HALF * 2, "paso $step")
        }
    }

    @Test
    fun `siempre pican adentro de la bandeja`() {
        for (step in 0..200) for (index in 0..1) {
            val progress = DICE_STOP * step / 200
            val pose = diePose(index, 2, progress, exit)
            if (pose.height < 0.05f) assertTrue(onTray(pose.at, margin = DIE_HALF * 0.9f), "dado $index en $progress: ${pose.at}")
        }
    }

    @Test
    fun `cada punto del tablero se ve donde se lo toca`() {
        for (camera in listOf(BoardCamera(), BoardCamera().zoomedAt(Point(2f, -1f)))) {
            for (p in listOf(Point(0f, 0f), Point(3f, 2f), Point(-3.4f, -2.5f))) {
                val seen = camera.screenAt(p, 0f, 2400, 800)
                assertTrue(camera.groundAt(seen.x, seen.y, 2400, 800)!!.distanceTo(p) < 0.01f)
            }
        }
    }
}
