package ovejasyladrillos.app.avisos

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import ovejasyladrillos.app.MainActivity
import ovejasyladrillos.app.R
import ovejasyladrillos.app.cuenta.FirebaseIdentity
import ovejasyladrillos.app.enlace.AppLink
import ovejasyladrillos.core.Notice
import ovejasyladrillos.core.NoticeKind

/** Recibe los avisos del servidor, también con la app cerrada. */
class NoticeReceiver : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) = receive(message.data[Notice.KEY])

    /** Firebase cambia el identificador del celular cada tanto. Corre fuera del hilo de la pantalla. */
    override fun onNewToken(token: String) {
        val identity = FirebaseIdentity.create(this) ?: return
        val uid = identity.uid ?: return
        runBlocking {
            runCatching { Devices.create(this@NoticeReceiver).renew(uid, identity.token(), token) }.onFailure { Log.w("Avisos", "No se pudo anotar el celular", it) }
        }
    }
}

internal fun Context.receive(text: String?) {
    val notice = parseNotice(text) ?: return
    // Pudo haber salido de la cuenta sin internet.
    if (FirebaseIdentity.create(this)?.uid == null || !Watching.now.needs(notice)) return
    show(notice)
}

/** Si se le puede avisar. Antes de Android 13 no hacía falta permiso. */
internal val Context.canNotify: Boolean
    get() = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

internal fun Context.clearNotices() = NotificationManagerCompat.from(this).cancelAll()

@SuppressLint("MissingPermission")
private fun Context.show(notice: Notice) {
    if (!canNotify) return
    val isInvitation = notice.kind == NoticeKind.INVITE || notice.kind == NoticeKind.RESUME
    val channel = if (isInvitation) "invitaciones" else "turnos"
    val manager = NotificationManagerCompat.from(this)
    // Cada uno se puede apagar por separado en los ajustes de Android.
    manager.createNotificationChannel(NotificationChannel(channel, if (isInvitation) "Invitaciones" else "Cuando te toca", NotificationManager.IMPORTANCE_HIGH))
    val now = System.currentTimeMillis()
    // El mismo camino que un link: abre la partida, o la sala con la invitación.
    val open = Intent(Intent.ACTION_VIEW, AppLink.Room(notice.id).url.toUri(), this, MainActivity::class.java)
    val text = notice.body(now)
    val built = NotificationCompat.Builder(this, channel)
        .setSmallIcon(R.drawable.icono_notificacion)
        .setColor(0xFFB45309.toInt())
        .setContentTitle(notice.title)
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        .setAutoCancel(true)
        // Que lo vuelvan a invitar no hace sonar el celular otra vez.
        .setOnlyAlertOnce(isInvitation)
        // Si el reloj del celular adelanta, igual se ve un rato.
        .apply { notice.endsAt?.let { setTimeoutAfter((it - now).coerceAtLeast(MIN_LIFE)) } }
        .build()
    // Uno por partida: el nuevo reemplaza al anterior.
    manager.notify(notice.id, 0, built)
}

private const val MIN_LIFE = 60_000L
