package cn.qztc.timetable.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
    version = 1,
    exportSchema = false,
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
            if (allowMainThreadQueries) builder.allowMainThreadQueries()
            return builder.build()
        }
    }
}
