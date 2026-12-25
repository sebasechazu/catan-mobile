package ovejasyladrillos.core

import kotlinx.serialization.Serializable

/** Las partidas de una persona y cuánta de esa experiencia todavía no se le acreditó. */
@Serializable
public data class PlayerProgress(val history: PlayerHistory = PlayerHistory(), val pendingXp: Int = 0) {
    /** La experiencia ya acreditada. */
    public val xp: Int
        get() = history.xp - pendingXp

    public val level: Level
        get() = Level.of(xp)
}

/** Lo que manda la app: lo jugado contra la compu sin cuenta, en [guest], y con la cuenta, en [games]. */
@Serializable
public data class ProgressUpload(val guest: List<FinishedGame> = emptyList(), val games: List<FinishedGame> = emptyList())

/**
 * Lo que el servidor sabe del progreso de una cuenta. Lo jugado contra la compu no lo puede comprobar: se acepta, pero
 * acredita hasta [DAILY_XP] por día. Lo que sobra espera en [pendingXp].
 */
@Serializable
public data class AccountProgress(
    val history: PlayerHistory = PlayerHistory(),
    val pendingXp: Int = 0,
    /** El último día en que se acreditó algo, y cuánto. */
    val creditDay: Long = 0,
    val creditedXp: Int = 0,
    /** Si ya entró lo de un invitado sin tope. Pasa una sola vez por cuenta. */
    val hadGuest: Boolean = false,
) {
    /** Suma lo que llega el día [today], sin repetir partidas, y acredita lo que se pueda. */
    public fun after(upload: ProgressUpload, today: Long): AccountProgress {
        val isFree = !hadGuest && upload.guest.isNotEmpty()
        val withGuest = history + PlayerHistory(upload.guest)
        val all = withGuest + PlayerHistory(upload.games)
        val waiting = pendingXp + all.xp - (if (isFree) withGuest else history).xp
        // Un reloj que atrasa no abre un día nuevo.
        val isNewDay = today > creditDay
        val used = if (isNewDay) 0 else creditedXp
        val credit = minOf(waiting, DAILY_XP - used)
        return AccountProgress(
            history = all,
            pendingXp = waiting - credit,
            creditDay = if (credit > 0 && isNewDay) today else creditDay,
            creditedXp = if (credit > 0) used + credit else creditedXp,
            hadGuest = hadGuest || isFree,
        )
    }

    public companion object {
        public const val DAILY_XP: Int = 200
    }
}
