package ovejasyladrillos.app.reglamento

import java.text.Normalizer
import ovejasyladrillos.app.partida.label
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.Rules

/** Una regla corta, con lo que la resume adelante. */
data class Rule(val lead: String, val text: String)

/** Una parte del reglamento, que entra entera en la pantalla. [alsoCalled] son otras palabras con las que se la busca. */
data class RuleSection(val title: String, val rules: List<Rule>, val alsoCalled: String = "", val showsCosts: Boolean = false)

private fun section(title: String, vararg rules: Pair<String, String>, alsoCalled: String = "", showsCosts: Boolean = false) =
    RuleSection(title, rules.map { (lead, text) -> Rule(lead, text) }, alsoCalled, showsCosts)

/** El reglamento que se lee en la app. Los números salen del motor, para que no digan cosas distintas. */
val RULEBOOK: List<RuleSection> = listOf(
    section(
        "Costos",
        "Cómo ganar." to "Gana quien llega a ${Rules.POINTS_TO_WIN} puntos (PV) en su turno.",
        "Tus piezas." to "Tenés ${Rules.ROADS} caminos, ${Rules.SETTLEMENTS} poblados y ${Rules.CITIES} ciudades.",
        alsoCalled = "precio pagar camino poblado ciudad carta de desarrollo madera arcilla lana cereal mineral " +
            "ladrillo oveja trigo piedra",
        showsCosts = true,
    ),
    section(
        "Puntos y final",
        "Poblado:" to "1 punto.",
        "Ciudad:" to "2 puntos.",
        "Gran Ruta Comercial y Gran Ejército:" to "2 puntos cada uno.",
        "Carta de Punto de victoria:" to "1 punto. Los rivales no la ven hasta el final.",
        "Ganar." to "La partida termina apenas alguien llega a ${Rules.POINTS_TO_WIN} puntos en su propio turno.",
        "En el turno de otro." to "Si llegás a ${Rules.POINTS_TO_WIN} cuando juega otro, ganás al empezar tu turno, si todavía los tenés.",
        alsoCalled = "victoria PV terminar",
    ),
    section(
        "Cómo se empieza",
        "Orden." to "Lo sortea el juego.",
        "Primera vuelta." to "Cada uno pone un poblado y un camino pegado a ese poblado.",
        "Segunda vuelta." to "Se repite al revés: empieza el último. El segundo poblado puede ir lejos del primero.",
        "Primeras cartas." to "Recibís una carta por cada terreno que toca tu segundo poblado. El desierto no da nada.",
        "Distancia." to "Entre dos poblados tiene que haber por lo menos dos caminos de largo, sean de quien sean.",
        alsoCalled = "inicio colocar preparación armado serpiente",
    ),
    section(
        "Tu turno",
        "1. Tirá los dados." to "Lo que sale da cartas a todos los jugadores.",
        "2. Comerciá y construí." to "En el orden que quieras y todas las veces que puedas.",
        "3. Terminá el turno." to "Sigue el próximo jugador.",
        "Cartas de desarrollo." to "Podés jugar una por turno, también antes de tirar.",
        alsoCalled = "fases ronda",
    ),
    section(
        "Producción",
        "Qué cobrás." to "Cuando sale el número de un terreno, cada poblado que lo toca cobra 1 carta y cada ciudad, 2.",
        "Terrenos." to "El bosque da madera; las colinas, arcilla; los pastos, lana; los campos, cereal; y las montañas, mineral.",
        "Números." to "El 6 y el 8 van en rojo porque son los que más salen, después del 7.",
        "Ladrón." to "El terreno donde está no da nada.",
        "Si la banca no alcanza." to "Hay ${Rules.CARDS_PER_RESOURCE} cartas de cada recurso. Si no alcanzan para todos los que cobran uno, " +
            "nadie lo cobra. Si le toca a un solo jugador, se lleva las que queden.",
        alsoCalled = "recursos cartas dados desierto",
    ),
    section(
        "El 7 y el ladrón",
        "Nadie cobra." to "Con un 7 ningún terreno da cartas.",
        "Descarte." to "Quien tiene más de ${Rules.HAND_LIMIT} cartas de recurso descarta la mitad, redondeada para abajo. " +
            "Las de desarrollo no cuentan.",
        "Mover." to "Quien sacó el 7 lleva al ladrón a otro terreno. Puede ser el desierto.",
        "Robar." to "Después le saca una carta al azar a un rival que tenga un poblado o una ciudad ahí.",
        "Qué no hace." to "El ladrón no impide construir ni usar un puerto.",
        alsoCalled = "siete bloquear",
    ),
    section(
        "Comercio",
        "Con jugadores." to "En tu turno, después de tirar, podés ofrecer cambios. Los demás aceptan, rechazan o contraofertan.",
        "Contraofertas." to "Hasta ${Rules.MAX_COUNTER_OFFERS} con cada rival por oferta.",
        "Qué no se puede." to "Regalar cartas, cambiar un recurso por el mismo ni comerciar cartas de desarrollo.",
        "Con la banca." to "Das ${Rules.BANK_RATE} cartas iguales y recibís 1 a elección.",
        "Puerto 3:1." to "Das 3 iguales en vez de ${Rules.BANK_RATE}.",
        "Puerto 2:1." to "Das 2, pero solo del recurso que muestra.",
        "Usar un puerto." to "Necesitás un poblado o una ciudad en ese puerto.",
        alsoCalled = "cambiar intercambio oferta negociar barco",
    ),
    section(
        "Construir",
        "Camino." to "Va pegado a un camino, un poblado o una ciudad tuyos. No puede seguir de largo por un poblado o una ciudad rival.",
        "Poblado." to "Va pegado a un camino tuyo, y los tres cruces vecinos tienen que estar libres.",
        "Ciudad." to "Reemplaza a un poblado tuyo, que vuelve a tu reserva.",
        "Límite." to "Si no te quedan piezas de un tipo, no podés construir más. Con los ${Rules.SETTLEMENTS} poblados puestos, " +
            "primero convertí uno en ciudad.",
        alsoCalled = "edificar distancia mejorar",
    ),
    section(
        "Cartas de desarrollo",
        "Cuándo." to "Una por turno. La que comprás se puede jugar desde tu próximo turno.",
        "${DevCard.KNIGHT.label}." to "Movés al ladrón y robás una carta, sin descarte. Suma para el Gran Ejército.",
        "${DevCard.ROAD_BUILDING.label}." to "Ponés 2 caminos gratis.",
        "${DevCard.YEAR_OF_PLENTY.label}." to "Tomás 2 cartas de recurso de la banca, las que quieras.",
        "${DevCard.MONOPOLY.label}." to "Elegís un recurso y todos te dan las que tengan.",
        "${DevCard.VICTORY_POINT.label}." to "Vale 1 punto. No se juega: cuenta apenas la comprás.",
        "Mazo." to "Si se termina, no se pueden comprar más.",
        alsoCalled = "invento progreso soldado",
    ),
    section(
        "Gran Ruta Comercial",
        "Cómo se gana." to "Es del primero que tiene ${Rules.MIN_LONGEST_ROAD} caminos seguidos. Vale 2 puntos.",
        "Cómo se mide." to "Cuenta el tramo seguido más largo: los desvíos no suman.",
        "Cómo se pierde." to "Otro jugador te la saca si tiene una más larga. Empatar no alcanza.",
        "Cortar." to "Un poblado rival en el medio de tu ruta la corta en dos.",
        "Empate después de un corte." to "Si estás entre los más largos, la conservás. Si no, y empatan otros, no la tiene nadie hasta que se desempate.",
        alsoCalled = "camino más largo carretera",
    ),
    section(
        "Gran Ejército",
        "Cómo se gana." to "Es del primero que juega ${Rules.MIN_LARGEST_ARMY} Caballeros. Vale 2 puntos.",
        "Qué cuenta." to "Solo los Caballeros jugados, no los que tenés en la mano.",
        "Cómo se pierde." to "Otro jugador te lo saca si jugó más que vos. Empatar no alcanza.",
        "De a dos." to "Podés descartar un Caballero jugado para ganar fichas, y eso te puede costar el Gran Ejército.",
        alsoCalled = "soldados",
    ),
    section(
        "Duelo en la isla",
        "Qué es." to "El modo de a dos. También se gana con ${Rules.POINTS_TO_WIN} puntos.",
        "Dos tiradas." to "En cada turno tirás dos veces y las dos dan cartas. Si se repite el número, se tira de nuevo.",
        "Neutrales." to "Hay dos colores que no juega nadie. Cada uno empieza con un poblado.",
        "Construir." to "Por cada camino o poblado tuyo, ponés otro gratis para un neutral. Mejorar a ciudad y comprar cartas no les da nada.",
        "Dónde van." to "El camino, pegado a una pieza de ese neutral. El poblado, en cualquier cruce libre que respete la distancia.",
        "Gran Ruta." to "Un neutral la puede tener, pero no cobra cartas ni gana.",
        alsoCalled = "2 jugadores tirada doble neutral",
    ),
    section(
        "Fichas de comercio",
        "Para qué." to "Se usan en Duelo en la isla. Cada uno empieza con ${Rules.STARTING_TOKENS} y hay ${Rules.TOKENS} en total.",
        "Precio." to "Una acción por turno, también antes de tirar. Cuesta 1 ficha, o 2 si tenés más puntos a la vista que tu rival.",
        "Comercio forzado." to "Le sacás ${Rules.FORCED_TRADE_CARDS} cartas al azar a tu rival y le das ${Rules.FORCED_TRADE_CARDS} tuyas a elección.",
        "Ladrón al desierto." to "Lo sacás de donde esté.",
        "Ganar con poblados." to "${Rules.TOKENS_FOR_COAST} si está en la costa, ${Rules.TOKENS_FOR_DESERT} si toca el desierto y " +
            "${Rules.TOKENS_FOR_COAST + Rules.TOKENS_FOR_DESERT} si las dos cosas. Valen también los del principio.",
        "Ganar con un Caballero." to "Descartás uno jugado y ganás ${Rules.TOKENS_FOR_KNIGHT}, una vez por turno.",
        alsoCalled = "ficha duelo",
    ),
    section(
        "Reglas caseras",
        "Ladrón amigable." to "El ladrón no puede ir donde hay piezas de alguien con ${Rules.FRIENDLY_ROBBER_POINTS} puntos a la vista o menos, " +
            "ni robarle. Si no le queda lugar, va al desierto. El descarte sigue igual.",
        "Sin ladrón al principio." to "Hasta que todos tengan ${Rules.DELAYED_ROBBER_POINTS} puntos a la vista, un 7 no hace nada y los Caballeros " +
            "no se pueden jugar. Después el ladrón actúa hasta el final.",
        "Mazo de 36." to "En vez de tirar dados se saca una carta de un mazo con las 36 combinaciones. Los números salen más parejos. " +
            "Se vuelve a mezclar cuando quedan ${Rules.DICE_DECK_RESHUFFLE_AT}.",
        alsoCalled = "variantes opciones mazo de dados",
    ),
)

