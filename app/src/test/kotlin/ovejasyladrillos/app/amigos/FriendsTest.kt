package ovejasyladrillos.app.amigos

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import ovejasyladrillos.core.FriendLink
import ovejasyladrillos.core.FriendList
import ovejasyladrillos.core.FriendRequest
import ovejasyladrillos.core.Ranking
import ovejasyladrillos.core.RankingEntry
import ovejasyladrillos.core.Score

class FriendsTest {
    private val server = object : FriendsApi {
        var list = FriendList(received = listOf("beto"))
        var answer = FriendRequest.SENT
        var isDown = false
        override fun friends(token: String) = if (isDown) throw IOException() else list
        override fun ranking(token: String) = if (isDown) throw IOException() else Ranking(list.friends.map { RankingEntry(it, 1, Score(3, 1, 1)) })
        override fun ask(token: String, name: String): FriendRequest {
            if (isDown) throw IOException()
            if (answer == FriendRequest.SENT) list = list.copy(sent = list.sent + name)
            return answer
        }
        override fun accept(token: String, name: String) {
            list = list.copy(friends = list.friends + name, received = list.received - name)
        }
        override fun createLink(token: String) = FriendLink("abc", 0)
        override fun linkOwner(token: String, link: String) = "dani".takeIf { link == "abc" }
        override fun useLink(token: String, link: String): FriendRequest {
            if (link != "abc") return FriendRequest.NOT_FOUND
            list = list.copy(friends = list.friends + "dani")
            return FriendRequest.FRIENDS
        }
        override fun remove(token: String, name: String) {
            list = FriendList(list.friends - name, list.received - name, list.sent - name)
        }
    }
    private val friends = Friends(server) { "token" }

    @Test
    fun `cada cambio se ve enseguida en la lista`() = runBlocking {
        assertNull(friends.list)
        friends.load()
        friends.accept("beto")
        assertTrue(friends.ask("caro"))
        assertEquals(FriendList(friends = listOf("beto"), sent = listOf("caro")), friends.list)
        friends.remove("beto")
        assertEquals(FriendList(sent = listOf("caro")), friends.list)
    }

    @Test
    fun `sin internet queda el ranking que ya estaba, y si no habia lo dice`() = runBlocking {
        server.isDown = true
        friends.loadRanking()
        assertNull(friends.ranking)
        assertNotNull(friends.rankingProblem)
        server.isDown = false
        server.list = FriendList(friends = listOf("beto"))
        friends.loadRanking()
        server.isDown = true
        friends.loadRanking()
        assertEquals(listOf("beto"), friends.ranking?.entries?.map { it.name })
        assertNull(friends.rankingProblem)
    }

    @Test
    fun `con un link quedan amigos, y vencido no`() = runBlocking {
        val link = assertNotNull(friends.createLink())
        assertEquals("dani", friends.owner(link))
        assertTrue(friends.befriend(link, "dani"))
        assertEquals(listOf("dani"), friends.list?.friends)
        assertNull(friends.owner("viejo"))
        assertFalse(friends.befriend("viejo", "dani"))
    }

    @Test
    fun `A07 si no existe se avisa y no se agrega`() = runBlocking {
        server.answer = FriendRequest.NOT_FOUND
        assertFalse(friends.ask("nadie"))
        assertEquals("No hay nadie con ese nombre.", friends.message)
        assertEquals(emptyList(), friends.list?.sent)
    }

    @Test
    fun `sin conexion queda la lista que habia y se avisa`() = runBlocking {
        friends.load()
        server.isDown = true
        assertFalse(friends.ask("caro"))
        assertEquals(server.list, friends.list)
        assertNotNull(friends.message)
        assertFalse(friends.isBusy)
    }
}
