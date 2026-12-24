package ovejasyladrillos.app.partida

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.annotation.RawRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ovejasyladrillos.app.R
import ovejasyladrillos.app.tablero.LANDING_TIME
import ovejasyladrillos.app.tablero.LIGHT_TIME
import ovejasyladrillos.app.tablero.ROBBER_TIME
import ovejasyladrillos.app.tablero.ROLL_TIME
import ovejasyladrillos.core.GameEvent

/** Lo que tarda en armarse la pieza antes de empezar a caer, medido en un celular. */
private const val PREPARE_TIME = 190L

/** [millis] es lo que se espera antes del siguiente, cuando una jugada tiene varios. [wait], lo que se espera para que suene. */
enum class Sound(@param:RawRes val file: Int, val millis: Long, val wait: Long = 0) {
    CLICK(R.raw.click, 0),
    DICE(R.raw.dados, ROLL_TIME.toLong()),
    COLLECT(R.raw.cobrar_recursos, 400),
    HARVEST(R.raw.cobrar_recursos, 400, wait = LIGHT_TIME.toLong()),
    SEVEN(R.raw.siete, 800),
    DISCARD(R.raw.descarte, 350),
    ROBBER(R.raw.mover_ladron, ROBBER_TIME.toLong()),
    STEAL(R.raw.robo, 400),
    WOOD(R.raw.construir_madera, 400, wait = PREPARE_TIME + LANDING_TIME),
    STONE(R.raw.construir_piedra, 700, wait = PREPARE_TIME + LANDING_TIME),
    CARD(R.raw.carta_desarrollo, SHOW_TIME.toLong()),
    TRADE(R.raw.comercio, 400),
    TURN(R.raw.terminar_turno, 350),
    VICTORY(R.raw.victoria, 0),
}

/** Lo que suena con cada cosa que pasa, en orden. */
val GameEvent.sounds: List<Sound>
    get() = when (this) {
        is GameEvent.DiceRolled -> if (roll.sum == 7) listOf(Sound.DICE, Sound.SEVEN) else listOf(Sound.DICE)
        is GameEvent.ResourcesProduced -> if (gains.isEmpty()) emptyList() else listOf(Sound.HARVEST)
        is GameEvent.YearOfPlentyTaken, is GameEvent.MonopolyTaken, is GameEvent.TokensGained -> listOf(Sound.COLLECT)
        is GameEvent.CardsDiscarded -> listOf(Sound.DISCARD)
        is GameEvent.RobberMoved -> listOf(Sound.ROBBER)
        is GameEvent.CardStolen -> listOf(Sound.STEAL)
        is GameEvent.SettlementBuilt, is GameEvent.RoadBuilt,
        is GameEvent.NeutralSettlementPlaced, is GameEvent.NeutralRoadPlaced,
        -> listOf(Sound.WOOD)
        is GameEvent.CityBuilt -> listOf(Sound.STONE)
        is GameEvent.DevCardBought, is GameEvent.DevCardPlayed -> listOf(Sound.CARD)
        is GameEvent.BankTraded, is GameEvent.TradeCompleted,
        is GameEvent.ForcedTradeTaken, is GameEvent.ForcedTradeGiven,
        -> listOf(Sound.TRADE)
        is GameEvent.TurnStarted -> listOf(Sound.TURN)
        is GameEvent.GameWon -> listOf(Sound.VICTORY)
        is GameEvent.DiscardRequired,
        is GameEvent.TradeOffered,
        is GameEvent.TradeCountered,
        is GameEvent.TradeRejected,
        is GameEvent.TradeClosed,
        is GameEvent.LongestRoadChanged,
        is GameEvent.LargestArmyChanged,
        is GameEvent.SevenIgnored,
        is GameEvent.RobberActivated,
        is GameEvent.RollRepeated,
        is GameEvent.TokensPaid,
        is GameEvent.KnightDiscarded,
        -> emptyList()
    }

/** Los efectos de sonido. Si están apagados, queda guardado para la próxima vez. */
class Sounds(context: Context, private val scope: CoroutineScope) {
    private val settings = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ids = Sound.entries.associateWith { pool.load(context, it.file, 1) }

    var isOn by mutableStateOf(settings.getBoolean(KEY, true))
        private set

    fun toggle() {
        isOn = !isOn
        settings.edit().putBoolean(KEY, isOn).apply()
        if (isOn) play(Sound.CLICK) else pool.autoPause()
    }

    fun play(sound: Sound) {
        if (isOn) pool.play(ids.getValue(sound), 1f, 1f, 1, 0, 1f)
    }

    /** Uno atrás del otro. */
    fun play(sounds: List<Sound>) {
        scope.launch {
            for (sound in sounds) {
                delay(sound.wait)
                play(sound)
                delay(sound.millis)
            }
        }
    }

    fun release() = pool.release()

    private companion object {
        const val KEY = "sonido"
    }
}

/** Nada fuera de la app, por ejemplo en una vista previa. */
val LocalSounds = staticCompositionLocalOf<Sounds?> { null }
