package ovejasyladrillos.app.partida

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import ovejasyladrillos.app.R
import ovejasyladrillos.app.tablero.BoardCamera
import ovejasyladrillos.app.tablero.CARD_HEIGHT
import ovejasyladrillos.app.tablero.center
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.DiceRoll
import ovejasyladrillos.core.GameEvent
import ovejasyladrillos.core.Hex
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts

/** Lo que se ve de una carta que vuela. */
sealed interface CardFace {
    /** Una carta de recurso. Sin [resource], es una que la persona no puede ver. */
    data class OfResource(val resource: Resource?) : CardFace

    /** Una de desarrollo, siempre boca abajo. */
    data object Development : CardFace
}

/** Una carta que va de un jugador a otro. Sin jugador, es la banca, en el medio del tablero. Si es un cobro, sale de [hex]. */
data class FlyingCard(val from: Int?, val to: Int?, val face: CardFace, val hex: Hex? = null)

sealed interface TableStep {
    /** Los dados que ruedan. Con el mazo de dados también: ruedan y muestran lo que salió del mazo. */
    data class Roll(val roll: DiceRoll) : TableStep

    /** Se iluminan los hexágonos que producen. */
    data class Light(val hexes: List<Hex>) : TableStep

    /** Varias cartas a la vez. Las que hacen el mismo camino van en fila. */
    data class Fly(val cards: List<FlyingCard>) : TableStep

    /** Un jugador muestra la carta de desarrollo que juega. */
    data class Show(val player: Int, val card: DevCard) : TableStep

    /** Un aviso de algo que si no pasaría sin que se note. */
    data class Tell(val text: String, @param:DrawableRes val image: Int) : TableStep
}

/** Lo que se mueve sobre la mesa en una jugada, en orden y como lo ve la persona. [id] distingue dos jugadas iguales. */
data class TableMoves(val id: Int, val steps: List<TableStep>) {
    /** Lo que falta después de los primeros [done] pasos. */
    fun after(done: Int): TableMoves = copy(steps = steps.drop(done))
}

/** Lo que se mueve con estos eventos, sin nada que [human] no pueda saber. El robo va aparte. */
internal fun List<GameEvent>.tableSteps(human: Int): List<TableStep> = flatMap { event ->
    when (event) {
        is GameEvent.DiceRolled -> listOf(TableStep.Roll(event.roll))
        is GameEvent.RollRepeated -> listOf(
            TableStep.Roll(event.roll),
            TableStep.Tell("Se repitió el ${event.roll.sum}: se tira de nuevo", R.drawable.pieza_dados),
        )
        // Cobra un jugador por vez: si salen todas juntas se cruzan y no se ve de quién es cada carta.
        is GameEvent.ResourcesProduced -> listOf(TableStep.Light(event.sources.map { it.hex })) +
            event.sources.flatMap { (hex, gains) ->
                gains.flatMap { (player, cards) -> cards.flying(null, player).map { it.copy(hex = hex) } }
            }.groupBy { it.to }.values.map { TableStep.Fly(it) }
        else -> listOfNotNull(event.cardStep(human))
    }
}.filterNot { it is TableStep.Fly && it.cards.isEmpty() || it is TableStep.Light && it.hexes.isEmpty() }

private fun GameEvent.cardStep(human: Int): TableStep? = let { event ->
    when (event) {
        is GameEvent.BankTraded ->
            TableStep.Fly(event.gave.flying(event.player, null) + event.got.flying(null, event.player))
        is GameEvent.TradeCompleted -> TableStep.Fly(
            event.terms.activeGives.flying(event.active, event.rival) + event.terms.activeGets.flying(event.rival, event.active),
        )
        // De a dos no hay nadie más que no tenga que saberlo.
        is GameEvent.ForcedTradeTaken -> TableStep.Fly(event.cards?.flying(event.rival, event.player).orEmpty())
        is GameEvent.ForcedTradeGiven -> TableStep.Fly(event.cards?.flying(event.player, event.rival).orEmpty())
        is GameEvent.CardsDiscarded -> TableStep.Fly(event.cards.flying(event.player, null, hidden = event.player != human))
        is GameEvent.CardLost -> TableStep.Fly(ResourceCounts.of(event.resource).flying(event.player, null))
        is GameEvent.DevCardBought -> TableStep.Fly(listOf(FlyingCard(null, event.player, CardFace.Development)))
        is GameEvent.DevCardPlayed -> TableStep.Show(event.player, event.card)
        is GameEvent.SevenIgnored -> TableStep.Tell("Salió un 7, pero el ladrón todavía no actúa", R.drawable.pieza_ladron)
        is GameEvent.RobberActivated -> TableStep.Tell("Todos tienen 3 puntos: ¡el ladrón ya actúa!", R.drawable.pieza_ladron)
        is GameEvent.YearOfPlentyTaken -> TableStep.Fly(event.cards.flying(null, event.player))
        is GameEvent.MonopolyTaken -> TableStep.Fly(
            event.taken.flatMap { (victim, count) -> ResourceCounts.of(event.resource, count).flying(victim, event.player) },
        )
        else -> null
    }
}

