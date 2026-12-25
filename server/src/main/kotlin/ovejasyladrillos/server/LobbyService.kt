package ovejasyladrillos.server

import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import org.slf4j.LoggerFactory
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.LobbyAction
import ovejasyladrillos.core.LobbyResponse
import ovejasyladrillos.core.LobbyResult
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.LobbyView
import ovejasyladrillos.core.NewLobby
import ovejasyladrillos.core.Notice
import ovejasyladrillos.core.NoticeKind
import ovejasyladrillos.core.PLAYER_COLORS
import ovejasyladrillos.core.PlayerLook
import ovejasyladrillos.core.Presence

/** Una persona en la sala. */
@Serializable
data class Member(val uid: String, val name: String, val look: PlayerLook)

/** Una sala completa. Tiene los uid, así que no sale del servidor: cada uno recibe su [LobbyView]. */
@Serializable
data class Lobby(
    val id: String,
    val config: GameConfig,
    val playerCount: Int,
    /** En el orden en que entraron. La primera manda; si se va, le toca a la que sigue. */
    val members: List<Member>,
    val bots: List<String> = emptyList(),
    /** Los invitados que no entraron: su nombre, por uid. */
    val invited: Map<String, String> = emptyMap(),
    val expiresAt: Long,
    val hasStarted: Boolean = false,
    val rematchOf: String? = null,
    /** Con qué versión de las reglas se armó. Falta en las guardadas antes de que se controlara. */
    val protocol: Int = 1,
    val isByTurns: Boolean = false,
) {
    val isFull: Boolean get() = members.size + bots.size >= playerCount

    /** Todos los que tienen que ver la sala. */
    val watchers: Set<String> get() = members.mapTo(mutableSetOf()) { it.uid } + invited.keys

    fun viewFor(uid: String): LobbyView {
        val free = (0 until PLAYER_COLORS) - members.map { it.look.color }.toSet()
        return LobbyView(
            id = id,
            config = config,
            playerCount = playerCount,
            seats = members.map { LobbySeat(it.name, it.look.color, avatar = it.look.avatar) } +
                bots.mapIndexed { i, name -> LobbySeat(name, free[i], isBot = true) },
            invited = invited.values.sortedBy(String::lowercase),
            you = members.indexOfFirst { it.uid == uid }.takeIf { it >= 0 },
            expiresAt = expiresAt,
            hasStarted = hasStarted,
            rematchOf = rematchOf,
            isByTurns = isByTurns,
        )
    }
}

/** Lo que hay que guardar junto. Sin [lobby], se borra. En [views], null borra la sala de lo que ve esa persona. */
data class LobbyChange(val lobby: Lobby?, val views: Map<String, LobbyView?>)

interface LobbyStore {
    /** Lee la sala, llama a [decide] y guarda todo junto, o nada. Puede llamarla más de una vez. */
    suspend fun <T> transact(id: String, decide: (Lobby?) -> Pair<T, LobbyChange?>): T

    /** Las salas que ve [uid]: las suyas y a las que lo invitaron. */
    suspend fun seenBy(uid: String): Set<String>

    /** Lo mismo, como las ve. */
    suspend fun viewsOf(uid: String): List<LobbyView>

    /** Borra el documento donde [uid] las ve. */
    suspend fun deleteViews(uid: String)

    /** Las salas sin empezar que vencieron en [time] o antes. Pueden no venir todas juntas. */
    suspend fun overdue(time: Long): List<String>
}

