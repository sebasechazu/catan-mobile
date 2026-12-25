package ovejasyladrillos.server

import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreOptions
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.GameBreak
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameState
import ovejasyladrillos.core.LobbyAction
import ovejasyladrillos.core.LobbyResult
import ovejasyladrillos.core.LobbyView
import ovejasyladrillos.core.NewLobby
import ovejasyladrillos.core.OnlineTable
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.PlayerHistory
import ovejasyladrillos.core.PlayerLook
import ovejasyladrillos.core.SeededRng
import ovejasyladrillos.core.Username

/** Las mismas pruebas para la memoria y para Firestore. [seen] es lo que le llega a una persona de una sala. */
abstract class LobbyServiceTest(
    private val accounts: AccountStore,
    private val bonds: FriendStore,
    private val store: LobbyStore,
    private val games: GameStore,
    private val progress: ProgressStore, private val scores: RankingStore,
    private val seen: suspend (uid: String, lobby: String) -> LobbyView?,
    private val gameSeen: suspend (uid: String, game: String) -> PlayerGameView?,
) {
    private var now = Instant.parse("2026-12-24T12:00:00Z")
    private val clock = object : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: java.time.ZoneId) = this
        override fun instant() = now
    }
    private val presence = MemoryPresenceStore()
    private val play = GameService(games, SeededRng(1))
    private val service = LobbyService(accounts, bonds, store, play, presence, clock)
    private val tag = UUID.randomUUID().toString().take(6)

    // Ana es amiga de todos; los demás no se conocen.
    private val ana = "ana_$tag"
    private val beto = "beto_$tag"
    private val caro = "caro_$tag"
    private val dani = "dani_$tag"

    private fun uid(name: String) = "uid-$name"
    private fun look(color: Int) = PlayerLook(color, "SHEEP")
    private suspend fun act(name: String, action: LobbyAction, lobby: String) = service.act(lobby, uid(name), action)!!.result
    private suspend fun view(name: String, lobby: String) = seen(uid(name), lobby)
    private suspend fun names(name: String, lobby: String) = view(name, lobby)?.seats?.map { it.name }

    private fun test(players: Int = 4, block: suspend (lobby: String) -> Unit) = runBlocking {
        val friends = FriendService(accounts, bonds, MemoryFriendLinkStore())
        for (name in listOf(ana, beto, caro, dani)) accounts.rename(uid(name), name)
        for (name in listOf(beto, caro, dani)) {
            friends.request(uid(name), ana)
            friends.accept(uid(ana), name)
        }
        block(service.create(uid(ana), NewLobby(players, GameConfig(friendlyRobber = true), look(2)))!!.id!!)
    }

    private suspend fun invite(vararg names: String, lobby: String) {
        for (name in names) assertEquals(LobbyResult.OK, act(ana, LobbyAction.Invite(name), lobby))
    }

    @Test
    fun `un amigo invitado ve la sala, entra y los dos lo ven`() = test { lobby ->
        invite(beto, lobby = lobby)
        val invitation = assertNotNull(view(beto, lobby))
        assertNull(invitation.you)
        assertEquals(GameConfig(friendlyRobber = true), invitation.config)
        assertEquals(listOf(beto), view(ana, lobby)!!.invited)

        assertEquals(LobbyResult.OK, act(beto, LobbyAction.Join(look(4)), lobby))
        // Tocar dos veces no lo sienta dos veces.
        assertEquals(LobbyResult.OK, act(beto, LobbyAction.Join(look(4)), lobby))
        for (name in listOf(ana, beto)) {
            assertEquals(listOf(ana, beto), names(name, lobby))
            assertEquals(emptyList(), view(name, lobby)!!.invited)
        }
        assertEquals(listOf(0, 1), listOf(view(ana, lobby)!!.you, view(beto, lobby)!!.you))
    }

    @Test
    fun `solo se invita a amigos, y rechazar la hace desaparecer`() = test { lobby ->
        invite(beto, caro, lobby = lobby)
        act(beto, LobbyAction.Join(look(0)), lobby)
        assertEquals(LobbyResult.NOT_FRIENDS, act(beto, LobbyAction.Invite(dani), lobby))
        assertEquals(LobbyResult.NOT_FRIENDS, act(ana, LobbyAction.Invite("nadie_$tag"), lobby))
        assertEquals(LobbyResult.CLOSED, act(dani, LobbyAction.Leave, lobby))
        assertEquals(LobbyResult.OK, act(caro, LobbyAction.Leave, lobby))
        assertNull(view(caro, lobby))
        assertEquals(emptyList(), view(ana, lobby)!!.invited)
    }

    @Test
    fun `si dos quieren el mismo color, el segundo recibe otro libre y lo puede cambiar`() = test { lobby ->
        invite(beto, lobby = lobby)
        act(beto, LobbyAction.Join(look(2)), lobby)
        act(ana, LobbyAction.AddBot("Yorch"), lobby)
        assertEquals(listOf(2, 0, 1), view(ana, lobby)!!.seats.map { it.color })
        assertEquals(LobbyResult.TAKEN, act(beto, LobbyAction.SetColor(2), lobby))
        // El de la compu se puede tomar: ella se corre.
        assertEquals(LobbyResult.OK, act(beto, LobbyAction.SetColor(1), lobby))
        assertEquals(listOf(2, 1, 0), view(ana, lobby)!!.seats.map { it.color })
    }

    @Test
    fun `O30 si se va quien la creo, manda la que entro despues, y sin nadie se cierra`() = test { lobby ->
        invite(beto, caro, dani, lobby = lobby)
        act(beto, LobbyAction.Join(look(0)), lobby)
        act(caro, LobbyAction.Join(look(1)), lobby)
        act(ana, LobbyAction.Leave, lobby)
        assertNull(view(ana, lobby))
        assertEquals(listOf(true, false), listOf(view(beto, lobby)!!.isHost, view(caro, lobby)!!.isHost))
        assertEquals(LobbyResult.OK, act(beto, LobbyAction.AddBot("Turco"), lobby))
        act(beto, LobbyAction.Leave, lobby)
        act(caro, LobbyAction.Leave, lobby)
        // El invitado que no llegó a entrar tampoco la ve más.
        assertNull(view(dani, lobby))
        assertEquals(LobbyResult.CLOSED, act(dani, LobbyAction.Join(look(0)), lobby))
    }

    @Test
    fun `O30 solo quien manda empieza, saca o suma a la compu`() = test(players = 3) { lobby ->
        invite(beto, caro, lobby = lobby)
        act(beto, LobbyAction.Join(look(0)), lobby)
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.AddBot("Yorch"), lobby))
        for (action in listOf(LobbyAction.Start, LobbyAction.AddBot("Turco"), LobbyAction.Remove("Yorch", true), LobbyAction.Remove(ana, false))) {
            assertEquals(LobbyResult.NOT_HOST, act(beto, action, lobby), "$action")
            assertEquals(LobbyResult.CLOSED, act(caro, action, lobby), "$action")
        }
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Remove("Yorch", true), lobby))
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Remove(beto, false), lobby))
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Remove(caro, false), lobby))
        assertEquals(listOf(ana), names(ana, lobby))
        assertNull(view(beto, lobby))
        assertNull(view(caro, lobby))
        // A uno mismo no: para eso está salir.
        act(ana, LobbyAction.Remove(ana, false), lobby)
        assertEquals(listOf(ana), names(ana, lobby))
    }

    @Test
    fun `O13 para empezar hacen falta dos personas y todos los lugares`() = test(players = 3) { lobby ->
        invite(beto, caro, lobby = lobby)
        act(ana, LobbyAction.AddBot("Yorch"), lobby)
        act(ana, LobbyAction.AddBot("Turco"), lobby)
        assertEquals(LobbyResult.TAKEN, act(ana, LobbyAction.AddBot("Yorch"), lobby))
        assertEquals(LobbyResult.NOT_READY, act(ana, LobbyAction.Start, lobby))
        assertEquals(LobbyResult.FULL, act(beto, LobbyAction.Join(look(0)), lobby))
        act(ana, LobbyAction.Remove("Turco", true), lobby)
        assertEquals(LobbyResult.NOT_READY, act(ana, LobbyAction.Start, lobby))
        act(beto, LobbyAction.Join(look(0)), lobby)
        assertNull(gameSeen(uid(ana), lobby))
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Start, lobby))

        for (name in listOf(ana, beto)) {
            assertEquals(true, view(name, lobby)!!.hasStarted)
            // Con los nombres: los uid no salen del servidor.
            assertEquals(setOf(ana, beto, "Yorch"), assertNotNull(gameSeen(uid(name), lobby)).players.map { it.id }.toSet())
        }
        assertNull(view(caro, lobby))
        // Después no cambia nada, y tocar dos veces no la reinicia.
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Start, lobby))
        assertEquals(LobbyResult.OK, act(beto, LobbyAction.Start, lobby))
        assertEquals(LobbyResult.CLOSED, act(caro, LobbyAction.Start, lobby))
        assertEquals(LobbyResult.CLOSED, act(caro, LobbyAction.Join(look(0)), lobby))
        assertEquals(LobbyResult.CLOSED, act(beto, LobbyAction.Leave, lobby))
    }

    @Test
    fun `O30 por turnos se empieza aunque falte alguno, y la revancha tambien es por turnos`() = test(players = 2) { _ ->
        val lobby = service.create(uid(ana), NewLobby(2, GameConfig(), look(2), isByTurns = true))!!.id!!
        invite(beto, lobby = lobby)
        assertEquals(true, view(beto, lobby)!!.isByTurns)
        act(beto, LobbyAction.Join(look(0)), lobby)
        presence.away += beto
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Start, lobby))
        assertEquals(true, play.find(lobby)!!.isByTurns)

        games.transact(lobby) { game -> Decision(Unit, GameChange(game!!.copy(state = game.state.copy(phase = Phase.GameOver(0))), emptyMap())) }
        val rematch = service.rematch(lobby, uid(ana)).id!!
        assertEquals(true, view(ana, rematch)!!.isByTurns)
    }

    @Test
    fun `O30 para empezar tienen que estar todos conectados`() = test(players = 2) { lobby ->
        assertEquals(mapOf(uid(ana) to ana), presence.rooms[lobby])
        invite(beto, lobby = lobby)
        act(beto, LobbyAction.Join(look(0)), lobby)
        assertEquals(mapOf(uid(ana) to ana, uid(beto) to beto), presence.rooms[lobby])
        presence.away += beto
        assertEquals(LobbyResult.AWAY, act(ana, LobbyAction.Start, lobby))
        assertEquals(false, view(ana, lobby)!!.hasStarted)

        // Si al entrar no se lo pudo anotar, intentar empezar lo arregla.
        presence.away.clear()
        presence.rooms[lobby] = emptyMap()
        assertEquals(LobbyResult.AWAY, act(ana, LobbyAction.Start, lobby))
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Start, lobby))
    }

    @Test
    fun `sin la base de presencia se puede armar la sala y empezar`() = test(players = 2) { lobby ->
        presence.isBroken = true
        invite(beto, lobby = lobby)
        assertEquals(LobbyResult.OK, act(beto, LobbyAction.Join(look(0)), lobby))
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Start, lobby))
    }

    @Test
    fun `quien sale deja de contar, y al cerrarse la sala no queda nadie`() = test { lobby ->
        invite(beto, lobby = lobby)
        act(beto, LobbyAction.Join(look(0)), lobby)
        act(beto, LobbyAction.Leave, lobby)
        assertEquals(mapOf(uid(ana) to ana), presence.rooms[lobby])
        act(ana, LobbyAction.Leave, lobby)
        assertNull(presence.rooms[lobby])
    }

    @Test
    fun `quien abandona deja de verla cuando sale, y el otro sigue`() = test(players = 2) { lobby ->
        invite(beto, lobby = lobby)
        act(beto, LobbyAction.Join(look(0)), lobby)
        act(ana, LobbyAction.Start, lobby)
        assertIs<PlayResult.Accepted>(play.abandon(lobby, uid(ana)))
        assertNotNull(view(ana, lobby))
        assertEquals(LobbyResult.CLOSED, act(beto, LobbyAction.Leave, lobby))
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Leave, lobby))
        assertNull(view(ana, lobby))
        assertNotNull(view(beto, lobby))
    }

    private suspend fun playToTheEnd(lobby: String) {
        var plays = 0
        while (gameSeen(uid(ana), lobby)!!.winner == null) {
            val (uid, command) = listOf(ana, beto).firstNotNullOf { name ->
                Bot.nextCommand(gameSeen(uid(name), lobby)!!)?.let { uid(name) to it }
            }
            assertIs<PlayResult.Accepted>(play.play(lobby, uid, "c${plays++}", command))
        }
    }

    @Test
    fun `O14 se juega una sola en vivo a la vez, y por turnos las que quiera`() = test(players = 2) { live ->
        suspend fun open(name: String, isByTurns: Boolean) = service.create(uid(name), NewLobby(2, GameConfig(), look(0), isByTurns))!!
        // Mientras no empieza ninguna, puede estar en las dos salas.
        val second = open(ana, isByTurns = false).id!!
        invite(beto, lobby = live)
        invite(caro, lobby = second)
        act(beto, LobbyAction.Join(look(0)), live)
        act(caro, LobbyAction.Join(look(0)), second)
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Start, live))
        assertEquals(LobbyResult.BUSY, act(ana, LobbyAction.Start, second))
        // También si el ocupado es otro.
        assertEquals(LobbyResult.BUSY, act(caro, LobbyAction.Start, second))
        assertEquals(LobbyResult.BUSY, open(beto, isByTurns = false).result)
        val third = open(dani, isByTurns = false).id!!
        assertEquals(LobbyResult.BUSY, act(beto, LobbyAction.Join(look(1)), third))
        assertTrue(service.isPlayingLive(uid(ana)))
        assertFalse(service.isPlayingLive(uid(ana), except = live))
        assertFalse(service.isPlayingLive(uid(caro)))

        for (i in 1..2) {
            val slow = open(ana, isByTurns = true).id!!
            invite(beto, lobby = slow)
            assertEquals(LobbyResult.OK, act(beto, LobbyAction.Join(look(1)), slow))
            assertEquals(LobbyResult.OK, act(ana, LobbyAction.Start, slow))
        }

        // En pausa no ocupa lugar.
        games.transact(live) { Decision(Unit, GameChange(it!!.copy(pause = GamePause(rest = GameBreak(closesAt = Long.MAX_VALUE))), emptyMap())) }
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Start, second))
        assertTrue(service.isPlayingLive(uid(ana), except = live))
    }

    @Test
    fun `A08 la revancha abre una sala igual e invita a los mismos`() = test(players = 3) { lobby ->
        invite(beto, lobby = lobby)
        act(beto, LobbyAction.Join(look(4)), lobby)
        act(ana, LobbyAction.AddBot("Turco"), lobby)
        act(ana, LobbyAction.Start, lobby)
        assertEquals(LobbyResult.CLOSED, service.rematch(lobby, uid(ana)).result)
        playToTheEnd(lobby)
        assertEquals(LobbyResult.CLOSED, service.rematch(lobby, uid(caro)).result)

        // También si el otro ya salió.
        act(ana, LobbyAction.Leave, lobby)
        val rematch = assertNotNull(service.rematch(lobby, uid(beto)).id)
        val invitation = assertNotNull(view(ana, rematch))
        assertEquals(lobby, invitation.rematchOf)
        assertNull(invitation.you)
        assertEquals(view(ana, rematch)!!.config, GameConfig(friendlyRobber = true))
        assertEquals(listOf(beto to 4, "Turco" to 0), invitation.seats.map { it.name to it.color })

        // Quien la pide después entra a la misma, con su color.
        assertEquals(rematch, service.rematch(lobby, uid(ana)).id)
        assertEquals(rematch, service.rematch(lobby, uid(ana)).id)
        assertEquals(listOf(beto to 4, ana to 2, "Turco" to 0), view(beto, rematch)!!.seats.map { it.name to it.color })

        assertEquals(LobbyResult.OK, act(beto, LobbyAction.Start, rematch))
        assertEquals(LobbyResult.CLOSED, service.rematch(lobby, uid(ana)).result)
        playToTheEnd(rematch)
        for (name in listOf(ana, beto)) act(name, LobbyAction.Leave, rematch)
        // La vieja no vuelve a abrir una que ya se jugó, y la nueva tiene su propia revancha.
        assertEquals(LobbyResult.CLOSED, service.rematch(lobby, uid(ana)).result)
        assertNotEquals(rematch, assertNotNull(service.rematch(rematch, uid(ana)).id))
    }

    @Test
    fun `O31 quien elimina la cuenta desaparece de todos lados y la compu sigue por ella`() = test(players = 3) { lobby ->
        suspend fun play(lobby: String) {
            invite(beto, lobby = lobby)
            act(beto, LobbyAction.Join(look(4)), lobby)
            act(ana, LobbyAction.AddBot("Turco"), lobby)
            act(ana, LobbyAction.Start, lobby)
        }
        suspend fun create(name: String, isByTurns: Boolean = false) = service.create(uid(name), NewLobby(3, GameConfig(), look(2), isByTurns))!!.id!!
        // Una terminada de la que ya salió, una por la mitad, una sala propia y una invitación.
        play(lobby)
        playToTheEnd(lobby)
        act(ana, LobbyAction.Leave, lobby)
        val open = create(ana, isByTurns = true).also { play(it) }
        val waiting = create(ana).also { invite(beto, lobby = it) }
        val other = create(beto)
        assertEquals(LobbyResult.OK, service.act(other, uid(beto), LobbyAction.Invite(ana))!!.result)
        assertEquals(1, progress.update(uid(ana)) { it }.history.games.size)

        val friends = FriendService(accounts, bonds, MemoryFriendLinkStore())
        var signedOut = 0
        val deletion = AccountDeletion(accounts, friends, service, play, ChatService(MemoryChatStore(), games), ProgressService(progress), RankingService(accounts, bonds, scores), {
            // La primera vez se corta justo al final.
            if (signedOut++ == 0) throw IOException("Se cortó")
        })
        assertFailsWith<IOException> { deletion.delete(uid(ana)) }
        deletion.delete(uid(ana))

        assertNull(accounts.owner(ana))
        assertEquals(emptyMap(), bonds.read(uid(beto)))
        assertEquals(PlayerHistory(), progress.update(uid(ana)) { it }.history)
        for (id in listOf(lobby, open, waiting, other)) {
            assertNull(view(ana, id), id)
            assertNull(gameSeen(uid(ana), id), id)
        }
        assertNull(view(beto, waiting))
        assertEquals(emptyList(), view(beto, other)!!.invited)
        assertEquals(listOf(beto), names(beto, open)!!.filter { it != "Turco" })
        for (id in listOf(lobby, open)) {
            assertEquals(setOf(Username.DELETED, beto, "Turco"), gameSeen(uid(beto), id)!!.players.map { it.id }.toSet())
        }
        // Lo que pasa después tampoco le llega.
        assertTrue(gameSeen(uid(beto), open)!!.players.single { it.id == Username.DELETED }.isReplaced)
        repeat(6) { i ->
            val command = assertNotNull(Bot.nextCommand(gameSeen(uid(beto), open)!!))
            assertIs<PlayResult.Accepted>(play.play(open, uid(beto), "d$i", command))
        }
        assertNull(gameSeen(uid(ana), open))
        // Beto puede pedir la revancha, y queda un lugar libre.
        assertEquals(listOf(beto, "Turco"), view(beto, service.rematch(lobby, uid(beto)).id!!)!!.seats.map { it.name })
    }

    @Test
    fun `A08 si la piden a la vez se encuentran en la misma sala`() = test(players = 2) { lobby ->
        invite(beto, lobby = lobby)
        act(beto, LobbyAction.Join(look(0)), lobby)
        act(ana, LobbyAction.Start, lobby)
        playToTheEnd(lobby)
        val ids = coroutineScope { listOf(ana, beto).map { async(Dispatchers.Default) { service.rematch(lobby, uid(it)).id } }.awaitAll() }
        assertEquals(1, ids.toSet().size)
        assertEquals(setOf(ana, beto), names(ana, assertNotNull(ids[0]))!!.toSet())
    }

    @Test
    fun `una partida terminada la deja de ver cada uno cuando sale`() = test(players = 2) { lobby ->
        invite(beto, lobby = lobby)
        act(beto, LobbyAction.Join(look(0)), lobby)
        act(ana, LobbyAction.Start, lobby)
        assertEquals(LobbyResult.CLOSED, act(ana, LobbyAction.Leave, lobby))
        playToTheEnd(lobby)
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Leave, lobby))
        assertNull(view(ana, lobby))
        assertNotNull(view(beto, lobby))
        assertEquals(LobbyResult.OK, act(beto, LobbyAction.Leave, lobby))
        assertNull(view(beto, lobby))
    }

    @Test
    fun `O30 con el link entra alguien que no fue invitado, mientras haya sala`() = test(players = 2) { lobby ->
        val found = assertNotNull(service.find(lobby, uid(dani)))
        assertNull(found.you)
        assertEquals(listOf(ana), found.seats.map { it.name })
        assertEquals(LobbyResult.OK, act(dani, LobbyAction.Join(look(0)), lobby))
        assertEquals(true, service.find(lobby, uid(beto))!!.isFull)
        assertEquals(LobbyResult.FULL, act(beto, LobbyAction.Join(look(0)), lobby))
        act(ana, LobbyAction.Start, lobby)
        assertNull(service.find(lobby, uid(beto)))
        assertEquals(LobbyResult.CLOSED, act(beto, LobbyAction.Join(look(0)), lobby))
        assertEquals(true, service.find(lobby, uid(dani))!!.hasStarted)
        assertNull(service.find("inventada_$tag", uid(beto)))
    }

    @Test
    fun `O30 el link vence con la sala`() = test { lobby ->
        now += Duration.ofHours(24)
        assertNull(service.find(lobby, uid(beto)))
    }

    @Test
    fun `O30 a las 24 horas se cierra`() = test { lobby ->
        invite(beto, lobby = lobby)
        now += Duration.ofHours(24).minusSeconds(1)
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.AddBot("Yorch"), lobby))
        now += Duration.ofSeconds(1)
        assertEquals(LobbyResult.CLOSED, act(beto, LobbyAction.Join(look(0)), lobby))
        assertNull(view(ana, lobby))
        assertNull(view(beto, lobby))
    }

    @Test
    fun `O30 el barrido cierra las vencidas y no toca las que empezaron`() = test(players = 2) { waiting ->
        invite(beto, lobby = waiting)
        val started = service.create(uid(ana), NewLobby(2, GameConfig(), look(2)))!!.id!!
        invite(beto, lobby = started)
        act(beto, LobbyAction.Join(look(4)), started)
        assertEquals(LobbyResult.OK, act(ana, LobbyAction.Start, started))
        now += Duration.ofHours(23)
        val recent = service.create(uid(ana), NewLobby(2, GameConfig(), look(2), isByTurns = true))!!.id!!
        service.sweep()
        assertNotNull(view(beto, waiting))

        now += Duration.ofHours(1)
        // En la base puede haber salas de otras pruebas, y se cierran de a tandas.
        while (store.overdue(now.toEpochMilli()).isNotEmpty()) service.sweep()
        assertNull(view(ana, waiting))
        assertNull(view(beto, waiting))
        assertNull(service.find(waiting, uid(ana)))
        assertNotNull(view(ana, recent))
        assertNotNull(view(ana, started))
        assertNotNull(gameSeen(uid(beto), started))
    }

    @Test
    fun `O15 una sala armada con las reglas de antes no empieza`() = test(players = 2) { lobby ->
        invite(beto, lobby = lobby)
        act(beto, LobbyAction.Join(look(4)), lobby)
        val updated = LobbyService(accounts, bonds, store, play, presence, clock, GameState.RULES_VERSION + 1)
        assertNull(updated.find(lobby, uid(caro)))
        assertEquals(LobbyResult.CLOSED, updated.act(lobby, uid(ana), LobbyAction.Start)!!.result)
        assertNull(view(ana, lobby))
        assertNull(view(beto, lobby))
        val new = updated.create(uid(ana), NewLobby(2, GameConfig(), look(2)))!!.id!!
        assertEquals(LobbyResult.OK, updated.act(new, uid(ana), LobbyAction.Invite(beto))!!.result)
    }

    @Test
    fun `si alguien elimina la cuenta justo al empezar, el otro no queda en una partida que no existe`() = test(players = 2) { lobby ->
        invite(beto, lobby = lobby)
        act(beto, LobbyAction.Join(look(4)), lobby)
        // Empezó, pero se cortó antes de crear la partida.
        store.transact(lobby) { Unit to LobbyChange(it!!.copy(hasStarted = true), emptyMap()) }
        service.forget(uid(beto))
        assertNotNull(view(ana, lobby))
        assertEquals(LobbyResult.CLOSED, act(ana, LobbyAction.Start, lobby))
        assertNull(view(ana, lobby))
    }

    @Test
    fun `si varios entran a la vez no se sientan de mas ni repiten color`() = test(players = 3) { lobby ->
        invite(beto, caro, dani, lobby = lobby)
        val results = coroutineScope {
            listOf(beto, caro, dani).map { async(Dispatchers.Default) { act(it, LobbyAction.Join(look(2)), lobby) } }.awaitAll()
        }
        assertEquals(mapOf(LobbyResult.OK to 2, LobbyResult.FULL to 1), results.groupingBy { it }.eachCount())
        assertEquals(setOf(0, 1, 2), view(ana, lobby)!!.seats.map { it.color }.toSet())
    }
}

private val lobbies = MemoryLobbyStore()
private val games = MemoryGameStore()

class MemoryLobbyServiceTest : LobbyServiceTest(
    MemoryAccountStore(), MemoryFriendStore(), lobbies, games, games, games,
    seen = { uid, id -> lobbies.seen[uid to id] },
    gameSeen = { uid, id -> games.sentTo(id, uid).lastOrNull()?.table?.view },
)

private val db: Firestore by lazy { FirestoreOptions.newBuilder().setProjectId("ovejas-y-ladrillos").build().service }

@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
class FirestoreLobbyServiceTest : LobbyServiceTest(
    FirestoreAccountStore(db), FirestoreFriendStore(db), FirestoreLobbyStore(db), FirestoreGameStore(db), FirestoreProgressStore(db), FirestoreRankingStore(db),
    seen = { uid, id -> (db.document("home/$uid").get().get().get("lobbies") as? Map<*, *>)?.get(id)?.let { Json.decodeFromString<LobbyView>(it as String) } },
    gameSeen = { uid, id -> db.document("games/$id/views/$uid").get().get().getString("data")?.let { Json.decodeFromString<OnlineTable>(it).view } },
)
