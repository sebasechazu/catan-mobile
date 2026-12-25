package ovejasyladrillos.app.version

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import ovejasyladrillos.core.GameState

class OnlineGateTest {
    private val gate = OnlineGate()
    private fun update(protocol: Int) = Update("9.0.0", "", "https://example.com", protocol)

    @Test
    fun `O15 otra version de la app con las mismas reglas juega igual`() {
        gate.check(null)
        gate.check(update(GameState.RULES_VERSION))
        assertTrue(gate.allows())
        assertFalse(gate.isAsking)
    }

    @Test
    fun `O15 con otras reglas avisa cada vez que se quiere jugar, y no antes`() {
        gate.check(update(GameState.RULES_VERSION + 1))
        assertFalse(gate.isAsking)
        repeat(2) {
            assertFalse(gate.allows())
            assertTrue(gate.isAsking)
            gate.close()
        }
        // Lo que la app pide sola no vuelve a interrumpir.
        gate.refuse()
        assertFalse(gate.isAsking)
    }

    @Test
    fun `O15 si lo dice el servidor avisa una vez`() {
        gate.refuse()
        assertTrue(gate.isAsking)
        gate.close()
        gate.refuse()
        assertFalse(gate.isAsking)
        assertFalse(gate.allows())
    }

    @Test
    fun `el aviso no se confunde con no tener internet`() {
        assertEquals("Hace falta actualizar la app.", OutdatedException().explain("Sin internet"))
        assertEquals("Sin internet", IOException().explain("Sin internet"))
    }
}
