package ovejasyladrillos.server

import com.auth0.jwk.Jwk
import com.auth0.jwk.JwkProvider
import com.auth0.jwk.SigningKeyNotFoundException
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.request.bearerAuth
import io.ktor.client.HttpClient
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.time.Instant
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.PauseRequest
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.GameBreak
import ovejasyladrillos.core.PlayerLook
import ovejasyladrillos.core.NewLobby
import ovejasyladrillos.core.LobbyAction
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.LobbyResponse
import ovejasyladrillos.core.LobbyResult
import ovejasyladrillos.core.FriendLink
import ovejasyladrillos.core.PlayRequest
import ovejasyladrillos.core.PlayerProgress
import ovejasyladrillos.core.Ranking
import ovejasyladrillos.core.RankingEntry
import ovejasyladrillos.core.Score
import ovejasyladrillos.core.SeededRng

class ApiTest {
    private val project = "proyecto-de-prueba"
    private val googleKey = newKey()
    private val store = MemoryGameStore()
    private val accounts = MemoryAccountStore()
    private val bonds = MemoryFriendStore()
    private val deleted = mutableListOf<String>()
    private val games = GameService(store, SeededRng(1))
    private val chats = MemoryChatStore()
    private val devices = MemoryDeviceStore()
    private val lobbies = LobbyService(accounts, bonds, MemoryLobbyStore(), games)
    private val pulses = MemoryPulseStore()

    private val tasks = CloudAlarmConfig("projects/p/locations/l/queues/q", "tareas@p.iam.gserviceaccount.com", "https://servidor.example")

