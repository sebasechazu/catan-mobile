package ovejasyladrillos.server

import com.auth0.jwk.JwkProvider
import com.auth0.jwk.JwkProviderBuilder
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTAuthenticationProvider
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.bodylimit.RequestBodyLimit
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.header
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.routing
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import ovejasyladrillos.core.Account
import ovejasyladrillos.core.Chat
import ovejasyladrillos.core.ChatRequest
import ovejasyladrillos.core.DeviceUpdate
import ovejasyladrillos.core.FriendRequest
import ovejasyladrillos.core.FriendRequestResult
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.LobbyAction
import ovejasyladrillos.core.LobbyResponse
import ovejasyladrillos.core.LobbyResult
import ovejasyladrillos.core.NewLobby
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PauseRequest
import ovejasyladrillos.core.PauseResponse
import ovejasyladrillos.core.PauseResult
import ovejasyladrillos.core.PlayRequest
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.ProgressUpload
import ovejasyladrillos.core.Rules
import ovejasyladrillos.core.Username

fun main() {
    val project = checkNotNull(System.getenv("FIREBASE_PROJECT")) { "Falta FIREBASE_PROJECT" }
    val port = System.getenv("PORT")?.toInt() ?: 8080
    val db = FirestoreGameStore.connect(project)
    val store = FirestoreGameStore(db)
    // Antes de aceptar pedidos: después, Cloud Run frena el procesador mientras nadie llama y la conexión se corta a medias.
    val log = LoggerFactory.getLogger("Main")
    runBlocking {
        runCatching { withTimeout(WARM_UP_LIMIT) { store.warmUp() } }
            .onSuccess { log.info("Firestore listo en $it ms") }
            .onFailure { log.error("Firestore no responde: ${it.message}") }
    }
    embeddedServer(CIO, port) {
        val cloud = CloudAlarmConfig.fromEnvironment()
        val pulses = FirestorePulseStore(db)
        val presence = RealtimePresenceStore.fromEnvironment(project)
        val notices = NoticeService(FirestoreDeviceStore(db), CloudNoticeSender.fromEnvironment(project))
        val games = if (cloud != null) GameService(store, alarm = CloudTasksAlarm(cloud), pulses = pulses, presence = presence, notices = notices) else localGames(store, pulses, presence, notices)
        val accounts = FirestoreAccountStore(db)
        val friends = FirestoreFriendStore(db)
        val lobbies = LobbyService(accounts, friends, FirestoreLobbyStore(db), games, presence, notices = notices)
        val sweep = Sweep(pulses, games, lobbies)
        if (cloud == null) launch {
            while (true) {
                sweep.run()
                delay(SWEEP_PAUSE)
            }
        }
        api(
            games, ChatService(FirestoreChatStore(db), store), accounts, FriendService(accounts, friends, FirestoreFriendLinkStore(db)), lobbies, ProgressService(FirestoreProgressStore(db)),
            RankingService(accounts, friends, FirestoreRankingStore(db)),
            FirebaseIdentityStore.fromEnvironment(project), sweep, tokenVerifier(project), cloud?.let { taskTokens(it) }, notices = notices, limit = VersionLimit.fromEnvironment(),
        )
    }.start(wait = true)
}

/** Las partidas en una computadora de desarrollo: el despertador corre en este mismo proceso. */
private fun Application.localGames(store: GameStore, pulses: PulseStore, presence: PresenceStore, notices: NoticeService): GameService {
    // Para no esperar 5 minutos al probar un vencimiento.
    val turn = System.getenv("SEGUNDOS_POR_TURNO")?.let { TurnTimes(turn = it.toLong() * 1_000) } ?: TurnTimes()
    lateinit var games: GameService
    games = GameService(store, times = turn, alarm = TimerAlarm(this) { games.expire(it) }, pulses = pulses, presence = presence, notices = notices)
    return games
}

/** Las claves públicas con las que Firebase firma los tokens. Google las cambia, así que se guardan por un rato. */
internal fun googleKeys(): JwkProvider =
    JwkProviderBuilder(URI("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com").toURL())
        .cached(10, 6, TimeUnit.HOURS)
        .rateLimited(10, 1, TimeUnit.MINUTES)
        .build()

/** Controla que un token sea de Firebase y de [project]. */
internal fun interface TokenVerifier {
    fun JWTAuthenticationProvider.Config.install()
}

