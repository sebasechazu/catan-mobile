package ovejasyladrillos.app.tutorial

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import ovejasyladrillos.app.partida.commandAt
import ovejasyladrillos.app.partida.spots
import ovejasyladrillos.app.partida.victimsAt
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts

class LessonTest {
    /** Lo que hace la persona siguiendo el paso, como lo arma la pantalla. */
    private fun Lesson.askedCommand(): GameCommand {
        val step = step as LessonStep.Do
        val view = match.view
        step.target?.let { target ->
            assertTrue(target in view.spots(building = step.button == LessonButton.BUILD), "No se puede tocar en “${step.title}”")
            return view.commandAt(target, view.victimsAt(target).singleOrNull())
        }
        return when (step.button) {
            LessonButton.ROLL -> GameCommand.RollDice(view.player)
            LessonButton.END -> GameCommand.EndTurn(view.player)
            LessonButton.TRADE -> GameCommand.OfferTrade(
                view.player, ResourceCounts.of(Resource.ORE), ResourceCounts.of(Resource.BRICK), view.players.indices.toSet() - view.player,
            )
            LessonButton.BUILD, null -> error("Falta el lugar en “${step.title}”")
        }
    }

    private fun Lesson.play(command: GameCommand) {
        assertNull(match.play(command), "$command")
        played(command)
    }

    /** Sigue los pasos hasta el que se llama [title], o hasta el final. */
    private fun Lesson.follow(title: String? = null) {
        repeat(100) {
            val step = step ?: return
            if (step.title == title) return
            val rival = match.nextCommand()
            when {
                step is LessonStep.Read -> next()
                rival != null -> play(rival)
                else -> askedCommand().let { assertTrue(allows(it), "$it"); play(it) }
            }
        }
        error("El tutorial se traba en “${step?.title}”")
    }

    @Test
    fun `se termina siguiendo los pasos`() {
        val lesson = Lesson()
        lesson.follow()
        assertNull(lesson.step)
        assertEquals(3, lesson.match.view.visiblePoints(lesson.match.human))
    }

    @Test
    fun `lo que dicen los textos es lo que pasa`() {
        val lesson = Lesson()
        val hand = { lesson.match.view.hand }
        lesson.follow("Tus primeras cartas")
        assertEquals(ResourceCounts(brick = 1, wood = 1, ore = 1), hand())
        lesson.follow("Construí un camino")
        assertEquals(11, lesson.match.rolls.single().sum)
        assertEquals(1, hand()[Resource.WOOL])
        lesson.follow("Otra vez tu turno")
        assertEquals(ResourceCounts(wood = 1, grain = 1, wool = 1, ore = 1), hand())
        lesson.follow("Comerciá")
        assertEquals(TURCO, assertNotNull(lesson.match.theft).victim)
        assertEquals(ResourceCounts(wood = 2, grain = 1, wool = 1, ore = 1), hand())
        lesson.follow("Construí un poblado")
        assertEquals(ResourceCounts(wood = 2, brick = 1, grain = 1, wool = 1), hand())
    }

    @Test
    fun `solo deja hacer lo que pide el paso`() {
        val lesson = Lesson()
        assertTrue(lesson.isReading)
        assertFalse(lesson.allows(GameCommand.RollDice(0)))
        lesson.follow("Construí un camino")
        assertFalse(lesson.allows(GameCommand.EndTurn(0)))
        assertFalse(lesson.allows(GameCommand.BuyDevCard(0)))
        lesson.follow("Comerciá")
        val ore = ResourceCounts.of(Resource.ORE)
        val brick = ResourceCounts.of(Resource.BRICK)
        assertFalse(lesson.allows(GameCommand.OfferTrade(0, ore, brick, setOf(TURCO))))
        assertFalse(lesson.allows(GameCommand.OfferTrade(0, ResourceCounts.of(Resource.WOOD), brick, setOf(YORCH))))
        assertTrue(lesson.allows(GameCommand.OfferTrade(0, ore, brick, setOf(YORCH))))
    }

    @Test
    fun `cada paso que señala algo habla de la flecha`() {
        for (step in Lesson().steps) {
            val isPointed = (step as? LessonStep.Do)?.target != null || (step as? LessonStep.Read)?.showsCards == true
            assertEquals(isPointed, "flecha" in step.text, step.title)
        }
    }

    @Test
    fun `el cambio que se arma siguiendo las flechas es el que pide el paso`() {
        val lesson = Lesson()
        lesson.follow("Comerciá")
        val offer = assertNotNull((lesson.step as LessonStep.Do).offer)
        assertTrue(lesson.allows(GameCommand.OfferTrade(0, ResourceCounts.of(offer.give), ResourceCounts.of(offer.get), setOf(TURCO, YORCH))))
    }

    @Test
    fun `los textos entran en el panel`() {
        for (step in Lesson().steps) assertTrue(step.text.length <= 190, "“${step.title}” tiene ${step.text.length} letras")
    }
}
