package ovejasyladrillos.server

import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.FirestoreOptions
import java.io.IOException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.LobbyAction
import ovejasyladrillos.core.LobbyResult
import ovejasyladrillos.core.NewLobby
import ovejasyladrillos.core.Notice
import ovejasyladrillos.core.NoticeKind
import ovejasyladrillos.core.PauseAction
import ovejasyladrillos.core.PauseResult
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayResult
import ovejasyladrillos.core.PlayerLook
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.SeededRng

private const val HOUR = 60 * 60_000L

class NoticeServiceTest {
    private val store = MemoryGameStore()
    private val devices = MemoryDeviceStore()
    private val presence = MemoryPresenceStore()
    private var now = 1_000_000L
    private val people = listOf("ana", "beto", "caro")
    private var plays = 0

    /** Lo que llegó, por celular. */
    private val sent = mutableListOf<Pair<String, Notice>>()
    private var answer: suspend (String) -> Boolean = { true }
    private val notices = NoticeService(devices, { token, notice, _ ->
        synchronized(sent) { sent += token to notice }
        answer(token)
    }, { now })
    private val service = GameService(store, SeededRng(3), clock = { now }, presence = presence, notices = notices)

    private fun take(): Map<String, Notice> = synchronized(sent) { sent.toMap().also { sent.clear() } }
    private fun kinds() = take().mapValues { it.value.kind }
    private suspend fun game(): OnlineGame = store.transact("g") { Decision(it!!) }
    private suspend fun edit(change: (OnlineGame) -> OnlineGame) = store.transact("g") { Decision(Unit, GameChange(change(it!!), emptyMap())) }
    private suspend fun uidOf(seat: Int) = game().state.players[seat].id
    private suspend fun play(seat: Int, command: GameCommand) = assertIs<PlayResult.Accepted>(service.play("g", uidOf(seat), "c${plays++}", command))

    /** Llega al primer turno en el que hay que tirar los dados, y devuelve de quién es. */
    private suspend fun start(isByTurns: Boolean): Int {
        people.forEach { notices.register(it, "cel-$it", true) }
        presence.update("g", people.associateWith { "nombre-$it" }, emptyMap())
        service.create("g", GameConfig(), named(people), emptyList(), isByTurns)
        while (game().state.phase != Phase.Turn) {
            val (uid, command) = people.firstNotNullOf { uid -> Bot.nextCommand(store.sentTo("g", uid).last().table.view)?.let { uid to it } }
            assertIs<PlayResult.Accepted>(service.play("g", uid, "c${plays++}", command))
        }
        return game().state.activePlayer
    }

    private suspend fun give(cards: Map<Int, ResourceCounts>, hasRolled: Boolean) = edit { g ->
        val players = g.state.players.mapIndexed { i, p -> p.copy(hand = cards[i] ?: ResourceCounts.NONE) }
        g.copy(state = g.state.copy(phase = Phase.Turn, hasRolled = hasRolled, players = players))
    }

    @Test
    fun `O16 por turnos avisa a quien le toca aunque este conectado, y no a quien jugo`() = runBlocking {
        val active = start(isByTurns = true)
        assertTrue(kinds().values.all { it == NoticeKind.TURN })
        give(emptyMap(), hasRolled = true)
        play(active, GameCommand.EndTurn(active))
        val next = game().state.activePlayer
        val (device, notice) = take().entries.single()
        assertEquals("cel-${uidOf(next)}", device)
        assertEquals(NoticeKind.TURN, notice.kind)
        assertEquals("g", notice.id)
        assertEquals((people - uidOf(next)).map { "nombre-$it" }.toSet(), notice.others.toSet())
        assertEquals(now + 24 * HOUR, notice.endsAt)

        // Si se le vence, le toca al que sigue. Al que lo perdió no.
        now += 24 * HOUR
        service.expire("g")
        assertEquals(mapOf("cel-${uidOf(game().state.activePlayer)}" to NoticeKind.TURN), kinds())
    }

