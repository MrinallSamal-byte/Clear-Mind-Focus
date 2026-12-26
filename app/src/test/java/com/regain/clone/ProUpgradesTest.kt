package com.regain.clone

import com.regain.clone.data.db.BlockEventEntity
import com.regain.clone.data.db.FocusSessionEntity
import com.regain.clone.data.db.ScheduleEntity
import com.regain.clone.data.engine.BlockingContext
import com.regain.clone.data.engine.BlockingEngine
import com.regain.clone.data.engine.BurnoutGuardEngine
import com.regain.clone.data.engine.BurnoutStatus
import com.regain.clone.data.engine.CognitiveChallengeEngine
import com.regain.clone.data.engine.FocusWorldEngine
import com.regain.clone.data.engine.RoutinePresets
import com.regain.clone.data.engine.StatsCalculator
import com.regain.clone.data.model.AppSettings
import com.regain.clone.data.model.BlockReason
import com.regain.clone.data.model.CognitiveChallengeMode
import com.regain.clone.data.model.TimerRuntimeState
import com.regain.clone.security.PinSecurity
import com.regain.clone.util.ExportImportUtil
import com.regain.clone.util.FocusRulesetPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

class ProUpgradesTest {

    @Test
    fun pinSecurity_hashesWithSaltAndVerifiesConstantTime() {
        val h1 = PinSecurity.hashSecret("2468")
        val h2 = PinSecurity.hashSecret("2468")
        assertNotEquals("Salted hashes must differ", h1, h2)
        assertTrue("Expected PBKDF2 format", h1.startsWith("pbkdf2:120000:"))
        assertTrue(PinSecurity.verifySecret("2468", h1))
        assertTrue(PinSecurity.verifySecret(" 2468 ", h2))
        assertFalse(PinSecurity.verifySecret("1357", h1))
        assertFalse(PinSecurity.verifySecret("", h1))
        assertFalse(PinSecurity.verifySecret("2468", "malformed"))
        assertFalse(PinSecurity.verifySecret("2468", "pbkdf2:999:0011:2233"))

        // Legacy salted SHA-256 verification compatibility
        val salt = ByteArray(16) { it.toByte() }
        val md = java.security.MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update("1234".toByteArray(Charsets.UTF_8))
        val legacy = "${salt.joinToString("") { "%02x".format(it) }}:${md.digest().joinToString("") { "%02x".format(it) }}"
        assertTrue(PinSecurity.verifySecret("1234", legacy))
        assertFalse(PinSecurity.verifySecret("0000", legacy))
    }

    @Test
    fun cognitiveChallenge_mathAndTypingRoundTrip() {
        val math = CognitiveChallengeEngine.generate(CognitiveChallengeMode.MATH, Random(42))
        assertNotNull(math)
        assertTrue(CognitiveChallengeEngine.verify(math!!, math.expectedAnswer))
        assertFalse(CognitiveChallengeEngine.verify(math, "999999"))

        val typing = CognitiveChallengeEngine.generate(CognitiveChallengeMode.TYPING, Random(7))
        assertNotNull(typing)
        assertTrue(CognitiveChallengeEngine.verify(typing!!, typing.expectedAnswer))
        assertFalse(CognitiveChallengeEngine.verify(typing, "wrong phrase"))
    }

    @Test
    fun blockingEngine_enforcesSessionCooldown() {
        val now = 1_700_000_000_000L
        val ctx = BlockingContext(
            nowMillis = now,
            minuteOfDay = 600,
            isoDayOfWeek = 1,
            settings = AppSettings(),
            timerState = TimerRuntimeState(),
            appRules = emptyMap(),
            appGroups = emptyList(),
            schedules = emptyList(),
            blockedSites = emptyList(),
            youtubeRules = emptyList(),
            todayAppUsageMinutes = emptyMap(),
            todayAppLaunches = emptyMap(),
            activeSessionCooldownUntil = mapOf("com.google.android.youtube" to now + 180_000L),
        )
        val decision = BlockingEngine.evaluateAppLaunch("com.google.android.youtube", ctx)
        assertTrue(decision.shouldBlock)
        assertEquals(BlockReason.SESSION_COOLDOWN, decision.reason)
    }

