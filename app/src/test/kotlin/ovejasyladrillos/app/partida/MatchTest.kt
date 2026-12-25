package ovejasyladrillos.app.partida

import ovejasyladrillos.app.tablero.BoardTarget
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.DiceRoll
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.SavedGame
import ovejasyladrillos.core.TradeTerms
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchTest {
    private val rivals = listOf("Turco", "Yorch", "Gushtavo")

    /** Juega con la compu también en el lugar de la persona, y revisa que la pantalla ofrezca cada lugar que usa. */
    private fun LocalMatch.playOut(onStep: (LocalMatch) -> Unit = {}) {
        repeat(20_000) {
            if (view.winner != null) return
            val command = nextCommand() ?: assertNotNull(Bot.nextCommand(view), "Nadie juega en ${view.phase}")
            if (command.player == human) command.target()?.let { (target, piece) ->
                assertTrue(target in view.spots(building = true), "La pantalla no ofrece $command")
                assertEquals(piece, view.pieceAt(target))
                val victim = (command as? GameCommand.MoveRobber)?.victim
                val neutral = command.neutral()
                assertEquals(command, view.commandAt(target, victim, neutral))
                if (neutral != null) assertTrue(neutral in view.neutralsAt(target)) else assertTrue(view.neutralsAt(target).isEmpty())
                if (victim != null) assertTrue(victim in view.victimsAt(target))
            }
            assertNull(play(command), "$command")
            onStep(this)
        }
        error("La partida no termina")
    }

    private fun GameCommand.target(): Pair<BoardTarget, Piece?>? = when (this) {
        is GameCommand.BuildSettlement -> BoardTarget.OnVertex(vertex) to Piece.SETTLEMENT
        is GameCommand.BuildCity -> BoardTarget.OnVertex(vertex) to Piece.CITY
        is GameCommand.BuildRoad -> BoardTarget.OnEdge(edge) to Piece.ROAD
        is GameCommand.MoveRobber -> BoardTarget.OnHex(hex) to null
        is GameCommand.PlaceNeutralSettlement -> BoardTarget.OnVertex(vertex) to Piece.SETTLEMENT
        is GameCommand.PlaceNeutralRoad -> BoardTarget.OnEdge(edge) to Piece.ROAD
        else -> null
    }

    private fun GameCommand.neutral(): Int? = when (this) {
        is GameCommand.PlaceNeutralSettlement -> neutral
        is GameCommand.PlaceNeutralRoad -> neutral
        else -> null
    }

    @Test
    fun `una partida se juega entera y la pantalla ofrece cada lugar valido`() {
        for (seed in 0L until 20L) {
            val names = rivals.take(3 - (seed % 3).toInt())
            val config = GameConfig(friendlyRobber = seed / 2 % 2 == 1L, delayedRobber = seed / 4 % 2 == 1L)
            val match = LocalMatch.start(config, names, seed)
            assertEquals(names.toSet(), match.rivals.toSet())
            assertNull(match.finalPoints)
            match.playOut()
            assertTrue(assertNotNull(match.finalPoints)[assertNotNull(match.view.winner)] >= 10)
        }
    }

    @Test
    fun `en Duelo en la isla se guardan las dos tiradas del turno y lo que saco la persona`() {
        var twoRolls = 0
        var forced = 0
        for (seed in 0L until 20L) LocalMatch.start(GameConfig(), rivals.take(1), seed).playOut { match ->
            val view = match.view
            if (view.hasRolled) {
                assertEquals(2, match.rolls.size)
                assertTrue(match.rolls[0].sum != match.rolls[1].sum)
                twoRolls++
            } else {
                assertEquals(listOfNotNull(view.firstRoll), match.rolls.map { it.sum })
            }
            if (view.phase == Phase.ForcedTrade && view.activePlayer == match.human) {
                assertTrue(view.hand.covers(assertNotNull(match.forcedCards)))
                forced++
            }
            view.spots(building = false).takeIf { view.phase is Phase.PlaceNeutral && view.activePlayer == match.human }?.let { spots ->
                assertTrue(spots.isNotEmpty() && spots.all { view.neutralsAt(it).isNotEmpty() })
                assertTrue(view.placeNotice(spots, null)!!.text.endsWith("para un neutral"))
            }
        }
        assertTrue(twoRolls > 100 && forced > 5, "$twoRolls y $forced")
    }

    @Test
    fun `guardada y retomada sigue igual`() {
        val whole = LocalMatch.start(GameConfig(), rivals, 7)
        // La misma partida: cada una nueva tiene su propio identificador.
        var resumed = LocalMatch.fromJson(whole.toJson())
        whole.playOut {
            resumed = LocalMatch.fromJson(resumed.toJson())
            assertNull(resumed.play(resumed.nextCommand() ?: assertNotNull(Bot.nextCommand(resumed.view))))
            assertEquals(it.view, resumed.view)
        }
        assertEquals(whole.toJson(), resumed.toJson())
    }

    @Test
    fun `la compu espera a que la persona conteste, y lo que no se puede pagar se rechaza solo`() {
        var waited = 0
        var rejected = 0
        for (seed in 0L until 20L) LocalMatch.start(GameConfig(), rivals, seed).playOut { match ->
            val view = match.view
            val thread = view.tradeOffer?.threads?.get(match.human)?.takeIf { !it.waitingForActive } ?: return@playOut
            if (view.activePlayer == match.human) return@playOut
            if (view.hand.covers(thread.terms.activeGets)) {
                assertNull(match.nextCommand())
                waited++
            } else {
                assertEquals(GameCommand.RejectTrade(match.human, view.tradeOffer!!.id, match.human), match.nextCommand())
                rejected++
            }
        }
        assertTrue(waited > 10 && rejected > 10, "Esperó $waited, rechazó $rejected")
    }

    @Test
    fun `el registro no cuenta lo que la persona no puede saber`() {
        val names = listOf("Vos", "Turco", "Yorch")
        fun GameEvent.text() = describe(names, human = 0, active = 1)?.text
        assertEquals("Turco le robó una carta a Yorch", GameEvent.CardStolen(1, 2, Resource.ORE).text())
        assertEquals("Turco te robó 1 mineral", GameEvent.CardStolen(1, 0, Resource.ORE).text())
        assertEquals("Turco compró una carta de desarrollo", GameEvent.DevCardBought(1, DevCard.VICTORY_POINT).text())
        assertEquals("Turco descartó 4 cartas", GameEvent.CardsDiscarded(1, ResourceCounts(wood = 4)).text())
        val terms = TradeTerms(ResourceCounts(grain = 1), ResourceCounts(brick = 1))
        assertEquals("Turco te dio 1 cereal por 1 arcilla", GameEvent.TradeCompleted(1, 1, 0, terms).text())
    }

    @Test
    fun `fuera de su turno no hay lugares para tocar`() {
        val match = LocalMatch.start(GameConfig(), rivals, 3)
        match.playOut {
            if (it.view.activePlayer != it.human) assertTrue(it.view.spots(building = true).isEmpty())
            if (it.view.phase == Phase.Turn) assertTrue(it.view.spots(building = false).isEmpty())
        }
    }

    @Test
    fun `cada jugada suena con lo suyo, en orden y sin repetir`() {
        val heard = HashSet<Sound>()
        for (seed in 0L until 10L) LocalMatch.start(GameConfig(), rivals, seed).playOut { match ->
            assertEquals(match.lastSounds.distinct(), match.lastSounds)
            heard += match.lastSounds
        }
        // El clic es de los botones, no de las jugadas.
        assertEquals(Sound.entries.toSet() - Sound.CLICK, heard)
        assertEquals(listOf(Sound.DICE, Sound.SEVEN), GameEvent.DiceRolled(0, DiceRoll(3, 4)).sounds)
    }

    @Test
    fun `el resultado cuenta lo mismo aunque la partida se corte y se retome`() {
        var match = LocalMatch.start(GameConfig(), rivals, 5)
        val whole = LocalMatch.fromJson(match.toJson())
        whole.playOut()
        repeat(20_000) {
            if (match.view.winner != null) return@repeat
            assertNull(match.result)
            assertNull(match.facts)
            match = LocalMatch.fromJson(match.toJson())
            assertNull(match.play(match.nextCommand() ?: assertNotNull(Bot.nextCommand(match.view))))
        }
        val result = assertNotNull(match.result)
        assertEquals(whole.result, result)
        val facts = assertNotNull(match.facts)
        assertEquals(whole.facts, facts)
        assertTrue(facts.rolls.values.sum() > 20 && facts.produced.total > 20)
        assertEquals(4, result.playerCount)
        assertEquals(match.view.winner == match.human, result.won)
        assertEquals(assertNotNull(match.finalPoints)[match.human], result.points)
    }

    @Test
    fun `una partida guardada antes de las estadisticas se puede seguir`() {
        val old = SavedGame.fromJson(LocalMatch.start(GameConfig(), rivals, 1).toJson()).copy(id = null, stats = null)
        val match = LocalMatch.fromJson(old.toJson())
        match.playOut()
        assertNotNull(match.result)
    }
}