    @Test
    fun `O16 avisa una sola vez que hay que descartar, y despues que sigue el turno`() = runBlocking {
        val active = start(isByTurns = true)
        val others = game().state.players.indices - active
        while (game().state.phase !is Phase.Discard) {
            edit { it.copy(state = it.state.copy(activePlayer = active)) }
            give(others.associateWith { ResourceCounts(4, 4, 0, 0, 0) }, hasRolled = false)
            take()
            play(active, GameCommand.RollDice(active))
        }
        val first = take()
        assertEquals(others.map { "cel-${uidOf(it)}" }.toSet(), first.keys)
        assertTrue(first.values.all { it.kind == NoticeKind.DISCARD && it.endsAt == now + 12 * HOUR })
        play(others[0], GameCommand.Discard(others[0], ResourceCounts(4, 0, 0, 0, 0)))
        assertEquals(emptyMap(), kinds())
        play(others[1], GameCommand.Discard(others[1], ResourceCounts(4, 0, 0, 0, 0)))
        assertEquals(mapOf("cel-${uidOf(active)}" to NoticeKind.TURN), kinds())
    }

    @Test
    fun `O16 las ofertas y contraofertas avisan solo por turnos, sin decir que se ofrece`() = runBlocking {
        val active = start(isByTurns = true)
        val others = game().state.players.indices - active
        give((others + active).associateWith { ResourceCounts(2, 2, 2, 2, 2) }, hasRolled = true)
        take()
        val one = ResourceCounts(1, 0, 0, 0, 0)
        val two = ResourceCounts(0, 1, 0, 0, 0)
        play(active, GameCommand.OfferTrade(active, one, two, others.toSet()))
        val offered = take()
        assertEquals(others.map { "cel-${uidOf(it)}" }.toSet(), offered.keys)
        val fields = Json.encodeToJsonElement(Notice.serializer(), offered.values.first()).jsonObject
        assertEquals(setOf("kind", "id", "who", "others", "isByTurns", "endsAt"), fields.keys)
        assertEquals("nombre-${uidOf(active)}", offered.values.first().who)

        val offer = assertNotNull(game().state.tradeOffer).id
        play(others[0], GameCommand.CounterTrade(others[0], offer, others[0], one, ResourceCounts(0, 0, 1, 0, 0)))
        val counter = take().entries.single()
        assertEquals("cel-${uidOf(active)}", counter.key)
        assertEquals(NoticeKind.OFFER, counter.value.kind)
        assertEquals("nombre-${uidOf(others[0])}", counter.value.who)
        play(others[1], GameCommand.RejectTrade(others[1], offer, others[1]))
        assertEquals(emptyMap(), kinds())
    }

    @Test
    fun `O16 en vivo avisa solo a quien no esta conectado, y las ofertas no`() = runBlocking {
        val active = start(isByTurns = false)
        assertEquals(emptyMap(), kinds())
        val next = (active + 1) % 3
        presence.away += "nombre-${uidOf(next)}"
        give((0..2).associateWith { ResourceCounts(2, 2, 2, 2, 2) }, hasRolled = true)
        play(active, GameCommand.OfferTrade(active, ResourceCounts(1, 0, 0, 0, 0), ResourceCounts(0, 1, 0, 0, 0), (0..2).toSet() - active))
        assertEquals(emptyMap(), kinds())
        play(active, GameCommand.WithdrawTrade(active, game().state.tradeOffer!!.id))
        play(active, GameCommand.EndTurn(active))
        assertEquals(next, game().state.activePlayer)
        assertEquals(mapOf("cel-${uidOf(next)}" to NoticeKind.TURN), kinds())
    }

    @Test
    fun `O16 avisa que alguien quiere seguir una partida en pausa, y al repetirlo no`() = runBlocking {
        start(isByTurns = false)
        assertEquals(PauseResult.OK, service.pause("g", "ana", PauseAction.ASK))
        listOf("beto", "caro").forEach { service.pause("g", it, PauseAction.ACCEPT) }
        assertNotNull(game().pause.rest)
        take()
        presence.away += people.map { "nombre-$it" }
        now += HOUR
        service.pause("g", "beto", PauseAction.RESUME)
        val asked = take()
        assertEquals(setOf("cel-ana", "cel-caro"), asked.keys)
        assertTrue(asked.values.all { it.kind == NoticeKind.RESUME && it.who == "nombre-beto" })
        now += 60_000
        service.pause("g", "beto", PauseAction.RESUME)
        assertEquals(emptyMap(), kinds())
    }