internal fun firebaseTokens(project: String, keys: JwkProvider) = TokenVerifier {
    verifier(keys, issuer(project)) { withAudience(project) }
}

/** Los tokens del emulador de cuentas no van firmados: valen solo en una computadora de desarrollo, nunca en Cloud Run. */
private fun emulatorTokens(project: String) = TokenVerifier {
    verifier(JWT.require(Algorithm.none()).withIssuer(issuer(project)).withAudience(project).build())
}

private fun tokenVerifier(project: String): TokenVerifier {
    if (System.getenv("FIREBASE_AUTH_EMULATOR_HOST") == null) return firebaseTokens(project, googleKeys())
    check(System.getenv("K_SERVICE") == null) { "El emulador de cuentas no se usa en Cloud Run" }
    return emulatorTokens(project)
}

private fun issuer(project: String) = "https://securetoken.google.com/$project"

/** Sin [tasks] no hay rutas internas: es lo que usan Cloud Tasks y Cloud Scheduler. */
internal fun Application.api(
    games: GameService,
    chats: ChatService,
    accounts: AccountStore,
    friends: FriendService,
    lobbies: LobbyService,
    progress: ProgressService,
    ranking: RankingService,
    identities: IdentityStore,
    sweep: Sweep,
    tokens: TokenVerifier,
    tasks: TokenVerifier? = null,
    protocol: Int = GameState.RULES_VERSION,
    notices: NoticeService? = null,
    /** Hasta cuándo sirve la versión anterior. Sin esto no vence. */
    limit: VersionLimit? = null,
) {
    /** Ya venció la versión anterior, que es la que usa. */
    suspend fun ApplicationCall.isExpired() = this.protocol < protocol && limit?.isOver() == true

    val deletion = AccountDeletion(accounts, friends, lobbies, games, chats, progress, ranking, identities, notices)
    // Estricto: un campo de más, como un resultado de dados, se rechaza.
    install(ContentNegotiation) { json(Json { encodeDefaults = true }) }
    // Los plazos van con la hora del servidor: con esto la app sabe cuánto se corre el reloj del celular.
    intercept(ApplicationCallPipeline.Plugins) { call.response.header(TIME_HEADER, System.currentTimeMillis()) }
    // Con la versión anterior se puede terminar lo que ya empezó, y pasado el plazo, solo una en vivo. Con una más vieja, solo eliminar la cuenta.
    intercept(ApplicationCallPipeline.Plugins) {
        val path = call.request.path()
        val isForApp = path != "/salud" && !path.startsWith("/internal/")
        val isDeletion = path == "/me" && call.request.httpMethod == HttpMethod.Delete
        if (isForApp && !isDeletion && (call.protocol < protocol - 1 || !call.isForOpenGame && call.isExpired())) {
            call.respond(HttpStatusCode.UpgradeRequired)
            finish()
        }
    }
    install(RequestBodyLimit) { bodyLimit { if (it.request.path() == "/me/progress") MAX_PROGRESS else MAX_BODY } }
    install(StatusPages) {
        exception<BadRequestException> { call, _ -> call.respond(HttpStatusCode.BadRequest) }
    }
    install(Authentication) {
        jwt {
            with(tokens) { install() }
            validate { credential -> credential.subject?.takeIf { it.isNotEmpty() }?.let { JWTPrincipal(credential.payload) } }
        }
        if (tasks != null) jwt(TASKS) {
            with(tasks) { install() }
            validate { JWTPrincipal(it.payload) }
        }
    }
    routing {
        // También sirve para despertar al servidor antes de la primera jugada.
        get("/salud") { call.respondText("ok") }
        if (tasks != null) authenticate(TASKS) {
            post("/internal/games/{id}/expire") {
                val id = call.parameters["id"]!!
                if (GAME_ID.matches(id)) games.expire(id)
                call.respond(HttpStatusCode.NoContent)
            }
            post("/internal/sweep") {
                sweep.run()
                call.respond(HttpStatusCode.NoContent)
            }
        }
        authenticate {
            get("/me") { call.respond(accounts.find(call.uid)) }
            delete("/me") {
                deletion.delete(call.uid)
                call.respond(HttpStatusCode.NoContent)
            }
            // El celular en el que entró, para mandarle los avisos.
            post("/me/devices") {
                val device = call.receive<DeviceUpdate>()
                if (!DEVICE_TOKEN.matches(device.token)) throw BadRequestException("Celular inválido")
                notices?.register(call.uid, device.token, device.isActive)
                call.respond(HttpStatusCode.NoContent)
            }
            // Sin nada para sumar, trae el progreso y acredita lo que estuviera pendiente.
            post("/me/progress") {
                val upload = call.receive<ProgressUpload>()
                if ((upload.guest + upload.games).any { !GAME_ID.matches(it.id) || it.playerCount !in Rules.PLAYER_COUNTS }) throw BadRequestException("Partida inválida")
                call.respond(progress.sync(call.uid, upload))
            }
            // Sirve para elegirlo la primera vez y para cambiarlo.
            put("/me/username") {
                val name = call.receive<Account>().username
                when {
                    name == null || !Username.isValid(name) -> call.respond(HttpStatusCode.BadRequest)
                    accounts.rename(call.uid, name) -> call.respond(Account(name))
                    else -> call.respond(HttpStatusCode.Conflict)
                }
            }
            get("/ranking") { call.respond(ranking.of(call.uid)) }
            get("/friends") { call.respond(friends.list(call.uid)) }
            post("/friends") {
                val name = call.receive<Account>().username ?: throw BadRequestException("Falta el nombre")
                // Sin nombre propio, el otro no sabría de quién es la solicitud.
                if (accounts.find(call.uid).username == null) return@post call.respond(HttpStatusCode.Forbidden)
                call.respond(FriendRequestResult(friends.request(call.uid, name)))
            }
            post("/friends/{name}/accept") {
                val accepted = friends.accept(call.uid, call.parameters["name"]!!)
                call.respond(if (accepted) HttpStatusCode.NoContent else HttpStatusCode.NotFound)
            }
            delete("/friends/{name}") {
                friends.remove(call.uid, call.parameters["name"]!!)
                call.respond(HttpStatusCode.NoContent)
            }
            post("/friend-links") {
                // Quien lo abre tiene que ver de quién es.
                if (accounts.find(call.uid).username == null) return@post call.respond(HttpStatusCode.Forbidden)
                call.respond(friends.link(call.uid))
            }
            get("/friend-links/{id}") {
                val id = call.parameters["id"]!!
                val owner = if (GAME_ID.matches(id)) friends.linkOwner(id) else null
                call.respond(Account(owner ?: return@get call.respond(HttpStatusCode.NotFound)))
            }
            post("/friend-links/{id}") {
                val id = call.parameters["id"]!!
                if (accounts.find(call.uid).username == null) return@post call.respond(HttpStatusCode.Forbidden)
                call.respond(FriendRequestResult(if (GAME_ID.matches(id)) friends.useLink(call.uid, id) else FriendRequest.NOT_FOUND))
            }
            get("/lobbies/{id}") {
                val id = call.parameters["id"]!!
                val lobby = if (GAME_ID.matches(id)) lobbies.find(id, call.uid) else null
                call.respond(lobby ?: return@get call.respond(HttpStatusCode.NotFound))
            }
            post("/lobbies") {
                if (call.protocol < protocol) return@post call.respond(HttpStatusCode.UpgradeRequired)
                val new = call.receive<NewLobby>()
                if (new.playerCount !in Rules.PLAYER_COUNTS || !new.look.isValid()) throw BadRequestException("Sala inválida")
                call.respond(lobbies.create(call.uid, new) ?: return@post call.respond(HttpStatusCode.Forbidden))
            }
            post("/lobbies/{id}/actions") {
                val action = call.receive<LobbyAction>()
                if (!action.isValid()) throw BadRequestException("Acción inválida")
                if (call.protocol < protocol && action !is LobbyAction.Leave) return@post call.respond(HttpStatusCode.UpgradeRequired)
                val id = call.parameters["id"]!!
                if (!GAME_ID.matches(id)) return@post call.respond(LobbyResponse(LobbyResult.CLOSED))
                call.respond(lobbies.act(id, call.uid, action) ?: return@post call.respond(HttpStatusCode.Forbidden))
            }
            post("/games/{id}/commands") {
                val request = call.receive<PlayRequest>()
                if (call.isExpired() && !games.canFinish(call.parameters["id"]!!, call.uid)) return@post call.respond(HttpStatusCode.UpgradeRequired)
                if (request.commandId.length !in 1..MAX_COMMAND_ID) throw BadRequestException("commandId inválido")
                val gameId = call.parameters["id"]!!
                // Va a parar a una ruta de la base: con una barra se podría apuntar a otro documento.
                if (!GAME_ID.matches(gameId)) return@post call.answer(PlayResult.NotPlaying)
                call.answer(games.play(gameId, call.uid, request.commandId, request.command))
            }
            post("/games/{id}/chat") {
                val request = call.receive<ChatRequest>()
                if (call.isExpired() && !games.canFinish(call.parameters["id"]!!, call.uid)) return@post call.respond(HttpStatusCode.UpgradeRequired)
                if (request.id.length !in 1..MAX_COMMAND_ID) throw BadRequestException("id inválido")
                val text = Chat.clean(request.text) ?: throw BadRequestException("Mensaje inválido")
                val gameId = call.parameters["id"]!!
                val result = if (GAME_ID.matches(gameId)) chats.send(gameId, call.uid, request.id, text) else ChatResult.NOT_PLAYING
                call.respond(
                    when (result) {
                        ChatResult.SENT -> HttpStatusCode.NoContent
                        ChatResult.NOT_PLAYING -> HttpStatusCode.NotFound
                        ChatResult.TOO_MANY -> HttpStatusCode.TooManyRequests
                    },
                )
            }
            post("/games/{id}/pause") {
                val action = call.receive<PauseRequest>().action
                if (call.isExpired() && !games.canFinish(call.parameters["id"]!!, call.uid)) return@post call.respond(HttpStatusCode.UpgradeRequired)
                val gameId = call.parameters["id"]!!
                val result = when {
                    !GAME_ID.matches(gameId) -> PauseResult.NOT_PLAYING
                    (action == PauseAction.RESUME || action == PauseAction.SKIP) && lobbies.isPlayingLive(call.uid, except = gameId) -> PauseResult.BUSY
                    else -> games.pause(gameId, call.uid, action)
                }
                call.respond(PauseResponse(result))
            }
            post("/games/{id}/rematch") {
                if (call.protocol < protocol) return@post call.respond(HttpStatusCode.UpgradeRequired)
                val gameId = call.parameters["id"]!!
                call.respond(if (GAME_ID.matches(gameId)) lobbies.rematch(gameId, call.uid) else LobbyResponse(LobbyResult.CLOSED))
            }
            post("/games/{id}/abandon") {
                if (call.isExpired() && !games.canFinish(call.parameters["id"]!!, call.uid)) return@post call.respond(HttpStatusCode.UpgradeRequired)
                val gameId = call.parameters["id"]!!
                call.answer(if (GAME_ID.matches(gameId)) games.abandon(gameId, call.uid) else PlayResult.NotPlaying)
            }
        }
    }
}

