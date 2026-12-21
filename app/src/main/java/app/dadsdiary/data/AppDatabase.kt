package app.dadsdiary.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DiaryEntry::class, DiaryFts::class, Swim::class, Saying::class, GolfCourse::class, GolfRound::class, PubVisit::class, Photo::class, DayWeather::class],
    version = 7,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun diaryDao(): DiaryDao
    abstract fun swimDao(): SwimDao
    abstract fun sayingDao(): SayingDao
    abstract fun golfDao(): GolfDao
    abstract fun pubVisitDao(): PubVisitDao
    abstract fun photoDao(): PhotoDao
    abstract fun weatherDao(): WeatherDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "diary.db",
                ).addMigrations(*MIGRATIONS).build().also { instance = it }
            }
    }
}

/** Version 2 adds golf. Existing diary, swims and sayings are untouched. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `golf_course` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `osm_id` TEXT, `name` TEXT NOT NULL, `lat` REAL, `lon` REAL, `town` TEXT, `website` TEXT, `phone` TEXT, `holes` INTEGER, `par` INTEGER, `course_rating` REAL, `slope` INTEGER, `yards` INTEGER, `private_club` INTEGER NOT NULL, `my_rating` INTEGER, `played_before` INTEGER NOT NULL, `notes` TEXT, `hidden` INTEGER NOT NULL)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_golf_course_osm_id` ON `golf_course` (`osm_id`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `golf_round` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `course_id` INTEGER NOT NULL, `date` TEXT NOT NULL, `score` INTEGER NOT NULL, `handicap` REAL, `notes` TEXT)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_golf_round_course_id` ON `golf_round` (`course_id`)")
    }
}

/** Version 3 adds hole-by-hole pars and scores. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `golf_course` ADD COLUMN `hole_pars` TEXT")
        db.execSQL("ALTER TABLE `golf_round` ADD COLUMN `hole_scores` TEXT")
    }
}

/** Version 4 adds the Holts pub passport. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `pub_visit` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `pub_key` TEXT NOT NULL, `name` TEXT NOT NULL, `date` TEXT NOT NULL)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_pub_visit_pub_key` ON `pub_visit` (`pub_key`)")
    }
}

/** Version 5 adds photos on reports. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `photo` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` TEXT NOT NULL, `file` TEXT NOT NULL, `added_at` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_photo_date` ON `photo` (`date`)")
    }
}

/** Version 6 adds his verdict on each stamped pub. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `pub_visit` ADD COLUMN `rating` INTEGER")
        db.execSQL("ALTER TABLE `pub_visit` ADD COLUMN `note` TEXT")
    }
}

/** Version 7 adds the weather filed with each report. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `weather` (`date` TEXT NOT NULL, `code` INTEGER NOT NULL, `high_c` REAL NOT NULL, `low_c` REAL NOT NULL, `rain_mm` REAL, `fetched_at` INTEGER NOT NULL, PRIMARY KEY(`date`))")
    }
}

val MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
