package ovejasyladrillos.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Partida guardada en el celular. Con [rngState] sigue exactamente igual que si no se hubiera cortado. */
@Serializable
public data class SavedGame(val state: GameState, val rngState: Long) {
    public fun toJson(): String = json.encodeToString(this)

    public companion object {
        private val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

        public fun fromJson(text: String): SavedGame = json.decodeFromString(text)
    }
}
