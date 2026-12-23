package ovejasyladrillos.app.partida

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.R
import ovejasyladrillos.core.DevCard
import ovejasyladrillos.core.GameCommand
import ovejasyladrillos.core.Phase
import ovejasyladrillos.core.PlayerGameView
import ovejasyladrillos.core.Resource
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.Rules
import ovejasyladrillos.core.TradeOffer
import ovejasyladrillos.core.TradeThread
import ovejasyladrillos.core.bankRate

@Composable
internal fun BuildDialog(
    view: PlayerGameView,
    onDismiss: () -> Unit,
    onPiece: (Piece) -> Unit,
    play: (GameCommand) -> Unit,
) {
    GameDialog("Construir", onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (piece in Piece.entries) {
                val image = when (piece) {
                    Piece.ROAD -> R.drawable.pieza_camino
                    Piece.SETTLEMENT -> R.drawable.pieza_poblado
                    Piece.CITY -> R.drawable.pieza_ciudad
                }
                BuildOption(piece.label, image, piece.cost, view.whyNot(piece)) { onPiece(piece) }
            }
            val whyNot = when {
                view.devCardsLeft == 0 -> "No quedan"
                !view.hand.covers(Rules.DEV_CARD_COST) -> "Te faltan cartas"
                else -> null
            }
            BuildOption("Carta", R.drawable.carta_desarrollo_dorso, Rules.DEV_CARD_COST, whyNot) {
                play(GameCommand.BuyDevCard(view.player))
            }
        }
    }
}

