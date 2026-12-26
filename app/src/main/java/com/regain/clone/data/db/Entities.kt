package com.regain.clone.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: Long,
    val emoji: String,
    val weeklyGoalMinutes: Int = 300,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: String,
    val subjectName: String,
    val tag: String = "",
    val mode: String, // TimerMode name
    val protectionMode: String, // FocusProtectionMode name
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val durationSeconds: Int,
    val targetSeconds: Int,
    val completed: Boolean,
    val rating: Int = 0,
    val note: String = "",
    val xpEarned: Int = 0,
    val linkedTaskId: String? = null,
    val linkedRoomId: String? = null,
)

@Serializable
@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isBlockedAlways: Boolean = false,
    val blockDuringFocus: Boolean = true,
    val dailyLimitMinutes: Int = 0, // 0 = unlimited
    val dailyOpenLimit: Int = 0, // 0 = unlimited
    val mindfulPauseEnabled: Boolean = false,
    val strictLock: Boolean = false,
    val muteNotifications: Boolean = true,
    val groupId: String? = null,
    val tempAllowUntilMillis: Long = 0L,
    val appClassification: String = "NEUTRAL", // DISTRACTING, NEUTRAL, PRODUCTIVE
    val sessionAllowanceMinutes: Int = 0, // 0 = off; >0 enables ScreenZen-style paced session cap
    val sessionCooldownMinutes: Int = 0, // rest lockout after session allowance expires
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "app_groups")
data class AppGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val emoji: String,
    val colorHex: Long,
    val sharedDailyLimitMinutes: Int = 45,
    val blockDuringFocus: Boolean = true,
    val isEnabled: Boolean = true,
    val packagesCsv: String = "", // comma-separated package names
) {
    val packages: Set<String>
        get() = packagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

@Serializable
@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val emoji: String,
    val startMinuteOfDay: Int, // 0..1439
    val endMinuteOfDay: Int, // 0..1439 (may wrap midnight)
    val daysOfWeekCsv: String, // ISO 1=Mon .. 7=Sun
    val isEnabled: Boolean = true,
    val isStrictMode: Boolean = false,
    val muteNotifications: Boolean = true,
    val lockReelsShorts: Boolean = true,
    val grayscaleReminder: Boolean = false,
    val isBedtime: Boolean = false,
    val locationLabel: String = "",
    val locationRadiusMeters: Int = 0,
    val wifiSsid: String = "",
    val groupId: String? = null,
    val packagesCsv: String = "",
) {
    val daysOfWeek: Set<Int>
        get() = daysOfWeekCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()

    val packages: Set<String>
        get() = packagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

@Serializable
@Entity(tableName = "blocked_sites")
data class BlockedSiteEntity(
    @PrimaryKey val domain: String,
    val label: String = "",
    val isEnabled: Boolean = true,
    val category: String = "CUSTOM",
    val addedAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "youtube_rules")
data class YoutubeRuleEntity(
    @PrimaryKey val id: String,
    val value: String, // channel name/handle or blocked keyword
    val ruleType: String, // "CHANNEL_ALLOW" or "KEYWORD_BLOCK"
    val isEnabled: Boolean = true,
    val addedAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "focus_tasks")
data class FocusTaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subjectId: String,
    val targetPomodoros: Int = 2,
    val completedPomodoros: Int = 0,
    val isDone: Boolean = false,
    val priority: Int = 1, // 0=low, 1=med, 2=high
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "blocked_notifications")
data class BlockedNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMillis: Long,
    val reason: String,
    val isReviewed: Boolean = false,
)

@Serializable
@Entity(tableName = "block_events")
data class BlockEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val targetLabel: String,
    val reason: String, // BlockReason name
    val timestampMillis: Long,
    val estimatedSecondsSaved: Int = 180,
    val bypassed: Boolean = false,
    val intentTag: String = "", // Urge/trigger reason logged from BlockOverlayActivity
)

@Serializable
@Entity(tableName = "friends")
data class FriendEntity(
    @PrimaryKey val id: String,
    val name: String,
    val code: String,
    val avatarEmoji: String,
    val streakDays: Int,
    val totalFocusMinutes: Int,
    val weekFocusMinutes: Int,
    val todayFocusMinutes: Int,
    val status: String, // "Focusing", "On Break", "Offline"
    val activeSubject: String = "",
    val activeRemainingMinutes: Int = 0,
    val league: String = "GOLD",
    val lastNudgedAt: Long = 0L,
)

@Serializable
@Entity(tableName = "focus_rooms")
data class FocusRoomEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val emoji: String,
    val inviteCode: String,
    val modeLabel: String,
    val targetMinutes: Int,
    val isStrict: Boolean,
    val isPrivate: Boolean,
    val isJoined: Boolean = false,
    val memberCount: Int,
    val activeNowCount: Int,
    val maxCapacity: Int = 50,
    val hostName: String = "Regain Community",
)

@Serializable
@Entity(tableName = "room_messages")
data class RoomMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roomId: String,
    val senderName: String,
    val senderEmoji: String,
    val text: String,
    val timestampMillis: Long,
    val isMine: Boolean = false,
)

@Serializable
@Entity(tableName = "challenges")
data class ChallengeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val emoji: String,
    val metricType: String, // "FOCUS_MINUTES", "STREAK_DAYS", "BLOCKS_SAVED", "STRICT_SESSIONS", "BEDTIME_NIGHTS"
    val targetValue: Int,
    val rewardXp: Int,
    val isJoined: Boolean = true,
    val daysRemaining: Int = 7,
)
