package bg.dnevnitapet.art

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtTextTest {
    @Test
    fun machineTextLeavesTheTitle() {
        assertEquals(
            "A Sunday on La Grande Jatte",
            ArtText.title("A Sunday on La Grande Jatte -- 1884 label QS:Lfr,\"Un dimanche après-midi à l'Île de la Grande Jatte\" label QS:Len,\"A Sunday on La Grande Jatte\""),
        )
        assertEquals("The Starry Night", ArtText.title("The Starry Night"))
        assertEquals("Mona Lisa", ArtText.title("\"Mona Lisa\""))
        assertEquals("Impression, Sunrise", ArtText.title("Impression, Sunrise, 1872"))
    }

    @Test
    fun aTitleInSeveralLanguagesKeepsTheEnglishOne() {
        // With the machine text, without it, and only in another language.
        assertEquals(
            "The Birth of Venus",
            ArtText.titleFromHtml(
                "<div>Polish: <i>Narodziny Wenus</i></div><i>The Birth of Venus</i><div style=\"display: none;\">title QS:P1476,pl:&quot;Narodziny Wenus&quot;</div>" +
                    "<div style=\"display: none;\">label QS:Lpl,&quot;Narodziny Wenus&quot;</div><div style=\"display: none;\">label QS:Len,&quot;The Birth of Venus&quot;</div>",
            ),
        )
        assertEquals("The Birth of Venus", ArtText.titleFromHtml("<b>Polish:</b> <i>Narodziny Wenus</i> <i>The Birth of Venus</i>"))
        assertEquals("The Milkmaid", ArtText.titleFromHtml("<b>Dutch: Het melkmeisje</b><br><b>English:</b> <i>The Milkmaid</i>"))
        assertEquals("Het melkmeisje", ArtText.titleFromHtml("<b>Dutch:</b> <i>Het melkmeisje</i>"))
        assertEquals("The Starry Night", ArtText.titleFromHtml("<i>The <b>Starry</b> Night</i>"))
        assertEquals("The Kiss (Der Kuß)", ArtText.titleFromHtml("<div class=\"fn\">\n<div style=\"font-weight:bold;display:inline-block;\">The Kiss (Der Kuß)</div></div>"))
        // A colon in a real title is not a language.
        assertEquals("Venice: The Dogana", ArtText.titleFromHtml("Venice: The Dogana"))
        // Kept from an earlier version, cut in the middle of the machine text.
        assertEquals("The Birth of Venus", ArtText.title("Polish: Narodziny Wenus The Birth of Venus title QS:P1476,pl:\"Narodziny Wenus\" label QS:Lpl,\"Narod"))
        assertEquals(true, ArtText.mixed("Polish: Narodziny Wenus The Birth of Venus"))
        assertEquals(false, ArtText.mixed("Venice: The Dogana"))
    }

    @Test
    fun datesAreShort() {
        assertEquals("1884–1886", ArtText.date("between 1884 and 1886 date QS:P571,+1884-00-00T00:00:00Z/9,P1319,+1884-00-00T00:00:00Z/9", true))
        assertEquals("ок. 1665", ArtText.date("circa 1665", true))
        assertEquals("c. 1665", ArtText.date("circa 1665", false))
        assertEquals("1889", ArtText.date("1889-06-01", true))
        assertEquals("1503–1519", ArtText.date("1503-1519", true))
        assertEquals("1872", ArtText.date("1872", true))
    }

    @Test
    fun artistAndStoryLoseTheMachineText() {
        assertEquals("Georges Seurat", ArtText.artist("Georges Seurat (1859–1891) label QS:Len,\"Georges Seurat\""))
        assertEquals(
            "Painting by Georges Seurat. Art Institute of Chicago.",
            ArtText.story("Painting by Georges Seurat. label QS:Len,\"x\" Art Institute of Chicago."),
        )
    }
}
