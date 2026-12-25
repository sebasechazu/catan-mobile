package ovejasyladrillos.server

import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreOptions
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import ovejasyladrillos.core.Account

@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
class FirestoreAccountStoreTest {
    private val db: Firestore = FirestoreOptions.newBuilder().setProjectId("ovejas-y-ladrillos").build().service
    private val store = FirestoreAccountStore(db)

    // Cada prueba usa nombres propios: la base es la misma para todas.
    private val name = "N" + UUID.randomUUID().toString().take(8)

    @Test
    fun `si varios piden el mismo nombre a la vez, lo gana uno solo`() = runBlocking {
        val people = List(5) { "$name-$it" }
        val won = people.map { uid -> async { store.rename(uid, name) } }.awaitAll()
        assertEquals(1, won.count { it })
        assertEquals(List(5) { i -> Account(name.takeIf { won[i] }) }, people.map { store.find(it) })
    }

    @Test
    fun `al cambiarlo, el anterior queda libre`() = runBlocking {
        assertTrue(store.rename("$name-a", name))
        assertFalse(store.rename("$name-b", name.lowercase()))
        // Cambiar solo las mayúsculas del propio también vale.
        assertTrue(store.rename("$name-a", name.uppercase()))
        assertEquals(Account(name.uppercase()), store.find("$name-a"))
        assertTrue(store.rename("$name-a", "${name}_2"))
        assertTrue(store.rename("$name-b", name))
    }
}