/** Las salas: quién entra, quién manda y cuándo se empieza. */
class LobbyService(
    private val accounts: AccountStore,
    private val friends: FriendStore,
    private val store: LobbyStore,
    private val games: GameService,
    private val presence: PresenceStore = NoPresence,
    private val clock: Clock = Clock.systemUTC(),
    private val protocol: Int = GameState.RULES_VERSION,
    private val notices: NoticeService? = null,
) {
    private val log = LoggerFactory.getLogger(LobbyService::class.java)

    /** Devuelve null si [uid] todavía no tiene nombre. */
    suspend fun create(uid: String, new: NewLobby): LobbyResponse? {
        val name = accounts.find(uid).username ?: return null
        if (!new.isByTurns && isPlayingLive(uid)) return LobbyResponse(LobbyResult.BUSY)
        // Es también lo que lleva el link: no se tiene que poder adivinar.
        val id = secretId()
        val lobby = Lobby(id, new.config, new.playerCount, listOf(Member(uid, name, new.look)), expiresAt = clock.millis() + LIFE.toMillis(), protocol = protocol, isByTurns = new.isByTurns)
        store.transact(id) { existing ->
            check(existing == null) { "La sala $id ya existe" }
            Unit to change(null, lobby)
        }
        tellPresence(id, emptyList(), lobby)
        return LobbyResponse(LobbyResult.OK, id)
    }

    /** Lo que ve quien abrió el link. Null si ya no sirve; a quien está adentro le sirve siempre. */
    suspend fun find(id: String, uid: String): LobbyView? {
        val lobby = store.transact(id) { it to null } ?: return null
        val isInside = lobby.members.any { it.uid == uid }
        return if (isInside || !lobby.hasStarted && !lobby.isOver()) lobby.viewFor(uid) else null
    }

    /** Devuelve null si [uid] todavía no tiene nombre. */
    suspend fun act(id: String, uid: String, action: LobbyAction): LobbyResponse? {
        // Lo que está en otros documentos se lee antes: la sala se decide mirando solo la sala.
        val name = if (action is LobbyAction.Join) accounts.find(uid).username ?: return null else ""
        val guest = (action as? LobbyAction.Invite)?.let { friend(uid, it.friend) ?: return LobbyResponse(LobbyResult.NOT_FRIENDS) }

        if ((action is LobbyAction.Join || action is LobbyAction.Start) && isBusy(id, uid, action)) return LobbyResponse(LobbyResult.BUSY)

        val canLeave = action is LobbyAction.Leave && games.canLeave(id, uid)

        val people = if (action is LobbyAction.Start) presenceOf(id) else null

        val result = commit(id, uid) { lobby ->
            when {
                lobby == null -> LobbyResult.CLOSED to null
                lobby.hasStarted -> when {
                    lobby.members.none { it.uid == uid } -> LobbyResult.CLOSED to null
                    // Cualquiera puede terminar de crear la partida, si quedó a medias.
                    action is LobbyAction.Start -> LobbyResult.OK to null
                    // Deja de ver la que ya terminó, o la que ya no juega.
                    action is LobbyAction.Leave && canLeave -> LobbyResult.OK to change(lobby, lobby.without(uid))
                    else -> LobbyResult.CLOSED to null
                }
                lobby.isOver() -> LobbyResult.CLOSED to change(lobby, null)
                else -> decide(lobby, uid, action, name, guest, people)
            }
        }
        if (action is LobbyAction.Start && result == LobbyResult.OK && !startGame(id)) return LobbyResponse(LobbyResult.CLOSED)
        return LobbyResponse(result, id.takeIf { result == LobbyResult.OK })
    }

    /** Si [uid] ya juega una partida en vivo, sin contar [except]. Se juega una sola a la vez; por turnos, las que quiera. */
    suspend fun isPlayingLive(uid: String, except: String? = null): Boolean =
        store.viewsOf(uid).any { it.hasStarted && !it.isByTurns && it.id != except && games.isLive(it.id, uid) }

    /** Si [action] metería en la partida en vivo de esta sala a alguien que ya juega otra. */
    private suspend fun isBusy(id: String, uid: String, action: LobbyAction): Boolean {
        val lobby = store.transact(id) { it to null }?.takeIf { !it.isByTurns && !it.hasStarted } ?: return false
        val members = lobby.members.map { it.uid }
        return if (action is LobbyAction.Start) members.any { isPlayingLive(it) } else uid !in members && isPlayingLive(uid)
    }

    /**
     * [uid] quiere la revancha de una partida terminada: abre la sala con las mismas reglas y los mismos rivales de la
     * compu, e invita a los demás. Si otro ya la abrió, entra a esa.
     */
    suspend fun rematch(gameId: String, uid: String): LobbyResponse {
        val game = games.find(gameId)?.takeIf { it.state.winner != null } ?: return LobbyResponse(LobbyResult.CLOSED)
        if (!game.isByTurns && isPlayingLive(uid, except = rematchId(gameId))) return LobbyResponse(LobbyResult.BUSY)
        val (bots, people) = game.state.players.map { it.id }.withIndex().partition { it.index in game.bots }
        val names = accounts.names(people.map { it.value }.toSet())
        val name = names[uid] ?: return LobbyResponse(LobbyResult.CLOSED)
        // Cada uno sigue con el color y la cara que tenía.
        val look = game.seats.getValue(uid).let { PlayerLook(it.color, checkNotNull(it.avatar)) }
        val id = rematchId(gameId)
        val wasPlayed = games.find(id) != null
        val result = commit(id, uid) { lobby ->
            when {
                wasPlayed || lobby?.hasStarted == true -> LobbyResult.CLOSED to null
                lobby == null || lobby.isOver() -> LobbyResult.OK to change(
                    lobby,
                    Lobby(
                        id, game.state.config, game.state.players.size, listOf(Member(uid, name, look)), bots.map { it.value },
                        invited = names - uid, expiresAt = clock.millis() + LIFE.toMillis(), rematchOf = gameId, protocol = protocol,
                        isByTurns = game.isByTurns,
                    ),
                )
                else -> decide(lobby, uid, LobbyAction.Join(look), name, guest = null, people = null)
            }
        }
        return LobbyResponse(result, id.takeIf { result == LobbyResult.OK })
    }

    /** Saca a [uid] de todas las salas y borra sus invitaciones. De la partida que haya empezado se ocupa [GameService.forget]. */
    suspend fun forget(uid: String) {
        for (id in store.seenBy(uid)) commit(id) { lobby -> LobbyResult.OK to lobby?.let { change(it, it.without(uid)) } }
        store.deleteViews(uid)
    }

    /** Cierra las salas que vencieron sin empezar. */
    suspend fun sweep() {
        for (id in store.overdue(clock.millis())) {
            try {
                commit(id) { lobby ->
                    // Pudo empezar, o cerrarse, después de buscarla.
                    LobbyResult.CLOSED to lobby?.takeIf { !it.hasStarted && it.expiresAt <= clock.millis() }?.let { change(it, null) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.error("No se pudo cerrar la sala $id", e)
            }
        }
    }

    /** Guarda lo que decida [decide], actualiza quiénes pueden avisar que están conectados y les avisa a los que invitó [by]. */
    private suspend fun commit(id: String, by: String? = null, decide: (Lobby?) -> Pair<LobbyResult, LobbyChange?>): LobbyResult {
        var before: Lobby? = null
        val (result, change) = store.transact(id) { lobby ->
            before = lobby
            decide(lobby).let { it to it.second }
        }
        val members = before?.members.orEmpty()
        if (change != null) tellPresence(id, members, change.lobby)
        change?.lobby?.let { invite(it, it.invited.keys - before?.invited?.keys.orEmpty(), by) }
        // Por si alguno no pudo avisar porque se había cortado al anotarlo.
        if (result == LobbyResult.AWAY) tellPresence(id, emptyList(), before)
        return result
    }

    private suspend fun invite(lobby: Lobby, guests: Set<String>, by: String?) {
        if (notices == null || guests.isEmpty()) return
        val seats = lobby.viewFor("").seats.map { it.name }
        val host = lobby.members.find { it.uid == by }?.name
        notices.send(guests.associateWith { Notice(NoticeKind.INVITE, lobby.id, host, seats, lobby.isByTurns, lobby.expiresAt) })
    }

    /** Si no se puede consultar no frena a nadie. */
    private suspend fun presenceOf(id: String): Map<String, Presence>? = attempt { presence.read(id) }

    /** Quiénes pueden avisar que están conectados, si cambió. */
    private suspend fun tellPresence(id: String, before: List<Member>, lobby: Lobby?) {
        attempt {
            if (lobby == null) return@attempt presence.close(id)
            val old = before.associate { it.uid to it.name }
            val new = lobby.members.associate { it.uid to it.name }
            presence.update(id, joined = new - old.keys, left = old - new.keys)
        }
    }

    private suspend fun <T> attempt(action: suspend () -> T): T? = try {
        action()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("No se pudo usar la presencia", e)
        null
    }

    /**
     * La sala ya no cambia. Si algo se corta entre una cosa y la otra, volver a empezar termina de crearla.
     * Devuelve false si en el medio se eliminaron cuentas y no quedan personas para jugar: ahí la sala se cierra.
     */
    private suspend fun startGame(id: String): Boolean {
        if (games.find(id) != null) return true
        val lobby = store.transact(id) { lobby ->
            if (lobby == null || lobby.members.size >= 2) lobby to null else null to change(lobby, null)
        } ?: return false
        val seats = lobby.viewFor(lobby.members[0].uid).seats
        games.createOnce(id, lobby.config, lobby.members.map { it.uid }.zip(seats).toMap(), seats.filter { it.isBot }, lobby.isByTurns)
        return true
    }

    private suspend fun friend(uid: String, username: String): Pair<String, String>? {
        val other = accounts.owner(username) ?: return null
        if (friends.read(uid)[other] != Bond.FRIEND) return null
        return accounts.names(setOf(other))[other]?.let { other to it }
    }

    private fun decide(lobby: Lobby, uid: String, action: LobbyAction, name: String, guest: Pair<String, String>?, people: Map<String, Presence>?): Pair<LobbyResult, LobbyChange?> {
        fun no(result: LobbyResult) = result to null
        fun yes(new: Lobby?) = LobbyResult.OK to change(lobby, new)
        val isMember = lobby.members.any { it.uid == uid }
        val isHost = lobby.members[0].uid == uid

        when (action) {
            is LobbyAction.Join -> {
                if (isMember) return no(LobbyResult.OK)
                if (lobby.isFull) return no(LobbyResult.FULL)
                val member = Member(uid, name, action.look.copy(color = lobby.freeColor(action.look.color)))
                return yes(lobby.copy(members = lobby.members + member, invited = lobby.invited - uid))
            }
            LobbyAction.Leave -> {
                if (uid !in lobby.watchers) return no(LobbyResult.CLOSED)
                return yes(lobby.without(uid))
            }
            else -> if (!isMember) return no(LobbyResult.CLOSED)
        }
        when (action) {
            is LobbyAction.Invite -> {
                val (friend, friendName) = checkNotNull(guest)
                if (friend in lobby.watchers) return no(LobbyResult.OK)
                if (lobby.isFull || lobby.invited.size >= MAX_INVITED) return no(LobbyResult.FULL)
                return yes(lobby.copy(invited = lobby.invited + (friend to friendName)))
            }
            is LobbyAction.SetColor -> {
                if (lobby.members.any { it.uid != uid && it.look.color == action.color }) return no(LobbyResult.TAKEN)
                return yes(lobby.copy(members = lobby.members.map { if (it.uid == uid) it.copy(look = it.look.copy(color = action.color)) else it }))
            }
            else -> if (!isHost) return no(LobbyResult.NOT_HOST)
        }
        return when (action) {
            is LobbyAction.AddBot -> when {
                action.name in lobby.bots -> no(LobbyResult.TAKEN)
                lobby.isFull -> no(LobbyResult.FULL)
                else -> yes(lobby.copy(bots = lobby.bots + action.name))
            }
            is LobbyAction.Remove -> {
                if (action.isBot) return yes(lobby.copy(bots = lobby.bots - action.name))
                val other = lobby.members.find { it.name == action.name }?.uid
                    ?: lobby.invited.entries.find { it.value == action.name }?.key
                // Para sacarse a uno mismo está salir.
                if (other == null || other == uid) no(LobbyResult.OK) else yes(lobby.without(other))
            }
            LobbyAction.Start ->
                if (!lobby.viewFor(uid).canStart) no(LobbyResult.NOT_READY)
                // Quien empieza está: lo acaba de pedir. Por turnos no hace falta que estén los demás.
                else if (!lobby.isByTurns && people != null && lobby.members.any { it.uid != uid && people[it.name]?.isAway(clock.millis()) != false }) no(LobbyResult.AWAY)
                // Los que no llegaron a entrar dejan de verla.
                else yes(lobby.copy(hasStarted = true, invited = emptyMap()))
        }
    }

    /** Si venció, o si quedó de antes de cambiar las reglas: adentro puede haber alguien con la app vieja. */
    private fun Lobby.isOver() = expiresAt <= clock.millis() || protocol != this@LobbyService.protocol

    private fun Lobby.freeColor(wanted: Int): Int {
        val taken = members.map { it.look.color }
        return if (wanted !in taken) wanted else (0 until PLAYER_COLORS).first { it !in taken }
    }

    /** Null si no queda nadie: la compu sola no juega. */
    private fun Lobby.without(uid: String): Lobby? =
        copy(members = members.filter { it.uid != uid }, invited = invited - uid).takeIf { it.members.isNotEmpty() }

    private fun change(old: Lobby?, new: Lobby?): LobbyChange {
        val watchers = old?.watchers.orEmpty() + new?.watchers.orEmpty()
        return LobbyChange(new, watchers.associateWith { uid -> new?.takeIf { uid in it.watchers }?.viewFor(uid) })
    }

    companion object {
        val LIFE: Duration = Duration.ofHours(24)
        const val MAX_INVITED = 10
    }
}

/** Si lo que manda la app tiene sentido, sin mirar la sala. */
internal fun PlayerLook.isValid() = color in 0 until PLAYER_COLORS && AVATAR.matches(avatar)

internal fun LobbyAction.isValid() = when (this) {
    is LobbyAction.Join -> look.isValid()
    is LobbyAction.SetColor -> color in 0 until PLAYER_COLORS
    is LobbyAction.AddBot -> name in Bot.NAMES
    else -> true
}

private val AVATAR = Regex("[A-Z_]{1,20}")
