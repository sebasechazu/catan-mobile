package ovejasyladrillos.app.sala

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen
import ovejasyladrillos.app.BuildConfig
import ovejasyladrillos.app.cuenta.FirebaseIdentity
import ovejasyladrillos.app.cuenta.ServerClock
import ovejasyladrillos.core.Presence

/** Quién está conectado a una sala, o a la partida que salió de ella. */
fun interface PresenceFeed {
    /** Mientras se escucha, [name] figura conectado. Da lo de cada persona, por nombre. */
    fun watch(room: String, name: String): Flow<Map<String, Presence>>
}

/** Las reglas de Realtime Database dejan escribir solo lo propio y leer solo las salas donde se está. */
class RealtimePresence private constructor(private val db: FirebaseDatabase) : PresenceFeed {
    override fun watch(room: String, name: String): Flow<Map<String, Presence>> = callbackFlow {
        val everyone = db.getReference("presence/$room")
        val me = everyone.child(name)
        val lastSeen = me.child("lastSeenAt")
        var mine: DatabaseReference? = null
        // Cada vez que vuelve internet. La conexión anterior ya la borró el servidor.
        val online = listener({ close(it) }) { found ->
            if (found.getValue(Boolean::class.java) != true) return@listener
            val connection = me.child("connections").push()
            mine = connection
            // Primero lo que hay que hacer si se corta: después podría no llegar.
            connection.onDisconnect().removeValue()
            lastSeen.onDisconnect().setValue(ServerValue.TIMESTAMP)
            connection.setValue(true).addOnFailureListener { close(it) }
        }
        val people = listener({ close(it) }) { found ->
            trySend(found.children.associate { person -> person.key!! to person.read() })
        }
        val state = db.getReference(".info/connected")
        state.addValueEventListener(online)
        everyone.addValueEventListener(people)
        awaitClose {
            state.removeEventListener(online)
            everyone.removeEventListener(people)
            mine?.let {
                me.updateChildren(mapOf("connections/${it.key}" to null, "lastSeenAt" to ServerValue.TIMESTAMP))
                it.onDisconnect().cancel()
                lastSeen.onDisconnect().cancel()
            }
        }
    }.retryWhen { error, _ ->
        // Al entrar, el servidor puede no haber llegado a anotarlo en la sala.
        Log.w("Presencia", "No se pudo avisar", error)
        delay(RETRY)
        true
    }

    private fun listener(onError: (Throwable) -> Unit, onData: (DataSnapshot) -> Unit) = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) = onData(snapshot)
        override fun onCancelled(error: DatabaseError) = onError(error.toException())
    }

    private fun DataSnapshot.read() = Presence(
        connections = child("connections").children.associate { it.key!! to true },
        lastSeenAt = child("lastSeenAt").getValue(Long::class.java),
    )

    companion object {
        private const val RETRY = 2_000L
        private const val URL = "https://ovejas-y-ladrillos-default-rtdb.firebaseio.com"

        /** Null si la app se compiló sin google-services.json. */
        fun create(context: Context): RealtimePresence? {
            val db = FirebaseDatabase.getInstance(FirebaseIdentity.firebaseApp(context) ?: return null, URL)
            if (BuildConfig.EMULATORS) db.useEmulator("localhost", 9000)
            return RealtimePresence(db)
        }
    }
}

/** De [others], quiénes no están. Mientras no se sabe, nadie falta. */
internal fun Map<String, Presence>?.away(others: List<String>, now: Long): Set<String> =
    if (this == null) emptySet() else others.filterTo(mutableSetOf()) { (this[it] ?: Presence()).isAway(now) }

/** Avisa que [me] está en [room] mientras esto se ve, y dice quiénes de [others] no están. */
@Composable
internal fun PresenceFeed?.away(room: String, me: String, others: List<String>, clock: ServerClock): Set<String> {
    val lifecycle = LocalLifecycleOwner.current
    val people by produceState<Map<String, Presence>?>(null, this, room, me) {
        if (this@away == null) return@produceState
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Lo de antes de salir de la app ya es viejo.
            value = null
            watch(room, me).collect { value = it }
        }
    }
    // Los 30 segundos se cumplen sin que llegue nada nuevo.
    val away by produceState(emptySet<String>(), people, others) {
        while (true) {
            value = people.away(others, clock.time())
            delay(1_000)
        }
    }
    return away
}
