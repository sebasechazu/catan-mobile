package ovejasyladrillos.app.reglamento

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RulebookTest {
    private fun titles(query: String) = RULEBOOK.matching(query).map { it.title }

    @Test
    fun `estan todas las partes que se pueden jugar`() {
        assertEquals(RULEBOOK.size, RULEBOOK.map { it.title }.toSet().size)
        assertTrue(RULEBOOK.map { it.title }.containsAll(listOf("Duelo en la isla", "Fichas de comercio", "Reglas caseras")))
        val rules = RULEBOOK.first { it.title == "Reglas caseras" }.rules.map { it.lead }
        assertEquals(listOf("Ladrón amigable.", "Sin ladrón al principio.", "Mazo de 36."), rules)
    }

    @Test
    fun `sin escribir nada se ven todas, en orden`() {
        assertEquals(RULEBOOK, RULEBOOK.matching(""))
        assertEquals(RULEBOOK, RULEBOOK.matching("   "))
    }

    @Test
    fun `busca sin importar tildes, mayusculas ni plurales`() {
        assertEquals(titles("ladrón"), titles("LADRON"))
        assertEquals("El 7 y el ladrón", titles("ladron").first())
        assertTrue("Comercio" in titles("puertos"))
        assertEquals("Gran Ejército", titles("ejercito").first())
    }

    @Test
    fun `tienen que estar todas las palabras`() {
        assertTrue("Reglas caseras" in titles("ladrón amigable"))
        assertTrue("El 7 y el ladrón" !in titles("ladrón amigable"))
    }

    @Test
    fun `encuentra por otros nombres`() {
        assertEquals("Costos", titles("trigo").single())
        assertEquals("Costos", titles("ladrillo").single())
    }

    @Test
    fun `lo que no esta no encuentra nada`() {
        assertEquals(emptyList(), titles("dragón"))
        assertEquals(emptyList(), titles("(*["))
    }

    @Test
    fun `marca lo buscado en su lugar aunque lleve tilde`() {
        val text = "El ladrón y otro Ladrón"
        assertEquals(listOf("ladrón", "Ladrón"), matchesIn(text, "ladron").map(text::substring))
        assertEquals(emptyList(), matchesIn(text, ""))
    }
}
