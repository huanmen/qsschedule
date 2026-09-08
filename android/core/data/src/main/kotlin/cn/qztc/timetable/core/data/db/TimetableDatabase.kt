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
        UserSettingsEntity::class,
    ],
    version = 2,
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
                .addMigrations(MIGRATION_1_2)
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
    }
}
