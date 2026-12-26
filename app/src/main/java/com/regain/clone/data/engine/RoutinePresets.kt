package com.regain.clone.data.engine

import com.regain.clone.data.model.CognitiveChallengeMode
import com.regain.clone.data.model.SoundTrackId
import com.regain.clone.data.model.WebsiteCategory

data class RoutinePreset(
    val id: String,
    val name: String,
    val emoji: String,
    val subtitle: String,
    val dailyFocusGoalMinutes: Int,
    val defaultTimerMinutes: Int,
    val mindfulPauseSeconds: Int,
    val escalatingPause: Boolean,
    val cognitiveMode: CognitiveChallengeMode,
    val blockedCategories: Set<WebsiteCategory>,
    val notificationShield: Boolean,
    val soundTrack: SoundTrackId?,
    val blockSocialAlways: Boolean = false,
)

object RoutinePresets {
    val all = listOf(
        RoutinePreset(
            id = "preset_morning",
            name = "Morning Shield",
            emoji = "🌅",
            subtitle = "Zero doomscroll for the first hours · Rain",
            dailyFocusGoalMinutes = 150,
            defaultTimerMinutes = 45,
            mindfulPauseSeconds = 10,
            escalatingPause = true,
            cognitiveMode = CognitiveChallengeMode.MATH,
            blockedCategories = setOf(WebsiteCategory.ADULT, WebsiteCategory.SOCIAL, WebsiteCategory.NEWS),
            notificationShield = true,
            soundTrack = SoundTrackId.RAIN,
        ),
        RoutinePreset(
            id = "preset_exam",
            name = "Exam Sprint",
            emoji = "🎯",
            subtitle = "6h goal · 50m blocks · Typing lock",
            dailyFocusGoalMinutes = 360,
            defaultTimerMinutes = 50,
            mindfulPauseSeconds = 15,
            escalatingPause = true,
            cognitiveMode = CognitiveChallengeMode.TYPING,
            blockedCategories = setOf(
                WebsiteCategory.ADULT, WebsiteCategory.SOCIAL, WebsiteCategory.GAMING, WebsiteCategory.STREAMING,
            ),
            notificationShield = true,
            soundTrack = SoundTrackId.BROWN_NOISE,
        ),
        RoutinePreset(
            id = "preset_deepwork",
            name = "Deep Work Pod",
            emoji = "💻",
            subtitle = "4h goal · 45m sprint · Notification Vault",
            dailyFocusGoalMinutes = 240,
            defaultTimerMinutes = 45,
            mindfulPauseSeconds = 8,
            escalatingPause = true,
            cognitiveMode = CognitiveChallengeMode.MATH,
            blockedCategories = setOf(WebsiteCategory.ADULT, WebsiteCategory.SOCIAL, WebsiteCategory.NEWS),
            notificationShield = true,
            soundTrack = SoundTrackId.BINAURAL_ALPHA,
        ),
        RoutinePreset(
            id = "preset_detox",
            name = "Dopamine Detox",
            emoji = "🧘",
            subtitle = "Hard-lock social & streaming all day",
            dailyFocusGoalMinutes = 180,
            defaultTimerMinutes = 60,
            mindfulPauseSeconds = 20,
            escalatingPause = true,
            cognitiveMode = CognitiveChallengeMode.TYPING,
            blockedCategories = WebsiteCategory.entries.toSet(),
            notificationShield = true,
            soundTrack = SoundTrackId.FOREST_WIND,
            blockSocialAlways = true,
        ),
    )

    fun byId(id: String): RoutinePreset? = all.firstOrNull { it.id == id }
}
