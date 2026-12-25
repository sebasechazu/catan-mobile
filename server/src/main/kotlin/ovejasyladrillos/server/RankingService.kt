package ovejasyladrillos.server

import com.google.cloud.firestore.Firestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import ovejasyladrillos.core.Ranking
import ovejasyladrillos.core.Score

/** Los puntos de cada uno. Los suma [GameStore], junto con la jugada que termina la partida. */
interface RankingStore {
    /** Faltan los que no terminaron ninguna que sume. */
    suspend fun scores(uids: Set<String>): Map<String, Score>

    suspend fun deleteScore(uid: String)
}

/** El ranking de cada persona con sus amigos. */
class RankingService(private val accounts: AccountStore, private val friends: FriendStore, private val store: RankingStore) {
    suspend fun of(uid: String): Ranking {
        val uids = friends.read(uid).filterValues { it == Bond.FRIEND }.keys + uid
        val scores = store.scores(uids)
        val names = accounts.names(scores.keys)
        return Ranking.of(scores.mapNotNull { (key, score) -> names[key]?.let { it to score } }.toMap(), names[uid])
    }

    suspend fun forget(uid: String) = store.deleteScore(uid)
}

/** En `ranking/{uid}`: aparte del historial, que es mucho más grande, porque se lee el de todos los amigos. */
class FirestoreRankingStore(private val db: Firestore) : RankingStore {
    override suspend fun scores(uids: Set<String>): Map<String, Score> = runInterruptible(Dispatchers.IO) {
        val documents = uids.map { db.collection("ranking").document(it) }
        db.getAll(*documents.toTypedArray()).get().filter { it.exists() }.associate { saved ->
            fun count(field: String) = saved.getLong(field)?.toInt() ?: 0
            saved.id to Score(count("points"), count("wins"), count("games"), saved.getString("avatar"))
        }
    }

    override suspend fun deleteScore(uid: String) {
        runInterruptible(Dispatchers.IO) { db.collection("ranking").document(uid).delete().get() }
    }
}
