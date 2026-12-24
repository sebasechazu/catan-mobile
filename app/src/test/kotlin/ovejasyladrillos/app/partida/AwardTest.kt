package ovejasyladrillos.app.partida

import ovejasyladrillos.core.GameEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AwardTest {
    private val names = listOf("Vos", "Turco", "Yorch")
    private fun GameEvent.taken() = award(human = 0, names, id = 1)

    @Test
    fun `se festeja a quien toma el premio`() {
        val mine = GameEvent.LongestRoadChanged(from = 2, to = 0).taken()
        assertEquals(0 to "Tenés la Gran Ruta: +2 PV", mine?.let { it.player to it.text })
        val rival = GameEvent.LargestArmyChanged(from = null, to = 1).taken()
        assertEquals(1 to "Turco tiene el Gran Ejército: +2 PV", rival?.let { it.player to it.text })
    }

    @Test
    fun `perderlo sin que nadie lo tome no se festeja`() {
        assertNull(GameEvent.LongestRoadChanged(from = 2, to = null).taken())
    }

    @Test
    fun `si la toma un neutral se avisa sin puntos`() {
        val award = GameEvent.LongestRoadChanged(from = 0, to = 7).taken()
        assertEquals("Un neutral tiene la Gran Ruta", award?.text)
    }

    @Test
    fun `brilla dos veces y se apaga`() {
        assertEquals(listOf(0f, 0.5f, 0f, 0.5f, 1f), listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map { it.beat })
    }
}
