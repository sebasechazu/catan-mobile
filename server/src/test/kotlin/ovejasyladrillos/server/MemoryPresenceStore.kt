package ovejasyladrillos.server

import ovejasyladrillos.core.Presence

/** Quien entra a una sala queda conectado, salvo que esté en [away]. */
class MemoryPresenceStore : PresenceStore {
    val rooms = mutableMapOf<String, Map<String, String>>()
    val away = mutableSetOf<String>()
    var isBroken = false

    override suspend fun update(room: String, joined: Map<String, String>, left: Map<String, String>) = synchronized(this) {
        check(!isBroken)
        rooms[room] = rooms[room].orEmpty() + joined - left.keys
    }

    override suspend fun close(room: String) = synchronized(this) {
        rooms.remove(room)
        Unit
    }

    override suspend fun read(room: String): Map<String, Presence> = synchronized(this) {
        check(!isBroken)
        rooms[room].orEmpty().values.filter { it !in away }.associateWith { Presence(mapOf("x" to true)) }
    }
}
