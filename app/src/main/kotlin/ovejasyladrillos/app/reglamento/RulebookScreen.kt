package ovejasyladrillos.app.reglamento

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.Nunito
import ovejasyladrillos.app.PixelifySans
import ovejasyladrillos.app.R
import ovejasyladrillos.app.partida.CardsRow
import ovejasyladrillos.app.partida.Icon
import ovejasyladrillos.app.partida.IconButton
import ovejasyladrillos.app.partida.Label
import ovejasyladrillos.app.partida.Piece
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.app.partida.withClick
import ovejasyladrillos.core.ResourceCounts
import ovejasyladrillos.core.Rules

/** Abre el reglamento. Falta donde no se puede abrir. */
internal val LocalOpenRules = compositionLocalOf<(() -> Unit)?> { null }

/** El botón que abre el reglamento. */
@Composable
internal fun RulesButton() {
    val open = LocalOpenRules.current ?: return
    IconButton(R.drawable.icono_reglamento, "Abrir el reglamento", open)
}

/** El reglamento: las partes a la izquierda y la elegida a la derecha, que siempre entra entera. */
@Composable
internal fun RulebookScreen(onClose: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf(RULEBOOK.first().title) }
    val focus = LocalFocusManager.current
    val found = remember(query) { RULEBOOK.matching(query) }
    val shown = found.firstOrNull { it.title == chosen } ?: found.firstOrNull()
    BackHandler(onBack = onClose)

    // El teclado tapa lo de abajo, sin achicar la pantalla.
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    Column(
        Modifier
            .fillMaxSize()
            .background(Ui.Bar)
            // Lo que se toca acá no llega a la partida.
            .clickable(remember { MutableInteractionSource() }, indication = null) { focus.clearFocus() },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .padding(horizontal = 16.dp)
                .height(58.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(R.drawable.icono_izquierda, "Cerrar el reglamento", withClick(onClose))
            Text("Reglamento", color = Ui.Accent, fontFamily = PixelifySans, fontWeight = FontWeight.Bold, fontSize = 28.sp, maxLines = 1)
            Spacer(Modifier.weight(1f))
            SearchField(query, { query = it }, focus::clearFocus)
        }
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF0C2A42))
                .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (shown == null) {
                Text(
                    "No hay nada sobre “${query.trim()}”. Probá con otra palabra.",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                )
                return@Row
            }
            Column(Modifier.width(318.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (pair in found.chunked(2)) {
                    // Que cada una mida siempre lo mismo, haya las que haya.
                    Row(Modifier.fillMaxWidth().height(41.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (section in pair) {
                            SectionTab(section.title, section == shown) {
                                chosen = section.title
                                focus.clearFocus()
                            }
                        }
                        if (pair.size < 2) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Ui.Panel, Ui.Shape)
                    .border(1.dp, Ui.Line, Ui.Shape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Label(shown.title)
                if (shown.showsCosts) Costs()
                for (rule in shown.rules) {
                    Text(rule.marked(query), color = Color.White, fontSize = 14.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    BasicTextField(
        query,
        onChange,
        Modifier.width(250.dp).height(42.dp).semantics { contentDescription = "Buscar en el reglamento" },
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 15.sp),
        cursorBrush = SolidColor(Ui.Accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onDone() }),
    ) { field ->
        Row(
            Modifier.background(Ui.PanelLight, Ui.Shape).border(1.dp, Ui.Line, Ui.Shape).padding(start = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(R.drawable.icono_buscar, 18.dp, Ui.Faded)
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Buscar", color = Ui.Faded, fontSize = 15.sp)
                field()
            }
            if (query.isNotEmpty()) {
                Box(
                    Modifier.size(42.dp).clip(Ui.Shape).clickable(onClick = withClick { onChange("") }),
                    contentAlignment = Alignment.Center,
                ) { Icon(R.drawable.icono_cerrar, 16.dp, description = "Borrar la búsqueda") }
            }
        }
    }
}

@Composable
private fun RowScope.SectionTab(title: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(Ui.Shape)
            .background(if (selected) Ui.Accent else Ui.PanelLight)
            .border(1.dp, Ui.Line, Ui.Shape)
            .selectable(selected, onClick = withClick(onClick))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            title, color = if (selected) Ui.Ink else Color.White, fontWeight = FontWeight.Black,
            fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Lo que cuesta cada cosa, con sus dibujos. */
@Composable
private fun ColumnScope.Costs() {
    val costs = listOf(
        Triple("Camino", Piece.ROAD.cost, null),
        Triple("Poblado", Piece.SETTLEMENT.cost, "1 PV"),
        Triple("Ciudad", Piece.CITY.cost, "2 PV"),
        Triple("Desarrollo", Rules.DEV_CARD_COST, null),
    )
    val images = listOf(Piece.ROAD.image, Piece.SETTLEMENT.image, Piece.CITY.image, R.drawable.carta_desarrollo_dorso)
    for (row in costs.zip(images).chunked(2)) {
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((cost, image) in row) Cost(cost.first, cost.second, cost.third, image)
        }
    }
}

@Composable
private fun RowScope.Cost(name: String, cards: ResourceCounts, points: String?, image: Int) {
    Column(
        Modifier.weight(1f).fillMaxHeight().background(Ui.PanelLight, Ui.Shape).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(painterResource(image), null, Modifier.size(34.dp))
            Text(name, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp, maxLines = 1)
            if (points != null) Text(points, color = Ui.Accent, fontWeight = FontWeight.Black, fontSize = 14.sp)
        }
        CardsRow(cards, 28.dp)
    }
}

/** La regla con su comienzo en negrita y lo buscado marcado. */
private fun Rule.marked(query: String): AnnotatedString = buildAnnotatedString {
    append("$lead $text")
    addStyle(SpanStyle(color = Ui.Accent, fontWeight = FontWeight.Black), 0, lead.length)
    for (match in matchesIn("$lead $text", query)) {
        addStyle(SpanStyle(background = Ui.Accent, color = Ui.Ink), match.first, match.last + 1)
    }
}