private suspend fun ApplicationCall.answer(result: PlayResult) {
    val status = when (result) {
        is PlayResult.Accepted -> HttpStatusCode.OK
        is PlayResult.Rejected -> HttpStatusCode.Conflict
        PlayResult.NotPlaying -> HttpStatusCode.NotFound
    }
    respond<PlayResult>(status, result)
}

/** La versión de las reglas y los mensajes que entiende la app. 0 si no la dice. */
private val ApplicationCall.protocol: Int
    get() = request.header(GameState.VERSION_HEADER)?.toIntOrNull() ?: 0

/** Lo que hace falta para volver a una partida en vivo y terminarla: cada ruta controla lo suyo. */
private val ApplicationCall.isForOpenGame: Boolean
    get() = request.path().let { it == "/me" && request.httpMethod == HttpMethod.Get || OPEN_GAME.matches(it) }

private val ApplicationCall.uid: String
    get() = principal<JWTPrincipal>()!!.subject!!

/** Si la base no contesta en este tiempo, el servidor arranca igual y lo intenta con la primera jugada. */
private val WARM_UP_LIMIT = 5.seconds
private val SWEEP_PAUSE = 60.seconds
private const val TIME_HEADER = "X-Hora"
private const val TASKS = "tareas"
private val OPEN_GAME = Regex("/games/[^/]+/(commands|chat|pause|abandon)|/lobbies/[^/]+/actions")
private const val MAX_BODY = 16L * 1024

/** Entran unas mil partidas. */
private const val MAX_PROGRESS = 256L * 1024
private const val MAX_COMMAND_ID = 64
private val DEVICE_TOKEN = Regex("[A-Za-z0-9_:-]{1,1024}")
internal val GAME_ID = Regex("[A-Za-z0-9_-]{1,64}")
