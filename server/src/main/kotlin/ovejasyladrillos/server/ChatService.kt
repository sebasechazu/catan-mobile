package ovejasyladrillos.server

import ovejasyladrillos.core.Chat
import ovejasyladrillos.core.ChatLog
import ovejasyladrillos.core.ChatMessage

/** Lo que se hablan los que juegan cada partida. */
interface ChatStore {
    /**
     * Lee los mensajes, llama a [decide] y guarda lo que devuelva, junto con una copia para cada uid de [readers]. Si otro
     * los cambió en el medio, vuelve a llamar. Con nada no guarda.
     */
    suspend fun change(gameId: String, readers: List<String>, decide: (ChatLog) -> ChatLog?)
}

enum class ChatResult { SENT, NOT_PLAYING, TOO_MANY }

/** El chat de las partidas online. De la partida solo lee quién la juega. */
class ChatService(
    private val chats: ChatStore,
    private val games: GameStore,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /**
     * [uid] dice [text], que ya tiene que estar controlado con [Chat.clean]. También puede quien quedó mirando. Un [id]
     * repetido no se anota de nuevo.
     */
    suspend fun send(gameId: String, uid: String, id: String, text: String): ChatResult {
        val game = find(gameId)?.takeIf { uid in it.chatters } ?: return ChatResult.NOT_PLAYING
        val seat = game.state.players.indexOfFirst { it.id == uid }
        var result = ChatResult.SENT
        chats.change(gameId, game.chatters) { log ->
            val now = clock()
            val mine = log.messages.filter { it.seat == seat }
            result = if (mine.none { it.id == id } && mine.count { it.at > now - Chat.WINDOW } >= Chat.MAX_IN_WINDOW) ChatResult.TOO_MANY else ChatResult.SENT
            if (result == ChatResult.TOO_MANY || mine.any { it.id == id }) null
            else ChatLog((log.messages + ChatMessage(id, seat, text, now)).takeLast(Chat.MAX_KEPT))
        }
        return result
    }

    /** [uid] eliminó su cuenta: se borra todo lo que dijo. */
    suspend fun forget(uid: String) {
        for (gameId in games.playedBy(uid)) {
            val game = find(gameId) ?: continue
            val seat = game.state.players.indexOfFirst { it.id == uid }
            chats.change(gameId, game.chatters - uid) { log ->
                ChatLog(log.messages.filter { it.seat != seat }).takeIf { it != log }
            }
        }
    }

    private suspend fun find(gameId: String): OnlineGame? = games.transact(gameId) { Decision(it) }

    /** Las personas que siguen teniendo cuenta, jueguen o miren. */
    private val OnlineGame.chatters: List<String>
        get() = people - deleted
}
