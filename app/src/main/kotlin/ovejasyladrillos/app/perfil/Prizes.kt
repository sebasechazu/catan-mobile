package ovejasyladrillos.app.perfil

import androidx.annotation.DrawableRes
import ovejasyladrillos.app.R
import ovejasyladrillos.app.tablero.PieceDesign
import ovejasyladrillos.core.Achievement

internal val Achievement.label: String
    get() = when (this) {
        Achievement.FIRST_COLONY -> "Primera colonia"
        Achievement.MINIMALIST -> "Minimalista"
        Achievement.THIEF -> "Ladrón profesional"
        Achievement.ROAD_LORD -> "Señor de los caminos"
        Achievement.COMMANDER -> "Comandante"
        Achievement.TRADER -> "Mercader nato"
        Achievement.BANK_KING -> "Rey de la banca"
        Achievement.HIDDEN_STRATEGIST -> "Estratega oculto"
        Achievement.DUELIST -> "Duelo en la isla"
        Achievement.MARATHON -> "Maratonista"
    }

/** Qué hay que hacer. */
internal val Achievement.about: String
    get() = when (this) {
        Achievement.FIRST_COLONY -> "Ganar una partida"
        Achievement.MINIMALIST -> "Ganar sin hacer ciudades"
        Achievement.THIEF -> "Robar $goal cartas"
        Achievement.ROAD_LORD -> "Lograr $goal veces la Gran Ruta"
        Achievement.COMMANDER -> "Lograr $goal veces el Gran Ejército"
        Achievement.TRADER -> "$goal cambios con jugadores"
        Achievement.BANK_KING -> "$goal cambios con la banca en una partida"
        Achievement.HIDDEN_STRATEGIST -> "Ganar con 2 cartas de punto"
        Achievement.DUELIST -> "Ganar una partida de a dos"
        Achievement.MARATHON -> "Terminar $goal partidas"
    }

/** Lo que se gana con cada logro: una cara o un diseño de piezas. */
internal val Achievement.avatar: Avatar?
    get() = Avatar.entries.find { it.achievement == this }

internal val Achievement.design: PieceDesign?
    get() = PieceDesign.entries.find { it.achievement == this }

internal val PieceDesign.achievement: Achievement
    get() = when (this) {
        PieceDesign.WOOD_SETTLEMENTS -> Achievement.MINIMALIST
        PieceDesign.STONE_ROADS -> Achievement.ROAD_LORD
        PieceDesign.GOLD -> Achievement.MARATHON
    }

@get:DrawableRes
internal val PieceDesign.icon: Int
    get() = when (this) {
        PieceDesign.WOOD_SETTLEMENTS -> R.drawable.icono_construir
        PieceDesign.STONE_ROADS -> R.drawable.icono_ruta
        PieceDesign.GOLD -> R.drawable.icono_estrella
    }

/** El premio dicho con palabras. */
internal val Achievement.prize: String
    get() = avatar?.let { "avatar ${it.label}" } ?: checkNotNull(design).label.replaceFirstChar(Char::lowercase)
