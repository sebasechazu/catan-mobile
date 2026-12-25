package ovejasyladrillos.server

import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreOptions
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.ChatLog
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.FinishedGame
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.PlayerLook
import ovejasyladrillos.core.HomeTurn
import ovejasyladrillos.core.HomeTask
import ovejasyladrillos.core.OnlineChange
import ovejasyladrillos.core.OnlineTable
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PauseResult
import ovejasyladrillos.core.PausedGame
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.PlayerProgress
import ovejasyladrillos.core.PlayerStats
import ovejasyladrillos.core.ProgressUpload
import ovejasyladrillos.core.Score
import ovejasyladrillos.core.SeededRng
import ovejasyladrillos.core.TablePause

/** Contra el emulador de Firebase, que también aplica firestore.rules. */
@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
class FirestoreGameStoreTest {
    private val project = "ovejas-y-ladrillos"
    private val db: Firestore = FirestoreOptions.newBuilder().setProjectId(project).build().service
    private val store = FirestoreGameStore(db)
    private val people = listOf("ana", "beto")
    private val id = UUID.randomUUID().toString()

    private fun text(path: String): String = assertNotNull(db.document(path).get().get().getString("data"), path)

    private fun view(uid: String): PlayerGameView = Json.decodeFromString<OnlineTable>(text("games/$id/views/$uid")).view

    private suspend fun game(): OnlineGame = store.transact(id) { Decision(it!!) }

    private fun next(): Pair<String, GameCommand> =
        people.firstNotNullOf { uid -> Bot.nextCommand(view(uid))?.let { uid to it } }

    @Test
    fun `una partida se retoma con otro servidor y no se pierde ningun evento`() = runBlocking {
        GameService(store, SeededRng(1)).create(id, GameConfig(), named(people), bots("Yorch"))
        repeat(40) { i ->
            val (uid, command) = next()
            // Cada jugada la atiende un servidor recién prendido.
            assertIs<PlayResult.Accepted>(GameService(FirestoreGameStore(db), SeededRng(i.toLong())).play(id, uid, "c$i", command))
        }
        for (uid in people) {
            val seat = view(uid).player
            assertEquals(game().state.stateVersion, view(uid).stateVersion)
            val events = db.collection("games/$id/views/$uid/events").get().get().documents
                .flatMap { Json.decodeFromString<OnlineChange>(it.getString("data")!!).steps }.flatMap { it.events }
            assertEquals((1L..game().eventCounts[seat]).toList(), events.map { it.seq })
        }
    }

    @Test
    fun `O18 lo que termina cada uno se junta en su historial`() = runBlocking {
        val uids = people.map { "$it-$id" }
        val games = listOf("$id-1", "$id-2")
        for (game in games) {
            val service = GameService(store, SeededRng(1))
            service.create(game, GameConfig(), named(uids), emptyList())
            val state = store.transact(game) { Decision(it!!) }
            // A un paso de ganar, para no jugarla entera contra el emulador.
            val almost = state.state.copy(
                phase = Phase.Turn, players = state.state.players.map { it.copy(devCards = List(10) { DevCard.VICTORY_POINT }) },
            )
            store.transact(game) { Decision(Unit, GameChange(state.copy(state = almost), emptyMap())) }
            val seat = almost.activePlayer
            assertIs<PlayResult.Accepted>(service.play(game, almost.players[seat].id, "c", GameCommand.RollDice(seat)))
        }
        val progress = ProgressService(FirestoreProgressStore(db))
        val nothing = ProgressUpload()
        for (uid in uids) assertEquals(games, progress.sync(uid, nothing).history.games.map { it.id })
        assertEquals(games.size, uids.sumOf { progress.sync(it, nothing).history.wins })
        assertEquals(PlayerProgress(), progress.sync("nadie-$id", nothing))

        // O17: los puntos de las dos partidas, que suman 3 cada una.
        val ranking = FirestoreRankingStore(db)
        val scores = ranking.scores(uids.toSet() + "nadie-$id")
        assertEquals(uids.toSet(), scores.keys)
        assertEquals(listOf(6, 2, 4), listOf(scores.values.sumOf { it.points }, scores.values.sumOf { it.wins }, scores.values.sumOf { it.games }))
        for ((uid, score) in scores) assertEquals(Score(3 * score.wins, progress.sync(uid, nothing).history.wins, 2, "SHEEP"), score)
        assertEquals(403, request(uids[0], "ranking/${uids[0]}"))
        ranking.deleteScore(uids[0])
        assertEquals(setOf(uids[1]), ranking.scores(uids.toSet()).keys)
    }

