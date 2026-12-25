package ovejasyladrillos.app.cuenta

/** La hora del servidor, aunque el celular tenga otra. [now] es el reloj del celular, en milisegundos. */
class ServerClock(private val now: () -> Long = System::currentTimeMillis) {
    @Volatile
    private var ahead = 0L

    @Volatile
    private var error = Long.MAX_VALUE

    fun time(): Long = now() + ahead

    /** El servidor contestó que eran las [serverTime] a un pedido que salió a las [sentAt], en la hora del celular. */
    fun heard(serverTime: Long, sentAt: Long) {
        val received = now()
        val trip = received - sentAt
        // Con un pedido lento, como el que despierta al servidor, no se sabe bien en qué momento contestó.
        if (trip > error && trip > GOOD_TRIP) return
        error = trip
        ahead = serverTime - (sentAt + received) / 2
    }

    private companion object {
        const val GOOD_TRIP = 1_000L
    }
}
