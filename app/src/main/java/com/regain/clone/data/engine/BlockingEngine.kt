package com.regain.clone.data.engine

import com.regain.clone.data.db.AppGroupEntity
import com.regain.clone.data.db.AppRuleEntity
import com.regain.clone.data.db.BlockedSiteEntity
import com.regain.clone.data.db.ScheduleEntity
import com.regain.clone.data.db.YoutubeRuleEntity
import com.regain.clone.data.model.AppSettings
import com.regain.clone.data.model.BlockReason
import com.regain.clone.data.model.FeedBlockMode
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.TimerRuntimeState
import com.regain.clone.data.model.WebsiteCategory
import java.util.Locale

data class BlockDecision(
    val shouldBlock: Boolean,
    val reason: BlockReason? = null,
    val detail: String = "",
    val isStrict: Boolean = false,
    val mindfulPauseSeconds: Int = 0,
    val shouldRedirectHomeInApp: Boolean = false,
) {
    companion object {
        val ALLOW = BlockDecision(shouldBlock = false)
    }
}

data class BlockingContext(
    val nowMillis: Long,
    val minuteOfDay: Int, // 0..1439
    val isoDayOfWeek: Int, // 1=Mon..7=Sun
    val settings: AppSettings,
    val timerState: TimerRuntimeState,
    val appRules: Map<String, AppRuleEntity>,
    val appGroups: List<AppGroupEntity>,
    val schedules: List<ScheduleEntity>,
    val blockedSites: List<BlockedSiteEntity>,
    val youtubeRules: List<YoutubeRuleEntity>,
    val todayAppUsageMinutes: Map<String, Int>,
    val todayAppLaunches: Map<String, Int>,
    val todayShortFeedViews: Map<String, Int> = emptyMap(),
    val todayPauseAttempts: Map<String, Int> = emptyMap(),
    val activeSessionCooldownUntil: Map<String, Long> = emptyMap(),
    val activeWifiSsid: String = "",
    val ownPackageName: String = "com.regain.clone",
)

object BlockingEngine {

    fun isMinuteInRange(minuteOfDay: Int, startMinute: Int, endMinute: Int): Boolean {
        return if (startMinute <= endMinute) {
            minuteOfDay in startMinute until endMinute
        } else {
            // Wraps past midnight (e.g., 22:30 -> 06:30)
            minuteOfDay >= startMinute || minuteOfDay < endMinute
        }
    }

    fun activeSchedules(ctx: BlockingContext): List<ScheduleEntity> {
        val currentSsid = ctx.activeWifiSsid.trim().removeSurrounding("\"").lowercase(Locale.ROOT)
        return ctx.schedules.filter { schedule ->
            if (!schedule.isEnabled) return@filter false
            val dayAndTime = schedule.daysOfWeek.contains(ctx.isoDayOfWeek) &&
                isMinuteInRange(ctx.minuteOfDay, schedule.startMinuteOfDay, schedule.endMinuteOfDay)
            val targetSsid = schedule.wifiSsid.trim().removeSurrounding("\"").lowercase(Locale.ROOT)
            val wifiMatch = ctx.settings.contextAutoScheduleEnabled &&
                targetSsid.isNotEmpty() &&
                currentSsid.isNotEmpty() &&
                currentSsid == targetSsid
            dayAndTime || wifiMatch
        }
    }

    fun isBedtimeActive(ctx: BlockingContext): Boolean {
        return ctx.settings.bedtimeEnabled &&
            isMinuteInRange(ctx.minuteOfDay, ctx.settings.bedtimeStartMinute, ctx.settings.bedtimeEndMinute)
    }

