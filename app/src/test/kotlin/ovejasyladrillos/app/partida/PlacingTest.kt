package ovejasyladrillos.app.partida

import ovejasyladrillos.app.R
import ovejasyladrillos.app.tablero.BoardTarget
import ovejasyladrillos.app.tablero.previewMeshes
import ovejasyladrillos.app.tablero.standingMeshes
import ovejasyladrillos.core.Bot
import ovejasyladrillos.core.GameConfig
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayerGameView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlacingTest {
    /** Juega sola hasta que a la persona le toca algo que cumple [wanted]. */
    private fun viewWhere(wanted: (PlayerGameView) -> Boolean): PlayerGameView {
        for (seed in 0L until 20L) {
            val match = LocalMatch.start(GameConfig(), Bot.NAMES.take(2), seed)
            repeat(3_000) {
                val view = match.view
                if (view.winner != null) return@repeat
                if (view.activePlayer == view.player && wanted(view)) return view
                match.play(match.nextCommand() ?: Bot.nextCommand(view)!!)
            }
        }
        error("No se llegó a ese momento")
    }

    private fun PlayerGameView.notice(building: Boolean = false) = placeNotice(spots(building), chosen = null)

    @Test
    fun `el cartelito dice que pieza toca`() {
        val settlement = viewWhere { it.phase is Phase.SetupSettlement }
        assertEquals(PlaceNotice(listOf(R.drawable.pieza_poblado), "Colocá un poblado"), settlement.notice())
        val road = viewWhere { it.phase is Phase.SetupRoad }
        assertEquals(PlaceNotice(listOf(R.drawable.pieza_camino), "Colocá un camino"), road.notice())
        val robber = viewWhere { it.phase == Phase.MoveRobber }
        assertEquals(PlaceNotice(listOf(R.drawable.pieza_ladron), "Mové al ladrón"), robber.notice())
    }

    @Test
    fun `si alcanza para varias piezas muestra todas, y al elegir un lugar solo la suya`() {
        val view = viewWhere { view -> view.phase == Phase.Turn && view.hasRolled && Piece.entries.count { view.whyNot(it) == null } > 1 }
        val spots = view.spots(building = true)
        assertTrue(view.placeNotice(spots, null)!!.images.size > 1)
        for (spot in spots) {
            val piece = view.pieceAt(spot)!!
            assertEquals(PlaceNotice(listOf(piece.image), piece.request), view.placeNotice(spots, spot))
        }
        assertNull(view.notice(building = false))
    }

    @Test
    fun `la vista previa de una ciudad reemplaza al poblado`() {
        val view = viewWhere { it.phase == Phase.Turn && it.hasRolled && it.whyNot(Piece.CITY) == null }
        val spot = view.spots(building = true).first { view.pieceAt(it) == Piece.CITY } as BoardTarget.OnVertex
        val placed = view.pieces()
        val preview = view.piecesWith(spot)
        assertEquals(false, placed.buildings.getValue(spot.vertex).isCity)
        assertEquals(true, preview.buildings.getValue(spot.vertex).isCity)
        val without = placed.copy(buildings = placed.buildings - spot.vertex)
        assertEquals(without.standingMeshes(null).byColor.keys, placed.standingMeshes(preview).byColor.keys)
        assertTrue(preview.previewMeshes(placed).byColor.isNotEmpty())
        // Sin cambios no hay nada translúcido.
        assertTrue(placed.previewMeshes(placed).byColor.isEmpty())
    }
}
