package app.dadsdiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupFileTest {
    private fun file(body: String) = """{"format":"dads-diary","version":1,$body}"""

    @Test
    fun parsesAllSections() {
        val f = BackupFile.parse(
            file(
                """
                "exported_at":"2026-12-15T10:00:00Z",
                "diary":[{"date":"2020-01-02","text":"Swim / golf"}],
                "swims":[{"date":"2020-01-02","metres":1150,"lengths":46,"pool_metres":25},
                         {"date":"2020-01-03","metres":500}],
                "sayings":[{"text":"Close the door"}],
                "something_new":"ignored"
                """,
            ),
        )
        assertEquals(listOf(BackupFile.DiaryItem("2020-01-02", "Swim / golf")), f.diary)
        assertEquals(46, f.swims[0].lengths)
        assertEquals(25, f.swims[0].poolMetres)
        assertNull(f.swims[1].lengths)
        assertEquals("Close the door", f.sayings.single().text)
    }

    @Test
    fun missingSectionsAreEmpty() {
        val f = BackupFile.parse(file(""""diary":[]"""))
        assertEquals(0, f.swims.size)
        assertEquals(0, f.sayings.size)
    }

    @Test
    fun rejectsOtherJson() {
        assertThrows(IllegalArgumentException::class.java) { BackupFile.parse("""{"hello":1}""") }
        assertThrows(IllegalArgumentException::class.java) { BackupFile.parse("not json") }
        assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse("""{"format":"other","version":1}""")
        }
    }

    @Test
    fun rejectsNewerVersion() {
        val e = assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse("""{"format":"dads-diary","version":99}""")
        }
        assertEquals("This file was made by a newer version of the app.", e.message)
    }

    @Test
    fun rejectsBadData() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse(file(""""diary":[{"date":"02/01/2020","text":"x"}]"""))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse(file(""""swims":[{"date":"2020-01-02","metres":0}]"""))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse(file(""""diary":[{"date":"2020-01-02","text":"a"},{"date":"2020-01-02","text":"b"}]"""))
        }
    }
}