    @Test
    fun `O19 lo jugado en el celular se guarda una vez, aunque llegue dos veces a la vez`() = runBlocking {
        var now = Instant.parse("2026-12-25T02:59:00Z")
        val clock = object : Clock() {
            override fun getZone() = ZoneOffset.UTC
            override fun withZone(zone: ZoneId) = this
            override fun instant() = now
        }
        val progress = ProgressService(FirestoreProgressStore(db), clock)
        // Aunque la app diga que fueron online.
        val games = List(5) { FinishedGame("$it", playerCount = 3, won = true, points = 10, victoryCards = 0, PlayerStats(), online = true) }
        val upload = ProgressUpload(guest = games.take(1), games = games.drop(1))
        val results = List(4) { async { progress.sync(id, upload) } }.awaitAll()
        assertEquals(listOf(300 to 200), results.map { it.xp to it.pendingXp }.distinct())
        assertEquals(5, results.first().history.games.size)
        // Recién a la medianoche de Argentina empieza otro día.
        assertEquals(300, progress.sync(id, ProgressUpload()).xp)
        now += Duration.ofMinutes(1)
        assertEquals(500, progress.sync(id, ProgressUpload()).xp)
        assertEquals(500, progress.sync(id, upload).xp)
    }

    @Test
    fun `O06 la misma jugada muchas veces a la vez cuenta una sola`() = runBlocking {
        val service = GameService(store, SeededRng(1))
        service.create(id, GameConfig(), named(people), emptyList())
        val (uid, command) = next()
        val results = List(6) { async { service.play(id, uid, "misma", command) } }.awaitAll()
        assertEquals(listOf<PlayResult>(PlayResult.Accepted(1)), results.distinct())
        assertEquals(1, game().state.stateVersion)
        assertEquals(1, game().processed.size)
    }

    @Test
    fun `A07 los mensajes que llegan a la vez quedan todos, y cada uno lee solo su copia`() = runBlocking {
        val games = GameService(store, SeededRng(1))
        games.create(id, GameConfig(), named(people), bots("Yorch"))
        val chat = ChatService(FirestoreChatStore(db), store)
        val results = people.flatMap { uid -> List(3) { i -> async { chat.send(id, uid, "$i", "$uid $i") } } }.awaitAll()
        assertEquals(listOf(ChatResult.SENT), results.distinct())
        fun seenBy(uid: String) = Json.decodeFromString<ChatLog>(text("games/$id/views/$uid/chat/log")).messages.map { it.text }
        val all = people.flatMap { uid -> List(3) { "$uid $it" } }.toSet()
        for (uid in people) assertEquals(all, seenBy(uid).also { assertEquals(6, it.size) }.toSet())

        assertEquals(200, request("ana", "games/$id/views/ana/chat/log"))
        for (uid in listOf("beto", "intruso", null)) assertEquals(403, request(uid, "games/$id/views/ana/chat/log"), "$uid lee la copia de ana")
        assertEquals(403, request("ana", "games/$id/chat/log"))
        assertEquals(403, request("ana", "games/$id/views/ana/chat/log", "PATCH"), "ana se inventa un mensaje")

        chat.forget("ana")
        games.forget("ana")
        assertEquals(List(3) { "beto $it" }.toSet(), seenBy("beto").toSet())
        assertEquals(false, db.document("games/$id/views/ana/chat/log").get().get().exists())
    }

