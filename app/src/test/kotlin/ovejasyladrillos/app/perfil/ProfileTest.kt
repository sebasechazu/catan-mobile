package ovejasyladrillos.app.perfil

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import ovejasyladrillos.app.fakePreferences
import ovejasyladrillos.app.partida.Match
import ovejasyladrillos.app.partida.avatarOf
import ovejasyladrillos.app.tablero.PLAYER_COLORS
import ovejasyladrillos.app.tablero.PlayerPalette
import ovejasyladrillos.app.tablero.humanSeat
import ovejasyladrillos.app.tablero.playerPalette

class ProfileTest {
    private val saved = mutableMapOf<String, Any?>()

    @AfterTest
    fun restore() {
        Profile(fakePreferences(mutableMapOf()))
        playerPalette = PlayerPalette.STANDARD
        humanSeat = 0
    }

    @Test
    fun `arranca con la oveja y el primer color`() {
        val profile = Profile(fakePreferences(saved))
        assertEquals(Avatar.SHEEP, profile.avatar)
        assertEquals(0, profile.color)
    }

    @Test
    fun `lo elegido sigue la proxima vez y se ve en la partida`() {
        Profile(fakePreferences(saved)).apply {
            avatar = Avatar.BRAID
            color = 4
        }
        Profile(fakePreferences(mutableMapOf()))
        val profile = Profile(fakePreferences(saved))
        assertEquals(Avatar.BRAID, profile.avatar)
        assertEquals(4, profile.color)
        assertEquals(Avatar.BRAID.image, avatarOf(Match.HUMAN))
        humanSeat = 2
        assertEquals(PlayerPalette.STANDARD.choices[4].color, PLAYER_COLORS[2])
        playerPalette = PlayerPalette.COLORBLIND
        assertEquals(PlayerPalette.COLORBLIND.choices[4].color, PLAYER_COLORS[2])
    }

    @Test
    fun `algo guardado que no se entiende no rompe nada`() {
        saved += mapOf("avatar" to "OTRO", "color" to 99)
        val profile = Profile(fakePreferences(saved))
        assertEquals(Avatar.SHEEP, profile.avatar)
        assertEquals(0, profile.color)
    }
}
