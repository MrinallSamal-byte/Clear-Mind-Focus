package com.regain.clone.data.model

import kotlinx.serialization.Serializable

@Serializable
data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val isProUnlocked: Boolean = true, // Pro unlocked by default; toggleable in Profile/Paywall to test Free vs Pro
    val activePlanLabel: String = "Regain Pro Lifetime (Unlocked)",
    val userName: String = "Focus Explorer",
    val userAvatarEmoji: String = "🦉",
    val userFriendCode: String = "RG-4829",
    val goalPreset: GoalPreset = GoalPreset.DEEP_WORK,
    val targetExamName: String = "",
    val targetExamEpochDay: Long = 0L,
    val dailyFocusGoalMinutes: Int = 180,
    val dailyScreenLimitMinutes: Int = 150,
    val streakFreezesRemaining: Int = 2,
    val streakFrozenEpochDays: Set<Long> = emptySet(),
    val streakFreezeResetMonthKey: Int = 0, // YYYYMM
    val claimedChallengeIds: Set<String> = emptySet(),

    // Theme & appearance
    val activeTheme: RegainThemeId = RegainThemeId.DAYLIGHT,
    val grayscaleOverlayEnabled: Boolean = false,
    val grayscaleStrength: Float = 0.72f,
    val keepScreenOn: Boolean = true,
    val zenLandscapeHint: Boolean = true,

    // Timer preferences
    val defaultTimerMinutes: Int = 45,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroShortBreakMinutes: Int = 5,
    val pomodoroLongBreakMinutes: Int = 15,
    val pomodoroCyclesBeforeLong: Int = 4,
    val autoStartBreaks: Boolean = false,
    val autoStartNextFocus: Boolean = false,
    val vibrationEnabled: Boolean = true,
    val completionSoundEnabled: Boolean = true,
    val flipToFocusEnabled: Boolean = false,
    val floatingBubbleEnabled: Boolean = false,

    // Short-form Reels/Shorts feed blocking
    val feedBlockModes: Map<String, FeedBlockMode> = mapOf(
        ShortFeedPlatform.INSTAGRAM_REELS.packageName to FeedBlockMode.PATTERN_BREAKER,
        ShortFeedPlatform.YOUTUBE_SHORTS.packageName to FeedBlockMode.PATTERN_BREAKER,
        ShortFeedPlatform.FACEBOOK_REELS.packageName to FeedBlockMode.INSTANT_BLOCK,
        ShortFeedPlatform.SNAPCHAT_SPOTLIGHT.packageName to FeedBlockMode.INSTANT_BLOCK,
        ShortFeedPlatform.TIKTOK.packageName to FeedBlockMode.INSTANT_BLOCK,
        ShortFeedPlatform.REDDIT_FEED.packageName to FeedBlockMode.OFF,
        ShortFeedPlatform.X_FEED.packageName to FeedBlockMode.OFF,
    ),
    val dailyShortFeedCap: Int = 5,

    // YouTube Study Mode
    val youtubeStudyModeEnabled: Boolean = false,
    val youtubeHideHomeFeed: Boolean = true,
    val youtubeHideShortsShelf: Boolean = true,
    val youtubeHideComments: Boolean = true,

    // Website & Adult blocker
    val adultContentBlockEnabled: Boolean = true,
    val safeSearchEnabled: Boolean = true,
    val blockedWebsiteCategories: Set<WebsiteCategory> = setOf(WebsiteCategory.ADULT),

    // Notification shield
    val notificationShieldDuringFocus: Boolean = true,
    val notificationShieldDuringSchedules: Boolean = true,
    val notificationBlockAllExceptCalls: Boolean = false,
    val notificationMutedPackages: Set<String> = emptySet(),

    // Mindful Pause & Strict Anti-Cheat
    val mindfulPauseEnabled: Boolean = true,
    val mindfulPauseSeconds: Int = 5,
    val escalatingPauseEnabled: Boolean = true,
    val blockUninstallInStrictMode: Boolean = true,
    val blockSettingsBypassInStrictMode: Boolean = true,
    val homeScreenShieldInStrictMode: Boolean = false,
    val blockSplitScreenInStrictMode: Boolean = true,
    val strictLockUntilEpochMillis: Long = 0L,
    val preventLimitEditDuringBlock: Boolean = true,
    val requireEmergencyVowPhrase: Boolean = true,

    // Bedtime shortcut
    val bedtimeEnabled: Boolean = true,
    val bedtimeStartMinute: Int = 22 * 60 + 30,
    val bedtimeEndMinute: Int = 6 * 60 + 30,
    val bedtimeStrictMode: Boolean = false,
    val bedtimeGrayscaleHint: Boolean = true,

    // Active ambient sound volumes (0f..1f)
    val soundVolumes: Map<String, Float> = emptyMap(),

    // --- Pro+ Studio Upgrades (Features 1..16) ---
    // #3 Cognitive Unlock Friction
    val cognitiveChallengeMode: CognitiveChallengeMode = CognitiveChallengeMode.OFF,

    // #4 Delayed Cooldown & Offline Partner PIN (salted SHA-256 hash only)
    val ruleEditCooldownMinutes: Int = 0,
    val partnerPinEnabled: Boolean = false,
    val partnerPinHash: String = "",
    val pendingRuleChanges: List<PendingRuleChange> = emptyList(),

    // #5 Morning Briefing & Weekly Digest
    val morningBriefingEnabled: Boolean = true,
    val weeklyDigestEnabled: Boolean = true,

    // #6 Auto-DND & Call Guard
    val autoDndDuringFocus: Boolean = false,
    val pauseOnPhoneCall: Boolean = true,
    val savedDndFilter: Int? = null,

    // #7 Minimalist Focus Home
    val focusHomeEssentialPackages: Set<String> = emptySet(),

    // #8 DIY Physical NFC / QR / Barcode Key (salted SHA-256 hash only)
    val physicalKeyEnabled: Boolean = false,
    val physicalKeyValueHash: String = "",
    val physicalKeyLabel: String = "",
    val physicalKeyEmergencyLeft: Int = 2,
    val physicalKeyResetMonthKey: Int = 0,

    // #9 Step-Walk Unlock
    val stepUnlockEnabled: Boolean = false,
    val stepUnlockTarget: Int = 40,

    // #10 Opt-in Local DNS VPN Blocker
    val dnsVpnEnabled: Boolean = false,

    // #11 Context Auto-Schedules (Wi-Fi SSID)
    val contextAutoScheduleEnabled: Boolean = false,

    // #12 Active Smart Routine Preset
    val activeRoutineId: String? = null,

    // #13 Focus World Companion Growth
    val bonusGardenSeeds: Int = 0,

    // #14 Burnout Guard & Adaptive Goals
    val burnoutGuardEnabled: Boolean = true,
) {
    // Enforce Strict Lock independently of Pro test toggle so toggling Free cannot escape an active lock
    fun isStrictLockedNow(nowMillis: Long): Boolean = strictLockUntilEpochMillis > nowMillis
}
