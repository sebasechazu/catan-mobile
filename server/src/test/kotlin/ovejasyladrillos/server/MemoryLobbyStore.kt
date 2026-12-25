package ovejasyladrillos.server

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ovejasyladrillos.core.LobbyView

class MemoryLobbyStore : LobbyStore {
    private val lock = Mutex()
    private val lobbies = mutableMapOf<String, Lobby>()

    /** Lo que ve cada persona, por uid e id de la sala. */
    val seen = mutableMapOf<Pair<String, String>, LobbyView>()

    override suspend fun <T> transact(id: String, decide: (Lobby?) -> Pair<T, LobbyChange?>): T = lock.withLock {
        val (result, change) = decide(lobbies[id])
        if (change != null) {
            if (change.lobby == null) lobbies -= id else lobbies[id] = change.lobby
            for ((uid, view) in change.views) if (view == null) seen -= uid to id else seen[uid to id] = view
        }
        result
    }

    override suspend fun seenBy(uid: String) = seen.keys.filter { it.first == uid }.mapTo(mutableSetOf()) { it.second }

    override suspend fun viewsOf(uid: String) = seen.filterKeys { it.first == uid }.values.toList()

    override suspend fun overdue(time: Long) = lock.withLock { lobbies.values.filter { !it.hasStarted && it.expiresAt <= time }.map { it.id } }

    override suspend fun deleteViews(uid: String) {
        seen.keys.removeIf { it.first == uid }
    }
}
