package ovejasyladrillos.app.version

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import ovejasyladrillos.core.GameState

/** Esta versión de la app ya no puede hacer lo que pidió en el servidor. */
class OutdatedException : IOException("Hace falta actualizar la app")

/** Qué mostrar cuando algo no salió: [otherwise], salvo que haga falta actualizar. */
internal fun Exception.explain(otherwise: String): String = if (this is OutdatedException) "Hace falta actualizar la app." else otherwise

/**
 * Si se puede empezar algo online: solo juegan juntos los que tienen la misma versión de las reglas y los mensajes.
 * Con la versión anterior, lo que ya empezó se puede seguir por unos días.
 */
class OnlineGate {
    private var isOutdated by mutableStateOf(false)

    /** Desde cuándo no se puede seguir ni lo que ya empezó, salvo una en vivo. */
    private var endsAt by mutableStateOf<Long?>(null)

    /** Hay que mostrar que hace falta actualizar. */
    var isAsking by mutableStateOf(false)
        private set

    /** Lo que se publicó, si es más nuevo que esta app. No interrumpe: se avisa recién al querer jugar. */
    fun check(latest: Update?) {
        if (latest == null || latest.protocol == GameState.RULES_VERSION) return
        isOutdated = true
        // Dos versiones atrás ya no se entienden los mensajes.
        endsAt = if (latest.protocol > GameState.RULES_VERSION + 1) 0 else latest.until
    }

    /** Se terminó el plazo para seguir lo que ya empezó. */
    fun isOver(now: Long): Boolean = endsAt.let { it != null && now >= it }

    /** Muestra que hace falta actualizar. */
    fun ask() {
        isAsking = true
    }

    /** El servidor rechazó un pedido. Avisa la primera vez, y no en cada intento de la app por su cuenta. */
    fun refuse() {
        if (!isOutdated) isAsking = true
        isOutdated = true
    }

    /** Antes de empezar algo nuevo. Si no se puede, lo avisa. */
    fun allows(): Boolean {
        if (isOutdated) isAsking = true
        return !isOutdated
    }

    fun close() {
        isAsking = false
    }
}
