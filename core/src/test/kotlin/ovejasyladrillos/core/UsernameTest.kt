package ovejasyladrillos.core

import kotlin.test.Test
import kotlin.test.assertEquals

class UsernameTest {
    @Test
    fun `de 3 a 15 letras, numeros o guion bajo`() {
        val good = listOf("ana", "Beto_99", "___", "a".repeat(15))
        val bad = listOf("", "an", "a".repeat(16), "ana ", "ana beto", "ana-b", "ana/b", "áná", "ana\n", "аna")
        assertEquals(good, (good + bad).filter(Username::isValid))
    }

    @Test
    fun `las mayusculas no hacen otro nombre`() = assertEquals(Username.key("ana_1"), Username.key("ANA_1"))
}
