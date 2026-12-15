package app.dadsdiary.today

import app.dadsdiary.data.DiaryStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

private class FakeStore(initial: Map<LocalDate, String> = emptyMap()) : DiaryStore {
    val data = initial.toMutableMap()
    val saves = mutableListOf<Pair<LocalDate, String>>()
    var failNextSave = false
    var saveGate: CompletableDeferred<Unit>? = null

    override suspend fun load(date: LocalDate) = data[date] ?: ""
    override suspend fun save(date: LocalDate, text: String) {
        saveGate?.await()
        if (failNextSave) {
            failNextSave = false
            throw RuntimeException("disk full")
        }
        saves += date to text
        if (text.isBlank()) data.remove(date) else data[date] = text
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class EntryEditorTest {
    private val day1 = LocalDate.of(2026, 12, 14)
    private val day2 = LocalDate.of(2026, 12, 15)

    /** Lets all pending work, including debounced saves, run. (advanceUntilIdle skips backgroundScope.) */
    private fun TestScope.settle() {
        advanceTimeBy(10_000)
        runCurrent()
    }

    private fun TestScope.editor(store: FakeStore, start: LocalDate = day1) =
        EntryEditor(backgroundScope, store, start, debounceMillis = 1_000).also { runCurrent() }

    @Test
    fun loadsExistingText() = runTest {
        val e = editor(FakeStore(mapOf(day1 to "Swim then golf")))
        assertEquals("Swim then golf", e.state.value.text)
        assertFalse(e.state.value.loading)
        assertEquals(SaveStatus.Saved, e.state.value.status)
    }

    @Test
    fun savesAfterTypingStopsNotOnEveryKey() = runTest {
        val store = FakeStore()
        val e = editor(store)
        e.onTextChange("H")
        advanceTimeBy(500)
        e.onTextChange("Hi")
        advanceTimeBy(500)
        e.onTextChange("Hi Dad")
        assertEquals(SaveStatus.Unsaved, e.state.value.status)
        advanceTimeBy(999); runCurrent()
        assertTrue(store.saves.isEmpty())
        advanceTimeBy(2); runCurrent()
        assertEquals(listOf(day1 to "Hi Dad"), store.saves)
        assertEquals(SaveStatus.Saved, e.state.value.status)
    }

    @Test
    fun flushSavesStraightAway() = runTest {
        val store = FakeStore()
        val e = editor(store)
        e.onTextChange("Pressed home")
        e.flush(); runCurrent()
        assertEquals(listOf(day1 to "Pressed home"), store.saves)
        settle()
        assertEquals("debounced save must not repeat it", 1, store.saves.size)
    }

    @Test
    fun flushWithNothingChangedWritesNothing() = runTest {
        val store = FakeStore(mapOf(day1 to "x"))
        val e = editor(store)
        e.flush(); settle()
        assertTrue(store.saves.isEmpty())
    }

    @Test
    fun switchingDaySavesThenLoads() = runTest {
        val store = FakeStore(mapOf(day2 to "Tuesday entry"))
        val e = editor(store)
        e.onTextChange("Monday entry")
        e.open(day2); runCurrent()
        assertEquals(listOf(day1 to "Monday entry"), store.saves)
        assertEquals(day2, e.state.value.date)
        assertEquals("Tuesday entry", e.state.value.text)
        e.open(day1); runCurrent()
        assertEquals("Monday entry", e.state.value.text)
    }

    @Test
    fun typingIsIgnoredWhileLoading() = runTest {
        val store = FakeStore(mapOf(day2 to "Tuesday"))
        val e = editor(store)
        e.open(day2) // not run yet: still loading
        assertTrue(e.state.value.loading)
        e.onTextChange("lost keystroke")
        runCurrent()
        assertEquals("Tuesday", e.state.value.text)
        assertTrue(store.saves.isEmpty())
    }

    @Test
    fun clearingTextSavesBlank() = runTest {
        val store = FakeStore(mapOf(day1 to "oops"))
        val e = editor(store)
        e.onTextChange("")
        settle()
        assertEquals(listOf(day1 to ""), store.saves)
        assertFalse(store.data.containsKey(day1))
    }

    @Test
    fun failedSaveIsReportedAndRetried() = runTest {
        val store = FakeStore().apply { failNextSave = true }
        val e = editor(store)
        e.onTextChange("Important")
        settle()
        assertEquals(SaveStatus.Failed, e.state.value.status)
        assertTrue(store.saves.isEmpty())
        e.flush(); settle()
        assertEquals(listOf(day1 to "Important"), store.saves)
        assertEquals(SaveStatus.Saved, e.state.value.status)
    }

    @Test
    fun typingDuringASaveIsNotLost() = runTest {
        val store = FakeStore()
        val e = editor(store)
        e.onTextChange("First")
        val gate = CompletableDeferred<Unit>().also { store.saveGate = it }
        e.flush(); runCurrent() // save of "First" is now blocked inside the store
        assertEquals(SaveStatus.Saving, e.state.value.status)
        e.onTextChange("First and more")
        gate.complete(Unit); runCurrent()
        assertEquals("still has newer text to save", SaveStatus.Unsaved, e.state.value.status)
        settle()
        assertEquals(listOf(day1 to "First", day1 to "First and more"), store.saves)
        assertEquals(SaveStatus.Saved, e.state.value.status)
    }

    @Test
    fun reloadPicksUpOutsideChanges() = runTest {
        val store = FakeStore(mapOf(day1 to "old"))
        val e = editor(store)
        store.data[day1] = "imported"
        e.reload(); runCurrent()
        assertEquals("imported", e.state.value.text)
    }
}
