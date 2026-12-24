package bg.dnevnitapet.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningPictureTest {
    @Test
    fun `a prepared picture that was not seen comes first`() {
        assertEquals("b", OpeningPicture.pick(listOf("a", "b", "c"), listOf("h"), setOf("now"), listOf("a")))
        // Never the wallpaper itself, nor the picture that was just on the screen.
        assertEquals("c", OpeningPicture.pick(listOf("now", "b", "c"), emptyList(), setOf("now", "b"), emptyList()))
    }

    @Test
    fun `without new pictures an earlier wallpaper, then the one seen longest ago`() {
        assertEquals("h1", OpeningPicture.pick(listOf("a"), listOf("h1", "h2"), setOf("now"), listOf("a")))
        assertEquals("h1", OpeningPicture.pick(listOf("a"), listOf("h1"), setOf("now"), listOf("h1", "a")))
    }

    @Test
    fun `with no other picture the current one stays`() {
        assertNull(OpeningPicture.pick(emptyList(), emptyList(), setOf("now"), emptyList()))
        assertNull(OpeningPicture.pick(listOf("now"), listOf("now"), setOf("now"), emptyList()))
    }

    /** The wallpaper is held and there is no internet: the same few pictures, but a different one every time. */
    @Test
    fun `while the change is held every opening differs from the last`() {
        val queue = listOf("a", "b", "c", "d", "e")
        var shown = emptyList<String>()
        var last = "now"
        val met = mutableSetOf<String>()
        repeat(60) {
            val key = OpeningPicture.pick(queue, emptyList(), setOf("now", last), shown)!!
            assertNotEquals(last, key)
            assertNotEquals("now", key)
            shown = OpeningPicture.remember(shown, key)
            last = key
            met += key
        }
        assertEquals(queue.toSet(), met)
    }

    @Test
    fun `what was shown is remembered once and not forever`() {
        var shown = emptyList<String>()
        repeat(200) { shown = OpeningPicture.remember(shown, "k$it") }
        assertEquals(OpeningPicture.REMEMBERED, shown.size)
        assertEquals(listOf("b", "a"), OpeningPicture.remember(listOf("a", "b"), "a"))
        assertEquals(1, OpeningPicture.fresh(listOf("a", "b"), listOf("a")))
        assertTrue(OpeningPicture.fresh(emptyList(), listOf("a")) == 0)
    }
}
