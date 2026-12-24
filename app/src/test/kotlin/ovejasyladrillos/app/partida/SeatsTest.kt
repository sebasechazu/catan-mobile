package ovejasyladrillos.app.partida

import ovejasyladrillos.app.R
import ovejasyladrillos.core.Bot
import kotlin.test.Test
import kotlin.test.assertEquals

class SeatsTest {
    @Test
    fun `con 4 jugadores la persona va abajo a la izquierda y los rivales en las otras esquinas`() {
        assertEquals(
            mapOf(0 to Corner.BOTTOM_START, 1 to Corner.TOP_START, 2 to Corner.TOP_END, 3 to Corner.BOTTOM_END),
            corners(players = 4, me = 0),
        )
    }

    @Test
    fun `con 3 jugadores queda libre abajo a la derecha`() {
        assertEquals(
            mapOf(0 to Corner.BOTTOM_START, 1 to Corner.TOP_START, 2 to Corner.TOP_END),
            corners(players = 3, me = 0),
        )
    }

    @Test
    fun `de a dos el rival va arriba a la izquierda`() {
        assertEquals(mapOf(0 to Corner.BOTTOM_START, 1 to Corner.TOP_START), corners(players = 2, me = 0))
    }

    @Test
    fun `la persona va abajo a la izquierda aunque no sea la primera de la lista`() {
        assertEquals(
            mapOf(2 to Corner.BOTTOM_START, 3 to Corner.TOP_START, 0 to Corner.TOP_END, 1 to Corner.BOTTOM_END),
            corners(players = 4, me = 2),
        )
    }

    @Test
    fun `cada rival de la compu tiene su propia cara`() {
        val avatars = (Bot.NAMES + Match.HUMAN).map(::avatarOf) + R.drawable.avatar_compu
        assertEquals(avatars.size, avatars.toSet().size)
    }
}
