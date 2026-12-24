package ovejasyladrillos.app

import android.content.SharedPreferences
import java.lang.reflect.Proxy

/** Las preferencias del celular, en memoria: lo guardado va a [saved]. */
internal fun fakePreferences(saved: MutableMap<String, Any?>): SharedPreferences {
    lateinit var editor: SharedPreferences.Editor
    editor = fake { name, args ->
        if (name.startsWith("put")) saved[args[0] as String] = args[1]
        if (name == "apply") null else editor
    }
    return fake { name, args -> if (name == "edit") editor else saved.getOrDefault(args[0] as String, args[1]) }
}

private inline fun <reified T> fake(crossinline answer: (String, Array<Any?>) -> Any?): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
        answer(method.name, args ?: emptyArray())
    } as T