    fun evaluateAppLaunch(packageName: String, ctx: BlockingContext): BlockDecision {
        if (packageName.isBlank() || packageName == ctx.ownPackageName) return BlockDecision.ALLOW
        if (packageName in ContentFilterLists.neverBlockPackages) return BlockDecision.ALLOW

        val focusActive = ctx.timerState.isRunning &&
            ctx.timerState.phase == com.regain.clone.data.model.TimerPhase.FOCUS
        val strictFocusActive = focusActive &&
            ctx.timerState.protectionMode == FocusProtectionMode.STRICT &&
            ctx.settings.isProUnlocked
        val globalStrictLocked = ctx.settings.isStrictLockedNow(ctx.nowMillis)

        // 1. Uninstall & Settings Anti-Cheat guard in Strict Mode
        if (packageName in ContentFilterLists.settingsPackages) {
            if ((strictFocusActive || globalStrictLocked) &&
                ctx.settings.isProUnlocked &&
                ctx.settings.blockSettingsBypassInStrictMode
            ) {
                // Detailed text-level check happens in evaluateSettingsScreen too
                return BlockDecision.ALLOW
            }
            return BlockDecision.ALLOW
        }

        // 2. Home Screen Shield during Strict Focus (Pro)
        if (packageName in ContentFilterLists.launcherPackages) {
            if (strictFocusActive && ctx.settings.homeScreenShieldInStrictMode) {
                return BlockDecision(
                    shouldBlock = true,
                    reason = BlockReason.HOME_SCREEN_SHIELD,
                    detail = "Home screen is hidden until your strict focus session finishes.",
                    isStrict = true,
                )
            }
            return BlockDecision.ALLOW
        }

        val rule = ctx.appRules[packageName]
        val tempAllowed = rule != null && rule.tempAllowUntilMillis > ctx.nowMillis

        // 3. Paced session cooldown (ScreenZen-style: allowed X min, then mandatory rest break)
        val cooldownUntil = ctx.activeSessionCooldownUntil[packageName] ?: 0L
        if (cooldownUntil > ctx.nowMillis) {
            val minsLeft = ((cooldownUntil - ctx.nowMillis + 59_999L) / 60_000L).coerceAtLeast(1)
            return BlockDecision(
                shouldBlock = true,
                reason = BlockReason.SESSION_COOLDOWN,
                detail = "Paced rest active — ${ctx.appRules[packageName]?.appName ?: "this app"} unlocks in ${minsLeft}m.",
                isStrict = globalStrictLocked,
            )
        }

        // 4. Always-blocked apps
        if (rule != null && rule.isBlockedAlways && !tempAllowed) {
            return BlockDecision(
                shouldBlock = true,
                reason = if (rule.strictLock && ctx.settings.isProUnlocked) BlockReason.STRICT_SESSION else BlockReason.DAILY_LIMIT,
                detail = "${rule.appName} is currently locked.",
                isStrict = rule.strictLock && ctx.settings.isProUnlocked || globalStrictLocked,
            )
        }

        // 4. Active Focus / Strict session block
        if (focusActive && (ctx.timerState.protectionMode == FocusProtectionMode.FOCUS || strictFocusActive)) {
            // 4. Active Focus / Strict session block (also checks App Groups if Pro)
            val blockedByRule = rule?.blockDuringFocus == true
            val blockedByGroup = ctx.settings.isProUnlocked &&
                ctx.appGroups.any { it.isEnabled && it.blockDuringFocus && packageName in it.packages }
            if ((blockedByRule || blockedByGroup) && !tempAllowed) {
                return BlockDecision(
                    shouldBlock = true,
                    reason = if (strictFocusActive) BlockReason.STRICT_SESSION else BlockReason.FOCUS_SESSION,
                    detail = "Blocked during ${ctx.timerState.subjectName} session.",
                    isStrict = strictFocusActive,
                )
            }
        }

        // 5. Bedtime Wind-Down check
        if (isBedtimeActive(ctx) && !tempAllowed) {
            val isDistracting = rule != null && (rule.blockDuringFocus || rule.dailyLimitMinutes > 0 || rule.isBlockedAlways)
            val inGroup = ctx.appGroups.any { it.isEnabled && packageName in it.packages }
            if (isDistracting || inGroup) {
                return BlockDecision(
                    shouldBlock = true,
                    reason = BlockReason.BEDTIME,
                    detail = "Bedtime wind-down is active. Rest well for tomorrow.",
                    isStrict = ctx.settings.bedtimeStrictMode && ctx.settings.isProUnlocked,
                )
            }
        }

        // 6. Smart Schedules check
        val runningSchedules = activeSchedules(ctx)
        for (schedule in runningSchedules) {
            val matchesDirect = packageName in schedule.packages
            val matchesGroup = schedule.groupId != null &&
                ctx.appGroups.any { it.id == schedule.groupId && packageName in it.packages }
            if ((matchesDirect || matchesGroup) && !tempAllowed) {
                return BlockDecision(
                    shouldBlock = true,
                    reason = if (schedule.isBedtime) BlockReason.BEDTIME else BlockReason.SCHEDULE,
                    detail = "${schedule.name} schedule is active.",
                    isStrict = schedule.isStrictMode && ctx.settings.isProUnlocked,
                )
            }
        }

        // 7. Shared App Group daily budget (Pro feature)
        if (ctx.settings.isProUnlocked) {
            for (group in ctx.appGroups) {
                if (group.isEnabled && group.sharedDailyLimitMinutes > 0 && packageName in group.packages && !tempAllowed) {
                    val combinedUsage = group.packages.sumOf { ctx.todayAppUsageMinutes[it] ?: 0 }
                    if (combinedUsage >= group.sharedDailyLimitMinutes) {
                        return BlockDecision(
                            shouldBlock = true,
                            reason = BlockReason.GROUP_LIMIT,
                            detail = "${group.name} budget reached ($combinedUsage/${group.sharedDailyLimitMinutes}m).",
                            isStrict = globalStrictLocked,
                        )
                    }
                }
            }
        }

        // 8. Individual daily usage limit & open count limit
        if (rule != null && !tempAllowed) {
            val usedMin = ctx.todayAppUsageMinutes[packageName] ?: 0
            if (rule.dailyLimitMinutes > 0 && usedMin >= rule.dailyLimitMinutes) {
                return BlockDecision(
                    shouldBlock = true,
                    reason = BlockReason.DAILY_LIMIT,
                    detail = "You reached your ${rule.dailyLimitMinutes}m daily limit on ${rule.appName}.",
                    isStrict = (rule.strictLock && ctx.settings.isProUnlocked) || globalStrictLocked,
                )
            }
            val opens = ctx.todayAppLaunches[packageName] ?: 0
            if (rule.dailyOpenLimit > 0 && opens > rule.dailyOpenLimit) {
                return BlockDecision(
                    shouldBlock = true,
                    reason = BlockReason.OPEN_LIMIT,
                    detail = "Daily open cap reached ($opens/${rule.dailyOpenLimit} opens) on ${rule.appName}.",
                    isStrict = (rule.strictLock && ctx.settings.isProUnlocked) || globalStrictLocked,
                )
            }

            // 9. Mindful Pause breathing prompt (ScreenZen-style escalating delay option)
            if (rule.mindfulPauseEnabled && ctx.settings.mindfulPauseEnabled) {
                val attempts = ctx.todayPauseAttempts[packageName] ?: 0
                val delaySecs = if (ctx.settings.escalatingPauseEnabled) {
                    (ctx.settings.mindfulPauseSeconds + attempts * 5).coerceIn(3, 25)
                } else {
                    ctx.settings.mindfulPauseSeconds.coerceIn(3, 25)
                }
                return BlockDecision(
                    shouldBlock = true,
                    reason = BlockReason.MINDFUL_PAUSE,
                    detail = if (ctx.settings.escalatingPauseEnabled && attempts > 0) {
                        "Escalated pause (${attempts + 1}x today) — take a ${delaySecs}s breath before opening ${rule.appName}."
                    } else {
                        "Pause for ${delaySecs}s before opening ${rule.appName}."
                    },
                    isStrict = false,
                    mindfulPauseSeconds = delaySecs,
                )
            }
        }

        return BlockDecision.ALLOW
    }

