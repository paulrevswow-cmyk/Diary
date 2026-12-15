package app.dadsdiary.voice

/**
 * Turns what the speech recogniser heard into diary text, and joins it onto
 * what's already written.
 *
 * Spoken commands: "slash" → " / " (Dad separates events with it),
 * "new line", "new paragraph", "full stop", "comma", "question mark",
 * "exclamation mark".
 */
object VoiceText {
    private val commands = listOf(
        Regex("""\bnew paragraph\b""", RegexOption.IGNORE_CASE) to "\n\n",
        Regex("""\bnew line\b""", RegexOption.IGNORE_CASE) to "\n",
        Regex("""\b(forward )?slash\b""", RegexOption.IGNORE_CASE) to "/",
        Regex("""\bfull stop\b""", RegexOption.IGNORE_CASE) to ".",
        Regex("""\bcomma\b""", RegexOption.IGNORE_CASE) to ",",
        Regex("""\bquestion mark\b""", RegexOption.IGNORE_CASE) to "?",
        Regex("""\bexclamation mark\b""", RegexOption.IGNORE_CASE) to "!",
    )

    /** Applies spoken commands and tidies spacing within one stretch of speech. */
    fun format(heard: String): String {
        var s = heard
        for ((pattern, replacement) in commands) s = pattern.replace(s, replacement)
        s = s.replace(Regex("""[ \t]*/[ \t]*"""), " / ")          // " / " with single spaces
        s = s.replace(Regex("""[ \t]+([.,?!])"""), "$1")            // no space before punctuation
        s = s.replace(Regex("""([.,?!])(?=[^\s.,?!/])"""), "$1 ")  // one space after it
        s = s.replace(Regex("""[ \t]*\n[ \t]*"""), "\n")            // no spaces around line breaks
        s = s.replace(Regex("""[ \t]{2,}"""), " ")
        s = capitaliseAfterBreaks(s)
        // Leading/trailing spaces are dropped, but line breaks at the ends are kept.
        return s.trim(' ', '\t')
    }

    /** Joins [addition] (already formatted) onto [existing] with sensible spacing and capitals. */
    fun join(existing: String, addition: String): String {
        if (addition.isEmpty()) return existing
        if (existing.isEmpty()) return capitaliseFirst(addition.trimStart(' ', '/').trimStart())
        val last = existing.last()
        val first = addition.first()
        val needsSpace = !last.isWhitespace() && first != '\n' && first !in ".,?!" && first != ' '
        val startsSentence = startsSentence(existing)
        val add = if (startsSentence) capitaliseFirst(addition) else addition
        return existing + (if (needsSpace) " " else "") + add
    }

    private fun startsSentence(existing: String): Boolean {
        val t = existing.trimEnd(' ', '\t')
        return t.isEmpty() || t.last() in ".?!/\n"
    }

    private fun capitaliseFirst(s: String): String {
        val i = s.indexOfFirst { it.isLetter() }
        if (i < 0) return s
        // Only if the letter starts the text (allowing leading spaces/line breaks).
        if (s.substring(0, i).any { !it.isWhitespace() }) return s
        return s.substring(0, i) + s[i].uppercaseChar() + s.substring(i + 1)
    }

    private fun capitaliseAfterBreaks(s: String): String =
        Regex("""([.?!/\n]\s*)(\p{Ll})""").replace(s) { it.groupValues[1] + it.groupValues[2].uppercase() }
}
