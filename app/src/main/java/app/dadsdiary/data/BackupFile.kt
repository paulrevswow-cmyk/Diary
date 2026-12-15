package app.dadsdiary.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The app's import/backup file format. `tools/import_xlsx.py` writes it from the
 * original spreadsheet, and the app's export (phase 5) will write the same thing,
 * so one importer handles both the first load and restoring a backup.
 */
@Serializable
data class BackupFile(
    val format: String,
    val version: Int,
    @SerialName("exported_at") val exportedAt: String? = null,
    val diary: List<DiaryItem> = emptyList(),
    val swims: List<SwimItem> = emptyList(),
    val sayings: List<SayingItem> = emptyList(),
) {
    @Serializable
    data class DiaryItem(val date: String, val text: String)

    @Serializable
    data class SwimItem(
        val date: String,
        val metres: Int,
        val lengths: Int? = null,
        @SerialName("pool_metres") val poolMetres: Int? = null,
        val note: String? = null,
    )

    @Serializable
    data class SayingItem(val text: String)

    companion object {
        const val FORMAT = "dads-diary"
        const val VERSION = 1

        private val json = Json { ignoreUnknownKeys = true }
        private val prettyJson = Json { prettyPrint = true }

        fun encode(file: BackupFile): String = prettyJson.encodeToString(serializer(), file)
        private val isoDate = Regex("""\d{4}-\d{2}-\d{2}""")

        /** Parses and checks a backup file. Throws [IllegalArgumentException] with a readable message. */
        fun parse(text: String): BackupFile {
            val file = try {
                json.decodeFromString(serializer(), text)
            } catch (e: Exception) {
                throw IllegalArgumentException("This isn't a diary file the app recognises.", e)
            }
            require(file.format == FORMAT) { "This isn't a diary file the app recognises." }
            require(file.version <= VERSION) { "This file was made by a newer version of the app." }
            file.diary.forEach { require(isoDate.matches(it.date)) { "Bad diary date: ${it.date}" } }
            file.swims.forEach {
                require(isoDate.matches(it.date)) { "Bad swim date: ${it.date}" }
                require(it.metres > 0) { "Bad swim distance on ${it.date}" }
            }
            require(file.diary.map { it.date }.toSet().size == file.diary.size) {
                "The file has two diary entries for the same day."
            }
            return file
        }
    }
}
