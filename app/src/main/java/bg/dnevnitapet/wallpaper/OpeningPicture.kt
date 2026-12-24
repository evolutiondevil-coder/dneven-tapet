package bg.dnevnitapet.wallpaper

/**
 * "Друга снимка при отваряне": the picture the app opens with. The phone's wallpaper stays as it is
 * (also while it is held) – only what the main screen shows first is different every time.
 */
object OpeningPicture {
    /** How many pictures are remembered as already shown. */
    const val REMEMBERED = 80

    /**
     * @param upcoming keys of the prepared pictures, in the order they will come.
     * @param past keys of earlier wallpapers (for when nothing new could be downloaded).
     * @param avoid the current wallpaper and the picture that was on the screen last.
     * @param shown pictures seen in the app before, the latest at the end.
     * @return a prepared picture not seen yet; else an earlier wallpaper not seen lately; else the
     * one seen longest ago; null when there is no other picture at all.
     */
    fun pick(upcoming: List<String>, past: List<String>, avoid: Set<String>, shown: List<String>): String? {
        val next = upcoming.filter { it !in avoid }
        val earlier = past.filter { it !in avoid }
        val seen = shown.toSet()
        return next.firstOrNull { it !in seen }
            ?: earlier.firstOrNull { it !in seen }
            ?: (next + earlier).distinct().minByOrNull { shown.lastIndexOf(it) }
    }

    /** How many prepared pictures are still new to the user (few = time to download more). */
    fun fresh(upcoming: List<String>, shown: List<String>): Int = shown.toSet().let { seen -> upcoming.count { it !in seen } }

    fun remember(shown: List<String>, key: String): List<String> = (shown.filter { it != key } + key).takeLast(REMEMBERED)
}