    /**
     * Evaluates whether a short-form feed (Reels, Shorts, Spotlight, TikTok, etc.) should be blocked.
     * Supports Regain's signature Pattern Breaker: lets user glimpse 1 short, then redirects on swipe.
     */
    fun evaluateShortFeed(
        packageName: String,
        scrollCountInSession: Int,
        ctx: BlockingContext,
    ): BlockDecision {
        val scheduleLocksReels = activeSchedules(ctx).any { it.lockReelsShorts }
        val configuredMode = ctx.settings.feedBlockModes[packageName] ?: FeedBlockMode.OFF
        val effectiveMode = if (scheduleLocksReels) {
            FeedBlockMode.INSTANT_BLOCK
        } else {
            configuredMode
        }
        if (effectiveMode == FeedBlockMode.OFF) return BlockDecision.ALLOW

        val strict = ctx.settings.isStrictLockedNow(ctx.nowMillis) ||
            (ctx.timerState.isRunning && ctx.timerState.protectionMode == FocusProtectionMode.STRICT && ctx.settings.isProUnlocked)

        return when (effectiveMode) {
            FeedBlockMode.OFF -> BlockDecision.ALLOW
            FeedBlockMode.INSTANT_BLOCK -> BlockDecision(
                shouldBlock = true,
                reason = BlockReason.REELS_SHORTS,
                detail = "Short-form video feed blocked to stop doomscrolling.",
                isStrict = strict,
                shouldRedirectHomeInApp = true,
            )
            FeedBlockMode.PATTERN_BREAKER -> {
                if (scrollCountInSession >= 1) {
                    BlockDecision(
                        shouldBlock = true,
                        reason = BlockReason.REELS_SHORTS,
                        detail = "Swipe loop broken! Regain caught the second Reel/Short.",
                        isStrict = strict,
                        shouldRedirectHomeInApp = true,
                    )
                } else {
                    BlockDecision.ALLOW
                }
            }
            FeedBlockMode.DAILY_CAP -> {
                val seenToday = ctx.todayShortFeedViews[packageName] ?: 0
                if (seenToday >= ctx.settings.dailyShortFeedCap) {
                    BlockDecision(
                        shouldBlock = true,
                        reason = BlockReason.REELS_SHORTS,
                        detail = "Daily Shorts/Reels cap reached ($seenToday/${ctx.settings.dailyShortFeedCap}).",
                        isStrict = strict,
                        shouldRedirectHomeInApp = true,
                    )
                } else {
                    BlockDecision.ALLOW
                }
            }
        }
    }

