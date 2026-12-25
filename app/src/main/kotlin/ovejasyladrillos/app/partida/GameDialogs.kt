package ovejasyladrillos.app.partida

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.R
import ovejasyladrillos.app.perfil.News
import ovejasyladrillos.app.perfil.PrizePicture
import ovejasyladrillos.app.perfil.label
import ovejasyladrillos.app.tutorial.LessonOffer
import ovejasyladrillos.core.places
import ovejasyladrillos.core.xp
import ovejasyladrillos.app.tablero.PLAYER_COLORS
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

/** Las cartas de desarrollo propias, y comprar otra. */
@Composable
internal fun CardsDialog(view: PlayerGameView, onDismiss: () -> Unit, onCard: (DevCard) -> Unit, play: (GameCommand) -> Unit) {
    val cards = (view.devCards + view.newDevCards).groupingBy { it }.eachCount()
    GameDialog("Cartas de desarrollo", onDismiss, border = Ui.Purple) {
        if (cards.isEmpty()) {
            Body("Todavía no tenés ninguna.", Ui.Faded)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for ((card, count) in cards) {
                    Column(
                        Modifier.width(104.dp).liftOnPress().clip(Ui.Shape).clickable(onClick = withClick { onCard(card) }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box {
                            Image(painterResource(card.image), null, Modifier.height(130.dp))
                            if (count > 1) CountBadge(count, Modifier.align(Alignment.TopEnd))
                        }
                        Text(
                            card.label, color = Color.White, fontWeight = FontWeight.Bold,
                            fontSize = 13.sp, lineHeight = 15.sp, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        val whyNot = when {
            view.devCardsLeft == 0 -> "No quedan cartas para comprar."
            view.activePlayer != view.player || view.phase != Phase.Turn || !view.hasRolled -> "Se compran en tu turno, después de tirar."
            !view.hand.covers(Rules.DEV_CARD_COST) -> "No te alcanza para comprar otra."
            else -> null
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CardsRow(Rules.DEV_CARD_COST)
            MainButton("Comprar", { play(GameCommand.BuyDevCard(view.player)) }, enabled = whyNot == null, color = Ui.Purple)
        }
        if (whyNot != null) Body(whyNot, Ui.Faded)
    }
}

@Composable
internal fun DiscardDialog(match: Match, names: List<String>, amount: Int, play: (GameCommand) -> Unit) {
    val view = match.view
    var cards by remember { mutableStateOf(ResourceCounts.NONE) }
    val chosen = cards.total.toInt()
    val who = if (view.activePlayer == view.player) "Sacaste" else "${names[view.activePlayer]} sacó"
    GameDialog("$who un 7", border = Ui.Red) {
        Body("Tenés ${view.hand.total} cartas: elegí $amount para descartar.")
        AnswerClock(match, "Si no elegís, se descarta al azar.")
        ResourcePicker(cards, max = { if (chosen < amount) view.hand[it] else cards[it] }, hand = view.hand) { cards = it }
        MainButton(
            "Descartar $chosen / $amount",
            { play(GameCommand.Discard(view.player, cards)) },
            Modifier.fillMaxWidth(),
            enabled = chosen == amount,
            color = Ui.Red,
        )
    }
}

/** Las acciones con fichas de Duelo en la isla, y cómo ganar más. */
@Composable
internal fun TokensDialog(view: PlayerGameView, names: List<String>, canAct: Boolean, onDismiss: () -> Unit, play: (GameCommand) -> Unit) {
    val me = view.player
    val rival = 1 - me
    val own = view.players[me]
    val cost = view.tokenActionCost(me)
    val whyNotPay = when {
        !canAct -> "Se usan en tu turno."
        view.hasUsedTokens -> "Ya usaste tu acción de este turno."
        own.tokens < cost -> "No te alcanzan las fichas."
        else -> null
    }
    val afterTaking = view.hand.total + minOf(Rules.FORCED_TRADE_CARDS, view.players[rival].handSize)
    GameDialog("Fichas de comercio", onDismiss) {
        Body("Tenés ${own.tokens}. Podés usar una acción por turno: cuesta 1, o 2 si vas ganando.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TokenAction(
                "Comercio forzado", "Le sacás 2 cartas al azar a ${names[rival]} y le das 2 tuyas.",
                whyNotPay ?: "No te quedarían 2 cartas para dar.".takeIf { afterTaking < Rules.FORCED_TRADE_CARDS },
                "Pagar $cost",
            ) { play(GameCommand.ForceTrade(me)) }
            TokenAction(
                "Ladrón al desierto", "Lo sacás de donde esté, sin robar.",
                whyNotPay ?: "Ya está en el desierto.".takeIf { view.robber == view.board.desert },
                "Pagar $cost",
            ) { play(GameCommand.SendRobberToDesert(me)) }
            TokenAction(
                "Descartar un Caballero", "Ganás ${Rules.TOKENS_FOR_KNIGHT} fichas. Podés perder el Gran Ejército.",
                when {
                    !canAct -> "Se descarta en tu turno."
                    view.hasDiscardedKnight -> "Ya descartaste uno en este turno."
                    own.playedKnights == 0 -> "No tenés Caballeros jugados."
                    else -> null
                },
                "Descartar", Ui.Green,
            ) { play(GameCommand.DiscardKnight(me)) }
        }
        Body("También ganás con tus poblados: 1 en la costa y 2 al lado del desierto.", Ui.Faded)
    }
}

/** Una acción con su botón, o por qué ahora no se puede. */
@Composable
private fun TokenAction(title: String, about: String, whyNot: String?, button: String, color: Color = Ui.Accent, onClick: () -> Unit) {
    Column(
        Modifier.width(210.dp).height(150.dp * LocalDensity.current.fontScale).background(Ui.PanelLight, Ui.Shape).border(1.dp, Ui.Line, Ui.Shape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 18.sp)
        Text(about, Modifier.weight(1f), color = Color.White, fontSize = 13.sp, lineHeight = 17.sp)
        if (whyNot != null) Text(whyNot, color = Ui.Faded, fontSize = 13.sp, lineHeight = 16.sp)
        else MainButton(button, onClick, Modifier.fillMaxWidth(), color = color)
    }
}

/** Después de sacar las cartas de un comercio forzado hay que elegir cuáles dar. */
@Composable
internal fun GiveCardsDialog(match: Match, names: List<String>, play: (GameCommand) -> Unit) {
    val view = match.view
    val rival = names[1 - view.player]
    val amount = Rules.FORCED_TRADE_CARDS
    var cards by remember { mutableStateOf(ResourceCounts.NONE) }
    val chosen = cards.total.toInt()
    GameDialog("Comercio forzado") {
        match.forcedCards?.let { taken ->
            Body(if (taken.isEmpty) "$rival no tenía cartas." else "Le sacaste ${taken.describe()} a $rival.")
        }
        Body("Elegí $amount cartas tuyas para darle.")
        ResourcePicker(cards, max = { if (chosen < amount) view.hand[it] else cards[it] }, hand = view.hand) { cards = it }
        MainButton("Dar $chosen / $amount", { play(GameCommand.GiveCards(view.player, cards)) }, Modifier.fillMaxWidth(), enabled = chosen == amount)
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
        card == DevCard.KNIGHT && !view.robberActive -> "Se juega cuando todos tengan 3 puntos: el ladrón todavía no actúa."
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
internal fun TradeDialog(
    view: PlayerGameView,
    names: List<String>,
    onDismiss: () -> Unit,
    play: (GameCommand) -> Unit,
    /** En el tutorial, lo que hay que ofrecer: lo demás no se puede tocar. */
    guide: LessonOffer? = null,
    allows: (GameCommand) -> Boolean = { true },
) {
    var withBank by remember { mutableStateOf(false) }
    GameDialog("Comerciar", onDismiss, header = {
        Choice("Con jugadores", !withBank, { withBank = false }, color = Ui.Blue)
        if (guide == null) {
            Spacer(Modifier.width(6.dp))
            Choice("Con la banca", withBank, { withBank = true }, color = Ui.Blue)
        }
    }) {
        if (withBank) BankTrade(view, play, allows) else PlayersTrade(view, names, play, guide, allows)
    }
}

@Composable
private fun PlayersTrade(
    view: PlayerGameView,
    names: List<String>,
    play: (GameCommand) -> Unit,
    guide: LessonOffer?,
    allows: (GameCommand) -> Boolean,
) {
    val rivals = view.players.indices - view.player
    var to by remember { mutableStateOf(rivals.toSet()) }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(guide?.text ?: "Para:", Modifier.weight(1f), color = if (guide != null) Ui.Accent else Ui.Faded, fontWeight = FontWeight.Bold)
        if (rivals.size == 1 || guide != null) Text(rivals.joinToString(" y ", if (guide != null) "Para " else "") { names[it] }, color = Color.White, fontWeight = FontWeight.Black)
        else for (rival in rivals) {
            Choice(names[rival], rival in to, { to = if (rival in to) to - rival else to + rival }, color = Ui.Blue)
        }
    }
    TermsPicker(view, ResourceCounts.NONE, ResourceCounts.NONE, guide) { give, get, valid ->
        val command = GameCommand.OfferTrade(view.player, give, get, to)
        val canSend = valid && to.isNotEmpty() && allows(command)
        MainButton(
            "Enviar oferta",
            { play(command) },
            Modifier.weight(1f).next(guide != null && canSend),
            enabled = canSend,
            color = Ui.Blue,
        )
    }
}

/** Lo que das y lo que pedís. Un mismo recurso no puede estar de los dos lados. */
@Composable
private fun TermsPicker(
    view: PlayerGameView,
    startGive: ResourceCounts,
    startGet: ResourceCounts,
    guide: LessonOffer? = null,
    actions: @Composable RowScope.(ResourceCounts, ResourceCounts, Boolean) -> Unit,
) {
    var give by remember { mutableStateOf(startGive) }
    var get by remember { mutableStateOf(startGet) }
    TermsSide("Doy", Ui.Red) {
        ResourcePicker(
            give,
            max = { if (guide != null) (if (it == guide.give) 1 else 0) else if (get[it] > 0) 0 else view.hand[it] },
            hand = view.hand,
            pointed = guide?.give?.takeIf { give.isEmpty },
        ) { give = it }
    }
    TermsSide("Pido", Ui.Green) {
        ResourcePicker(
            get,
            max = { if (guide != null) (if (it == guide.get) 1 else 0) else if (give[it] > 0) 0 else Rules.CARDS_PER_RESOURCE },
            pointed = guide?.get?.takeIf { !give.isEmpty && get.isEmpty },
        ) { get = it }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        actions(give, get, !give.isEmpty && !get.isEmpty)
    }
}

@Composable
private fun TermsSide(title: String, color: Color, content: @Composable () -> Unit) {
    Row(
        Modifier.background(color.copy(alpha = 0.2f), Ui.Shape).border(1.dp, color.copy(alpha = 0.6f), Ui.Shape).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title.uppercase(), Modifier.width(48.dp), color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
        content()
    }
}

@Composable
private fun BankTrade(view: PlayerGameView, play: (GameCommand) -> Unit, allows: (GameCommand) -> Boolean) {
    val me = view.player
    var give by remember { mutableStateOf<Resource?>(null) }
    var get by remember { mutableStateOf<Resource?>(null) }
    val payable = Resource.entries.filter { view.hand[it] >= view.bankRate(me, it) }
    if (!view.hand.isEmpty) Body("Tenés ${view.hand.describe()}", Ui.Accent)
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
    val command = give?.let { from -> get?.let { to -> GameCommand.TradeWithBank(me, from, view.bankRate(me, from), to) } }
    MainButton("Cambiar", { command?.let(play) }, enabled = command != null && allows(command))
}

/** Una propuesta que espera la respuesta de la persona. [rival] es el hilo de la negociación. */
@Composable
internal fun AnswerDialog(
    view: PlayerGameView,
    names: List<String>,
    offerId: Int,
    rival: Int,
    thread: TradeThread,
    said: Said? = null,
    clock: @Composable () -> Unit = {},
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
            // La ventana tapa las fichas: lo que dice va acá.
            if (said?.player == other) Quote(said, names)
            clock()
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TradeSide("Te da", gets, Ui.Green)
                TradeSide("Te pide", gives, Ui.Red)
            }
            val canPay = view.hand.covers(gives)
            Body(if (canPay) "Tenés ${view.hand.describe()}" else "No tenés lo que te pide", Ui.Faded)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MainButton("Rechazar", { play(GameCommand.RejectTrade(me, offerId, rival)) }, color = Ui.Red)
                if (thread.counterOffers < Rules.MAX_COUNTER_OFFERS && !view.hand.isEmpty) {
                    MainButton("Contraofertar", { countering = true }, primary = false)
                }
                MainButton("Aceptar", { play(GameCommand.AcceptTrade(me, offerId, rival)) }, enabled = canPay, color = Ui.Green)
            }
        }
    }
}

@Composable
private fun TradeSide(title: String, cards: ResourceCounts, color: Color) {
    Column(
        Modifier
            .widthIn(min = 170.dp)
            .background(color.copy(alpha = 0.2f), Ui.Shape)
            .border(1.dp, color.copy(alpha = 0.6f), Ui.Shape)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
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
        AnswerDialog(view, names, offer.id, countered.key, countered.value, play = play)
        return
    }
    GameDialog("Esperando respuesta") {
        val thinking = offer.threads.filterValues { !it.waitingForActive }.keys
        Body(thinking.joinToString(", ") { names[it] } + if (thinking.size == 1) " está pensando" else " están pensando")
        MainButton("Retirar la oferta", { play(GameCommand.WithdrawTrade(view.player, offer.id)) }, primary = false)
    }
}

@Composable
internal fun GameOverDialog(match: Match, names: List<String>, news: News?, onLeave: () -> Unit, onRematch: () -> Unit, rematchNote: String?) {
    val points = match.finalPoints ?: return
    val winner = checkNotNull(match.view.winner)
    val order = points.indices.sortedWith(compareByDescending<Int> { it == winner }.thenByDescending { points[it] })
    val places = places(points, winner)
    fun place(player: Int) = "${places[player]}.º" + match.ranking?.let { "  ·  +${it[player]} ranking" }.orEmpty()

    var factsOpen by remember { mutableStateOf(false) }
    val facts = match.facts
    if (factsOpen && facts != null) {
        FactsDialog(facts, names, onRematch) { factsOpen = false }
        return
    }
    val xp = match.result?.let { " +${it.xp} XP" }.orEmpty()
    GameDialog((if (winner == match.self) "¡Ganaste!" else "¡Ganó ${names[winner]}!") + xp) {
        // Van en el mismo lugar: las dos cosas no entran.
        if (rematchNote != null) Body(rematchNote) else if (news != null) NewsLine(news) else match.said?.let { Quote(it, names) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            // El primero en el medio. De a dos no hay tercero.
            for (player in listOfNotNull(order[1], order[0], order.getOrNull(2))) {
                PodiumStep(player, names[player], places[player], place(player), points[player])
            }
        }
        order.getOrNull(3)?.let { player ->
            Row(
                Modifier.width(470.dp).background(Ui.PanelLight, Ui.Shape).padding(horizontal = 14.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(place(player), color = Ui.Faded, fontWeight = FontWeight.Black)
                PlayerBadge(player, 20.dp)
                Text(names[player], Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
                Text("${points[player]} PV", color = Color.White, fontWeight = FontWeight.Black)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MainButton("Volver al inicio", onLeave, primary = false)
            MainButton("Datos curiosos", { factsOpen = true }, primary = false)
            MainButton("Revancha", onRematch)
        }
    }
}

/** El nivel y los logros nuevos, con sus premios. */
@Composable
private fun NewsLine(news: News) {
    val level = news.level?.let { "¡Subiste al nivel $it!" }
    val achievements = news.achievements.takeIf { it.isNotEmpty() }?.let { list ->
        (if (list.size == 1) "Logro nuevo: " else "Logros nuevos: ") + list.joinToString { it.label }
    }
    Row(
        Modifier.width(470.dp).background(Ui.Green.copy(alpha = 0.3f), Ui.Shape).border(1.5.dp, Ui.Green, Ui.Shape).padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (achievement in news.achievements) PrizePicture(achievement, 30.dp)
        Text(
            listOfNotNull(level, achievements).joinToString(" "), Modifier.weight(1f, fill = false),
            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.sp,
        )
    }
}

/** Lo que dice un rival, con su cara. */
@Composable
private fun Quote(said: Said, names: List<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(avatarAt(said.player, names[said.player])), null, Modifier.size(34.dp).clip(CircleShape))
        SpeechBubble(said.text)
    }
}

/** Oro, plata y bronce. */
internal fun placeColor(place: Int): Color = when (place) {
    1 -> Ui.Accent
    2 -> Ui.Faded
    else -> Color(0xFFC2410C)
}

@Composable
private fun PodiumStep(player: Int, name: String, place: Int, placeText: String, points: Int) {
    val height = when (place) {
        1 -> 86.dp
        2 -> 64.dp
        else -> 52.dp
    }
    val color = placeColor(place)
    Column(Modifier.width(150.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PlayerAvatar(player, name, if (place == 1) 60.dp else 48.dp)
        Text(name, color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp, lineHeight = 18.sp)
        Column(
            Modifier
                .fillMaxWidth()
                .height(height)
                .background(color.copy(alpha = 0.2f), Ui.Shape)
                .border(2.dp, color, Ui.Shape),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(placeText, color = Ui.Faded, fontWeight = FontWeight.Black, fontSize = 14.sp, lineHeight = 17.sp)
            Text("$points PV", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
        }
    }
}

@Composable
private fun PlayerAvatar(player: Int, name: String, size: Dp) {
    Box {
        Image(
            painterResource(avatarAt(player, name)),
            null,
            Modifier.size(size).clip(CircleShape).border(3.dp, PLAYER_COLORS[player], CircleShape),
        )
        PlayerBadge(player, 20.dp, Modifier.align(Alignment.BottomEnd))
    }
}
