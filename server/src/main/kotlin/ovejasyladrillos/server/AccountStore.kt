package ovejasyladrillos.server

import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.SetOptions
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovejasyladrillos.core.Account
import ovejasyladrillos.core.Username

interface AccountStore {
    suspend fun find(uid: String): Account

    /** El uid de quien usa [name], sin distinguir mayúsculas. */
    suspend fun owner(name: String): String?

    /** El nombre de cada uno de [uids]. Faltan los que no tienen. */
    suspend fun names(uids: Set<String>): Map<String, String>

    /** Le pone [name] a [uid] y libera el que tenía. Devuelve false si lo usa otra persona. */
    suspend fun rename(uid: String, name: String): Boolean

    /** Borra la cuenta y deja libre su nombre. */
    suspend fun delete(uid: String)
}

/**
 * Las cuentas en Firestore:
 * - `users/{uid}`: la cuenta, con el nombre como se escribió.
 * - `usernames/{nombre en minúscula}`: de quién es. Que sea el nombre del documento lo hace único.
 */
class FirestoreAccountStore(private val db: Firestore) : AccountStore {
    override suspend fun find(uid: String): Account = withContext(Dispatchers.IO) {
        Account(db.collection("users").document(uid).get().get().getString("username"))
    }

    override suspend fun owner(name: String): String? =
        if (!Username.isValid(name)) null
        else withContext(Dispatchers.IO) { db.collection("usernames").document(Username.key(name)).get().get().getString("uid") }

    override suspend fun names(uids: Set<String>): Map<String, String> {
        if (uids.isEmpty()) return emptyMap()
        val users = uids.map { db.collection("users").document(it) }
        return withContext(Dispatchers.IO) { db.getAll(*users.toTypedArray()).get() }
            .mapNotNull { user -> user.getString("username")?.let { user.id to it } }.toMap()
    }

    override suspend fun rename(uid: String, name: String): Boolean = withContext(Dispatchers.IO) {
        val user = db.collection("users").document(uid)
        val names = db.collection("usernames")
        val wanted = names.document(Username.key(name))
        try {
            db.runTransaction { transaction ->
                val owner = transaction.get(wanted).get().getString("uid")
                val current = transaction.get(user).get().getString("username")
                if (owner != null && owner != uid) return@runTransaction false
                if (current != null && Username.key(current) != Username.key(name)) {
                    transaction.delete(names.document(Username.key(current)))
                }
                transaction.set(wanted, mapOf("uid" to uid))
                transaction.set(user, mapOf("username" to name), SetOptions.merge())
                true
            }.get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }

    override suspend fun delete(uid: String): Unit = withContext(Dispatchers.IO) {
        val user = db.collection("users").document(uid)
        try {
            db.runTransaction { transaction ->
                transaction.get(user).get().getString("username")?.let { transaction.delete(db.collection("usernames").document(Username.key(it))) }
                transaction.delete(user)
            }.get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }
}
