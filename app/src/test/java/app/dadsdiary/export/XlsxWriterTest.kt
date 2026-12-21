package app.dadsdiary.export

import app.dadsdiary.data.BackupFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipInputStream

class XlsxWriterTest {
    private fun unzip(bytes: ByteArray): Map<String, String> {
        val out = mutableMapOf<String, String>()
        ZipInputStream(bytes.inputStream()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                out[e.name] = z.readBytes().decodeToString()
            }
        }
        return out
    }

    @Test
    fun columnNames() {
        assertEquals(listOf("A", "B", "Z", "AA", "AB", "ZZ", "AAA"), listOf(0, 1, 25, 26, 27, 701, 702).map(XlsxWriter::columnName))
    }

    @Test
    fun escapesXmlAndDropsControlCharacters() {
        assertEquals("Fish &amp; chips &lt;3 &quot;yes&quot;\nok", XlsxWriter.escape("Fish & chips <3 \"yes\"\u0001\nok"))
    }

    private val sample = BackupFile(
        format = BackupFile.FORMAT, version = 1,
        diary = listOf(
            BackupFile.DiaryItem("2025-06-12", "Pint in the Wellington / Fish & chips"),
            BackupFile.DiaryItem("2017-08-02", "First entry\nsecond line"),
        ),
        swims = listOf(
            BackupFile.SwimItem("2017-08-02", 500),
            BackupFile.SwimItem("2017-09-04", 1150, 46, 25),
            BackupFile.SwimItem("2018-01-01", 1000),
        ),
        sayings = listOf(BackupFile.SayingItem("Close the car door")),
    )

    @Test
    fun writesAValidLookingWorkbook() {
        val bytes = ByteArrayOutputStream().also { XlsxWriter.write(DiaryWorkbook.sheets(sample), it) }.toByteArray()
        val files = unzip(bytes)
        assertEquals(
            setOf(
                "[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/_rels/workbook.xml.rels", "xl/styles.xml",
                "xl/worksheets/sheet1.xml", "xl/worksheets/sheet2.xml", "xl/worksheets/sheet3.xml",
            ),
            files.keys,
        )
        assertTrue(files.getValue("xl/workbook.xml").contains("""name="Ste P Sayings""""))
        val diary = files.getValue("xl/worksheets/sheet1.xml")
        // 2 August 2017 is Excel day 42949; oldest entry first.
        assertTrue(diary.contains("<c r=\"A2\" s=\"1\"><v>42949</v></c>"))
        assertTrue(diary.contains("Wednesday"))
        assertTrue(diary.contains("Fish &amp; chips"))
        val exercise = files.getValue("xl/worksheets/sheet2.xml")
        assertTrue(exercise.contains("<v>1150</v>"))
        assertTrue(exercise.contains("2017 total"))
        assertTrue(exercise.contains("<v>1650</v>")) // 2017 total
        assertTrue(exercise.contains("<v>2650</v>")) // grand total

        // Kept for checking by hand, e.g. with Python's openpyxl.
        File("build/test-xlsx").mkdirs()
        File("build/test-xlsx/sample.xlsx").writeBytes(bytes)
    }

    @Test
    fun golfSheets() {
        val data = sample.copy(
            golf = BackupFile.GolfSection(
                handicap = 18.4,
                courses = listOf(
                    BackupFile.CourseItem("c1", "Oak Park", par = 72, courseRating = 71.3, slope = 130, myRating = 8),
                    BackupFile.CourseItem("c2", "Never Played", town = "Elm"),
                    BackupFile.CourseItem("c3", "Hidden Range", hidden = true),
                ),
                rounds = listOf(
                    BackupFile.RoundItem("c1", "2026-06-01", 88, 18.4, "With Ste"),
                    BackupFile.RoundItem("c1", "2026-05-01", 96),
                    BackupFile.RoundItem("c1", "2026-07-01", 9, holeScores = listOf(5, 4, null)),
                ),
            ),
        )
        val sheets = DiaryWorkbook.sheets(data)
        assertEquals(listOf("Diary", "Exercise", "Ste P Sayings", "Golf rounds", "Golf courses"), sheets.map { it.name })
        val rounds = sheets[3].rows
        assertEquals(4, rounds.size)
        assertEquals(Cell.Text("In progress"), rounds[3][8])
        assertEquals(Cell.Text("5 4 –"), rounds[3][10])
        // Oldest first: 96 off 20 strokes = net 76, 4 over.
        assertEquals(Cell.Number(96), rounds[1][3])
        assertEquals(Cell.Number(76), rounds[1][7])
        assertEquals(Cell.Text("4 over your handicap"), rounds[1][8])
        assertEquals(Cell.Text("4 better than your handicap"), rounds[2][8])
        assertEquals(Cell.Text("With Ste"), rounds[2][9])
        val courses = sheets[4].rows
        assertEquals(listOf("Oak Park", "Never Played"), courses.drop(1).map { (it[0] as Cell.Text).value })
        assertEquals(Cell.Decimal(71.3), courses[1][4])
        assertEquals(Cell.Number(88), courses[1][9])
        assertEquals(Cell.Decimal(92.0), courses[1][10])
        assertEquals(Cell.Number(8), courses[1][11])

        val bytes = ByteArrayOutputStream().also { XlsxWriter.write(sheets, it) }.toByteArray()
        assertTrue(unzip(bytes).getValue("xl/worksheets/sheet5.xml").contains("<v>71.3</v>"))
        assertEquals(3, DiaryWorkbook.sheets(sample).size)
    }

    @Test
    fun excelDateEpoch() {
        val bytes = ByteArrayOutputStream().also {
            XlsxWriter.write(listOf(Sheet("S", listOf(listOf(Cell.Text("h")), listOf(Cell.Date(LocalDate.of(1900, 3, 1)))))), it)
        }.toByteArray()
        assertTrue(unzip(bytes).getValue("xl/worksheets/sheet1.xml").contains("<v>61</v>"))
    }

    /** Exports the real diary when the private file exists locally (never in CI). */
    @Test
    fun realDiaryExports() {
        val f = File("../private/diary-import.json")
        assumeTrue(f.exists())
        val data = BackupFile.parse(f.readText())
        File("build/test-xlsx").mkdirs()
        File("build/test-xlsx/real.xlsx").outputStream().use { XlsxWriter.write(DiaryWorkbook.sheets(data), it) }
    }

    @Test
    fun backupRoundTrips() {
        assertEquals(sample, BackupFile.parse(BackupFile.encode(sample)))
    }

    @Test
    fun weatherColumnOnlyWhenThereIsWeather() {
        val plain = DiaryWorkbook.sheets(sample).first()
        assertEquals(3, plain.rows.first().size)
        val withWeather = sample.copy(weather = listOf(BackupFile.WeatherItem("2025-06-12", 61, 9.4, 3.6)))
        val diary = DiaryWorkbook.sheets(withWeather).first()
        assertEquals(Cell.Text("Weather"), diary.rows.first()[3])
        // Rows are oldest first: 2017 has no weather, 2025 does.
        assertEquals(Cell.Text(""), diary.rows[1][3])
        assertEquals(Cell.Text("Light rain, 4–9°C"), diary.rows[2][3])
    }
}
