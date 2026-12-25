package ovejasyladrillos.server

import java.time.Clock
import java.time.Duration
import kotlinx.serialization.Serializable
import ovejasyladrillos.core.FriendLink
import ovejasyladrillos.core.FriendList
import ovejasyladrillos.core.FriendRequest

/** Cómo está alguien con otra persona. */
@Serializable
enum class Bond { FRIEND, SENT, RECEIVED }

/** Los lazos de una persona, por el uid de la otra. */
typealias Bonds = Map<String, Bond>

/** [mine] y [theirs] se guardan juntos. Null si no cambió nada. */
data class BondChange(val mine: Bonds, val theirs: Bonds)

interface FriendStore {
    suspend fun read(uid: String): Bonds

    /** Lee los lazos de los dos, llama a [decide] y guarda todo junto, o nada. Puede llamarla más de una vez. */
    suspend fun <T> transact(uid: String, other: String, decide: (mine: Bonds, theirs: Bonds) -> Pair<T, BondChange?>): T

    suspend fun delete(uid: String)
}

/** Amistades y solicitudes. Al otro se lo nombra por su usuario: su uid no sale del servidor. */
class FriendService(
    private val accounts: AccountStore,
    private val store: FriendStore,
    private val links: FriendLinkStore,
    private val clock: Clock = Clock.systemUTC(),
) {
    suspend fun list(uid: String): FriendList {
        val bonds = store.read(uid)
        val names = accounts.names(bonds.keys)
        fun with(bond: Bond) = bonds.filterValues { it == bond }.keys.mapNotNull(names::get).sortedBy(String::lowercase)
        return FriendList(with(Bond.FRIEND), with(Bond.RECEIVED), with(Bond.SENT))
    }

    suspend fun request(uid: String, username: String): FriendRequest {
        val other = accounts.owner(username) ?: return FriendRequest.NOT_FOUND
        if (other == uid) return FriendRequest.YOURSELF
        return store.transact(uid, other) { mine, theirs ->
            when {
                mine[other] == Bond.FRIEND -> FriendRequest.FRIENDS to null
                mine[other] == Bond.SENT -> FriendRequest.SENT to null
                // Los dos lo pidieron: ya está.
                mine[other] == Bond.RECEIVED -> FriendRequest.FRIENDS to friends(uid, other, mine, theirs)
                mine.size >= MAX_BONDS || theirs.size >= MAX_BONDS -> FriendRequest.FULL to null
                else -> FriendRequest.SENT to BondChange(mine + (other to Bond.SENT), theirs + (uid to Bond.RECEIVED))
            }
        }
    }

    /** Devuelve false si esa persona no lo había pedido. */
    suspend fun accept(uid: String, username: String): Boolean {
        val other = accounts.owner(username) ?: return false
        return store.transact(uid, other) { mine, theirs ->
            when (mine[other]) {
                Bond.RECEIVED -> true to friends(uid, other, mine, theirs)
                Bond.FRIEND -> true to null
                else -> false to null
            }
        }
    }

    /** Elimina a un amigo, rechaza su solicitud o retira la propia. Desaparece para los dos, sin aviso. */
    suspend fun remove(uid: String, username: String) {
        unlink(uid, accounts.owner(username) ?: return)
    }

    private suspend fun unlink(uid: String, other: String) {
        store.transact(uid, other) { mine, theirs ->
            Unit to if (other in mine || uid in theirs) BondChange(mine - other, theirs - uid) else null
        }
    }

    /** Borra los lazos de [uid], de los dos lados, y sus links. */
    suspend fun forget(uid: String) {
        links.delete(links.of(uid).map { it.id })
        for (other in store.read(uid).keys) unlink(uid, other)
        store.delete(uid)
    }

    /** Un link que dura 7 días. Si ya hay uno casi nuevo sirve ese, así tocar muchas veces no los junta. */
    suspend fun link(uid: String): FriendLink {
        val now = clock.millis()
        val (old, valid) = links.of(uid).partition { it.expiresAt <= now }
        links.delete(old.map { it.id })
        val link = valid.maxByOrNull { it.expiresAt }?.takeIf { it.expiresAt - now > (LINK_LIFE - REUSE).toMillis() }
            ?: SavedFriendLink(secretId(), uid, now + LINK_LIFE.toMillis()).also { links.save(it) }
        return FriendLink(link.id, link.expiresAt)
    }

    /** De quién es el link. Null si venció o no existe. */
    suspend fun linkOwner(id: String): String? = owner(id)?.let { accounts.names(setOf(it))[it] }

    /** Abrir el link y confirmar alcanza: quien lo mandó ya dijo que sí. */
    suspend fun useLink(uid: String, id: String): FriendRequest {
        val other = owner(id) ?: return FriendRequest.NOT_FOUND
        if (other == uid) return FriendRequest.YOURSELF
        return store.transact(uid, other) { mine, theirs ->
            when {
                mine[other] == Bond.FRIEND -> FriendRequest.FRIENDS to null
                other !in mine && (mine.size >= MAX_BONDS || theirs.size >= MAX_BONDS) -> FriendRequest.FULL to null
                else -> FriendRequest.FRIENDS to friends(uid, other, mine, theirs)
            }
        }
    }

    private suspend fun owner(id: String): String? = links.find(id)?.takeIf { it.expiresAt > clock.millis() }?.uid

    private fun friends(uid: String, other: String, mine: Bonds, theirs: Bonds) =
        BondChange(mine + (other to Bond.FRIEND), theirs + (uid to Bond.FRIEND))

    companion object {
        /** Entre amigos y solicitudes. Pone un techo a lo que se lee cada vez que se abre la lista. */
        const val MAX_BONDS = 100
        val LINK_LIFE: Duration = Duration.ofDays(7)
        private val REUSE: Duration = Duration.ofDays(1)
    }
}
