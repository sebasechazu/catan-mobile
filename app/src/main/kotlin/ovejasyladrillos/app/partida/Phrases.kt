package ovejasyladrillos.app.partida

import ovejasyladrillos.core.GameEvent
import kotlin.random.Random

/** Cuándo habla un rival de la compu. */
internal enum class Moment { TURN, BUILD, STEAL, OFFER, DEAL, WIN, LOSE }

/** Lo que dijo [player]. [id] distingue dos veces la misma frase. */
data class Said(val id: Int, val player: Int, val text: String)

/** Turco es el comerciante, Yorch el bueno y Gushtavo el malvado de la informática. Las eligió el dueño del juego. */
internal val PHRASES: Map<String, Map<Moment, List<String>>> = mapOf(
    "Turco" to mapOf(
        Moment.TURN to listOf("¿Qué hacés, maquinón?", "¿Cómo andás, maquinón?", "Abrió el negocio.", "Hoy se factura."),
        Moment.BUILD to listOf("Otra sucursal.", "Esto se paga solo.", "Ladrillo nunca pierde."),
        Moment.STEAL to listOf("¿Qué hacés, maquinón? Vengo a cobrar.", "No es robo, es comisión.", "Te lo cuido yo."),
        Moment.OFFER to listOf("¿Cómo andás, maquinón? Te tengo un negocio.", "¿Qué hacés, maquinón? Mirá esta oferta."),
        Moment.DEAL to listOf("Precio de amigo.", "Me estás fundiendo, pero dale."),
        Moment.WIN to listOf("Negocio cerrado.", "Un gusto hacer negocios."),
        Moment.LOSE to listOf("Te la dejé en cuotas.", "Mañana abrimos de nuevo."),
    ),
    "Yorch" to mapOf(
        Moment.TURN to listOf("¿Qué hacés, hermano?", "¿Cómo andás, hermano?", "Que salga algo para todos.", "Suerte para todos."),
        Moment.BUILD to listOf("Acá hay lugar para todos.", "Pasá cuando quieras.", "Quedó linda, ¿no?"),
        Moment.STEAL to listOf("Perdoname, hermano.", "Me duele más a mí.", "Te la devuelvo, eh."),
        Moment.OFFER to listOf("¿Te sirve, hermano?", "Si no te sirve, no pasa nada."),
        Moment.DEAL to listOf("Así ganamos los dos."),
        Moment.WIN to listOf("Jugaron bárbaro todos.", "Ganamos todos, hermano."),
        Moment.LOSE to listOf("Te lo merecías, hermano.", "Qué linda partida."),
    ),
    "Gushtavo" to mapOf(
        Moment.TURN to listOf(
            "¿Qué hacés, pibe?", "¿Todo bien, pibe? Qué lástima.", "Ejecutando plan malvado.", "Ya calculé cómo perdés.",
        ),
        Moment.BUILD to listOf("Instalando mi imperio.", "Nueva versión, más cruel.", "Compiló a la primera."),
        Moment.STEAL to listOf("Te hackeé, pibe.", "Permiso denegado.", "Tu carta ya está en mi nube."),
        Moment.OFFER to listOf("Aceptá los términos, pibe.", "Tiene un virus, pero chiquito."),
        Moment.DEAL to listOf("Nadie lee la letra chica."),
        Moment.WIN to listOf("Fin del programa, pibe.", "Error 404: tu victoria no existe."),
        Moment.LOSE to listOf("Esto es un bug.", "Voy a reiniciar, y vas a ver."),
    ),
)

/**
 * Elige qué dicen los rivales. Tiene su propio azar para no cambiar el de la partida.
 * Robar, comerciar y terminar siempre se comentan; lo de todos los turnos, solo a veces.
 */
internal class Banter(private val names: List<String?>, private val human: Int, private val random: Random = Random.Default) {
    private val last = mutableMapOf<Int, String>()
    private var count = 0

    /** Lo que se dice después de [events], o nada. [points] son los de cada uno y [active], quien tenía el turno. */
    fun after(events: List<GameEvent>, active: Int, points: List<Int>): Said? {
        val (player, moment) = events.mapNotNull { speaker(it, active, points) }
            .filter { it.first != human }
            .maxByOrNull { it.second } ?: return null
        if (moment <= Moment.BUILD && random.nextBoolean()) return null
        // La misma frase no sale dos veces seguidas, salvo que sea la única para ese momento.
        val options = PHRASES[names[player]]?.get(moment).orEmpty()
        val text = options.filter { it != last[player] }.ifEmpty { options }.randomOrNull(random) ?: return null
        last[player] = text
        return Said(count++, player, text)
    }

    private fun speaker(event: GameEvent, active: Int, points: List<Int>): Pair<Int, Moment>? = when (event) {
        is GameEvent.TurnStarted -> event.player to Moment.TURN
        is GameEvent.SettlementBuilt -> event.player to Moment.BUILD
        is GameEvent.CityBuilt -> event.player to Moment.BUILD
        is GameEvent.RoadBuilt -> event.player to Moment.BUILD
        is GameEvent.CardStolen -> event.thief to Moment.STEAL
        is GameEvent.ForcedTradeTaken -> event.player to Moment.STEAL
        is GameEvent.TradeOffered -> active to Moment.OFFER
        is GameEvent.TradeCompleted -> (if (event.active == human) event.rival else event.active) to Moment.DEAL
        is GameEvent.GameWon ->
            if (event.winner != human && names[event.winner] != null) event.winner to Moment.WIN
            // Si ganó una persona, habla el rival de la compu que quedó más cerca.
            else (names.indices - human).filter { names[it] != null }.maxByOrNull { points[it] }?.let { it to Moment.LOSE }
        else -> null
    }
}
