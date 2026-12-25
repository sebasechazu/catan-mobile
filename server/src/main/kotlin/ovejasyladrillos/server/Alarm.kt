package ovejasyladrillos.server

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * El despertador de los plazos. Puede perderse o sonar de más: el plazo que vale es el guardado con la partida, y lo que
 * quede sin atender lo encuentra [GameService.sweep].
 */
fun interface Alarm {
    suspend fun set(gameId: String, at: Long)
}

/** Dentro de este mismo proceso, para probar en la computadora. En Cloud Run no sirve: se apaga cuando nadie llama. */
class TimerAlarm(private val scope: CoroutineScope, private val ring: suspend (String) -> Unit) : Alarm {
    private val jobs = ConcurrentHashMap<String, Job>()

    override suspend fun set(gameId: String, at: Long) {
        val job = scope.launch {
            delay(at - System.currentTimeMillis())
            // Ya sonó: si al atenderlo se pone el próximo, no tiene que cortar a este.
            jobs.remove(gameId)
            ring(gameId)
        }
        jobs.put(gameId, job)?.cancel()
    }
}
