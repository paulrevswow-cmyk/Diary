package app.dadsdiary.data

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Checks the app accepts the real converted diary. The file is git-ignored
 * (personal data), so this test is skipped anywhere it doesn't exist, such as CI.
 * Create it with: python3 tools/import_xlsx.py Diary.xlsx private/diary-import.json
 */
class PrivateFileTest {
    @Test
    fun realImportFileParses() {
        val f = File("../private/diary-import.json")
        assumeTrue("private/diary-import.json not present", f.exists())
        val parsed = BackupFile.parse(f.readText())
        assertTrue(parsed.diary.size > 2000)
        assertTrue(parsed.swims.isNotEmpty())
        println("Real file: ${parsed.diary.size} diary, ${parsed.swims.size} swims, ${parsed.sayings.size} sayings")
    }
}
