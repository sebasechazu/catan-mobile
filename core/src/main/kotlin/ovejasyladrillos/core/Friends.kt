package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** Los amigos de alguien y las solicitudes sin contestar, por nombre de usuario. */
@Serializable
public data class FriendList(
    val friends: List<String> = emptyList(),
    /** Le pidieron ser amigos. */
    val received: List<String> = emptyList(),
    /** Pidió ser amigo y esperan respuesta. */
    val sent: List<String> = emptyList(),
)

/** Qué pasó al pedirle a alguien ser amigos. */
@Serializable
public enum class FriendRequest {
    SENT,

    /** Ya lo eran, o la otra persona lo había pedido antes. */
    FRIENDS,
    NOT_FOUND,
    YOURSELF,

    /** Alguno de los dos llegó al máximo. */
    FULL,
}

/** Un link de amistad: [id] es lo que va en la dirección. */
@Serializable
public data class FriendLink(val id: String, val expiresAt: Long)

@Serializable
public data class FriendRequestResult(val result: FriendRequest)
