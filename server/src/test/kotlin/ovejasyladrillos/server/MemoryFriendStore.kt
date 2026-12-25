package ovejasyladrillos.server

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MemoryFriendStore : FriendStore {
    private val lock = Mutex()
    private val saved = mutableMapOf<String, Bonds>()

    override suspend fun read(uid: String) = saved[uid].orEmpty()

    override suspend fun <T> transact(uid: String, other: String, decide: (Bonds, Bonds) -> Pair<T, BondChange?>): T = lock.withLock {
        val (result, change) = decide(read(uid), read(other))
        if (change != null) {
            saved[uid] = change.mine
            saved[other] = change.theirs
        }
        result
    }

    override suspend fun delete(uid: String) {
        saved -= uid
    }
}
