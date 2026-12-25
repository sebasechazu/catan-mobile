package ovejasyladrillos.server

class MemoryPulseStore : PulseStore {
    var pulse: Pulse? = null

    override suspend fun read() = pulse

    override suspend fun beat(now: Long) {
        pulse = pulse?.beat(now) ?: Pulse(now)
    }
}
