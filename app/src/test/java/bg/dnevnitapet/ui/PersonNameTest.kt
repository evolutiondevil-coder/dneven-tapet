package bg.dnevnitapet.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PersonNameTest {
    @Test
    fun `names are kept tidy`() {
        assertEquals("Иван", PersonName.clean("  иван "))
        assertEquals("Анна-Мария", PersonName.clean("анна-мария"))
        assertEquals("Мария Луиза", PersonName.clean("мария   луиза"))
        assertEquals("O'Neil", PersonName.clean("o'Neil"))
        // The rest of the word stays as it was written.
        assertEquals("McKay", PersonName.clean("McKay"))
    }

    @Test
    fun `only a name gets through`() {
        assertEquals("", PersonName.clean("   "))
        assertEquals("", PersonName.clean("123 !?"))
        assertEquals("", PersonName.clean("- '"))
        assertEquals("Иван", PersonName.clean("Иван😀5\n"))
        assertEquals(PersonName.MAX, PersonName.typing("а".repeat(60)).length)
    }

    @Test
    fun `the greeting calls by name`() {
        assertEquals("Добър ден, Иван", Greeting.named("Добър ден", "Иван"))
        assertEquals("Добър ден", Greeting.named("Добър ден", ""))
    }
}
