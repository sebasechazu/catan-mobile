package ovejasyladrillos.app.partida

import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.TradeTerms
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhrasesTest {
    private val names = listOf("Turco", "Vos", "Yorch", "Gushtavo")
    private val points = listOf(5, 10, 8, 3)

    private fun banter(seed: Int = 1) = Banter(names, human = 1, Random(seed))
    private fun Banter.after(event: GameEvent, active: Int = 0) = after(listOf(event), active, points)

    @Test
    fun `cada rival tiene frases para cada momento`() {
        assertEquals(Bot.NAMES.toSet(), PHRASES.keys)
        for ((name, phrases) in PHRASES) for (moment in Moment.entries) {
            assertTrue(!phrases[moment].isNullOrEmpty(), "$name no tiene nada para $moment")
        }
    }

    @Test
    fun `quien roba habla siempre y no repite la frase`() {
        val banter = banter()
        var before: String? = null
        repeat(50) {
            val said = assertNotNull(banter.after(GameEvent.CardStolen(3, 1, Resource.ORE), active = 3))
            assertEquals(3, said.player)
            assertTrue(said.text in PHRASES.getValue("Gushtavo").getValue(Moment.STEAL))
            assertTrue(said.text != before)
            before = said.text
        }
    }

    @Test
    fun `al empezar el turno habla a veces`() {
        val banter = banter()
        val said = (1..100).count { banter.after(GameEvent.TurnStarted(2, it)) != null }
        assertTrue(said in 25..75, "Habló $said veces")
    }

    @Test
    fun `la persona no dice nada, y si gana habla el rival mas cercano`() {
        val banter = banter()
        repeat(20) { assertNull(banter.after(GameEvent.TurnStarted(1, it), active = 1)) }
        assertNull(banter.after(GameEvent.CardStolen(1, 0, Resource.ORE), active = 1))
        val said = assertNotNull(banter.after(GameEvent.GameWon(1), active = 1))
        assertEquals(2, said.player)
        assertTrue(said.text in PHRASES.getValue("Yorch").getValue(Moment.LOSE))
    }

    @Test
    fun `si un momento tiene una sola frase igual habla dos veces seguidas`() {
        val banter = banter()
        val deal = GameEvent.TradeCompleted(1, active = 2, rival = 1, TradeTerms(ResourceCounts.of(Resource.WOOL), ResourceCounts.of(Resource.ORE)))
        val first = assertNotNull(banter.after(deal, active = 2))
        val second = assertNotNull(banter.after(deal, active = 2))
        assertEquals(2, second.player)
        assertEquals(first.text, second.text)
    }
}
