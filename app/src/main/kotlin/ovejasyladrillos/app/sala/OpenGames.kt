package ovejasyladrillos.app.sala

import ovejasyladrillos.app.partida.daysText
import ovejasyladrillos.app.partida.inWords
import ovejasyladrillos.core.HomeTask
import ovejasyladrillos.core.LobbyView

/** Una partida abierta, como se la muestra en el inicio. */
internal data class OpenGame(val game: LobbyView, val kind: Kind, val label: String, val detail: String, val action: String) {
    /** En el orden en que aparecen. */
    enum class Kind { MINE, LIVE, PAUSED, ROOM, WAITING, OVER }

    /** Si con una versión vencida de la app ya no se puede entrar. Una en vivo se termina igual, y una terminada se puede mirar. */
    val needsUpdate: Boolean
        get() = kind == Kind.MINE || kind == Kind.PAUSED || kind == Kind.WAITING

    val title: String
        get() = game.others.let { if (it.isEmpty()) "Tu sala" else "Con ${it.inWords()}" }
}

/** Los demás que la juegan, sin quien mira. */
internal val LobbyView.others: List<String>
    get() = seats.filterIndexed { i, _ -> i != you }.map { it.name }

/** Las partidas en las que está sentado y las salas que dejó [aside]: primero donde le toca, y en cada grupo la que vence antes. */
internal fun List<LobbyView>.openGames(aside: Set<String>, now: Long): List<OpenGame> =
    filter { it.you != null && (it.hasStarted || it.id in aside && it.expiresAt > now) }
        .map { it.toOpenGame(now) }
        .sortedWith(compareBy({ it.kind }, { it.game.turn?.endsAt ?: it.game.paused?.closesAt ?: it.game.expiresAt }))

private fun LobbyView.toOpenGame(now: Long): OpenGame {
    val pace = if (isByTurns) "Por turnos" else "En vivo"
    fun row(kind: OpenGame.Kind, label: String, action: String, vararg details: String?) =
        OpenGame(this, kind, label, (listOf(pace) + details.filterNotNull()).joinToString(" · "), action)

    val paused = paused
    val turn = turn
    val left = turn?.endsAt?.let { "Quedan ${leftText(it - now)}" }
    return when {
        !hasStarted -> row(OpenGame.Kind.ROOM, "Sala", "Entrar", "${seats.size} de $playerCount lugares", closingText(expiresAt - now))
        paused != null && paused.isProposed(now) -> row(OpenGame.Kind.PAUSED, "Pausada", "Entrar", "${paused.proposedBy} quiere seguirla")
        paused != null -> row(OpenGame.Kind.PAUSED, "Pausada", "Reanudar", "Se cierra en ${daysText(paused.closesAt - now)}")
        !isByTurns -> row(OpenGame.Kind.LIVE, "Jugando", "Volver", "$playerCount jugadores")
        else -> when (turn?.task) {
            HomeTask.PLAY -> row(OpenGame.Kind.MINE, "Es tu turno", "Jugar", left)
            HomeTask.DISCARD -> row(OpenGame.Kind.MINE, "Tenés que descartar", "Jugar", left)
            HomeTask.ANSWER -> row(OpenGame.Kind.MINE, "Te ofrecen un cambio", "Jugar", "Turno de ${turn.active}")
            HomeTask.WAIT, null -> row(OpenGame.Kind.WAITING, "Esperando", "Ver", turn?.active?.let { "Turno de $it" }, left)
            HomeTask.WATCH -> row(OpenGame.Kind.OVER, "La sigue la compu", "Mirar")
            HomeTask.OVER -> row(OpenGame.Kind.OVER, "Terminó", "Ver final")
        }
    }
}

/** "17 h 20 min" o "45 min". Redondea para arriba. */
internal fun leftText(left: Long): String {
    val minutes = ((left + 59_999) / 60_000).coerceAtLeast(1)
    return listOfNotNull("${minutes / 60} h".takeIf { minutes >= 60 }, "${minutes % 60} min".takeIf { minutes % 60 > 0 }).joinToString(" ")
}
