package ovejasyladrillos.server

import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.Firestore
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Un link para hacerse amigo de [uid]. [id] va en el link, así que no se tiene que poder adivinar. */
data class SavedFriendLink(val id: String, val uid: String, val expiresAt: Long)

interface FriendLinkStore {
    suspend fun find(id: String): SavedFriendLink?

    /** Los que hizo [uid], también los vencidos. */
    suspend fun of(uid: String): List<SavedFriendLink>

    suspend fun save(link: SavedFriendLink)

    suspend fun delete(ids: List<String>)
}

/** En `friendLinks/{id}`. No los lee nadie más que el servidor. */
class FirestoreFriendLinkStore(private val db: Firestore) : FriendLinkStore {
    private val links = db.collection("friendLinks")

    override suspend fun find(id: String) = io { links.document(id).get().get().takeIf { it.exists() }?.read() }

    override suspend fun of(uid: String) = io { links.whereEqualTo("uid", uid).get().get().documents.map { it.read() } }

    override suspend fun save(link: SavedFriendLink) {
        io { links.document(link.id).set(mapOf("uid" to link.uid, "expiresAt" to link.expiresAt)).get() }
    }

    override suspend fun delete(ids: List<String>) {
        if (ids.isNotEmpty()) io { db.batch().apply { ids.forEach { delete(links.document(it)) } }.commit().get() }
    }

    private fun DocumentSnapshot.read() = SavedFriendLink(id, getString("uid")!!, getLong("expiresAt")!!)

    private suspend fun <T> io(action: () -> T): T = withContext(Dispatchers.IO) {
        try {
            action()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }
}