/** Sin tildes ni mayúsculas, y del mismo largo que [text] para poder marcar lo encontrado. */
private fun plain(text: String): String = buildString(text.length) {
    for (char in text) append(Normalizer.normalize(char.toString(), Normalizer.Form.NFD).first().lowercaseChar())
}

/** Las palabras buscadas. Sin la "s" final, para que "puertos" también encuentre "puerto". */
private fun words(query: String): List<String> =
    plain(query).split(Regex("\\s+")).filter { it.isNotEmpty() }.map { if (it.length > 3) it.removeSuffix("s") else it }

/** Las partes donde están todas las palabras de [query], sin importar tildes ni mayúsculas. Sin nada escrito, todas. */
fun List<RuleSection>.matching(query: String): List<RuleSection> {
    val words = words(query)
    val found = filter { section ->
        val text = plain("${section.title} ${section.alsoCalled} ${section.rules.joinToString(" ") { "${it.lead} ${it.text}" }}")
        words.all { it in text }
    }
    // Primero las que lo tienen en el título.
    return if (words.isEmpty()) found else found.sortedByDescending { section -> words.all { it in plain(section.title) } }
}

/** Dónde aparecen en [text] las palabras de [query], para marcarlas. */
fun matchesIn(text: String, query: String): List<IntRange> {
    val plain = plain(text)
    return words(query).flatMap { word -> Regex(Regex.escape(word)).findAll(plain).map { it.range } }
}