    @Test
    fun `O16 avisa al invitado, y no de nuevo cuando la sala cambia`() = runBlocking {
        val accounts = MemoryAccountStore()
        val bonds = MemoryFriendStore()
        for (name in people) accounts.rename(name, "nombre_$name")
        val friends = FriendService(accounts, bonds, MemoryFriendLinkStore())
        friends.request("ana", "nombre_beto")
        friends.accept("beto", "nombre_ana")
        notices.register("beto", "cel-beto", true)
        val lobbies = LobbyService(accounts, bonds, MemoryLobbyStore(), service, presence, notices = notices)
        now = System.currentTimeMillis()
        val lobby = lobbies.create("ana", NewLobby(3, GameConfig(), PlayerLook(0, "SHEEP"), isByTurns = true))!!.id!!
        assertEquals(emptyMap(), kinds())
        assertEquals(LobbyResult.OK, lobbies.act(lobby, "ana", LobbyAction.Invite("nombre_beto"))!!.result)
        val invitation = take().getValue("cel-beto")
        assertEquals(NoticeKind.INVITE, invitation.kind)
        assertEquals("nombre_ana", invitation.who)
        assertEquals(lobby, invitation.id)
        assertTrue(invitation.isByTurns)
        lobbies.act(lobby, "ana", LobbyAction.AddBot("Turco"))
        assertEquals(emptyMap(), kinds())
    }

    @Test
    fun `si los avisos fallan o tardan, la jugada sale igual`() = runBlocking {
        val active = start(isByTurns = true)
        give(emptyMap(), hasRolled = true)
        answer = { throw IOException("Se cortó") }
        play(active, GameCommand.EndTurn(active))
        val next = game().state.activePlayer
        give(emptyMap(), hasRolled = true)
        answer = { awaitCancellation() }
        play(next, GameCommand.EndTurn(next))
        assertFalse(next == game().state.activePlayer)
    }

    @Test
    fun `se olvida el celular sin la app, y uno es de una sola persona`() = runBlocking {
        notices.register("ana", "viejo", true)
        notices.register("ana", "nuevo", true)
        answer = { it != "viejo" }
        notices.send(mapOf("ana" to Notice(NoticeKind.TURN, "g")))
        assertEquals(listOf("nuevo"), devices.of("ana"))

        notices.register("beto", "nuevo", true)
        // Llega tarde el aviso de que Ana salió.
        notices.register("ana", "nuevo", false)
        assertEquals(emptyList(), devices.of("ana"))
        assertEquals(listOf("nuevo"), devices.of("beto"))
        take()
        // Ya no sirve.
        notices.send(mapOf("beto" to Notice(NoticeKind.TURN, "g", endsAt = now)))
        assertEquals(emptyMap(), take())
    }

    @Test
    fun `el mensaje lleva el aviso entero, con prioridad y hasta cuando vale`() {
        val notice = Notice(NoticeKind.OFFER, "g", "Beto", listOf("Beto"), true, 5)
        val message = Json.parseToJsonElement(messageFor("cel", notice, 90)).jsonObject.getValue("message").jsonObject
        assertEquals("cel", message.getValue("token").jsonPrimitive.content)
        assertEquals(notice, Json.decodeFromString(message.getValue("data").jsonObject.getValue(Notice.KEY).jsonPrimitive.content))
        val android = message.getValue("android").jsonObject
        assertEquals("HIGH", android.getValue("priority").jsonPrimitive.content)
        assertEquals("90s", android.getValue("ttl").jsonPrimitive.content)
    }
}

@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
class FirestoreDeviceStoreTest {
    private val db: Firestore = FirestoreOptions.newBuilder().setProjectId("ovejas-y-ladrillos").build().service
    private val store = FirestoreDeviceStore(db)
    private val tag = UUID.randomUUID().toString().take(8)

    @Test
    fun `cada celular es de la ultima persona que entro`() = runBlocking {
        val (ana, beto) = "ana-$tag" to "beto-$tag"
        store.add(ana, "a:$tag/1")
        store.add(ana, "a:$tag/2")
        store.add(ana, "a:$tag/2")
        assertEquals(setOf("a:$tag/1", "a:$tag/2"), store.of(ana).toSet())
        store.add(beto, "a:$tag/1")
        store.remove(ana, "a:$tag/1")
        assertEquals(listOf("a:$tag/1"), store.of(beto))
        assertEquals(listOf("a:$tag/2"), store.of(ana))
        store.forget(ana)
        store.forget(ana)
        assertEquals(emptyList(), store.of(ana))
        store.remove(beto, "a:$tag/1")
        assertEquals(emptyList(), store.of(beto))
    }
}