private fun ResourceCounts.flying(from: Int?, to: Int?, hidden: Boolean = false): List<FlyingCard> =
    Resource.entries.flatMap { resource ->
        List(this[resource]) { FlyingCard(from, to, CardFace.OfResource(resource.takeIf { !hidden })) }
    }

/** Cuántas cartas de recurso le están llegando a [player]: en su ficha se suman recién cuando llegan. */
internal fun TableMoves.arriving(player: Int): Int = steps.filterIsInstance<TableStep.Fly>()
    .sumOf { step -> step.cards.count { it.to == player && it.face is CardFace.OfResource } }

/** Las que le están llegando a [player], de las que se sabe qué son. */
internal fun TableMoves.arrivingCards(player: Int): ResourceCounts = steps.filterIsInstance<TableStep.Fly>()
    .flatMap { it.cards }
    .filter { it.to == player }
    .mapNotNull { (it.face as? CardFace.OfResource)?.resource }
    .fold(ResourceCounts.NONE) { sum, resource -> sum + ResourceCounts.of(resource) }

/** La mano sin las cartas que todavía están volando. Nunca baja de cero si ya se gastaron. */
internal fun PlayerGameView.shownHand(moves: TableMoves?): ResourceCounts {
    val arriving = moves?.arrivingCards(player) ?: return hand
    return ResourceCounts.build { (hand[it] - arriving[it]).coerceAtLeast(0) }
}

/** Con más cartas que estas en el mismo camino, las que sobran no se dibujan. */
private const val MAX_IN_LINE = 5
private const val CARD_TIME = 420

/** Cuánto sale una carta después de la anterior, comparado con lo que tarda en llegar. */
private const val LINE_GAP = 0.14f

/** Las cartas que se dibujan, cada una con su lugar en la fila. */
private fun List<FlyingCard>.inLine(): List<Pair<FlyingCard, Int>> =
    groupBy { Triple(it.from, it.to, it.hex) }.values.flatMap { line -> line.take(MAX_IN_LINE).mapIndexed { i, card -> card to i } }

/** Lo que tardan en llegar todas, en milisegundos. */
internal fun List<FlyingCard>.flightTime(): Int = (CARD_TIME * lineLength()).toInt()

private fun List<FlyingCard>.lineLength(): Float = 1 + LINE_GAP * (inLine().maxOfOrNull { it.second } ?: 0)

/** Qué parte de su camino hizo la carta que está en el lugar [place] de la fila, con [progress] de 0 a 1 para todas. */
internal fun List<FlyingCard>.progressOf(place: Int, progress: Float): Float =
    (progress * lineLength() - LINE_GAP * place).coerceIn(0f, 1f)

/**
 * Las cartas que van de una esquina a otra, o al medio, según [progress], de 0 a 1. Las de un cobro salen de donde se
 * ve su hexágono con [camera], o del borde más cercano si quedó afuera. No reciben toques.
 */
