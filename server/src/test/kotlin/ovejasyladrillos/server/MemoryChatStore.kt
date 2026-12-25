package ovejasyladrillos.server

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ovejasyladrillos.core.ChatLog

class MemoryChatStore : ChatStore {
    private val lock = Mutex()
    private val logs = mutableMapOf<String, ChatLog>()
    private val copies = mutableMapOf<Pair<String, String>, ChatLog>()

    override suspend fun change(gameId: String, readers: List<String>, decide: (ChatLog) -> ChatLog?): Unit = lock.withLock {
        val log = decide(logs[gameId] ?: ChatLog()) ?: return
        logs[gameId] = log
        for (uid in readers) copies[gameId to uid] = log
    }

    /** Lo que lee [uid]. */
    fun seenBy(gameId: String, uid: String): List<String> = copies[gameId to uid]?.messages.orEmpty().map { it.text }
}
