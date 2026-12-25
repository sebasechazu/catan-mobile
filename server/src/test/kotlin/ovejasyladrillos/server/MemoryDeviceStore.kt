package ovejasyladrillos.server

class MemoryDeviceStore : DeviceStore {
    val owners = mutableMapOf<String, String>()

    override suspend fun add(uid: String, token: String) = synchronized(this) { owners[token] = uid }

    override suspend fun remove(uid: String, token: String) = synchronized(this) {
        owners.remove(token, uid)
        Unit
    }

    override suspend fun of(uid: String) = synchronized(this) { owners.filterValues { it == uid }.keys.toList() }

    override suspend fun forget(uid: String) = synchronized(this) {
        owners.values.removeAll { it == uid }
        Unit
    }
}
