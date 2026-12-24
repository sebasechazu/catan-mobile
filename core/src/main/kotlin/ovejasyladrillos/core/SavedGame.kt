package ovejasyladrillos.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Partida guardada en el celular. Con [rngState] sigue exactamente igual que si no se hubiera cortado. */
@Serializable
public data class SavedGame(
    val state: GameState,
    val rngState: Long,
    /** Distingue a esta partida de las demás. Falta en las guardadas antes de que hubiera estadísticas. */
    val id: String? = null,
    /** Lo que hizo cada jugador hasta ahora. Falta en las mismas. */
    val stats: List<PlayerStats>? = null,
    /** Cuántas veces salió cada suma de los dados. */
    val rolls: Map<Int, Int> = emptyMap(),
) {
    public fun toJson(): String = json.encodeToString(this)

    public companion object {
        private val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

        public fun fromJson(text: String): SavedGame = json.decodeFromString(text)
    }
}
