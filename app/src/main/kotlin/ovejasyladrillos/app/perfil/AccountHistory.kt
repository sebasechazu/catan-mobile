package ovejasyladrillos.app.perfil

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import java.io.File
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.PlayerHistory
import ovejasyladrillos.core.PlayerProgress
import ovejasyladrillos.core.ProgressUpload
import ovejasyladrillos.core.xp

/** [unsent] son las que el servidor todavía no tiene, y [pendingXp] lo que él dijo que falta acreditar. */
@Serializable
private data class SavedAccount(val history: PlayerHistory = PlayerHistory(), val unsent: Set<String> = emptySet(), val pendingXp: Int = 0)

/**
 * El progreso de la cuenta [uid] en este celular: una copia de lo que tiene el servidor, para cuando no hay internet, y
 * lo que falta mandarle. Queda guardado aunque se cierre la sesión.
 */
class AccountHistory(folder: File, uid: String, private val now: () -> Long = { System.nanoTime() / 1_000_000 }) {
    private val file = SafeFile(folder, "historial-$uid.json")
    private var isLoaded = false
    private var saved by mutableStateOf(SavedAccount())
    private val turn = Mutex()
    private var syncedAt: Long? = null

    val unsent: Set<String>
        get() = saved.unsent

    /** Junto con lo del invitado que todavía no pasó. Lo que falta mandar cuenta como pendiente. */
    fun progress(guest: PlayerHistory): PlayerProgress {
        val all = saved.history + guest
        val waiting = all.games.drop(saved.history.games.size) + saved.history.games.filter { it.id in saved.unsent }
        return PlayerProgress(all, saved.pendingXp + waiting.sumOf { it.xp })
    }

    @Synchronized
    fun load() {
        if (isLoaded) return
        isLoaded = true
        file.read { json.decodeFromString<SavedAccount>(it) }?.let { Snapshot.withMutableSnapshot { saved = it } }
    }

    @Synchronized
    fun add(game: FinishedGame) {
        load()
        if (saved.history.games.any { it.id == game.id }) return
        // Las online ya las anotó el servidor.
        save(saved.copy(history = saved.history + game, unsent = if (game.online) saved.unsent else saved.unsent + game.id))
    }

    /**
     * Manda lo que falte con [send], que devuelve cómo quedó la cuenta. Lo de [guest] se borra recién cuando está
     * guardado: si se corta en el medio se manda de nuevo, y el servidor no lo repite.
     */
    suspend fun sync(guest: SavedHistory, send: suspend (ProgressUpload) -> PlayerProgress) = turn.withLock {
        load()
        guest.load()
        val upload = ProgressUpload(guest.history.games, saved.history.games.filter { it.id in saved.unsent })
        val isRecent = syncedAt.let { it != null && now() - it < FRESH }
        if (isRecent && upload == ProgressUpload()) return@withLock
        receive(send(upload), upload.games)
        guest.remove(upload.guest)
        syncedAt = now()
    }

    /** La cuenta ya no existe. */
    @Synchronized
    fun delete() = file.delete()

    @Synchronized
    private fun receive(account: PlayerProgress, sent: List<FinishedGame>) =
        // Pudo terminar otra mientras tanto.
        save(SavedAccount(account.history + saved.history, saved.unsent - sent.map { it.id }.toSet(), account.pendingXp))

    private fun save(next: SavedAccount) {
        if (next == saved) return
        file.write(json.encodeToString(next))
        Snapshot.withMutableSnapshot { saved = next }
    }

    private companion object {
        /** Con esto de recién traído no se vuelve a pedir, salvo que haya algo para mandar. */
        const val FRESH = 60_000L

        val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }
    }
}
