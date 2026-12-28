package com.regain.clone.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class MainTab {
    FOCUS,
    BLOCKS,
    INSIGHTS,
    ROOMS,
    PROFILE,
}

@Serializable
enum class TimerMode(val label: String) {
    TIMER("Timer"),
    POMODORO("Pomodoro"),
    STOPWATCH("Stopwatch"),
}

@Serializable
enum class TimerPhase(val label: String) {
    IDLE("Ready"),
    FOCUS("Deep Focus"),
    SHORT_BREAK("Short Break"),
    LONG_BREAK("Long Break"),
    PAUSED("Paused"),
}

@Serializable
enum class FocusProtectionMode(val label: String, val isPro: Boolean) {
    NORMAL("Normal", false),
    FOCUS("Focus", false),
    STRICT("Strict", true),
}

@Serializable
enum class FeedBlockMode(val label: String) {
    OFF("Off"),
    PATTERN_BREAKER("Break Loop"),
    INSTANT_BLOCK("Instant Block"),
    DAILY_CAP("Daily Cap"),
}

@Serializable
enum class ShortFeedPlatform(
    val label: String,
    val packageName: String,
    val shortName: String,
) {
    INSTAGRAM_REELS("Instagram Reels & Explore", "com.instagram.android", "IG Reels"),
    YOUTUBE_SHORTS("YouTube Shorts", "com.google.android.youtube", "YT Shorts"),
    FACEBOOK_REELS("Facebook Reels", "com.facebook.katana", "FB Reels"),
    SNAPCHAT_SPOTLIGHT("Snapchat Spotlight", "com.snapchat.android", "Spotlight"),
    TIKTOK("TikTok Feed", "com.zhiliaoapp.musically", "TikTok"),
    REDDIT_FEED("Reddit Infinite Feed", "com.reddit.frontpage", "Reddit"),
    X_FEED("X / Twitter For You", "com.twitter.android", "X Feed"),
}

@Serializable
enum class BlockReason(val title: String) {
    FOCUS_SESSION("Stay in Focus Mode"),
    STRICT_SESSION("Strict Mode Locked"),
    DAILY_LIMIT("Daily App Limit Reached"),
    OPEN_LIMIT("Daily Open Limit Reached"),
    GROUP_LIMIT("App Group Budget Used"),
    SCHEDULE("Scheduled Block Active"),
    BEDTIME("Bedtime Wind-Down Active"),
    REELS_SHORTS("Short-Form Loop Broken"),
    YOUTUBE_STUDY_MODE("YouTube Study Mode"),
    BLOCKED_WEBSITE("Blocked Website"),
    ADULT_CONTENT("Adult Content Shield"),
    UNINSTALL_PROTECTED("Uninstall Protection Active"),
    HOME_SCREEN_SHIELD("Home Screen Shield Active"),
    MINDFUL_PAUSE("Take a Mindful Breath"),
    SESSION_COOLDOWN("Paced Rest Break Active"),
}

@Serializable
enum class CognitiveChallengeMode(val label: String) {
    OFF("Off"),
    MATH("Math Puzzle"),
    TYPING("Type Code"),
}

@Serializable
data class PendingRuleChange(
    val id: String,
    val label: String,
    val actionType: String, // "WEAKEN_RULE", "RELEASE_STRICT", "DISABLE_PHYSICAL_KEY", "DISABLE_COOLDOWN"
    val targetId: String,
    val unlockAtMillis: Long,
    val payloadJson: String = "",
)

@Serializable
enum class RegainThemeId(
    val label: String,
    val subtitle: String,
    val isPro: Boolean,
    val previewPrimaryHex: Long,
    val previewBgHex: Long,
) {
    DAYLIGHT("Daylight", "Clean white & emerald", false, 0xFF137A53, 0xFFF7F8F9),
    AURORA("Regain Aurora", "Charcoal & emerald", false, 0xFF4FD69C, 0xFF0E0F11),
    MINIMAL_ZEN("Minimal Zen", "Pure OLED black & silver", false, 0xFFEDEDEF, 0xFF000000),
    MIDNIGHT_SPACE("Midnight Space", "Ink & soft blue", true, 0xFF7AA7F5, 0xFF0C0E14),
    FOREST_RAIN("Forest Rain", "Deep pine & sage calm", true, 0xFF7CC6A4, 0xFF0D110F),
    SUNSET_AMBER("Sunset Amber", "Warm dusk & amber", true, 0xFFE8AC66, 0xFF12100E),
    LAVENDER_DUSK("Lavender Dusk", "Plum shadow & soft violet", true, 0xFFAD97E8, 0xFF100E14),
    OCEAN_DEPTH("Ocean Depth", "Deep slate & aqua", true, 0xFF5CC8C0, 0xFF0B1012),
    PAPER_SEPIA("Paper Sepia", "Warm daylight reading", true, 0xFF1F6F52, 0xFFF7F5F0),
}