    /**
     * Evaluates YouTube Study Mode against local allowed channels and blocked keywords.
     */
    fun evaluateYoutubeStudyContent(
        visibleTitleText: String,
        visibleChannelText: String,
        isShortsScreen: Boolean,
        ctx: BlockingContext,
    ): BlockDecision {
        if (!ctx.settings.youtubeStudyModeEnabled) return BlockDecision.ALLOW

        if (isShortsScreen && ctx.settings.youtubeHideShortsShelf) {
            return BlockDecision(
                shouldBlock = true,
                reason = BlockReason.YOUTUBE_STUDY_MODE,
                detail = "YouTube Shorts are hidden in Study Mode.",
                shouldRedirectHomeInApp = true,
            )
        }

        val combined = "$visibleTitleText $visibleChannelText".lowercase(Locale.ROOT)
        val blockedKeywords = ctx.youtubeRules
            .filter { it.isEnabled && it.ruleType == "KEYWORD_BLOCK" }
            .map { it.value.lowercase(Locale.ROOT).trim() }
            .filter { it.isNotEmpty() }

        for (keyword in blockedKeywords) {
            if (combined.contains(keyword)) {
                return BlockDecision(
                    shouldBlock = true,
                    reason = BlockReason.YOUTUBE_STUDY_MODE,
                    detail = "Blocked keyword \"$keyword\" detected by Study Mode.",
                    shouldRedirectHomeInApp = true,
                )
            }
        }

        // Strict channel allowlist is a Pro capability (falls back to keyword filtering when Free)
        if (ctx.settings.isProUnlocked && visibleChannelText.isNotBlank()) {
            val allowedChannels = ctx.youtubeRules
                .filter { it.isEnabled && it.ruleType == "CHANNEL_ALLOW" }
                .map { it.value.lowercase(Locale.ROOT).trim() }
                .filter { it.isNotEmpty() }

            if (allowedChannels.isNotEmpty()) {
                val normalizedChannel = visibleChannelText.lowercase(Locale.ROOT)
                val isAllowed = allowedChannels.any { normalizedChannel.contains(it) || it.contains(normalizedChannel) }
                if (!isAllowed) {
                    return BlockDecision(
                        shouldBlock = true,
                        reason = BlockReason.YOUTUBE_STUDY_MODE,
                        detail = "\"$visibleChannelText\" is not on your Study Mode allowlist.",
                        shouldRedirectHomeInApp = true,
                    )
                }
            }
        }

        return BlockDecision.ALLOW
    }