    @Test
    fun `O11 la pausa se guarda con la partida, y cada uno la ve en la suya y en el inicio`() = runBlocking {
        val uids = people.map { "$it-$id" }
        val games = GameService(store, SeededRng(1))
        games.create(id, GameConfig(), named(uids), emptyList())
        store.transact(id) { Decision(Unit, GameChange(it!!.copy(state = it.state.copy(phase = Phase.Turn, hasRolled = true)), emptyMap())) }
        fun seenBy(uid: String) = Json.decodeFromString<TablePause>(text("games/$id/views/$uid/pause/now"))
        fun home(uid: String) = (db.document("home/$uid").get().get().get("paused") as Map<*, *>?)?.get(id)?.let { Json.decodeFromString<PausedGame>(it as String) }

        assertEquals(PauseResult.OK, games.pause(id, uids[0], PauseAction.ASK))
        for (uid in uids) assertNotNull(seenBy(uid).vote)
        assertEquals(PauseResult.OK, games.pause(id, uids[1], PauseAction.ACCEPT))
        for (uid in uids) assertEquals(assertNotNull(seenBy(uid).rest).closesAt, home(uid)?.closesAt)
        assertEquals(200, request(uids[0], "games/$id/views/${uids[0]}/pause/now"))
        assertEquals(403, request(uids[1], "games/$id/views/${uids[0]}/pause/now"))

        // Vuelven los dos a la vez.
        assertEquals(listOf(PauseResult.OK), uids.map { async { games.pause(id, it, PauseAction.RESUME) } }.awaitAll().distinct())
        for (uid in uids) {
            assertNull(seenBy(uid).rest)
            assertNull(home(uid))
        }
        assertNotNull(game().clock.turnEndsAt)
        Unit
    }

    @Test
    fun `O14 el inicio guarda como esta cada partida por turnos, y al dejar de verla se borra`() = runBlocking {
        val uids = people.map { "$it-$id" }
        fun home(uid: String) = (db.document("home/$uid").get().get().get("turns") as Map<*, *>?)?.get(id)?.let { Json.decodeFromString<HomeTurn>(it as String) }
        GameService(store, SeededRng(1)).create(id, GameConfig(), named(uids), emptyList(), isByTurns = true)
        assertEquals(setOf(HomeTask.PLAY, HomeTask.WAIT), uids.mapTo(mutableSetOf()) { assertNotNull(home(it)).task })
        val lobby = Lobby(id, GameConfig(), 2, uids.map { Member(it, it, PlayerLook(0, "SHEEP")) }, expiresAt = 1, hasStarted = true)
        FirestoreLobbyStore(db).transact(id) { Unit to LobbyChange(lobby, mapOf(uids[0] to null)) }
        assertNull(home(uids[0]))
        assertNotNull(home(uids[1]))
        Unit
    }

    @Test
    fun `si algo falla no queda nada a medias`() = runBlocking {
        GameService(store, SeededRng(1)).create(id, GameConfig(), named(people), emptyList())
        val before = game()
        assertFailsWith<IllegalStateException> { store.transact<Unit>(id) { error("Se cortó") } }
        assertFailsWith<IllegalStateException> { GameService(store).create(id, GameConfig(), named(people), emptyList()) }
        assertEquals(before, game())
    }

