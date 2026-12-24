package ovejasyladrillos.app.partida

import androidx.annotation.DrawableRes
import ovejasyladrillos.app.R
import ovejasyladrillos.app.tablero.BoardPieces
import ovejasyladrillos.app.tablero.BoardTarget
import ovejasyladrillos.core.Building
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.NeutralPiece
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.Rules
import ovejasyladrillos.core.canPlaceCity
import ovejasyladrillos.core.citySpots
import ovejasyladrillos.core.neutralRoadSpots
import ovejasyladrillos.core.neutralSettlementSpots
import ovejasyladrillos.core.roadSpots
import ovejasyladrillos.core.robberSpots
import ovejasyladrillos.core.robberVictims
import ovejasyladrillos.core.settlementSpots

/** Lo que se construye sobre el tablero. */
enum class Piece(val label: String, val cost: ResourceCounts, @DrawableRes val image: Int, val request: String) {
    ROAD("Camino", Rules.ROAD_COST, R.drawable.pieza_camino, "Colocá un camino"),
    SETTLEMENT("Poblado", Rules.SETTLEMENT_COST, R.drawable.pieza_poblado, "Colocá un poblado"),
    CITY("Ciudad", Rules.CITY_COST, R.drawable.pieza_ciudad, "Mejorá a ciudad"),
}

/** Lo que dice el cartelito de arriba, con las piezas que se pueden colocar. */
data class PlaceNotice(val images: List<Int>, val text: String)

/** Qué toca colocar en [spots], o en [chosen] si ya se eligió. Nada si no hay que colocar. */
fun PlayerGameView.placeNotice(spots: List<BoardTarget>, chosen: BoardTarget?): PlaceNotice? {
    val targets = if (chosen != null) listOf(chosen) else spots
    if (targets.isEmpty()) return null
    val pieces = targets.mapNotNull(::pieceAt).distinct().sorted()
    if (phase is Phase.PlaceNeutral) {
        return PlaceNotice(listOf(pieces.single().image), "Colocá un ${pieces.single().label.lowercase()} para un neutral")
    }
    return when (pieces.size) {
        0 -> PlaceNotice(listOf(R.drawable.pieza_ladron), "Mové al ladrón")
        1 -> PlaceNotice(listOf(pieces[0].image), pieces[0].request)
        else -> PlaceNotice(pieces.map { it.image }, "Elegí dónde construir")
    }
}

private fun PlayerGameView.spotsFor(piece: Piece): List<BoardTarget> = when (piece) {
    Piece.ROAD -> roadSpots(player).map(BoardTarget::OnEdge)
    Piece.SETTLEMENT -> settlementSpots(player).map(BoardTarget::OnVertex)
    Piece.CITY -> citySpots(player).map(BoardTarget::OnVertex)
}

/** Dónde puede tocar la persona ahora. Si está [building], todos los lugares de lo que le alcanza. */
fun PlayerGameView.spots(building: Boolean): List<BoardTarget> = when {
    activePlayer != player -> emptyList()
    phase is Phase.SetupSettlement -> spotsFor(Piece.SETTLEMENT)
    phase is Phase.SetupRoad || phase is Phase.RoadBuilding -> spotsFor(Piece.ROAD)
    phase is Phase.PlaceNeutral -> neutrals.flatMap(::neutralSpots).distinct()
    phase == Phase.MoveRobber -> robberSpots().map(BoardTarget::OnHex)
    phase == Phase.Turn && building -> Piece.entries.filter { whyNot(it) == null }.flatMap(::spotsFor)
    else -> emptyList()
}

/** Dónde puede ir la pieza que le toca a [neutral]. */
private fun PlayerGameView.neutralSpots(neutral: Int): List<BoardTarget> = when ((phase as? Phase.PlaceNeutral)?.piece) {
    NeutralPiece.ROAD -> neutralRoadSpots(neutral).map(BoardTarget::OnEdge)
    NeutralPiece.SETTLEMENT -> neutralSettlementSpots(neutral).map(BoardTarget::OnVertex)
    null -> emptyList()
}

/** De qué neutrales puede ser la pieza de [target]. Ninguno si la pieza es propia. */
fun PlayerGameView.neutralsAt(target: BoardTarget): List<Int> = neutrals.filter { target in neutralSpots(it) }

/** Por qué no se puede construir [piece], o nada si se puede. */
fun PlayerGameView.whyNot(piece: Piece): String? {
    val left = when (piece) {
        Piece.ROAD -> roadsLeft(player)
        Piece.SETTLEMENT -> settlementsLeft(player)
        Piece.CITY -> citiesLeft(player)
    }
    return when {
        left == 0 -> "No te quedan piezas"
        spotsFor(piece).isEmpty() -> "No hay lugar"
        !hand.covers(piece.cost) -> "Te faltan cartas"
        else -> null
    }
}

/** Qué pieza va en [target], o nada si es el ladrón. */
fun PlayerGameView.pieceAt(target: BoardTarget): Piece? = when (target) {
    is BoardTarget.OnHex -> null
    is BoardTarget.OnEdge -> Piece.ROAD
    is BoardTarget.OnVertex -> if (canPlaceCity(player, target.vertex)) Piece.CITY else Piece.SETTLEMENT
}

/** A quién se le puede robar si el ladrón va a ese lugar. */
fun PlayerGameView.victimsAt(target: BoardTarget): List<Int> =
    if (target !is BoardTarget.OnHex) emptyList()
    else robberVictims(player, target.hex).filter { players[it].handSize > 0 }

/** La jugada de poner algo en [target]. Con [neutral], la pieza es suya. */
fun PlayerGameView.commandAt(target: BoardTarget, victim: Int?, neutral: Int? = null): GameCommand = when (target) {
    is BoardTarget.OnHex -> GameCommand.MoveRobber(player, target.hex, victim)
    is BoardTarget.OnEdge ->
        if (neutral != null) GameCommand.PlaceNeutralRoad(player, neutral, target.edge)
        else GameCommand.BuildRoad(player, target.edge)
    is BoardTarget.OnVertex ->
        if (neutral != null) GameCommand.PlaceNeutralSettlement(player, neutral, target.vertex)
        else if (canPlaceCity(player, target.vertex)) GameCommand.BuildCity(player, target.vertex)
        else GameCommand.BuildSettlement(player, target.vertex)
}

/** Las piezas que ya están sobre el tablero. */
fun PlayerGameView.pieces() = BoardPieces(buildings, roads, robber)

/** Cómo quedaría el tablero con la pieza de [owner] que se está por poner en [target]. */
fun PlayerGameView.piecesWith(target: BoardTarget, owner: Int = player): BoardPieces = when (target) {
    is BoardTarget.OnHex -> BoardPieces(buildings, roads, target.hex)
    is BoardTarget.OnEdge -> BoardPieces(buildings, roads + (target.edge to owner), robber)
    is BoardTarget.OnVertex -> {
        val building = Building(owner, isCity = canPlaceCity(owner, target.vertex))
        BoardPieces(buildings + (target.vertex to building), roads, robber)
    }
}
