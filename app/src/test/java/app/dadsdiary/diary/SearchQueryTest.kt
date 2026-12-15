package app.dadsdiary.diary

import app.dadsdiary.diary.SearchQuery.END
import app.dadsdiary.diary.SearchQuery.START
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchQueryTest {
    @Test
    fun wordsBecomePrefixTerms() {
        assertEquals("golf* bail*", SearchQuery.toFtsMatch("Golf  Bail"))
    }

    @Test
    fun punctuationAndFtsSyntaxAreIgnored() {
        assertEquals("pete* clark*", SearchQuery.toFtsMatch("\"Pete\" (Clark)!*"))
        assertEquals("cheese* or* toast*", SearchQuery.toFtsMatch("cheese OR toast"))
        assertEquals("nicht* mit*", SearchQuery.toFtsMatch("NICHT -mit"))
    }

    @Test
    fun numbersAndAccentsKept() {
        assertEquals("11ish*", SearchQuery.toFtsMatch("11ish"))
        assertEquals("café*", SearchQuery.toFtsMatch("Café"))
    }

    @Test
    fun nothingToSearch() {
        assertNull(SearchQuery.toFtsMatch(""))
        assertNull(SearchQuery.toFtsMatch("   / - ! "))
    }

    @Test
    fun snippetHighlightsParsed() {
        val h = SearchQuery.parseSnippet("…played ${START}golf$END with ${START}Dave$END\nlater…")
        assertEquals("…played golf with Dave later…", h.text)
        assertEquals(listOf(8..11, 18..21), h.highlights)
        assertEquals("golf", h.text.substring(h.highlights[0]))
        assertEquals("Dave", h.text.substring(h.highlights[1]))
    }

    @Test
    fun snippetWithoutHighlights() {
        val h = SearchQuery.parseSnippet("plain text")
        assertEquals("plain text", h.text)
        assertEquals(emptyList<IntRange>(), h.highlights)
    }

    @Test
    fun unmatchedMarkersAreDropped() {
        val h = SearchQuery.parseSnippet("a${END}b${START}c")
        assertEquals("abc", h.text)
        assertEquals(emptyList<IntRange>(), h.highlights)
    }
}
