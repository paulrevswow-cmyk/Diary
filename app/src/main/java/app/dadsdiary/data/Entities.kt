package app.dadsdiary.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

/** One diary entry per day. [date] is ISO "YYYY-MM-DD" so it sorts correctly as text. */
@Entity(tableName = "diary_entry", indices = [Index(value = ["date"], unique = true)])
data class DiaryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val text: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** Full-text index over [DiaryEntry.text]; Room keeps it in sync with triggers. */
@Fts4(contentEntity = DiaryEntry::class)
@Entity(tableName = "diary_fts")
data class DiaryFts(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Long,
    val text: String,
)

@Entity(tableName = "swim", indices = [Index(value = ["date"])])
data class Swim(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val metres: Int,
    /** Lengths counted, when the swim was entered as lengths. */
    val lengths: Int? = null,
    @ColumnInfo(name = "pool_metres") val poolMetres: Int? = null,
    val note: String? = null,
)

@Entity(tableName = "saying")
data class Saying(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val position: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
