package app.dadsdiary.diary

/** Search text helpers. Plain Kotlin so they can be unit tested. */
object SearchQuery {
    /** Markers SQLite puts around matching words in snippets: characters that never appear in typed text. */
    const val START = "\u0001"
    const val END = "\u0002"

    private val word = Regex("""[\p{L}\p{N}]+""")

    /** The words in what Dad typed, lower-cased, ignoring punctuation. */
    fun words(typed: String): List<String> = word.findAll(typed.lowercase()).map { it.value }.toList()

    /**
     * Turns typed text into an FTS expression: every word must appear, and the last
     * one can be the start of a word, so "golf bail" finds "Baildon".
     * Earlier words also match as prefixes ("swim" finds "swimming").
     * Returns null when there's nothing to search for.
     */
    fun toFtsMatch(typed: String): String? {
        val w = words(typed)
        if (w.isEmpty()) return null
        // Lower-case words can't be FTS operators (those are upper-case AND/OR/NOT/NEAR).
        return w.joinToString(" ") { "$it*" }
    }

    /** A snippet from SQLite with the marker characters removed, and where the highlights were. */
    data class Highlighted(val text: String, val highlights: List<IntRange>)

    fun parseSnippet(snippet: String): Highlighted {
        val out = StringBuilder()
        val ranges = mutableListOf<IntRange>()
        var start = -1
        for (c in snippet) {
            when (c.toString()) {
                START -> start = out.length
                END -> {
                    if (start in 0 until out.length) ranges += start until out.length
                    start = -1
                }
                else -> out.append(if (c == '\n') ' ' else c)
            }
        }
        return Highlighted(out.toString(), ranges)
    }
}
