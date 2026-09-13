package cn.qztc.timetable.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SemesterEntity::class,
        CourseEntity::class,
        MeetingEntity::class,
        ScheduleExceptionEntity::class,
        PeriodSchemeEntity::class,
        SyncRunEntity::class,
        ChangeSetEntity::class,
        ActivityEntity::class,
        AcademicDayEntity::class,
        UserSettingsEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class TimetableDatabase : RoomDatabase() {

    abstract fun timetableDao(): TimetableDao
    abstract fun syncDao(): SyncDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        const val DEFAULT_NAME = "timetable.db"

        fun build(
            context: Context,
            name: String = DEFAULT_NAME,
            allowMainThreadQueries: Boolean = false,
        ): TimetableDatabase {
            val builder = Room.databaseBuilder(
                context.applicationContext,
                TimetableDatabase::class.java,
                name,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            if (allowMainThreadQueries) builder.allowMainThreadQueries()
            return builder.build()
        }

        /** Adds the ordering index without rewriting any timetable rows. */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_change_sets_semesterId_createdAt` " +
                        "ON `change_sets` (`semesterId`, `createdAt`)"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `activities` (" +
                        "`id` TEXT NOT NULL, " +
                        "`semesterId` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`timeText` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`color` INTEGER, " +
                        "`weekday` INTEGER, " +
                        "`periodStart` INTEGER, " +
                        "`periodEnd` INTEGER, " +
                        "`weeksCsv` TEXT NOT NULL, " +
                        "`startDate` TEXT, " +
                        "`endDate` TEXT, " +
                        "PRIMARY KEY(`id`))"
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_activities_semesterId` ON `activities` (`semesterId`)"
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE `courses` ADD COLUMN `nature` TEXT")
                database.execSQL("ALTER TABLE `courses` ADD COLUMN `credits` TEXT")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `academic_days` (" +
                        "`id` TEXT NOT NULL, " +
                        "`semesterId` TEXT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`sourceWeek` INTEGER, " +
                        "`sourceWeekday` INTEGER, " +
                        "`useCurrentWeek` INTEGER NOT NULL, " +
                        "`useCurrentWeekday` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_academic_days_semesterId` " +
                        "ON `academic_days` (`semesterId`)",
                )
                database.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_academic_days_semesterId_date` " +
                        "ON `academic_days` (`semesterId`, `date`)",
                )
            }
        }
    }
}