    /**
     * Evaluates a browser URL bar value locally on-device against Adult Shield, Category filters, and Custom domains.
     */
    fun evaluateWebsiteUrl(rawUrl: String, ctx: BlockingContext): BlockDecision {
        val cleaned = rawUrl.trim().lowercase(Locale.ROOT)
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
        if (cleaned.isBlank() || !cleaned.contains(".")) return BlockDecision.ALLOW

        val host = cleaned.substringBefore("/").substringBefore("?").substringBefore("#")

        // 1. Adult Content Shield (free & always prioritized; exact-host check prevents 'unisex.com' false positives)
        if (ctx.settings.adultContentBlockEnabled || WebsiteCategory.ADULT in ctx.settings.blockedWebsiteCategories) {
            val isExactHost = ContentFilterLists.adultExactHosts.any { host == it || host.endsWith(".$it") }
            val isPatternMatch = ContentFilterLists.adultDomainPatterns.any { host.contains(it) || cleaned.contains(it) }
            if (isExactHost || isPatternMatch) {
                return BlockDecision(
                    shouldBlock = true,
                    reason = BlockReason.ADULT_CONTENT,
                    detail = "Adult site blocked by Regain Shield.",
                    isStrict = ctx.settings.isStrictLockedNow(ctx.nowMillis),
                )
            }
        }

        // 2. Custom blocked sites
        val customMatch = ctx.blockedSites.firstOrNull { site ->
            val domain = site.domain.trim().lowercase(Locale.ROOT).removePrefix("www.")
            site.isEnabled && domain.isNotEmpty() && (host == domain || host.endsWith(".$domain"))
        }
        if (customMatch != null) {
            return BlockDecision(
                shouldBlock = true,
                reason = BlockReason.BLOCKED_WEBSITE,
                detail = "${customMatch.domain} is on your blocked websites list.",
                isStrict = ctx.settings.isStrictLockedNow(ctx.nowMillis),
            )
        }

        // 3. Category filters (Pro for non-Adult categories)
        if (ctx.settings.isProUnlocked) {
            for (category in ctx.settings.blockedWebsiteCategories) {
                if (category == WebsiteCategory.ADULT) continue
                val patterns = ContentFilterLists.categoryDomains[category].orEmpty()
                if (patterns.any { host == it || host.endsWith(".$it") }) {
                    return BlockDecision(
                        shouldBlock = true,
                        reason = BlockReason.BLOCKED_WEBSITE,
                        detail = "Blocked by ${category.label} filter.",
                        isStrict = ctx.settings.isStrictLockedNow(ctx.nowMillis),
                    )
                }
            }
        }

        return BlockDecision.ALLOW
    }

    /**
     * Guards against uninstalling Regain or force-stopping it via Android Settings during Strict Mode.
     */
    fun evaluateSettingsBypass(screenText: String, ctx: BlockingContext): BlockDecision {
        val strictFocusActive = ctx.timerState.isRunning &&
            ctx.timerState.protectionMode == FocusProtectionMode.STRICT &&
            ctx.settings.isProUnlocked
        val globalStrictLocked = ctx.settings.isStrictLockedNow(ctx.nowMillis)
        if (!strictFocusActive && !globalStrictLocked) return BlockDecision.ALLOW
        if (!ctx.settings.blockUninstallInStrictMode && !ctx.settings.blockSettingsBypassInStrictMode) {
            return BlockDecision.ALLOW
        }

        val lower = screenText.lowercase(Locale.ROOT)
        val targetsRegain = lower.contains("regain")
        val dangerAction = lower.contains("uninstall") ||
            lower.contains("force stop") ||
            lower.contains("deactivate") ||
            lower.contains("clear storage") ||
            lower.contains("disable accessibility") ||
            (lower.contains("accessibility") && lower.contains("use regain"))
        if (targetsRegain && dangerAction) {
            return BlockDecision(
                shouldBlock = true,
                reason = BlockReason.UNINSTALL_PROTECTED,
                detail = "Strict Mode prevents changing or uninstalling Regain until your lock expires.",
                isStrict = true,
            )
        }
        return BlockDecision.ALLOW
    }

    fun shouldMuteNotification(packageName: String, ctx: BlockingContext): Boolean {
        if (packageName == ctx.ownPackageName) return false
        if (packageName in ContentFilterLists.neverBlockPackages) return false

        val focusActive = ctx.timerState.isRunning &&
            ctx.timerState.phase == com.regain.clone.data.model.TimerPhase.FOCUS &&
            ctx.timerState.protectionMode != FocusProtectionMode.NORMAL
        val scheduleMuted = ctx.settings.notificationShieldDuringSchedules &&
            activeSchedules(ctx).any { it.muteNotifications }
        val focusMuted = ctx.settings.notificationShieldDuringFocus && focusActive

        if (!focusMuted && !scheduleMuted) return false
        if (ctx.settings.notificationBlockAllExceptCalls) return true
        if (packageName in ctx.settings.notificationMutedPackages) return true
        val rule = ctx.appRules[packageName]
        return rule?.muteNotifications == true && (rule.blockDuringFocus || rule.dailyLimitMinutes > 0 || rule.isBlockedAlways)
    }
}