@Composable
private fun BuildOption(name: String, image: Int, cost: ResourceCounts, whyNot: String?, onClick: () -> Unit) {
    Column(
        Modifier.width(150.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Image(painterResource(image), null, Modifier.size(64.dp))
        CardsRow(cost, 20.dp)
        MainButton(name, onClick, enabled = whyNot == null)
        Text(whyNot.orEmpty(), color = Ui.Faded, fontSize = 13.sp)
    }
}

@Composable
internal fun DiscardDialog(view: PlayerGameView, amount: Int, play: (GameCommand) -> Unit) {
    var cards by remember { mutableStateOf(ResourceCounts.NONE) }
    val missing = amount - cards.total.toInt()
    GameDialog("Salió un 7: descartá $amount cartas") {
        ResourcePicker(cards, max = { if (missing > 0) view.hand[it] else cards[it] }) { cards = it }
        Body("Tenés ${view.hand.describe()}", Ui.Faded)
        MainButton(
            if (missing == 0) "Descartar" else "Faltan $missing",
            { play(GameCommand.Discard(view.player, cards)) },
            enabled = missing == 0,
        )
    }
}

@Composable
internal fun CardDialog(view: PlayerGameView, card: DevCard, onDismiss: () -> Unit, play: (GameCommand) -> Unit) {
    val me = view.player
    var cards by remember { mutableStateOf(ResourceCounts.NONE) }
    val whyNot = when {
        card == DevCard.VICTORY_POINT -> "Vale 1 punto y nadie más la ve. No hace falta jugarla."
        view.activePlayer != me || view.phase != Phase.Turn -> "Se juega en tu turno."
        card !in view.devCards -> "La compraste recién: se puede jugar desde tu próximo turno."
        view.hasPlayedDevCard -> "Ya jugaste una carta en este turno."
        else -> null
    }
    GameDialog(card.label, onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(card.image), null, Modifier.height(150.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Body(
                    when (card) {
                        DevCard.KNIGHT -> "Mové al ladrón y robale una carta a alguien."
                        DevCard.ROAD_BUILDING -> "Poné 2 caminos gratis."
                        DevCard.YEAR_OF_PLENTY -> "Tomá 2 cartas de la banca."
                        DevCard.MONOPOLY -> "Elegí un recurso: todos te dan lo que tengan."
                        DevCard.VICTORY_POINT -> "Suma 1 punto."
                    },
                )
                if (whyNot != null) {
                    Body(whyNot, Ui.Faded)
                } else {
                    when (card) {
                        DevCard.KNIGHT -> MainButton("Jugar", { play(GameCommand.PlayKnight(me)) })
                        DevCard.ROAD_BUILDING -> MainButton("Jugar", { play(GameCommand.PlayRoadBuilding(me)) })
                        DevCard.YEAR_OF_PLENTY -> {
                            ResourcePicker(cards, max = { if (cards.total < 2) view.bank[it] else cards[it] }) { cards = it }
                            MainButton("Tomar", { play(GameCommand.PlayYearOfPlenty(me, cards)) }, enabled = cards.total == 2L)
                        }
                        DevCard.MONOPOLY -> {
                            ResourceChoice(cards.toCards().firstOrNull()) { cards = ResourceCounts.of(it) }
                            MainButton(
                                "Jugar",
                                { play(GameCommand.PlayMonopoly(me, cards.toCards().first())) },
                                enabled = !cards.isEmpty,
                            )
                        }
                        DevCard.VICTORY_POINT -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun ResourceChoice(selected: Resource?, onSelect: (Resource) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (resource in Resource.entries) {
            Choice(resource.label.replaceFirstChar(Char::uppercase), resource == selected, { onSelect(resource) })
        }
    }
}

@Composable
internal fun TradeDialog(view: PlayerGameView, names: List<String>, onDismiss: () -> Unit, play: (GameCommand) -> Unit) {
    var withBank by remember { mutableStateOf(false) }
    GameDialog("Comerciar", onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Con jugadores", !withBank, { withBank = false })
            Choice("Con la banca", withBank, { withBank = true })
        }
        if (withBank) BankTrade(view, play) else PlayersTrade(view, names, play)
    }
}

@Composable
private fun PlayersTrade(view: PlayerGameView, names: List<String>, play: (GameCommand) -> Unit) {
    val rivals = view.players.indices - view.player
    var to by remember { mutableStateOf(rivals.toSet()) }
    TermsPicker(view, ResourceCounts.NONE, ResourceCounts.NONE) { give, get, valid ->
        for (rival in rivals) {
            Choice(names[rival], rival in to, { to = if (rival in to) to - rival else to + rival })
        }
        MainButton(
            "Ofrecer",
            { play(GameCommand.OfferTrade(view.player, give, get, to)) },
            enabled = valid && to.isNotEmpty(),
        )
    }
}

/** Lo que das y lo que pedís. Un mismo recurso no puede estar de los dos lados. */
@Composable
private fun TermsPicker(
    view: PlayerGameView,
    startGive: ResourceCounts,
    startGet: ResourceCounts,
    actions: @Composable (ResourceCounts, ResourceCounts, Boolean) -> Unit,
) {
    var give by remember { mutableStateOf(startGive) }
    var get by remember { mutableStateOf(startGet) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Das", Modifier.width(44.dp), color = Color.White, fontWeight = FontWeight.Bold)
        ResourcePicker(give, max = { if (get[it] > 0) 0 else view.hand[it] }) { give = it }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Pedís", Modifier.width(44.dp), color = Color.White, fontWeight = FontWeight.Bold)
        ResourcePicker(get, max = { if (give[it] > 0) 0 else Rules.CARDS_PER_RESOURCE }) { get = it }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions(give, get, !give.isEmpty && !get.isEmpty) }
}

@Composable
private fun BankTrade(view: PlayerGameView, play: (GameCommand) -> Unit) {
    val me = view.player
    var give by remember { mutableStateOf<Resource?>(null) }
    var get by remember { mutableStateOf<Resource?>(null) }
    val payable = Resource.entries.filter { view.hand[it] >= view.bankRate(me, it) }
    if (payable.isEmpty()) {
        Body("No te alcanza para cambiar. Necesitás:")
        Body(Resource.entries.joinToString("   ") { "${view.bankRate(me, it)} ${it.label}" }, Ui.Faded)
        return
    }
    Body("Das", Ui.Faded)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (resource in payable) {
            Choice("${view.bankRate(me, resource)} ${resource.label}", give == resource, {
                give = resource
                if (get == resource) get = null
            })
        }
    }
    Body("Recibís", Ui.Faded)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (resource in Resource.entries) {
            if (resource != give && view.bank[resource] > 0) {
                Choice("1 ${resource.label}", get == resource, { get = resource })
            }
        }
    }
    MainButton("Cambiar", {
        val from = give
        val to = get
        if (from != null && to != null) play(GameCommand.TradeWithBank(me, from, view.bankRate(me, from), to))
    }, enabled = give != null && get != null)
}

/** Una propuesta que espera la respuesta de la persona. [rival] es el hilo de la negociación. */
@Composable
internal fun AnswerDialog(
    view: PlayerGameView,
    names: List<String>,
    offerId: Int,
    rival: Int,
    thread: TradeThread,
    play: (GameCommand) -> Unit,
) {
    val me = view.player
    val iAmActive = view.activePlayer == me
    val other = if (iAmActive) rival else view.activePlayer
    val gives = if (iAmActive) thread.terms.activeGives else thread.terms.activeGets
    val gets = if (iAmActive) thread.terms.activeGets else thread.terms.activeGives
    var countering by remember(thread) { mutableStateOf(false) }
    GameDialog(if (countering) "Tu contraoferta para ${names[other]}" else "${names[other]} te propone un cambio") {
        if (countering) {
            // Lo que ya no tengo no puede quedar puesto.
            val start = ResourceCounts.build { minOf(gives[it], view.hand[it]) }
            TermsPicker(view, start, gets) { give, get, valid ->
                MainButton("Volver", { countering = false }, primary = false)
                MainButton(
                    "Proponer",
                    { play(GameCommand.CounterTrade(me, offerId, rival, give, get)) },
                    enabled = valid,
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                TradeSide("Te da", gets)
                TradeSide("Te pide", gives)
            }
            val canPay = view.hand.covers(gives)
            Body(if (canPay) "Tenés ${view.hand.describe()}" else "No tenés lo que te pide", Ui.Faded)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MainButton("Rechazar", { play(GameCommand.RejectTrade(me, offerId, rival)) }, primary = false)
                if (thread.counterOffers < Rules.MAX_COUNTER_OFFERS && !view.hand.isEmpty) {
                    MainButton("Contraofertar", { countering = true }, primary = false)
                }
                MainButton("Aceptar", { play(GameCommand.AcceptTrade(me, offerId, rival)) }, enabled = canPay)
            }
        }
    }
}

@Composable
private fun TradeSide(title: String, cards: ResourceCounts) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Body(title, Ui.Faded)
        CardsRow(cards, 40.dp)
    }
}

