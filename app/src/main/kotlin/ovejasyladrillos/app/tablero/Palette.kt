package ovejasyladrillos.app.tablero

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import ovejasyladrillos.core.LobbySeat
import ovejasyladrillos.core.Terrain

/** Un color para elegir, con el nombre con el que se lo conoce. */
class PlayerColor(val label: String, val color: Color)

/** Los colores que se pueden elegir. Los que quedan se reparten en este orden. */
enum class PlayerPalette(val label: String, val choices: List<PlayerColor>) {
    STANDARD(
        "Estándar",
        listOf(
            PlayerColor("Rojo", Color(0xFFE11D48)),
            PlayerColor("Azul", Color(0xFF2563EB)),
            PlayerColor("Verde", Color(0xFF16A34A)),
            PlayerColor("Ámbar", Color(0xFFF59E0B)),
            PlayerColor("Violeta", Color(0xFF9333EA)),
            PlayerColor("Turquesa", Color(0xFF06B6D4)),
        ),
    ),

    /** De la paleta Okabe-Ito, que se distingue con cualquier daltonismo. */
    COLORBLIND(
        "Daltónica",
        listOf(
            PlayerColor("Naranja", Color(0xFFD55E00)),
            PlayerColor("Azul", Color(0xFF0072B2)),
            PlayerColor("Verde", Color(0xFF009E73)),
            PlayerColor("Rosa", Color(0xFFCC79A7)),
            PlayerColor("Ámbar", Color(0xFFE69F00)),
            PlayerColor("Celeste", Color(0xFF56B4E9)),
        ),
    ),
    ;

    /** El color de cada lugar: quien está en [seat] lleva el [preferred] y los demás, los primeros que quedan. */
    fun bySeat(preferred: Int, seat: Int): List<Color> {
        val others = choices.indices.filter { it != preferred }.take(SEATS - 1)
        return (others.take(seat) + preferred + others.drop(seat)).map { choices[it].color }
    }

    /** Los que se eligieron en la sala. Los neutrales llevan los primeros que quedan. */
    fun online(chosen: List<Int>): List<Color> = (chosen + (choices.indices - chosen.toSet())).take(SEATS).map { choices[it].color }

    companion object {
        const val COLORS = 6
        private const val SEATS = 4
    }
}

/** La que se usa en toda la app. La cambian los ajustes. */
internal var playerPalette by mutableStateOf(PlayerPalette.STANDARD)

/** El color que prefiere la persona, por su lugar en la paleta. Lo cambia el perfil. */
internal var preferredColor by mutableIntStateOf(0)

/** Dónde se sienta la persona en la partida que está en pantalla. */
internal var humanSeat by mutableIntStateOf(0)

/** Quién es cada uno en la partida online que está en pantalla. En las demás, nada. */
internal var tableSeats by mutableStateOf<List<LobbySeat>?>(null)

/** El color de cada jugador, en el orden en que se sientan. */
val PLAYER_COLORS: List<Color>
    get() = tableSeats?.let { playerPalette.online(it.map { seat -> seat.color }) } ?: playerPalette.bySeat(preferredColor, humanSeat)

internal object Palette {
    val SEA = Color(0xFF1C86C9)
    val SHALLOW = Color(0xFF2C9FDB)
    val LAGOON = Color(0xFF4FC3E8)
    val FOAM = Color(0xFFD9F4FA)
    val WAVE = Color(0xFF6FC4EC)
    val SAND = Color(0xFFF3DFA6)
    val DUNE = Color(0xFFDDBF78)
    val TOKEN = Color(0xFFFFF4DA)
    val WHITE = Color(0xFFFFFFFF)
    val WOOD = Color(0xFFA9713F)
    val WOOD_LIGHT = Color(0xFFC48D55)
    val WOOD_DARK = Color(0xFF6E4526)
    val PINES = listOf(Color(0xFF1F7A3A), Color(0xFF2E9447), Color(0xFF17613A))
    val LEAVES = Color(0xFF6BBF3B)
    val HILL = Color(0xFF7CC63C)
    val FLOWERS = listOf(Color(0xFFFF6B9A), Color(0xFFFFE14D), Color(0xFFFFFFFF))
    val ROCKS = listOf(Color(0xFF7D879B), Color(0xFF939DB0), Color(0xFF666F83))
    val CRYSTAL = Color(0xFF58D0E6)
    val WHEAT = Color(0xFFFFD75E)
    val STALK = Color(0xFFD79A25)
    val SOIL = Color(0xFFC98F2B)
    val CLAYS = listOf(Color(0xFFC65F35), Color(0xFFDB7D4E), Color(0xFFA94826))
    val BRICK = Color(0xFFE2683C)
    val CACTUS = Color(0xFF3F9A55)
    val DARK = Color(0xFF2B2B33)
    val FLAG = Color(0xFFE23D3D)
    val CLOAK = Color(0xFF4A3B66)
    val SKIN = Color(0xFFF2BE94)
    val SHADOW = Color(0x59000820)
    val CLOUD_SHADOW = Color(0x05000820)
    val TRAY = Color(0x8C0B1330)
    val TRAY_EDGE = Color(0xE6FFC83D)
    val SOFT_SHADOW = Color(0x14000820)
    val GLASS = Color(0xFF3E6E8E)
    val WALL = Color(0xFFFFF0CF)
    val OUTLINE = Color(0xFFFFFBEF)
    val GOLD = Color(0xFFF2B21B)
    val GOLD_LIGHT = Color(0xFFFFD866)
    val GOLD_DARK = Color(0xFFB87A10)
}

internal fun Color.darker(amount: Float = 0.3f): Color = lerp(this, Color.Black, amount)

internal val Terrain.color: Color
    get() = when (this) {
        Terrain.WOOD -> Color(0xFF4C9A3F)
        Terrain.BRICK -> Color(0xFFE08A5A)
        Terrain.WOOL -> Color(0xFF97D94A)
        Terrain.GRAIN -> Color(0xFFE9B43A)
        Terrain.ORE -> Color(0xFFA9B2C0)
        Terrain.DESERT -> Color(0xFFEBD396)
    }

/** El piso donde le da la sombra. */
internal val Terrain.shadeColor: Color
    get() = lerp(color, Color(0xFF001030), 0.3f)

/** El costado de cada hexágono, más oscuro para que se despegue de la arena. */
internal val Terrain.edgeColor: Color
    get() = color.darker(0.25f)
