package app.dadsdiary.voice

import app.dadsdiary.voice.VoiceText.format
import app.dadsdiary.voice.VoiceText.join
import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceTextTest {
    @Test
    fun plainSpeechIsUnchanged() {
        assertEquals("went to the pool", format("went to the pool"))
    }

    @Test
    fun slashBecomesDadsSeparator() {
        assertEquals("up early / Work till 11ish / Home", format("up early slash work till 11ish slash home"))
        assertEquals("a / B", format("a forward slash b"))
        assertEquals("a / B", format("a/b"))
    }

    @Test
    fun punctuationCommands() {
        assertEquals("Hello, world. Next?", format("Hello comma world full stop next question mark"))
        assertEquals("wow!", format("wow exclamation mark"))
    }

    @Test
    fun lineBreaks() {
        assertEquals("one\nTwo", format("one new line two"))
        assertEquals("one\n\nTwo", format("one new paragraph two"))
        assertEquals("\n", format("new line"))
    }

    @Test
    fun commandsAreCaseInsensitive() {
        assertEquals("a / B", format("a Slash b"))
    }

    @Test
    fun wordsContainingCommandsAreLeftAlone() {
        assertEquals("slashed prices at the commander's", format("slashed prices at the commander's"))
    }

    @Test
    fun joinOntoEmptyCapitalises() {
        assertEquals("Went swimming", join("", "went swimming"))
        assertEquals("Went", join("", " / went"))
    }

    @Test
    fun joinAddsOneSpace() {
        assertEquals("Swim then golf", join("Swim", "then golf"))
        assertEquals("Swim then", join("Swim ", "then"))
    }

    @Test
    fun joinCapitalisesNewSentence() {
        assertEquals("Swim. Then golf", join("Swim.", "then golf"))
        assertEquals("Swim / Then golf", join("Swim /", "then golf"))
        assertEquals("Swim / Golf", join("Swim", format("slash golf")))
        assertEquals("Swim\nGolf", join("Swim\n", "golf"))
    }

    @Test
    fun joinPunctuationAndLineBreaksWithoutSpace() {
        assertEquals("Swim.", join("Swim", "."))
        assertEquals("Swim,", join("Swim", ","))
        assertEquals("Swim\n", join("Swim", "\n"))
    }

    @Test
    fun midSentenceStaysLowerCase() {
        assertEquals("I went to the pool", join("I went", "to the pool"))
    }
}
