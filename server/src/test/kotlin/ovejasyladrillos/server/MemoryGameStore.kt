package ovejasyladrillos.server

import java.io.IOException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ovejasyladrillos.core.AccountProgress
import ovejasyladrillos.core.HomeTurn
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.PlayerHistory
import ovejasyladrillos.core.Score

/** Guarda las partidas en memoria, para probar el servicio sin Firestore. */
class MemoryGameStore : GameStore, ProgressStore, RankingStore {
    private val lock = Mutex()

    /** Que falle lo próximo que se quiera guardar. */
    var fail = false

    /** Lo que muestra el inicio de cada partida por turnos, por partida y uid. */
    val turns = mutableMapOf<Pair<String, String>, HomeTurn>()

    /** Cuántas veces se guardó. */
    var turnWrites = 0
    private val games = mutableMapOf<String, OnlineGame>()
    private val histories = mutableMapOf<String, AccountProgress>()
    private val scores = mutableMapOf<String, Score>()
    private val sent = mutableMapOf<Pair<String, String>, List<PlayerUpdate>>()

    override suspend fun <T> transact(gameId: String, decide: (OnlineGame?) -> Decision<T>): T = lock.withLock {
        if (fail) {
            fail = false
            throw IOException("Se cortó")
        }
        val (result, change) = decide(games[gameId])
        if (change != null) {
            games[gameId] = change.game
            for ((uid, result) in change.results) histories.getOrElse(uid, ::AccountProgress).let { histories[uid] = it.copy(history = it.history + result) }
            for ((uid, score) in change.scores) add(uid, score)
            for ((uid, turn) in change.turns) turns[gameId to uid] = turn
            turnWrites += change.turns.size
            for ((uid, update) in change.updates) sent.merge(gameId to uid, listOf(update)) { old, new -> old + new }
        }
        result
    }

    override suspend fun update(uid: String, change: (AccountProgress) -> AccountProgress) =
        lock.withLock { change(histories.getOrElse(uid, ::AccountProgress)).also { histories[uid] = it } }

    override suspend fun delete(uid: String) {
        lock.withLock { histories -= uid }
    }

    private fun add(uid: String, new: Score) {
        scores.merge(uid, new) { old, _ -> Score(old.points + new.points, old.wins + new.wins, old.games + new.games, new.avatar) }
    }

    suspend fun addScore(uid: String, score: Score) = lock.withLock { add(uid, score) }

    override suspend fun scores(uids: Set<String>) = lock.withLock { scores.filterKeys { it in uids } }

    override suspend fun deleteScore(uid: String) {
        lock.withLock { scores -= uid }
    }

    override suspend fun playedBy(uid: String) = lock.withLock { games.values.filter { uid in it.people }.map { it.id } }

    override suspend fun deleteView(gameId: String, uid: String) {
        lock.withLock { sent -= gameId to uid }
    }

    suspend fun history(uid: String): PlayerHistory = update(uid) { it }.history

    override suspend fun overdue(time: Long): List<String> =
        lock.withLock { games.values.filter { (it.clock.nextAt ?: Long.MAX_VALUE) < time }.map { it.id } }

    /** Todo lo que recibió [uid], en orden. */
    suspend fun sentTo(gameId: String, uid: String): List<PlayerUpdate> =
        lock.withLock { sent[gameId to uid].orEmpty() }
}

/** Personas con un nombre distinto de su uid. */
fun named(uids: List<String>): Map<String, LobbySeat> =
    uids.withIndex().associate { (i, uid) -> uid to LobbySeat("nombre-$uid", color = i, avatar = "SHEEP") }

fun bots(vararg names: String): List<LobbySeat> = names.mapIndexed { i, name -> LobbySeat(name, color = 5 - i, isBot = true) }