    private fun newKey(): KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    private val keys = JwkProvider { id ->
        if (id != "k1") throw SigningKeyNotFoundException("No está $id", null)
        val key = googleKey.public as RSAPublicKey
        fun encode(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        Jwk.fromValues(
            mapOf(
                "kid" to "k1", "kty" to "RSA", "alg" to "RS256", "use" to "sig",
                "n" to encode(key.modulus.toByteArray()), "e" to encode(key.publicExponent.toByteArray()),
            ),
        )
    }

    private fun token(
        uid: String,
        project: String = this.project,
        issuer: String = "https://securetoken.google.com/$project",
        expires: Instant = Instant.now().plusSeconds(3600),
        key: KeyPair = googleKey,
    ): String = JWT.create().withKeyId("k1").withSubject(uid).withAudience(project).withIssuer(issuer).withExpiresAt(expires)
        .sign(Algorithm.RSA256(null, key.private as RSAPrivateKey))

    /** La app, con la versión que se le pida. */
    private lateinit var app: HttpClient
    private fun ApplicationTestBuilder.useApp(version: Int?) {
        app = createClient { defaultRequest { version?.let { header(GameState.VERSION_HEADER, it) } } }
    }

    private fun server(protocol: Int = GameState.RULES_VERSION, limit: VersionLimit? = null, test: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        useApp(protocol)
        application { api(games, ChatService(chats, store), accounts, FriendService(accounts, bonds, MemoryFriendLinkStore()), lobbies, ProgressService(store), RankingService(accounts, bonds, store), { deleted += it }, Sweep(pulses, games, lobbies), firebaseTokens(project, keys), taskTokens(tasks, keys), protocol, NoticeService(devices, { _, _, _ -> true }), limit) }
        games.create("g", GameConfig(), named(listOf("ana", "beto")), emptyList())
        test()
    }

    private suspend fun ApplicationTestBuilder.send(token: String?, body: String, game: String = "g") =
        app.post("/games/$game/commands") {
            token?.let(::bearerAuth)
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    /** Quien empieza y su primera jugada. */
    private suspend fun first(): Pair<String, String> = listOf("ana", "beto").firstNotNullOf { uid ->
        Bot.nextCommand(store.sentTo("g", uid).last().table.view)?.let { uid to Json.encodeToString(PlayRequest("c1", it)) }
    }

    private fun taskToken(email: String = tasks.account, audience: String = tasks.url, issuer: String = "https://accounts.google.com", key: KeyPair = googleKey) =
        JWT.create().withKeyId("k1").withSubject("1").withAudience(audience).withIssuer(issuer).withClaim("email", email).withClaim("email_verified", true)
            .withExpiresAt(Instant.now().plusSeconds(60)).sign(Algorithm.RSA256(null, key.private as RSAPrivateKey))

    @Test
    fun `los links de amistad y de sala piden cuenta y no muestran uid`() = server {
        assertEquals(HttpStatusCode.Unauthorized, app.post("/friend-links").status)
        assertEquals(HttpStatusCode.Forbidden, app.post("/friend-links") { bearerAuth(token("sin-nombre")) }.status)
        accounts.rename("ana", "Ana_1")
        accounts.rename("beto", "Beto_1")
        val link = Json.decodeFromString<FriendLink>(app.post("/friend-links") { bearerAuth(token("ana")) }.bodyAsText())
        assertEquals(HttpStatusCode.NotFound, app.get("/friend-links/inventado") { bearerAuth(token("beto")) }.status)
        assertEquals("""{"username":"Ana_1"}""", app.get("/friend-links/${link.id}") { bearerAuth(token("beto")) }.bodyAsText())
        assertEquals("""{"result":"FRIENDS"}""", app.post("/friend-links/${link.id}") { bearerAuth(token("beto")) }.bodyAsText())
        assertEquals(HttpStatusCode.Unauthorized, app.get("/lobbies/inventada").status)
        assertEquals(HttpStatusCode.NotFound, app.get("/lobbies/inventada") { bearerAuth(token("beto")) }.status)
    }

    @Test
    fun `A07 el chat es de quien juega, y no acepta cualquier cosa`() = server {
        suspend fun say(uid: String?, body: String, game: String = "g") = app.post("/games/$game/chat") {
            uid?.let { bearerAuth(token(it)) }
            contentType(ContentType.Application.Json)
            setBody(body)
        }.status
        assertEquals(HttpStatusCode.NoContent, say("ana", """{"id":"1","text":" Hola  a todos "}"""))
        assertEquals(listOf("Hola a todos"), chats.seenBy("g", "beto"))
        assertEquals(HttpStatusCode.Unauthorized, say(null, """{"id":"2","text":"Hola"}"""))
        assertEquals(HttpStatusCode.NotFound, say("intruso", """{"id":"2","text":"Hola"}"""))
        assertEquals(HttpStatusCode.NotFound, say("ana", """{"id":"2","text":"Hola"}""", "g%2Fviews"))
        assertEquals(HttpStatusCode.BadRequest, say("ana", """{"id":"2","text":"  "}"""))
        assertEquals(HttpStatusCode.BadRequest, say("ana", """{"id":"2","text":"${"a".repeat(121)}"}"""))
        assertEquals(HttpStatusCode.BadRequest, say("ana", """{"id":"","text":"Hola"}"""))
        // Nadie habla por otro.
        assertEquals(HttpStatusCode.BadRequest, say("ana", """{"id":"2","text":"Hola","seat":1}"""))
        for (i in 2..5) assertEquals(HttpStatusCode.NoContent, say("ana", """{"id":"$i","text":"Hola"}"""))
        assertEquals(HttpStatusCode.TooManyRequests, say("ana", """{"id":"6","text":"Hola"}"""))
        assertEquals(5, chats.seenBy("g", "beto").size)
    }

    @Test
    fun `O11 la pausa es de quien juega`() = server {
        suspend fun ask(uid: String?, body: String = """{"action":"ASK"}""", game: String = "g") = app.post("/games/$game/pause") {
            uid?.let { bearerAuth(token(it)) }
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        assertEquals(HttpStatusCode.Unauthorized, ask(null).status)
        assertEquals("""{"result":"NOT_NOW"}""", ask("ana").bodyAsText())
        assertEquals("""{"result":"NOT_PLAYING"}""", ask("intruso").bodyAsText())
        assertEquals("""{"result":"NOT_PLAYING"}""", ask("ana", game = "g%2Fviews").bodyAsText())
        assertEquals(HttpStatusCode.BadRequest, ask("ana", """{"action":"ASK","voters":[0]}""").status)
        assertEquals(HttpStatusCode.BadRequest, ask("ana", """{"action":"OTRA"}""").status)
    }

    @Test
    fun `abandonar es de quien juega, y una sola vez`() = server {
        suspend fun abandon(uid: String?) = app.post("/games/g/abandon") { uid?.let { bearerAuth(token(it)) } }.status
        assertEquals(HttpStatusCode.Unauthorized, abandon(null))
        assertEquals(HttpStatusCode.NotFound, abandon("intruso"))
        assertEquals(HttpStatusCode.OK, abandon("ana"))
        assertEquals(HttpStatusCode.NotFound, abandon("ana"))
    }

    @Test
    fun `las rutas internas son solo para la cuenta de las tareas`() = server {
        for (path in listOf("/internal/sweep", "/internal/games/g/expire", "/internal/games/no-existe/expire")) {
            assertEquals(HttpStatusCode.NoContent, app.post(path) { bearerAuth(taskToken()) }.status, path)
            val bad = listOf(
                token("ana"), taskToken(email = "otra@p.iam.gserviceaccount.com"), taskToken(audience = "https://otro.example"),
                taskToken(issuer = "https://example.com"), taskToken(key = newKey()),
            )
            for (wrong in bad) assertEquals(HttpStatusCode.Unauthorized, app.post(path) { bearerAuth(wrong) }.status, path)
            assertEquals(HttpStatusCode.Unauthorized, app.post(path).status, path)
        }
        // Y la de las tareas no sirve para jugar.
        assertEquals(HttpStatusCode.Unauthorized, app.get("/me") { bearerAuth(taskToken()) }.status)
    }

    @Test
    fun `la tarea lleva la partida, la hora y la cuenta`() {
        assertEquals(
            "{\"task\":{\"scheduleTime\":\"1970-01-01T00:00:02Z\",\"httpRequest\":{\"httpMethod\":\"POST\"," +
                "\"url\":\"https://servidor.example/internal/games/g1/expire\",\"oidcToken\":" +
                "{\"serviceAccountEmail\":\"tareas@p.iam.gserviceaccount.com\",\"audience\":\"https://servidor.example\"}}}}",
            taskFor(tasks, "g1", 1_001),
        )
    }

    @Test
    fun `la salud se consulta sin token`() = server {
        assertEquals(HttpStatusCode.OK, app.get("/salud").status)
    }

    @Test
    fun `O05 una jugada con un token valido se acepta`() = server {
        val (uid, body) = first()
        val response = send(token(uid), body)
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("""{"type":"accepted","stateVersion":1}""", response.bodyAsText())
    }

    @Test
    fun `O05 sin un token de Firebase valido se rechaza`() = server {
        val (uid, body) = first()
        val bad = mapOf(
            "sin token" to null,
            "cualquier cosa" to "hola",
            "firmado por otro" to token(uid, key = newKey()),
            "vencido" to token(uid, expires = Instant.now().minusSeconds(60)),
            "de otro proyecto" to token(uid, project = "otro"),
            "de otro emisor" to token(uid, issuer = "https://example.com"),
            "sin usuario" to token(""),
        )
        for ((name, token) in bad) assertEquals(HttpStatusCode.Unauthorized, send(token, body).status, name)
        assertEquals(1, store.sentTo("g", uid).size)
    }

    @Test
    fun `O05 no se puede mandar el resultado de los dados ni un pedido mal armado`() = server {
        val bad = listOf(
            """{"commandId":"1","command":{"type":"rollDice","player":0,"roll":{"first":6,"second":6}}}""",
            """{"commandId":"1","command":{"type":"discard","player":0,"cards":{"wood":-4}}}""",
            """{"commandId":"1","command":{"type":"inventado","player":0}}""",
            """{"commandId":"","command":{"type":"rollDice","player":0}}""",
            """{"command":{"type":"rollDice","player":0}}""",
            "nada",
        )
        for (body in bad) assertEquals(HttpStatusCode.BadRequest, send(token("ana"), body).status, body)
    }

    private suspend fun ApplicationTestBuilder.rename(uid: String?, name: String) = app.put("/me/username") {
        uid?.let { bearerAuth(token(it)) }
        contentType(ContentType.Application.Json)
        setBody("""{"username":"$name"}""")
    }.status

    @Test
    fun `el nombre de usuario se elige, no se repite y se puede cambiar`() = server {
        suspend fun me(uid: String) = app.get("/me") { bearerAuth(token(uid)) }.bodyAsText()
        assertEquals(HttpStatusCode.Unauthorized, app.get("/me").status)
        assertEquals(HttpStatusCode.Unauthorized, rename(null, "ana"))
        assertEquals("""{"username":null}""", me("1"))
        assertEquals(HttpStatusCode.BadRequest, rename("1", "no vale"))
        assertEquals(HttpStatusCode.OK, rename("1", "Ana"))
        assertEquals("""{"username":"Ana"}""", me("1"))
        assertEquals(HttpStatusCode.Conflict, rename("2", "ANA"))
        assertEquals("""{"username":null}""", me("2"))
        // El que se deja queda libre.
        assertEquals(HttpStatusCode.OK, rename("1", "Anita"))
        assertEquals(HttpStatusCode.OK, rename("2", "ana"))
    }

    @Test
    fun `el progreso es el propio, pide cuenta y no acepta cualquier cosa`() = server {
        suspend fun sync(uid: String?, body: String) = app.post("/me/progress") {
            uid?.let { bearerAuth(token(it)) }
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        fun game(id: String) = "{\"id\":\"$id\",\"playerCount\":3,\"won\":true,\"points\":10,\"victoryCards\":0,\"stats\":{}}"
        assertEquals(HttpStatusCode.Unauthorized, sync(null, "{}").status)
        assertEquals("{\"history\":{\"games\":[]},\"pendingXp\":0}", sync("ana", "{}").bodyAsText())
        // El invitado puede traer muchas más de las que entran en los demás pedidos.
        val many = (1..300).joinToString(",") { game("g$it") }
        assertEquals(300, Json.decodeFromString<PlayerProgress>(sync("ana", "{\"guest\":[$many]}").bodyAsText()).history.wins)
        assertEquals("{\"history\":{\"games\":[]},\"pendingXp\":0}", sync("beto", "{}").bodyAsText())
        for (bad in listOf(game("no vale"), game("a").replace("3", "9"), "{}")) assertEquals(HttpStatusCode.BadRequest, sync("ana", "{\"games\":[$bad]}").status)
    }

    @Test
    fun `O15 con la version anterior se termina lo empezado y no se empieza nada`() = server(protocol = 3) {
        accounts.rename("ana", "Ana_1")
        accounts.rename("beto", "Beto_1")
        suspend fun post(path: String, body: String) = app.post(path) {
            bearerAuth(token("ana"))
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        val new = Json.encodeToString(NewLobby(2, GameConfig(), PlayerLook(1, "SHEEP")))
        fun action(action: LobbyAction) = Json.encodeToString<LobbyAction>(action)
        val lobby = Json.decodeFromString<LobbyResponse>(post("/lobbies", new).bodyAsText()).id!!
        val (uid, play) = first()

        useApp(2)
        assertEquals(HttpStatusCode.UpgradeRequired, post("/lobbies", new).status)
        assertEquals(HttpStatusCode.UpgradeRequired, post("/games/g/rematch", "").status)
        for (action in listOf(LobbyAction.Join(PlayerLook(1, "SHEEP")), LobbyAction.Start, LobbyAction.AddBot("Yorch"))) {
            assertEquals(HttpStatusCode.UpgradeRequired, post("/lobbies/$lobby/actions", action(action)).status)
        }
        assertEquals(HttpStatusCode.OK, app.get("/friends") { bearerAuth(token("ana")) }.status)
        assertEquals(HttpStatusCode.OK, send(token(uid), play).status)
        assertEquals(HttpStatusCode.OK, post("/lobbies/$lobby/actions", action(LobbyAction.Leave)).status)
        assertEquals(HttpStatusCode.OK, post("/games/g/abandon", "").status)
    }

    @Test
    fun `O15 y O28 pasados los 7 dias solo se termina una en vivo`() {
        val until = Instant.parse("2027-01-08T00:00:00Z").toEpochMilli()
        var now = until - 1
        val limit = VersionLimit(3, { now }) { """{"protocolVersion":3,"protocoloAnteriorHasta":"2027-01-08T00:00:00Z"}""" }
        server(protocol = 3, limit) {
            games.createOnce("lenta", GameConfig(), named(listOf("ana", "beto")), emptyList(), isByTurns = true)
            games.create("pausada", GameConfig(), named(listOf("ana", "beto")), emptyList())
            store.transact("pausada") { Decision(Unit, GameChange(it!!.copy(pause = GamePause(rest = GameBreak(closesAt = Long.MAX_VALUE))), emptyMap())) }
            suspend fun post(path: String, body: String, uid: String = "ana") = app.post(path) {
                bearerAuth(token(uid))
                contentType(ContentType.Application.Json)
                setBody(body)
            }.status
            val refuse = Json.encodeToString(PauseRequest(PauseAction.REFUSE))
            val chat = """{"id":"1","text":"hola"}"""
            val (uid, play) = first()
            useApp(2)
            for (game in listOf("g", "lenta", "pausada")) assertEquals(HttpStatusCode.OK, post("/games/$game/pause", refuse), game)

            now = until
            for (game in listOf("lenta", "pausada", "otra")) {
                assertEquals(HttpStatusCode.UpgradeRequired, post("/games/$game/commands", play, uid), game)
                assertEquals(HttpStatusCode.UpgradeRequired, post("/games/$game/chat", chat), game)
                assertEquals(HttpStatusCode.UpgradeRequired, post("/games/$game/pause", refuse), game)
                assertEquals(HttpStatusCode.UpgradeRequired, post("/games/$game/abandon", ""), game)
            }
            assertEquals(HttpStatusCode.UpgradeRequired, app.get("/friends") { bearerAuth(token("ana")) }.status)
            assertEquals(HttpStatusCode.UpgradeRequired, post("/games/g/chat", chat, "intruso"))
            // La que está en vivo sigue, también si vuelve a abrir la app.
            assertEquals(HttpStatusCode.OK, app.get("/me") { bearerAuth(token("ana")) }.status)
            assertEquals(HttpStatusCode.OK, post("/games/g/commands", play, uid))
            assertEquals(HttpStatusCode.NoContent, post("/games/g/chat", chat))
            assertEquals(HttpStatusCode.OK, post("/games/g/abandon", ""))
            assertEquals(HttpStatusCode.OK, post("/lobbies/g/actions", Json.encodeToString<LobbyAction>(LobbyAction.Leave)))
            assertEquals(HttpStatusCode.NoContent, app.delete("/me") { bearerAuth(token("beto")) }.status)
            // Con la nueva no cambia nada.
            useApp(3)
            assertEquals(HttpStatusCode.OK, post("/games/lenta/pause", refuse))
        }
    }

    @Test
    fun `O15 con una version mas vieja, o que no se dice, solo se puede eliminar la cuenta`() = server(protocol = 3) {
        for (version in listOf(1, null)) {
            useApp(version)
            for (path in listOf("/me", "/friends")) assertEquals(HttpStatusCode.UpgradeRequired, app.get(path) { bearerAuth(token("ana")) }.status, path)
            assertEquals(HttpStatusCode.UpgradeRequired, send(token("ana"), "{}").status)
            assertEquals(HttpStatusCode.OK, app.get("/salud").status)
            assertEquals(HttpStatusCode.NoContent, app.post("/internal/sweep") { bearerAuth(taskToken()) }.status)
            assertEquals(HttpStatusCode.NoContent, app.delete("/me") { bearerAuth(token("ana")) }.status)
        }
    }

    @Test
    fun `O16 cada uno anota su celular y se borra con la cuenta`() = server {
        suspend fun tell(who: String?, body: String) = app.post("/me/devices") {
            who?.let { bearerAuth(token(it)) }
            contentType(ContentType.Application.Json)
            setBody(body)
        }.status
        assertEquals(HttpStatusCode.Unauthorized, tell(null, """{"token":"a:1","isActive":true}"""))
        assertEquals(HttpStatusCode.BadRequest, tell("ana", """{"token":"","isActive":true}"""))
        assertEquals(HttpStatusCode.BadRequest, tell("ana", """{"token":"a/b","isActive":true}"""))
        assertEquals(HttpStatusCode.NoContent, tell("ana", """{"token":"a:1","isActive":true}"""))
        assertEquals(HttpStatusCode.NoContent, tell("beto", """{"token":"b:1","isActive":true}"""))
        assertEquals(HttpStatusCode.NoContent, tell("beto", """{"token":"a:1","isActive":false}"""))
        assertEquals(mapOf("a:1" to "ana", "b:1" to "beto"), devices.owners)
        assertEquals(HttpStatusCode.NoContent, app.delete("/me") { bearerAuth(token("ana")) }.status)
        assertEquals(mapOf("b:1" to "beto"), devices.owners)
    }

    @Test
    fun `O31 cada uno elimina solo su cuenta`() = server {
        assertEquals(HttpStatusCode.Unauthorized, app.delete("/me").status)
        rename("ana", "ana_1")
        rename("beto", "beto_1")
        assertEquals(HttpStatusCode.NoContent, app.delete("/me") { bearerAuth(token("ana")) }.status)
        assertEquals(listOf("ana"), deleted)
        assertEquals("beto_1", accounts.find("beto").username)
        assertEquals(HttpStatusCode.NotFound, app.post("/games/g/abandon") { bearerAuth(token("ana")) }.status)
        // El nombre queda libre.
        assertEquals(HttpStatusCode.OK, rename("caro", "Ana_1"))
    }

    @Test
    fun `los amigos se piden y se aceptan por la red, y hace falta tener nombre`() = server {
        suspend fun call(uid: String, method: HttpMethod, path: String, body: String? = null) = app.request(path) {
            this.method = method
            bearerAuth(token(uid))
            contentType(ContentType.Application.Json)
            body?.let(::setBody)
        }
        rename("1", "ana")
        assertEquals(HttpStatusCode.Unauthorized, app.get("/friends").status)
        assertEquals(HttpStatusCode.Forbidden, call("2", HttpMethod.Post, "/friends", """{"username":"ana"}""").status)
        rename("2", "beto")
        assertEquals("""{"result":"SENT"}""", call("2", HttpMethod.Post, "/friends", """{"username":"ANA"}""").bodyAsText())
        assertEquals("""{"friends":[],"received":["beto"],"sent":[]}""", call("1", HttpMethod.Get, "/friends").bodyAsText())
        assertEquals(HttpStatusCode.NotFound, call("2", HttpMethod.Post, "/friends/ana/accept").status)
        assertEquals(HttpStatusCode.NoContent, call("1", HttpMethod.Post, "/friends/beto/accept").status)
        assertEquals("""{"friends":["ana"],"received":[],"sent":[]}""", call("2", HttpMethod.Get, "/friends").bodyAsText())
        assertEquals(HttpStatusCode.NoContent, call("1", HttpMethod.Delete, "/friends/beto").status)
        assertEquals("""{"friends":[],"received":[],"sent":[]}""", call("2", HttpMethod.Get, "/friends").bodyAsText())
    }

    @Test
    fun `O17 el ranking es entre amigos, pide cuenta y no muestra uid`() = server {
        suspend fun ranking(uid: String) = app.get("/ranking") { bearerAuth(token(uid)) }.bodyAsText()
        assertEquals(HttpStatusCode.Unauthorized, app.get("/ranking").status)
        rename("uid-1", "ana")
        rename("uid-2", "beto")
        assertEquals("""{"entries":[]}""", ranking("uid-1"))
        store.addScore("uid-1", Score(1, 0, 1))
        store.addScore("uid-2", Score(3, 1, 1, "KING"))
        val mine = RankingEntry("ana", 1, Score(1, 0, 1), isYou = true)
        assertEquals(Ranking(listOf(mine)), Json.decodeFromString(ranking("uid-1")))
        // Una solicitud sin aceptar no alcanza.
        bonds.transact("uid-1", "uid-2") { _, _ -> Unit to BondChange(mapOf("uid-2" to Bond.SENT), mapOf("uid-1" to Bond.RECEIVED)) }
        assertEquals(Ranking(listOf(mine)), Json.decodeFromString(ranking("uid-1")))
        bonds.transact("uid-1", "uid-2") { _, _ -> Unit to BondChange(mapOf("uid-2" to Bond.FRIEND), mapOf("uid-1" to Bond.FRIEND)) }
        assertEquals(Ranking(listOf(RankingEntry("beto", 1, Score(3, 1, 1, "KING")), mine.copy(place = 2))), Json.decodeFromString(ranking("uid-1")))
        assertEquals(false, "uid-" in ranking("uid-1"))
    }

    @Test
    fun `una sala se crea y se usa por la red, y lo que no tiene sentido se rechaza`() = server {
        suspend fun call(uid: String, path: String, body: String) = app.post(path) {
            bearerAuth(token(uid))
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        fun new(players: Int = 3, color: Int = 0, avatar: String = "SHEEP") =
            """{"playerCount":$players,"config":{},"look":{"color":$color,"avatar":"$avatar"}}"""
        assertEquals(HttpStatusCode.Forbidden, call("1", "/lobbies", new()).status)
        rename("1", "ana")
        for (bad in listOf(new(players = 5), new(color = 6), new(avatar = "<b>"))) {
            assertEquals(HttpStatusCode.BadRequest, call("1", "/lobbies", bad).status, bad)
        }
        val created = Json.decodeFromString<LobbyResponse>(call("1", "/lobbies", new()).bodyAsText())
        assertEquals(LobbyResult.OK, created.result)
        val actions = "/lobbies/${created.id}/actions"
        assertEquals(HttpStatusCode.BadRequest, call("1", actions, """{"type":"addBot","name":"Otro"}""").status)
        assertEquals("""{"result":"OK","id":"${created.id}"}""", call("1", actions, """{"type":"addBot","name":"Yorch"}""").bodyAsText())
        assertEquals("""{"result":"NOT_READY","id":null}""", call("1", actions, """{"type":"start"}""").bodyAsText())
        assertEquals("""{"result":"CLOSED","id":null}""", call("1", "/lobbies/a%2Fb/actions", """{"type":"start"}""").bodyAsText())
        assertEquals(HttpStatusCode.Unauthorized, app.post(actions).status)
    }

    @Test
    fun `una jugada que no vale dice por que, y una partida ajena no se encuentra`() = server {
        val (uid, body) = first()
        val other = if (uid == "ana") "beto" else "ana"
        val rejected = send(token(other), body)
        assertEquals(HttpStatusCode.Conflict, rejected.status)
        assertEquals("""{"type":"rejected","reason":"NOT_YOUR_TURN"}""", rejected.bodyAsText())
        assertEquals(HttpStatusCode.NotFound, send(token("intruso"), body).status)
        assertEquals(HttpStatusCode.NotFound, send(token(uid), body, game = "otra").status)
        // Una barra escondida no apunta a otro documento de la base.
        assertEquals(HttpStatusCode.NotFound, send(token(uid), body, game = "g%2Fviews%2Fana").status)
    }
}
