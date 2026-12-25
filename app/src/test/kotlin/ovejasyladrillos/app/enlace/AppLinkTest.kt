package ovejasyladrillos.app.enlace

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppLinkTest {
    @Test
    fun `lo que se comparte se vuelve a leer igual`() {
        for (link in listOf(AppLink.Room("ABCDefgh23456789"), AppLink.Friend("ABCDefgh23456789"))) {
            assertEquals(link, AppLink.parse(link.url))
            // WhatsApp y otras apps le agregan cosas.
            assertEquals(link, AppLink.parse(link.url + "/?fbclid=x"))
        }
    }

    @Test
    fun `lo que no es del juego no se abre`() {
        for (url in listOf(
            null, "", "https://ovejas-y-ladrillos.web.app/", "https://ovejas-y-ladrillos.web.app/sala/", "https://ovejas-y-ladrillos.web.app/sala/../me",
            "https://ovejas-y-ladrillos.web.app/otra/ABCDefgh23456789", "https://ovejas-y-ladrillosXweb.app/sala/ABCDefgh23456789",
            "https://otro.com/https://ovejas-y-ladrillos.web.app/sala/ABCDefgh23456789",
        )) assertNull(AppLink.parse(url), url)
    }
}
