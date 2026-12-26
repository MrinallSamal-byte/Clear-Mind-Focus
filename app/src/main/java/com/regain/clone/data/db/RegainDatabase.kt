package com.regain.clone.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SubjectEntity::class,
        FocusSessionEntity::class,
        AppRuleEntity::class,
        AppGroupEntity::class,
        ScheduleEntity::class,
        BlockedSiteEntity::class,
        YoutubeRuleEntity::class,
        FocusTaskEntity::class,
        BlockedNotificationEntity::class,
        BlockEventEntity::class,
        FriendEntity::class,
        FocusRoomEntity::class,
        RoomMessageEntity::class,
        ChallengeEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class RegainDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun appRuleDao(): AppRuleDao
    abstract fun appGroupDao(): AppGroupDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun blockedSiteDao(): BlockedSiteDao
    abstract fun youtubeRuleDao(): YoutubeRuleDao
    abstract fun focusTaskDao(): FocusTaskDao
    abstract fun blockedNotificationDao(): BlockedNotificationDao
    abstract fun blockEventDao(): BlockEventDao
    abstract fun socialDao(): SocialDao

    companion object {
        @Volatile
        private var instance: RegainDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_rules ADD COLUMN appClassification TEXT NOT NULL DEFAULT 'NEUTRAL'")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_rules ADD COLUMN sessionAllowanceMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_rules ADD COLUMN sessionCooldownMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE schedules ADD COLUMN wifiSsid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE block_events ADD COLUMN intentTag TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): RegainDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RegainDatabase::class.java,
                    "regain_local.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
