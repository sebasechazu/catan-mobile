package ovejasyladrillos.app.perfil

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovejasyladrillos.app.partida.Match
import ovejasyladrillos.app.partida.ScreenBar
import ovejasyladrillos.app.partida.Section
import ovejasyladrillos.app.partida.Ui
import ovejasyladrillos.app.partida.hexagons
import ovejasyladrillos.app.partida.withClick
import ovejasyladrillos.app.tablero.playerPalette
import ovejasyladrillos.app.tablero.preferredColor

/** Cómo te ven en la partida. Cada cambio queda guardado enseguida. */
@Composable
internal fun ProfileScreen(profile: Profile, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(Ui.Bar)) {
        ScreenBar("Perfil", "Cerrar el perfil", onClose)
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .hexagons()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.weight(1f).background(Ui.Panel, Ui.Shape).border(1.dp, Ui.Line, Ui.Shape).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ProfileFace(96.dp)
                Text(Match.HUMAN, color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                Text(
                    "Jugás como invitado. Tu perfil queda en este celular.",
                    color = Ui.Faded, fontSize = 14.sp, lineHeight = 18.sp, textAlign = TextAlign.Center,
                )
            }
            Column(Modifier.weight(2.4f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Section("Avatar") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (avatar in Avatar.entries) {
                            Option(avatar.label, profile.avatar == avatar, { profile.avatar = avatar }, Modifier.weight(1f)) {
                                Image(painterResource(avatar.image), null, Modifier.size(58.dp).clip(CircleShape))
                            }
                        }
                    }
                }
                Section("Color preferido") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        playerPalette.choices.forEachIndexed { i, choice ->
                            Option(choice.label, profile.color == i, { profile.color = i }, Modifier.weight(1f)) {
                                Box(Modifier.size(38.dp).background(choice.color, CircleShape).border(2.dp, Color.White, CircleShape))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** La cara de la persona, con el borde de su color. */
@Composable
internal fun ProfileFace(size: Dp, modifier: Modifier = Modifier) = Image(
    painterResource(humanAvatar.image), null,
    modifier.size(size).clip(CircleShape).border(size / 24 + 1.dp, playerPalette.choices[preferredColor].color, CircleShape),
)

@Composable
private fun Option(name: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier, picture: @Composable () -> Unit) {
    Column(
        modifier
            .clip(Ui.Shape)
            .background(if (selected) Ui.Green else Ui.PanelLight)
            .border(1.5.dp, if (selected) Color.White else Ui.Line, Ui.Shape)
            .selectable(selected, onClick = withClick(onClick))
            .padding(vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        picture()
        Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1)
    }
}
