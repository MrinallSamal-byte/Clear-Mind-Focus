package com.regain.clone

import com.regain.clone.data.db.AppGroupEntity
import com.regain.clone.data.db.AppRuleEntity
import com.regain.clone.data.db.BlockedSiteEntity
import com.regain.clone.data.db.ScheduleEntity
import com.regain.clone.data.db.YoutubeRuleEntity
import com.regain.clone.data.engine.BlockingContext
import com.regain.clone.data.engine.BlockingEngine
import com.regain.clone.data.model.AppSettings
import com.regain.clone.data.model.BlockReason
import com.regain.clone.data.model.FeedBlockMode
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.TimerPhase
import com.regain.clone.data.model.TimerRuntimeState
import com.regain.clone.data.model.WebsiteCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockingEngineTest {

    private fun baseContext(
        minuteOfDay: Int = 10 * 60,
        isoDay: Int = 1,
        settings: AppSettings = AppSettings(bedtimeEnabled = false),
        timer: TimerRuntimeState = TimerRuntimeState(),
        rules: List<AppRuleEntity> = emptyList(),
        groups: List<AppGroupEntity> = emptyList(),
        schedules: List<ScheduleEntity> = emptyList(),
        sites: List<BlockedSiteEntity> = emptyList(),
        ytRules: List<YoutubeRuleEntity> = emptyList(),
        usageMin: Map<String, Int> = emptyMap(),
        launches: Map<String, Int> = emptyMap(),
        shortViews: Map<String, Int> = emptyMap(),
    ) = BlockingContext(
        nowMillis = 1_700_000_000_000L,
        minuteOfDay = minuteOfDay,
        isoDayOfWeek = isoDay,
        settings = settings,
        timerState = timer,
        appRules = rules.associateBy { it.packageName },
        appGroups = groups,
        schedules = schedules,
        blockedSites = sites,
        youtubeRules = ytRules,
        todayAppUsageMinutes = usageMin,
        todayAppLaunches = launches,
        todayShortFeedViews = shortViews,
    )

    @Test
    fun `midnight wraparound range matches late night and early morning`() {
        assertTrue(BlockingEngine.isMinuteInRange(23 * 60, 22 * 60 + 30, 6 * 60 + 30))
        assertTrue(BlockingEngine.isMinuteInRange(5 * 60, 22 * 60 + 30, 6 * 60 + 30))
        assertFalse(BlockingEngine.isMinuteInRange(12 * 60, 22 * 60 + 30, 6 * 60 + 30))
    }

    @Test
    fun `never blocks own app or emergency dialer`() {
        val ctx = baseContext(
            timer = TimerRuntimeState(isRunning = true, phase = TimerPhase.FOCUS, protectionMode = FocusProtectionMode.STRICT),
        )
        assertFalse(BlockingEngine.evaluateAppLaunch("com.regain.clone", ctx).shouldBlock)
        assertFalse(BlockingEngine.evaluateAppLaunch("com.android.dialer", ctx).shouldBlock)
    }

    @Test
    fun `strict focus session blocks rule app strictly`() {
        val ctx = baseContext(
            timer = TimerRuntimeState(isRunning = true, phase = TimerPhase.FOCUS, protectionMode = FocusProtectionMode.STRICT, subjectName = "Physics"),
            rules = listOf(AppRuleEntity("com.instagram.android", "Instagram", blockDuringFocus = true)),
        )
        val decision = BlockingEngine.evaluateAppLaunch("com.instagram.android", ctx)
        assertTrue(decision.shouldBlock)
        assertEquals(BlockReason.STRICT_SESSION, decision.reason)
        assertTrue(decision.isStrict)
    }

    @Test
    fun `pattern breaker allows first reel and blocks on swipe`() {
        val ctx = baseContext(
            settings = AppSettings(
                bedtimeEnabled = false,
                feedBlockModes = mapOf("com.instagram.android" to FeedBlockMode.PATTERN_BREAKER),
            ),
        )
        assertFalse(BlockingEngine.evaluateShortFeed("com.instagram.android", 0, ctx).shouldBlock)
        val second = BlockingEngine.evaluateShortFeed("com.instagram.android", 1, ctx)
        assertTrue(second.shouldBlock)
        assertEquals(BlockReason.REELS_SHORTS, second.reason)
        assertTrue(second.shouldRedirectHomeInApp)
    }

    @Test
    fun `daily short feed cap enforces threshold`() {
        val ctx = baseContext(
            settings = AppSettings(
                bedtimeEnabled = false,
                dailyShortFeedCap = 3,
                feedBlockModes = mapOf("com.google.android.youtube" to FeedBlockMode.DAILY_CAP),
            ),
            shortViews = mapOf("com.google.android.youtube" to 3),
        )
        assertTrue(BlockingEngine.evaluateShortFeed("com.google.android.youtube", 0, ctx).shouldBlock)
    }

    @Test
    fun `youtube study mode allows whitelisted channel and blocks keyword or unknown channel`() {
        val ctx = baseContext(
            settings = AppSettings(bedtimeEnabled = false, youtubeStudyModeEnabled = true, isProUnlocked = true),
            ytRules = listOf(
                YoutubeRuleEntity("a1", "3Blue1Brown", "CHANNEL_ALLOW", true),
                YoutubeRuleEntity("b1", "vlog", "KEYWORD_BLOCK", true),
            ),
        )
        assertFalse(BlockingEngine.evaluateYoutubeStudyContent("Linear Algebra", "3Blue1Brown", false, ctx).shouldBlock)
        assertTrue(BlockingEngine.evaluateYoutubeStudyContent("Funny Gaming Channel", "Random Gamer", false, ctx).shouldBlock)
        assertTrue(BlockingEngine.evaluateYoutubeStudyContent("Daily Vlog Episode", "3Blue1Brown", false, ctx).shouldBlock)
        assertTrue(BlockingEngine.evaluateYoutubeStudyContent("Lecture", "3Blue1Brown", true, ctx).shouldBlock)
    }

    @Test
    fun `website blocker catches adult domains custom sites and pro categories`() {
        val ctx = baseContext(
            settings = AppSettings(
                bedtimeEnabled = false,
                isProUnlocked = true,
                adultContentBlockEnabled = true,
                blockedWebsiteCategories = setOf(WebsiteCategory.ADULT, WebsiteCategory.SHOPPING),
            ),
            sites = listOf(BlockedSiteEntity("news.example.com", "News", true)),
        )
        assertEquals(BlockReason.ADULT_CONTENT, BlockingEngine.evaluateWebsiteUrl("https://www.pornhub.com/view", ctx).reason)
        assertEquals(BlockReason.ADULT_CONTENT, BlockingEngine.evaluateWebsiteUrl("https://sex.com/home", ctx).reason)
        // Exact-host check must NOT false-positive on "unisex.com" or "sussex.com"
        assertFalse(BlockingEngine.evaluateWebsiteUrl("https://www.unisex.com/style", ctx).shouldBlock)
        assertFalse(BlockingEngine.evaluateWebsiteUrl("https://sussex.com/news", ctx).shouldBlock)
        assertEquals(BlockReason.BLOCKED_WEBSITE, BlockingEngine.evaluateWebsiteUrl("https://sub.news.example.com/a", ctx).reason)
        assertEquals(BlockReason.BLOCKED_WEBSITE, BlockingEngine.evaluateWebsiteUrl("amazon.in/deals", ctx).reason)
        assertFalse(BlockingEngine.evaluateWebsiteUrl("https://en.wikipedia.org/wiki/Focus", ctx).shouldBlock)
    }

    @Test
    fun `escalating mindful pause scales delay with repeated daily opens`() {
        val rule = AppRuleEntity("com.p", "P", mindfulPauseEnabled = true)
        val settings = AppSettings(bedtimeEnabled = false, mindfulPauseEnabled = true, mindfulPauseSeconds = 5, escalatingPauseEnabled = true)
        val first = BlockingEngine.evaluateAppLaunch("com.p", baseContext(settings = settings, rules = listOf(rule)))
        val fourth = BlockingEngine.evaluateAppLaunch(
            "com.p",
            BlockingContext(
                nowMillis = 1_700_000_000_000L,
                minuteOfDay = 600,
                isoDayOfWeek = 1,
                settings = settings,
                timerState = TimerRuntimeState(),
                appRules = mapOf("com.p" to rule),
                appGroups = emptyList(),
                schedules = emptyList(),
                blockedSites = emptyList(),
                youtubeRules = emptyList(),
                todayAppUsageMinutes = emptyMap(),
                todayAppLaunches = emptyMap(),
                todayPauseAttempts = mapOf("com.p" to 3),
            ),
        )
        assertEquals(5, first.mindfulPauseSeconds)
        assertEquals(20, fourth.mindfulPauseSeconds)
    }

    @Test
    fun `active schedule lockReelsShorts overrides pattern breaker with instant block`() {
        val sch = ScheduleEntity("s1", "Morning", "🌅", 9 * 60, 12 * 60, "1", isEnabled = true, lockReelsShorts = true)
        val ctx = baseContext(
            minuteOfDay = 10 * 60,
            isoDay = 1,
            settings = AppSettings(
                bedtimeEnabled = false,
                feedBlockModes = mapOf("com.instagram.android" to FeedBlockMode.PATTERN_BREAKER),
            ),
            schedules = listOf(sch),
        )
        val decision = BlockingEngine.evaluateShortFeed("com.instagram.android", 0, ctx)
        assertTrue(decision.shouldBlock)
        assertEquals(BlockReason.REELS_SHORTS, decision.reason)
    }

    @Test
    fun `app group daily budget respects Pro gating`() {
        val grp = AppGroupEntity("g1", "Social", "📱", 0xFFFB7185, sharedDailyLimitMinutes = 30, packagesCsv = "com.a,com.b")
        val freeCtx = baseContext(settings = AppSettings(bedtimeEnabled = false, isProUnlocked = false), groups = listOf(grp), usageMin = mapOf("com.a" to 20, "com.b" to 15))
        assertFalse(BlockingEngine.evaluateAppLaunch("com.a", freeCtx).shouldBlock)
    }

    @Test
    fun `app group budget and daily limit and open limit trigger properly`() {
        val grp = AppGroupEntity("g1", "Social", "📱", 0xFFFB7185, sharedDailyLimitMinutes = 30, packagesCsv = "com.a,com.b")
        val ctxGroup = baseContext(groups = listOf(grp), usageMin = mapOf("com.a" to 18, "com.b" to 15))
        assertEquals(BlockReason.GROUP_LIMIT, BlockingEngine.evaluateAppLaunch("com.a", ctxGroup).reason)

        val ctxOpens = baseContext(
            rules = listOf(AppRuleEntity("com.x", "X", dailyOpenLimit = 5)),
            launches = mapOf("com.x" to 6),
        )
        assertEquals(BlockReason.OPEN_LIMIT, BlockingEngine.evaluateAppLaunch("com.x", ctxOpens).reason)

        val ctxPause = baseContext(
            rules = listOf(AppRuleEntity("com.p", "P", mindfulPauseEnabled = true)),
        )
        assertEquals(BlockReason.MINDFUL_PAUSE, BlockingEngine.evaluateAppLaunch("com.p", ctxPause).reason)
    }

    @Test
    fun `settings uninstall guard protects regain during strict mode`() {
        val ctx = baseContext(
            settings = AppSettings(bedtimeEnabled = false, isProUnlocked = true, strictLockUntilEpochMillis = 1_700_000_999_000L),
        )
        val block = BlockingEngine.evaluateSettingsBypass("App info Regain Uninstall Force stop", ctx)
        assertTrue(block.shouldBlock)
        assertEquals(BlockReason.UNINSTALL_PROTECTED, block.reason)
    }

    @Test
    fun `notification shield mutes blocked app only during focus or active schedule`() {
        val rule = AppRuleEntity("com.instagram.android", "Instagram", blockDuringFocus = true, muteNotifications = true)
        val idleCtx = baseContext(rules = listOf(rule))
        assertFalse(BlockingEngine.shouldMuteNotification("com.instagram.android", idleCtx))

        val focusCtx = baseContext(
            rules = listOf(rule),
            timer = TimerRuntimeState(isRunning = true, phase = TimerPhase.FOCUS, protectionMode = FocusProtectionMode.FOCUS),
        )
        assertTrue(BlockingEngine.shouldMuteNotification("com.instagram.android", focusCtx))
        assertFalse(BlockingEngine.shouldMuteNotification("com.android.dialer", focusCtx))
    }
}
