package app.dadsdiary.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewTest {
    @Test
    fun onlyAfterAnUpdateAndOnlyOnce() {
        assertFalse("new install", WhatsNew.shouldShow(setUpDone = false, seenVersion = 0))
        assertTrue("updated, not seen", WhatsNew.shouldShow(setUpDone = true, seenVersion = 0))
        assertFalse("already seen", WhatsNew.shouldShow(setUpDone = true, seenVersion = WhatsNew.VERSION))
        assertTrue("five items or fewer, so it fits", WhatsNew.ITEMS.size in 1..5)
    }
}
