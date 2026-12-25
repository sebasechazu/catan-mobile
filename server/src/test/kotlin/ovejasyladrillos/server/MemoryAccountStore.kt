package ovejasyladrillos.server

import ovejasyladrillos.core.Account
import ovejasyladrillos.core.Username

class MemoryAccountStore : AccountStore {
    private val names = mutableMapOf<String, String>()

    override suspend fun find(uid: String) = Account(names[uid])

    override suspend fun owner(name: String) = names.entries.find { Username.key(it.value) == Username.key(name) }?.key

    override suspend fun names(uids: Set<String>) = names.filterKeys { it in uids }

    override suspend fun rename(uid: String, name: String): Boolean {
        if (names.any { (owner, it) -> owner != uid && Username.key(it) == Username.key(name) }) return false
        names[uid] = name
        return true
    }

    override suspend fun delete(uid: String) {
        names -= uid
    }
}
