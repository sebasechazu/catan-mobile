package ovejasyladrillos.server

import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory

/** Lo que se hace una vez por minuto. */
class Sweep(
    private val pulses: PulseStore,
    private val games: GameService,
    private val lobbies: LobbyService,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val log = LoggerFactory.getLogger(Sweep::class.java)

    suspend fun run() {
        // Primero la señal: si el servidor recién vuelve, la caída queda anotada antes de mirar qué venció.
        attempt("dar la señal de vida") { pulses.beat(clock()) }
        attempt("cerrar los turnos vencidos") { games.sweep() }
        attempt("cerrar las salas vencidas") { lobbies.sweep() }
    }

    /** Que falle una cosa no frena a las demás. */
    private suspend fun attempt(what: String, action: suspend () -> Unit) {
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.error("El barrido no pudo $what", e)
        }
    }
}
