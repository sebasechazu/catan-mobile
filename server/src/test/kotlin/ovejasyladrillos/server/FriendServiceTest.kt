package ovejasyladrillos.server

import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreOptions
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import ovejasyladrillos.core.FriendList
import ovejasyladrillos.core.FriendRequest

abstract class FriendServiceTest(private val accounts: AccountStore, store: FriendStore, links: FriendLinkStore) {
    private var now = Instant.parse("2026-12-24T12:00:00Z")
    private val clock = object : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: java.time.ZoneId) = this
        override fun instant() = now
    }
    private val friends = FriendService(accounts, store, links, clock)

    // La base del emulador es la misma para todas las pruebas: cada una usa nombres propios.
    private val id = UUID.randomUUID().toString().take(6)
    private val ana = "ana_$id"
    private val beto = "Beto_$id"

    // Para no confundir uno con otro, el uid no es el nombre.
    private fun uid(name: String) = "uid-$name"

    private fun test(block: suspend () -> Unit) = runBlocking {
        for (name in listOf(ana, beto)) assertTrue(accounts.rename(uid(name), name))
        block()
    }

    private suspend fun list(name: String) = friends.list(uid(name))

    @Test
    fun `una solicitud aceptada los hace amigos a los dos`() = test {
        assertEquals(FriendRequest.SENT, friends.request(uid(ana), beto.uppercase()))
        assertEquals(FriendRequest.SENT, friends.request(uid(ana), beto))
        assertEquals(FriendList(sent = listOf(beto)), list(ana))
        assertEquals(FriendList(received = listOf(ana)), list(beto))
        // Quien la mandó no puede aceptarla por el otro.
        assertFalse(friends.accept(uid(ana), beto))
        assertTrue(friends.accept(uid(beto), ana))
        assertEquals(FriendList(friends = listOf(beto)), list(ana))
        assertEquals(FriendList(friends = listOf(ana)), list(beto))
        assertEquals(FriendRequest.FRIENDS, friends.request(uid(ana), beto))
    }

    @Test
    fun `quien abre el link y confirma queda como amigo, tambien si habia una solicitud`() = test {
        val link = friends.link(uid(ana))
        assertEquals(ana, friends.linkOwner(link.id))
        assertEquals(FriendRequest.YOURSELF, friends.useLink(uid(ana), link.id))
        friends.request(uid(beto), ana)
        assertEquals(FriendRequest.FRIENDS, friends.useLink(uid(beto), link.id))
        assertEquals(FriendRequest.FRIENDS, friends.useLink(uid(beto), link.id))
        assertEquals(FriendList(friends = listOf(beto)), list(ana))
        assertEquals(FriendList(friends = listOf(ana)), list(beto))
    }

    @Test
    fun `un link de amistad vencido no agrega a nadie`() = test {
        val link = friends.link(uid(ana))
        now += Duration.ofHours(23)
        assertEquals(link, friends.link(uid(ana)))
        now += Duration.ofHours(2)
        val newer = friends.link(uid(ana))
        assertNotEquals(link, newer)
        now += Duration.ofDays(7) - Duration.ofHours(25)
        for (id in listOf(link.id, "inventado")) {
            assertNull(friends.linkOwner(id))
            assertEquals(FriendRequest.NOT_FOUND, friends.useLink(uid(beto), id))
        }
        assertEquals(FriendList(), list(ana))
        assertEquals(ana, friends.linkOwner(newer.id))
    }

    @Test
    fun `eliminar, rechazar o retirar lo borra para los dos`() = test {
        friends.request(uid(ana), beto)
        friends.remove(uid(beto), ana)
        assertEquals(List(2) { FriendList() }, listOf(list(ana), list(beto)))
        assertFalse(friends.accept(uid(beto), ana))

        friends.request(uid(ana), beto)
        friends.remove(uid(ana), beto)
        assertEquals(List(2) { FriendList() }, listOf(list(ana), list(beto)))

        friends.request(uid(ana), beto)
        friends.accept(uid(beto), ana)
        friends.remove(uid(ana), beto)
        assertEquals(List(2) { FriendList() }, listOf(list(ana), list(beto)))
    }

    @Test
    fun `si los dos se piden a la vez quedan amigos`() = test {
        coroutineScope {
            listOf(ana to beto, beto to ana).map { (from, to) -> async(Dispatchers.Default) { friends.request(uid(from), to) } }.awaitAll()
        }
        assertEquals(FriendList(friends = listOf(beto)), list(ana))
        assertEquals(FriendList(friends = listOf(ana)), list(beto))
    }

    @Test
    fun `no se agrega a quien no existe ni a uno mismo`() = test {
        for (name in listOf("nadie_$id", "", "a/b", "../users")) {
            assertEquals(FriendRequest.NOT_FOUND, friends.request(uid(ana), name), name)
            assertFalse(friends.accept(uid(ana), name))
            friends.remove(uid(ana), name)
        }
        assertEquals(FriendRequest.YOURSELF, friends.request(uid(ana), ana.uppercase()))
        assertEquals(FriendList(), list(ana))
    }

    @Test
    fun `si un amigo cambia de nombre se ve el nuevo`() = test {
        friends.request(uid(ana), beto)
        friends.accept(uid(beto), ana)
        accounts.rename(uid(beto), "b_$id")
        assertEquals(FriendList(friends = listOf("b_$id")), list(ana))
    }
}

class MemoryFriendServiceTest : FriendServiceTest(MemoryAccountStore(), MemoryFriendStore(), MemoryFriendLinkStore()) {
    @Test
    fun `hay un maximo, tambien para quien recibe`() = runBlocking {
        val accounts = MemoryAccountStore()
        val friends = FriendService(accounts, MemoryFriendStore(), MemoryFriendLinkStore())
        for (i in 0..FriendService.MAX_BONDS + 1) accounts.rename("$i", "u_$i")
        for (i in 1..FriendService.MAX_BONDS) assertEquals(FriendRequest.SENT, friends.request("$i", "u_0"))
        val last = FriendService.MAX_BONDS + 1
        assertEquals(FriendRequest.FULL, friends.request("$last", "u_0"))
        assertEquals(FriendRequest.FULL, friends.request("0", "u_$last"))
        // Aceptar a quien ya está en la lista no agrega a nadie.
        assertTrue(friends.accept("0", "u_1"))
    }
}

private val db: Firestore by lazy { FirestoreOptions.newBuilder().setProjectId("ovejas-y-ladrillos").build().service }

@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
class FirestoreFriendServiceTest : FriendServiceTest(FirestoreAccountStore(db), FirestoreFriendStore(db), FirestoreFriendLinkStore(db))
