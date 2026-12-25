package ovejasyladrillos.app.avisos

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import ovejasyladrillos.app.fakePreferences

class DevicesTest {
    private val saved = mutableMapOf<String, Any?>()
    private val told = mutableListOf<String>()
    private var isDown = false
    private var number = 1
    private var now = 0L
    private val address = object : PushAddress {
        override fun current() = "cel$number"
        override fun forget() {
            number++
        }
    }

    private fun open(address: PushAddress? = this.address) = Devices({ token, device, isActive ->
        if (isDown) throw IOException()
        told += "$token $device $isActive"
    }, address, fakePreferences(saved)) { now }

    @Test
    fun `se anota una vez, y otra si cambia, si paso una semana o si antes no salio`() = runBlocking {
        isDown = true
        open().register("1", "t")
        isDown = false
        repeat(2) { open().register("1", "t") }
        assertEquals(listOf("t cel1 true"), told)
        open().renew("1", "t", "otro")
        now += 7 * 24 * 60 * 60_000L
        open().renew("1", "t", "otro")
        assertEquals(listOf("t otro true", "t otro true"), told.drop(1))
    }

    @Test
    fun `al salir deja de recibir, y entrar enseguida con otra cuenta queda bien`() = runBlocking {
        val devices = open()
        devices.register("1", "ana")
        val leaving = devices.release("ana")
        leaving!!.join()
        devices.register("2", "beto")
        assertEquals(listOf("ana cel1 true", "ana cel1 false", "beto cel2 true"), told)
        // Sin internet también cambia el identificador.
        isDown = true
        devices.release(null)!!.join()
        assertEquals("cel3", address.current())
        assertNull(devices.release("beto"))
    }

    @Test
    fun `sin Firebase no hace nada, y el permiso se pide una vez`() = runBlocking {
        open(address = null).register("1", "t")
        assertEquals(emptyList(), told)
        assertTrue(open().shouldAsk())
        assertFalse(open().shouldAsk())
    }
}
