package ovejasyladrillos.server

import java.util.concurrent.ConcurrentHashMap

class MemoryFriendLinkStore : FriendLinkStore {
    private val saved = ConcurrentHashMap<String, SavedFriendLink>()

    override suspend fun find(id: String) = saved[id]
    override suspend fun of(uid: String) = saved.values.filter { it.uid == uid }
    override suspend fun save(link: SavedFriendLink) { saved[link.id] = link }
    override suspend fun delete(ids: List<String>) = ids.forEach(saved::remove)
}
