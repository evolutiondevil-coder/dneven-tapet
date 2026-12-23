package bg.dnevnitapet.archive

import bg.dnevnitapet.model.Candidate
import bg.dnevnitapet.model.Category
import bg.dnevnitapet.sources.CategoryClassifier
import bg.dnevnitapet.sources.label
import java.text.Normalizer

/** Search and filters of the archive. Pure logic, unit-tested. */
object ArchiveSearch {
    private val ACCENTS = Regex("\\p{Mn}+")
    private val SPACES = Regex("\\s+")

    data class Query(
        val text: String = "",
        val category: Category? = null,
        val color: String? = null,
        val country: String? = null,
        val source: String? = null,
        val year: Int? = null,
    ) {
        /** The words to look for, ready for comparing (worked out once, not for every picture). */
        val words: List<String> by lazy { normalize(text).split(SPACES).filter { it.length >= 2 } }

        val isEmpty get() = text.isBlank() && category == null && color == null && country == null && source == null && year == null
    }

    fun category(c: Candidate): Category? = c.category ?: CategoryClassifier.classify(c)

    /** The country of a place: the last part of "Hamnøya, Lofoten, Norway" (without brackets). */
    fun country(c: Candidate): String {
        val place = c.location.substringBefore('(').trim().trimEnd(',', '.')
        if (!place.contains(',')) return ""
        return place.substringAfterLast(',').trim()
    }

    fun year(e: ArchiveEntry): Int? =
        e.candidate.date.take(4).toIntOrNull()
            ?: e.shownAt.takeIf { it > 0 }?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).year }

    /** Lower case, no accents ("Hamnøya" finds "hamnoya"), so typing is forgiving. */
    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(ACCENTS, "")
            .replace('ø', 'o').replace('æ', 'a').replace('ß', 's')

    /**
     * Every word of the search must be found in the title, place, story, category or country —
     * in the original or in Bulgarian ([translations]: original → Bulgarian).
     */
    fun matches(e: ArchiveEntry, q: Query, translations: Map<String, String>): Boolean =
        Index(listOf(e), translations).find(q).isNotEmpty()

    /**
     * The archive ready for searching: each picture's texts are put together once, at the first
     * search, and not again at every letter typed.
     */
    class Index(private val entries: List<ArchiveEntry>, private val translations: Map<String, String>) {
        private val texts = arrayOfNulls<String>(entries.size)

        /** [step] is called for every picture (to stop a search that is not wanted any more). */
        fun find(q: Query, step: () -> Unit = {}): List<ArchiveEntry> = entries.filterIndexed { i, e ->
            step()
            passes(e, q) && (q.words.isEmpty() || (texts[i] ?: text(e).also { texts[i] = it }).let { t -> q.words.all { it in t } })
        }

        private fun text(e: ArchiveEntry): String {
            val c = e.candidate
            val country = country(c)
            return normalize(
                listOf(
                    c.title, c.location, c.description, country,
                    translations[c.title.trim()].orEmpty(), translations[c.location.trim()].orEmpty(), translations[country].orEmpty(),
                    category(c)?.label.orEmpty(),
                ).joinToString(" "),
            )
        }
    }

    /** The filters (everything but the words). */
    private fun passes(e: ArchiveEntry, q: Query): Boolean {
        val c = e.candidate
        return (q.category == null || category(c) == q.category) &&
            (q.color == null || e.color == q.color) &&
            (q.country == null || country(c) == q.country) &&
            (q.source == null || c.sourceId == q.source) &&
            (q.year == null || year(e) == q.year)
    }

    /** Countries in the archive, the most frequent first. */
    fun countries(entries: List<ArchiveEntry>): List<String> =
        entries.map { country(it.candidate) }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

    fun years(entries: List<ArchiveEntry>): List<Int> = entries.mapNotNull { year(it) }.distinct().sortedDescending()

    fun sources(entries: List<ArchiveEntry>): List<String> = entries.map { it.candidate.sourceId }.distinct()
}