@Serializable
enum class SoundTrackId(
    val label: String,
    val category: String,
    val isPro: Boolean,
) {
    WHITE_NOISE("White Noise", "Noise", false),
    RAIN("Soft Rain", "Nature", false),
    BROWN_NOISE("Brown Noise", "Noise", true),
    PINK_NOISE("Pink Noise", "Noise", true),
    LOFI_DRONE("Lo-fi Warm Chords", "Music", true),
    BINAURAL_GAMMA("Binaural 40Hz Gamma", "Binaural", true),
    BINAURAL_ALPHA("Binaural 10Hz Alpha", "Binaural", true),
    OCEAN_WAVES("Ocean Waves", "Nature", true),
    FOREST_WIND("Forest Wind", "Nature", true),
    FIREPLACE("Fireplace Crackle", "Cozy", true),
    SPACE_AMBIANCE("Deep Space Drift", "Ambient", true),
    CLOCK_TICK("Study Clock Tick", "Focus", true),
}

@Serializable
enum class LeagueTier(
    val label: String,
    val minHours: Int,
    val colorHex: Long,
) {
    BRONZE("Bronze", 0, 0xFFCD7F32),
    SILVER("Silver", 5, 0xFFC0CBD6),
    GOLD("Gold", 15, 0xFFFFC845),
    PLATINUM("Platinum", 35, 0xFF5EEAD4),
    DIAMOND("Diamond", 75, 0xFF60A5FA),
    GRANDMASTER("Grandmaster", 150, 0xFFC084FC),
}

@Serializable
enum class RegaMood {
    IDLE,
    FOCUSING,
    HAPPY,
    WARNING,
    SLEEPING,
    SHIELD,
}

@Serializable
enum class WebsiteCategory(val label: String, val isPro: Boolean) {
    ADULT("Adult & NSFW", false),
    SOCIAL("Social Media", true),
    NEWS("News & Feeds", true),
    GAMING("Gaming & Esports", true),
    STREAMING("Video & Streaming", true),
    SHOPPING("Shopping", true),
}

@Serializable
enum class GoalPreset(val label: String, val emoji: String) {
    COMPETITIVE_EXAMS("JEE / NEET / UPSC", "🎯"),
    UNIVERSITY("College & Exams", "🎓"),
    DEEP_WORK("Work & Coding", "💻"),
    QUIT_SCROLLING("Stop Doomscrolling", "📵"),
    BETTER_SLEEP("Healthy Sleep", "🌙"),
}

@Serializable
enum class AppClassification(val label: String) {
    DISTRACTING("Distracting"),
    NEUTRAL("Neutral"),
    PRODUCTIVE("Productive"),
}

@Serializable
enum class InsightsRange(val label: String, val isPro: Boolean) {
    TODAY("Today", false),
    WEEK("7 Days", false),
    MONTH("30 Days", true),
    ALL("All Time", true),
}

data class PermissionSnapshot(
    val usageStatsGranted: Boolean = false,
    val overlayGranted: Boolean = false,
    val notificationListenerGranted: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val deviceAdminGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val dndPolicyGranted: Boolean = false,
    val activityRecognitionGranted: Boolean = false,
    val locationGranted: Boolean = false,
    val nfcAvailable: Boolean = false,
) {
    val coreGrantedCount: Int
        get() = listOf(
            usageStatsGranted,
            overlayGranted,
            notificationListenerGranted,
            deviceAdminGranted,
        ).count { it }
}

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val category: String,
    val todayUsageMinutes: Int = 0,
    val todayLaunches: Int = 0,
)

data class HourlyUsagePoint(
    val hour: Int,
    val screenMinutes: Int,
    val focusMinutes: Int,
)

data class DailyTrendPoint(
    val dayEpoch: Long,
    val label: String,
    val screenMinutes: Int,
    val focusMinutes: Int,
    val blocksCount: Int,
)

data class SubjectBreakdownItem(
    val subjectId: String,
    val name: String,
    val colorHex: Long,
    val minutes: Int,
    val percentage: Float,
)

data class MilestoneBadge(
    val id: String,
    val title: String,
    val subtitle: String,
    val emoji: String,
    val current: Int,
    val target: Int,
    val unlocked: Boolean,
)

@Serializable
data class TimerRuntimeState(
    val mode: TimerMode = TimerMode.POMODORO,
    val phase: TimerPhase = TimerPhase.IDLE,
    val pausedFromPhase: TimerPhase = TimerPhase.FOCUS,
    val protectionMode: FocusProtectionMode = FocusProtectionMode.FOCUS,
    val subjectId: String = "subj_general",
    val subjectName: String = "Deep Work",
    val tag: String = "",
    val linkedTaskId: String? = null,
    val linkedRoomId: String? = null,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val elapsedSeconds: Int = 0,
    val completedPomodoros: Int = 0,
    val targetPomodoros: Int = 4,
    val isRunning: Boolean = false,
    val sessionStartedAtMillis: Long = 0L,
    val phaseEndElapsedRealtime: Long = 0L,
    val lapSeconds: List<Int> = emptyList(),
)

data class ServiceHealthState(
    val usageMonitorRunning: Boolean = false,
    val lastMonitorPollMillis: Long = 0L,
    val monitorEventCount: Long = 0L,
    val notificationListenerConnected: Boolean = false,
    val lastTimerTickMillis: Long = 0L,
    val dnsVpnRunning: Boolean = false,
    val dnsBlockedCount: Long = 0L,
    val lastDnsBlockedDomain: String = "",
    val activeWifiSsid: String = "",
)

data class SessionCompleteSummary(
    val sessionId: Long,
    val subjectName: String,
    val durationMinutes: Int,
    val mode: TimerMode,
    val protectionMode: FocusProtectionMode,
    val xpEarned: Int,
    val streakDays: Int,
)