    @Test
    fun `O03 cada uno lee solo su vista y sus eventos, y nadie escribe`() = runBlocking {
        GameService(store, SeededRng(1)).create(id, GameConfig(), named(people), bots("Yorch"))
        repeat(3) { i -> next().let { (uid, command) -> GameService(store).play(id, uid, "$i", command) } }
        val events = db.collection("games/$id/views/ana/events").get().get().documents.first().id

        assertEquals(200, request("ana", "games/$id/views/ana"))
        assertEquals(200, request("ana", "games/$id/views/ana/events/$events"))

        for (uid in listOf("beto", "intruso", null)) {
            assertEquals(403, request(uid, "games/$id/views/ana"), "$uid lee la vista de ana")
            assertEquals(403, request(uid, "games/$id/views/ana/events/$events"), "$uid lee los eventos de ana")
        }
        for (uid in listOf("ana", null)) {
            assertEquals(403, request(uid, "games/$id"), "$uid lee la partida completa")
            assertEquals(403, request(uid, "games"), "$uid lista las partidas")
            assertEquals(403, request(uid, "games/$id/views"), "$uid lista las vistas")
            assertEquals(403, request(uid, "games/$id/views/ana", "PATCH"), "$uid escribe su vista")
            assertEquals(403, request(uid, "games/$id", "PATCH"), "$uid escribe la partida")
            assertEquals(403, request(uid, "users/ana"), "$uid lee una cuenta")
            assertEquals(403, request(uid, "home/beto"), "$uid lee las invitaciones de beto")
            assertEquals(403, request(uid, "home/ana", "PATCH"), "$uid se inventa una invitación")
            assertEquals(403, request(uid, "lobbies/sala"), "$uid lee la sala completa")
            assertEquals(403, request(uid, "history/ana", "PATCH"), "$uid se inventa partidas ganadas")
            assertEquals(403, request(uid, "friends/ana"), "$uid lee los amigos por afuera")
            assertEquals(403, request(uid, "usernames/ana", "PATCH"), "$uid se queda con un nombre")
            assertEquals(403, request(uid, "otra/cosa"), "$uid lee algo sin regla")
        }
    }

    /** Un pedido como el que haría la app de [uid]. El emulador acepta tokens sin firmar. */
    private fun request(uid: String?, path: String, method: String = "GET"): Int {
        fun encode(text: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray())
        val host = System.getenv("FIRESTORE_EMULATOR_HOST")
        val request = HttpRequest.newBuilder(URI("http://$host/v1/projects/$project/databases/(default)/documents/$path"))
        if (uid != null) {
            val claims = """{"sub":"$uid","user_id":"$uid","aud":"$project","iss":"https://securetoken.google.com/$project"}"""
            request.header("Authorization", "Bearer ${encode("""{"alg":"none","typ":"JWT"}""")}.${encode(claims)}.")
        }
        val body = HttpRequest.BodyPublishers.ofString("""{"fields":{"data":{"stringValue":"trampa"}}}""")
        if (method == "PATCH") request.method("PATCH", body)
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode()
    }

    @Test
    fun `O24 la caida queda anotada en la base`() = runBlocking {
        val pulses = FirestorePulseStore(db)
        // Más adelante que cualquier señal que haya quedado de otra prueba.
        val start = (pulses.read()?.at ?: 0) + 1_000
        pulses.beat(start)
        pulses.beat(start + 179_999)
        assertEquals(false, pulses.read()!!.outages.any { it.from == start })
        pulses.beat(start + 359_999)
        assertEquals(Outage(start + 179_999, start + 359_999), pulses.read()!!.outages.last())
    }

    @Test
    fun `el barrido encuentra las partidas vencidas y corre su plazo`() = runBlocking {
        // Antes que cualquier otra de la base, que puede tener partidas viejas.
        var now = 1_000L
        val service = GameService(store, SeededRng(1), clock = { now })
        service.create(id, GameConfig(), named(people), emptyList())
        val ends = store.transact(id) { Decision(it!!.clock.nextAt!!) }
        assertEquals(false, id in store.overdue(ends))
        assertEquals(true, id in store.overdue(ends + 1))
        now = ends + 60_001
        service.sweep()
        assertEquals(now + 120_000, store.transact(id) { Decision(it!!.clock.nextAt!!) })
        assertEquals(false, id in store.overdue(now))
    }
}
