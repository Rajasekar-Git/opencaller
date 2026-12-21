package com.opencaller.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CallerEntry::class, BlockRule::class, AllowedNumber::class, BlockedLogEntry::class, LabelOverride::class],
    version = 2,
    exportSchema = true,
    // 1 -> 2: adds label_overrides ("Not spam / wrong label"). Existing data is kept.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun callerDao(): CallerDao
    abstract fun ruleDao(): RuleDao
    abstract fun blockedLogDao(): BlockedLogDao
    abstract fun overrideDao(): OverrideDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "opencaller.db")
                .build().also { instance = it }
        }
    }
}