    @Test
    fun blockingEngine_matchesWifiSsidScheduleWhenEnabled() {
        val schedule = ScheduleEntity(
            id = "sch_lib",
            name = "Library Lock",
            emoji = "📚",
            startMinuteOfDay = 23 * 60,
            endMinuteOfDay = 23 * 60 + 30,
            daysOfWeekCsv = "7", // Sunday only
            isEnabled = true,
            wifiSsid = "CampusLibrary",
            packagesCsv = "com.instagram.android",
        )
        val ctx = BlockingContext(
            nowMillis = 1_700_000_000_000L,
            minuteOfDay = 10 * 60, // Outside time window!
            isoDayOfWeek = 2, // Tuesday!
            settings = AppSettings(contextAutoScheduleEnabled = true),
            timerState = TimerRuntimeState(),
            appRules = emptyMap(),
            appGroups = emptyList(),
            schedules = listOf(schedule),
            blockedSites = emptyList(),
            youtubeRules = emptyList(),
            todayAppUsageMinutes = emptyMap(),
            todayAppLaunches = emptyMap(),
            activeWifiSsid = "\"CampusLibrary\"",
        )
        val decision = BlockingEngine.evaluateAppLaunch("com.instagram.android", ctx)
        assertTrue(decision.shouldBlock)
        assertEquals(BlockReason.SCHEDULE, decision.reason)
    }

    @Test
    fun statsCalculator_urgeBreakdownAndPeakHour() {
        val zone = ZoneId.of("UTC")
        val t21 = LocalDate.of(2026, 12, 20).atTime(21, 15).atZone(zone).toInstant().toEpochMilli()
        val t14 = LocalDate.of(2026, 12, 20).atTime(14, 10).atZone(zone).toInstant().toEpochMilli()
        val events = listOf(
            BlockEventEntity(packageName = "a", targetLabel = "YT", reason = "FOCUS_SESSION", timestampMillis = t21, intentTag = "Habit / Boredom"),
            BlockEventEntity(packageName = "b", targetLabel = "IG", reason = "FOCUS_SESSION", timestampMillis = t21 + 60_000L, intentTag = "Habit / Boredom"),
            BlockEventEntity(packageName = "c", targetLabel = "X", reason = "FOCUS_SESSION", timestampMillis = t14, intentTag = ""),
        )
        val breakdown = StatsCalculator.buildUrgeBreakdown(events)
        assertEquals("Habit / Boredom", breakdown.first().label)
        assertEquals(2, breakdown.first().count)
        assertEquals("Walked Away", breakdown.last().label)
        assertEquals(21, StatsCalculator.findPeakTemptationHour(events, zone))
    }

    @Test
    fun focusWorld_andBurnoutGuard_computeCorrectly() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 12, 26)
        val nowMillis = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val sessions = listOf(
            FocusSessionEntity(subjectId = "s1", subjectName = "Coding", mode = "TIMER", protectionMode = "FOCUS", startedAtMillis = nowMillis, endedAtMillis = nowMillis + 370 * 60_000L, durationSeconds = 370 * 60, targetSeconds = 370 * 60, completed = true),
        )
        val world = FocusWorldEngine.compute(sessions, currentStreak = 5, bonusSeeds = 10)
        assertTrue(world.treesGrown >= 1)
        assertTrue(world.stageLevel >= 3)

        val burnout = BurnoutGuardEngine.evaluate(sessions, currentDailyGoalMinutes = 180, today = today, zone = zone)
        assertEquals(BurnoutStatus.TAKE_BREAK, burnout.status)
    }

    @Test
    fun rulesetPack_andPresets_roundTripCleanly() {
        assertEquals(4, RoutinePresets.all.size)
        val pack = FocusRulesetPack(
            name = "JEE Sprint",
            goalMinutes = 300,
            blockedCategories = setOf("ADULT", "SOCIAL"),
        )
        val encoded = ExportImportUtil.encodeRulesetPack(pack, compact = true)
        val decoded = ExportImportUtil.decodeRulesetPack(encoded)
        assertTrue(decoded.isSuccess)
        assertEquals("JEE Sprint", decoded.getOrThrow().name)
        assertEquals(300, decoded.getOrThrow().goalMinutes)
    }

    @Test
    fun strictLock_staysActiveRegardlessOfProToggle_andPendingRuleRoundTrips() {
        val now = 1_700_000_000_000L
        val settings = AppSettings(isProUnlocked = false, strictLockUntilEpochMillis = now + 60_000L)
        assertTrue(settings.isStrictLockedNow(now))

        val original = com.regain.clone.data.db.AppRuleEntity(
            packageName = "com.instagram.android",
            appName = "Instagram",
            isBlockedAlways = false,
            dailyLimitMinutes = 45,
            sessionAllowanceMinutes = 10,
            sessionCooldownMinutes = 5,
        )
        val json = ExportImportUtil.encodeAppRule(original)
        val decoded = ExportImportUtil.decodeAppRule(json)
        assertEquals(original, decoded)
    }
}