@Composable
internal fun BoxScope.FlyingCards(
    cards: List<FlyingCard>,
    view: PlayerGameView,
    camera: () -> BoardCamera,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val seats = corners(view.players.size, view.player)
    val line = remember(cards) { cards.inLine() }
    Layout({ for ((card, _) in line) CardFaceImage(card.face) }, modifier.matchParentSize().padding(10.dp)) { measurables, constraints ->
        val placeables = measurables.map { it.measure(Constraints()) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeables.forEachIndexed { i, placeable ->
                val (card, place) = line[i]
                fun spot(player: Int?): Pair<Float, Float> {
                    val corner = player?.let(seats::getValue)
                    val (width, height) = constraints.maxWidth - placeable.width to constraints.maxHeight - placeable.height
                    return when (corner?.isStart) { null -> 0.5f; true -> 0f; false -> 1f } * width to
                        when (corner?.isTop) { null -> 0.5f; true -> 0f; false -> 1f } * height
                }
                val (endX, endY) = spot(card.to)
                // Las que van y las que vienen se abren para lados distintos, así no se chocan.
                val side = if ((card.from ?: -1) < (card.to ?: -1)) 1f else -1f
                // El tablero ocupa todo el lugar, y las cartas un poco menos.
                val board = coordinates?.parentLayoutCoordinates
                val inset = coordinates?.positionInParent() ?: Offset.Zero
                placeable.placeWithLayer(0, 0) {
                    val seen = card.hex?.takeIf { board != null }?.let {
                        camera().screenAt(it.center, CARD_HEIGHT, board!!.size.width, board.size.height) - inset
                    }
                    val (startX, startY) = seen?.let {
                        (it.x - placeable.width / 2f).coerceIn(0f, (constraints.maxWidth - placeable.width).toFloat()) to
                            (it.y - placeable.height / 2f).coerceIn(0f, (constraints.maxHeight - placeable.height).toFloat())
                    } ?: spot(card.from)
                    val done = cards.progressOf(place, progress())
                    val t = FastOutSlowInEasing.transform(done)
                    // A mitad de camino se levanta y se agranda, como si pasara por encima de la mesa.
                    val rise = sin(PI * t).toFloat()
                    // Nunca se sale de la pantalla: por el borde va derecho.
                    translationX = (startX + (endX - startX) * t + side * rise * 26.dp.toPx())
                        .coerceIn(0f, (constraints.maxWidth - placeable.width).toFloat())
                    translationY = (startY + (endY - startY) * t - rise * 28.dp.toPx() + side * rise * 18.dp.toPx())
                        .coerceIn(0f, (constraints.maxHeight - placeable.height).toFloat())
                    scaleX = 1f + rise * 0.3f
                    scaleY = scaleX
                    alpha = when {
                        // La que sale de una mano ya se ve antes de arrancar; las de la banca todavía no.
                        done == 0f -> if (place == 0 && card.from != null) 1f else 0f
                        done == 1f -> 0f
                        // En la banca aparecen y desaparecen de a poco.
                        card.to == null -> ((1f - done) * 4).coerceAtMost(1f)
                        card.from == null -> (done * 4).coerceAtMost(1f)
                        else -> 1f
                    }
                }
            }
        }
    }
}

@Composable
private fun CardFaceImage(face: CardFace) {
    val shape = RoundedCornerShape(8.dp)
    val color = (face as? CardFace.OfResource)?.resource?.color ?: Ui.PanelLight
    Box(
        Modifier.size(46.dp, 62.dp).clip(shape).background(color).border(2.dp, CARD_EDGE, shape),
        contentAlignment = Alignment.Center,
    ) {
        when (face) {
            CardFace.Development ->
                Image(painterResource(R.drawable.carta_desarrollo_dorso), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            is CardFace.OfResource ->
                if (face.resource != null) Image(painterResource(face.resource.image), null, Modifier.size(38.dp))
                else Icon(R.drawable.icono_mazo, 26.dp, Ui.Faded)
        }
    }
}

private val CARD_EDGE = Color(0xE6FEF3C7)

/** Lo que dura la carta de desarrollo en el medio, en milisegundos. */
internal const val SHOW_TIME = 1_000

// Qué parte de ese tiempo se va en llegar, y desde cuándo se empieza a ir.
private const val TURNED = 0.32f
private const val LEAVING = 0.86f

/** La carta de desarrollo que juega un jugador: sale boca abajo de su esquina y se da vuelta en el medio. */
@Composable
internal fun BoxScope.ShownCard(step: TableStep.Show, view: PlayerGameView, progress: () -> Float, modifier: Modifier = Modifier) {
    val corner = corners(view.players.size, view.player).getValue(step.player)
    // La cara cambia cuando la carta queda de canto.
    val isFaceUp by remember(step) { derivedStateOf { progress() > TURNED / 2 } }
    Layout(
        { DevCardImage(if (isFaceUp) step.card.image else R.drawable.carta_desarrollo_dorso) },
        modifier.matchParentSize().padding(10.dp),
    ) { measurables, constraints ->
        val card = measurables.single().measure(Constraints())
        layout(constraints.maxWidth, constraints.maxHeight) {
            val (width, height) = constraints.maxWidth - card.width to constraints.maxHeight - card.height
            val (startX, startY) = (if (corner.isStart) 0 else width) to (if (corner.isTop) 0 else height)
            card.placeWithLayer(0, 0) {
                val turn = (progress() / TURNED).coerceAtMost(1f)
                val t = FastOutSlowInEasing.transform(turn)
                translationX = startX + (width / 2f - startX) * t
                translationY = startY + (height / 2f - startY) * t
                scaleX = 0.35f + 0.65f * t
                scaleY = scaleX
                rotationY = if (turn > 0.5f) 180f * (turn - 1f) else 180f * turn
                cameraDistance = 16f
                alpha = ((1f - progress()) / (1f - LEAVING)).coerceIn(0f, 1f)
            }
        }
    }
}

@Composable
private fun DevCardImage(@DrawableRes image: Int) {
    val shape = RoundedCornerShape(12.dp)
    Image(
        painterResource(image), null,
        Modifier.size(124.dp, 165.dp).clip(shape).border(2.dp, CARD_EDGE, shape), contentScale = ContentScale.Crop,
    )
}
