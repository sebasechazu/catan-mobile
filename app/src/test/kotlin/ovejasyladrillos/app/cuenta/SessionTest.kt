package ovejasyladrillos.app.cuenta

import android.app.Activity
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import ovejasyladrillos.app.cuenta.Session.Status
import ovejasyladrillos.app.fakePreferences
import ovejasyladrillos.core.Account

class SessionTest {
    private val saved = mutableMapOf<String, Any?>()
    private val google = object : Identity {
        override var uid: String? = null
        var isCancelled = false
        override suspend fun signIn(activity: Activity): Boolean {
            if (!isCancelled) uid = "1"
            return !isCancelled
        }
        override suspend fun token() = "token de $uid"
        override suspend fun signOut() {
            uid = null
        }
    }
    private val server = object : AccountApi {
        var name: String? = null
        var isDown = false
        override fun me(token: String) = if (isDown) throw IOException() else Account(name)
        override fun rename(token: String, name: String): Boolean {
            if (isDown) throw IOException()
            if (name == "ocupado") return false
            this.name = name
            return true
        }
        override fun delete(token: String) {
            if (isDown) throw IOException()
            name = null
        }
    }

    private fun open(identity: Identity? = google) = Session(identity, server, fakePreferences(saved))

    @Test
    fun `la primera vez con Google pide el nombre, y despues lo recuerda sin internet`() = runBlocking {
        val session = open()
        assertEquals(Status.New, session.status)
        session.signIn(Activity())
        assertEquals(Status.ChoosingName, session.status)
        assertFalse(session.rename("ocupado"))
        assertNotNull(session.problem)
        assertEquals(Status.ChoosingName, session.status)
        assertTrue(session.rename("ana"))
        server.isDown = true
        assertEquals(Status.Player("ana"), open().status)
    }

    @Test
    fun `quien ya tenia nombre entra directo`() = runBlocking {
        server.name = "ana"
        assertEquals(Status.Player("ana"), open().apply { signIn(Activity()) }.status)
    }

    @Test
    fun `A11 si Google o el servidor fallan se puede jugar sin cuenta`() = runBlocking {
        for (session in listOf(open(identity = null), open().also { server.isDown = true })) {
            session.signIn(Activity())
            assertEquals(Status.New, session.status)
            assertNotNull(session.problem)
            assertNull(google.uid)
            assertFalse(session.isBusy)
        }
        val session = open().apply { playAsGuest() }
        assertEquals(Status.Guest, session.status)
        assertEquals(Status.Guest, open().status)
    }

    @Test
    fun `cerrar la ventana de Google no es un error`() = runBlocking {
        google.isCancelled = true
        val session = open().apply { signIn(Activity()) }
        assertEquals(Status.New, session.status)
        assertNull(session.problem)
    }

    @Test
    fun `O31 eliminar la cuenta vuelve al inicio, y si no se puede sigue adentro`() = runBlocking {
        server.name = "ana"
        val session = open().apply { signIn(Activity()) }
        server.isDown = true
        assertFalse(session.delete())
        assertNotNull(session.problem)
        assertEquals(Status.Player("ana"), session.status)
        server.isDown = false
        assertTrue(session.delete())
        assertNull(google.uid)
        assertEquals(Status.New, open().status)
        // La misma cuenta de Google empieza de cero.
        session.signIn(Activity())
        assertEquals(Status.ChoosingName, session.status)
    }

    @Test
    fun `quien vuelve atras al elegir nombre queda como estaba`() = runBlocking {
        val session = open().apply { playAsGuest() }
        session.signIn(Activity())
        assertEquals(Status.ChoosingName, session.status)
        // Si la app se cierra a mitad de camino, tampoco queda adentro.
        assertEquals(Status.Guest, open().status)
        session.signOut()
        assertEquals(Status.Guest, session.status)
    }

    @Test
    fun `al cerrar sesion vuelve al inicio, y si no se puede cambiar el nombre queda el que estaba`() = runBlocking {
        server.name = "ana"
        val session = open().apply { signIn(Activity()) }
        server.isDown = true
        assertFalse(session.rename("anita"))
        assertEquals(Status.Player("ana"), session.status)
        session.signOut()
        assertEquals(Status.New, session.status)
        assertEquals(Status.New, open().status)
    }
}