/** La oferta propia mientras contestan, o la contraoferta de alguno. */
@Composable
internal fun OwnOfferDialog(view: PlayerGameView, names: List<String>, offer: TradeOffer, play: (GameCommand) -> Unit) {
    // Primero contestan todos: alguno puede aceptar la oferta como está.
    val countered = offer.threads.entries.firstOrNull { it.value.waitingForActive }
    if (countered != null && offer.threads.values.all { it.waitingForActive }) {
        AnswerDialog(view, names, offer.id, countered.key, countered.value, play)
        return
    }
    GameDialog("Esperando respuesta") {
        val thinking = offer.threads.filterValues { !it.waitingForActive }.keys
        Body(thinking.joinToString(", ") { names[it] } + if (thinking.size == 1) " está pensando" else " están pensando")
        MainButton("Retirar la oferta", { play(GameCommand.WithdrawTrade(view.player, offer.id)) }, primary = false)
    }
}

@Composable
internal fun GameOverDialog(match: Match, names: List<String>, onLeave: () -> Unit, onRematch: () -> Unit) {
    val points = match.finalPoints ?: return
    val winner = checkNotNull(match.view.winner)
    GameDialog(if (winner == match.human) "¡Ganaste!" else "Ganó ${names[winner]}") {
        val order = points.indices.sortedWith(compareByDescending<Int> { it == winner }.thenByDescending { points[it] })
        for (player in order) {
            // Dos con los mismos puntos comparten el puesto.
            val place = if (player == winner) 1 else 2 + points.indices.count { it != winner && points[it] > points[player] }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$place.º", Modifier.width(32.dp), color = Ui.Faded, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                PlayerBadge(player, 24.dp)
                Text(names[player], Modifier.width(130.dp), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("${points[player]} puntos", color = Ui.Accent, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MainButton("Volver al inicio", onLeave, primary = false)
            MainButton("Revancha", onRematch)
        }
    }
}
