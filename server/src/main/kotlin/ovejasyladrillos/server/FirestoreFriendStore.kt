package ovejasyladrillos.server

import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.Firestore
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Los lazos de cada persona van en un solo documento, `friends/{uid}`, porque se cobra por documento leído. */
class FirestoreFriendStore(private val db: Firestore) : FriendStore {
    private fun document(uid: String) = db.collection("friends").document(uid)

    override suspend fun read(uid: String): Bonds = withContext(Dispatchers.IO) { document(uid).get().get().bonds() }

    override suspend fun <T> transact(
        uid: String,
        other: String,
        decide: (mine: Bonds, theirs: Bonds) -> Pair<T, BondChange?>,
    ): T = withContext(Dispatchers.IO) {
        try {
            db.runTransaction { transaction ->
                val (mine, theirs) = transaction.getAll(document(uid), document(other)).get().map { it.bonds() }
                val (result, change) = decide(mine, theirs)
                if (change != null) {
                    transaction.set(document(uid), change.mine.toDocument())
                    transaction.set(document(other), change.theirs.toDocument())
                }
                result
            }.get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }

    override suspend fun delete(uid: String) {
        withContext(Dispatchers.IO) { document(uid).delete().get() }
    }

    private fun DocumentSnapshot.bonds(): Bonds =
        (get("bonds") as? Map<*, *>).orEmpty().entries.associate { (uid, bond) -> uid as String to Bond.valueOf(bond as String) }

    private fun Bonds.toDocument() = mapOf("bonds" to mapValues { it.value.name })
}
