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

    @Test
    fun golfSectionIsReadAndChecked() {
        val f = BackupFile.parse(
            """{"format":"dads-diary","version":2,"golf":{"handicap":18.4,
               "courses":[{"ref":"c1","name":"Oak Park","osm_id":"way/1","par":72,"course_rating":71.3,"slope":130,"my_rating":8}],
               "rounds":[{"course":"c1","date":"2026-06-01","score":90,"handicap":18.0}]}}""",
        )
        val g = f.golf!!
        assertEquals(18.4, g.handicap!!, 0.0)
        assertEquals(71.3, g.courses.single().courseRating!!, 0.0)
        assertEquals(8, g.courses.single().myRating)
        assertEquals(90, g.rounds.single().score)
        assertNull(BackupFile.parse(file("\"diary\":[]")).golf)

        assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse("""{"format":"dads-diary","version":2,"golf":{"courses":[],"rounds":[{"course":"c9","date":"2026-06-01","score":90}]}}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse("""{"format":"dads-diary","version":${BackupFile.VERSION + 1}}""")
        }
        // A pub's rating is 1 to 5 pints, or left out.
        assertEquals(3, BackupFile.parse("""{"format":"dads-diary","version":4,"pubs":[{"key":"a","name":"A","date":"2026-12-01","rating":3}]}""").pubs!!.single().rating)
        assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse("""{"format":"dads-diary","version":4,"pubs":[{"key":"a","name":"A","date":"2026-12-01","rating":6}]}""")
        }
        // A saying's "added" day is optional, but must be a date when there.
        val sayings = BackupFile.parse("""{"format":"dads-diary","version":4,"sayings":[{"text":"A"},{"text":"B","added":"2026-11-30"}]}""").sayings
        assertEquals(listOf(null, "2026-11-30"), sayings.map { it.added })
        assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse("""{"format":"dads-diary","version":4,"sayings":[{"text":"B","added":"30/11/2026"}]}""")
        }
    }

    @Test
    fun holeByHoleRounds() {
        val f = BackupFile.parse(
            """{"format":"dads-diary","version":3,"golf":{
               "courses":[{"ref":"c1","name":"Nine","hole_pars":[4,3,null]}],
               "rounds":[{"course":"c1","date":"2026-06-01","score":0,"hole_scores":[null,null,null]}]}}""",
        )
        assertEquals(listOf(4, 3, null), f.golf!!.courses.single().holePars)
        assertEquals(listOf<Int?>(null, null, null), f.golf!!.rounds.single().holeScores)
        // A plain round still needs a score.
        assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse("""{"format":"dads-diary","version":3,"golf":{"courses":[{"ref":"c1","name":"X"}],"rounds":[{"course":"c1","date":"2026-06-01","score":0}]}}""")
        }
    }

    @Test
    fun weatherIsReadAndChecked() {
        val f = BackupFile.parse(file(""""weather":[{"date":"2026-12-21","code":61,"high_c":9.1,"low_c":4.2,"rain_mm":3.4},{"date":"2026-12-20","code":3,"high_c":8,"low_c":2}]"""))
        assertEquals(BackupFile.WeatherItem("2026-12-21", 61, 9.1, 4.2, 3.4), f.weather!![0])
        assertNull(f.weather!![1].rainMm)
        assertNull("older files have none", BackupFile.parse(file(""""diary":[]""")).weather)
        assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse(file(""""weather":[{"date":"21/12/2026","code":61,"high_c":9,"low_c":4}]"""))
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupFile.parse(file(""""weather":[{"date":"2026-12-21","code":100,"high_c":9,"low_c":4}]"""))
        }
    }
}
