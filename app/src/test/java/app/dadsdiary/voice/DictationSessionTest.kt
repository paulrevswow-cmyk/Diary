package app.dadsdiary.voice

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeEngine(override var isAvailable: Boolean = true) : SpeechEngine {
    lateinit var callbacks: SpeechListener
    var starts = 0
    var cancels = 0
    var destroyed = false
    override fun setListener(listener: SpeechListener) { callbacks = listener }
    override fun start() { starts++ }
    override fun cancel() { cancels++ }
    override fun destroy() { destroyed = true }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DictationSessionTest {
    private val engine = FakeEngine()
    private val texts = mutableListOf<String>()
    private val last get() = texts.last()

    private fun TestScope.session() = DictationSession(engine, backgroundScope, { texts += it })

    @Test
    fun partialWordsShowLiveThenFinalReplacesThem() = runTest {
        val s = session()
        s.start("Up early")
        assertEquals(1, engine.starts)
        assertTrue(s.state.value.listening)
        engine.callbacks.onPartial("went to")
        assertEquals("Up early went to", last)
        engine.callbacks.onPartial("went to the pool")
        assertEquals("Up early went to the pool", last)
        engine.callbacks.onFinal("went to the pool")
        assertEquals("Up early went to the pool", last)
        assertEquals("restarts for the next sentence", 2, engine.starts)
    }

    @Test
    fun severalSentencesWithVoiceCommands() = runTest {
        val s = session()
        s.start("")
        engine.callbacks.onFinal("up early slash work till 11")
        engine.callbacks.onFinal("slash home and shower")
        engine.callbacks.onFinal("new line tea")
        assertEquals("Up early / Work till 11 / Home and shower\nTea", last)
        assertTrue(s.state.value.listening)
    }

    @Test
    fun stopKeepsWordsAlreadyHeard() = runTest {
        val s = session()
        s.start("Swim")
        engine.callbacks.onPartial("forty lengths")
        s.stop()
        assertEquals("Swim forty lengths", last)
        assertFalse(s.state.value.listening)
        assertEquals(1, engine.cancels)
        // Late results after stopping are ignored.
        engine.callbacks.onFinal("forty lengths again")
        assertEquals("Swim forty lengths", last)
        assertEquals(1, engine.starts)
    }

    @Test
    fun silenceRestartsThenStopsByItself() = runTest {
        val s = session()
        s.start("x")
        engine.callbacks.onError(SpeechEngine.Failure.NoSpeech)
        engine.callbacks.onError(SpeechEngine.Failure.NoSpeech)
        assertTrue(s.state.value.listening)
        assertEquals(3, engine.starts)
        engine.callbacks.onError(SpeechEngine.Failure.NoSpeech)
        assertFalse(s.state.value.listening)
        assertTrue(s.state.value.stoppedForSilence)
        assertNull(s.state.value.error)
        assertEquals(3, engine.starts)
    }

    @Test
    fun speakingResetsTheSilenceCount() = runTest {
        val s = session()
        s.start("")
        repeat(5) {
            engine.callbacks.onError(SpeechEngine.Failure.NoSpeech)
            engine.callbacks.onSpeechStarted()
        }
        assertTrue(s.state.value.listening)
    }

    @Test
    fun emptyFinalCountsAsSilence() = runTest {
        val s = session()
        s.start("a")
        repeat(3) { engine.callbacks.onFinal("") }
        assertFalse(s.state.value.listening)
        assertEquals("a", last)
    }

    @Test
    fun emptyFinalAfterPartialKeepsThePartial() = runTest {
        val s = session()
        s.start("")
        engine.callbacks.onPartial("golf")
        engine.callbacks.onFinal("")
        assertEquals("Golf", last)
    }

    @Test
    fun busyRetriesAfterAPause() = runTest {
        val s = session()
        s.start("")
        engine.callbacks.onError(SpeechEngine.Failure.Busy)
        assertEquals(1, engine.starts)
        advanceTimeBy(401); runCurrent()
        assertEquals(2, engine.starts)
        assertTrue(s.state.value.listening)
    }

    @Test
    fun endlessBusyGivesUp() = runTest {
        val s = session()
        s.start("")
        repeat(6) {
            engine.callbacks.onError(SpeechEngine.Failure.Busy)
            advanceTimeBy(401); runCurrent()
        }
        assertFalse(s.state.value.listening)
        assertEquals(DictationError.Other, s.state.value.error)
    }

    @Test
    fun networkErrorStopsWithMessageButKeepsText() = runTest {
        val s = session()
        s.start("Pool")
        engine.callbacks.onPartial("was cold")
        engine.callbacks.onError(SpeechEngine.Failure.Network)
        assertEquals("Pool was cold", last)
        assertFalse(s.state.value.listening)
        assertEquals(DictationError.Network, s.state.value.error)
        s.clearError()
        assertNull(s.state.value.error)
    }

    @Test
    fun notAvailable() = runTest {
        engine.isAvailable = false
        val s = session()
        s.start("")
        assertEquals(0, engine.starts)
        assertEquals(DictationError.NotAvailable, s.state.value.error)
    }

    @Test
    fun levelIsClamped() = runTest {
        val s = session()
        s.start("")
        engine.callbacks.onLevel(3f)
        assertEquals(1f, s.state.value.level)
        engine.callbacks.onLevel(-1f)
        assertEquals(0f, s.state.value.level)
    }

    @Test
    fun destroyReleasesEngine() = runTest {
        val s = session()
        s.start("")
        s.destroy()
        assertTrue(engine.destroyed)
        assertFalse(s.state.value.listening)
    }
}
