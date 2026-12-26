package com.regain.clone

import com.regain.clone.data.db.BlockEventEntity
import com.regain.clone.data.db.FocusSessionEntity
import com.regain.clone.data.db.SubjectEntity
import com.regain.clone.data.engine.StatsCalculator
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.LeagueTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StatsCalculatorTest {

    private val zone = ZoneId.of("UTC")

    private fun sessionOn(date: LocalDate, minutes: Int, subjectId: String = "s1", mode: FocusProtectionMode = FocusProtectionMode.FOCUS): FocusSessionEntity {
        val start = date.atStartOfDay(zone).plusHours(9).toInstant().toEpochMilli()
        return FocusSessionEntity(
            subjectId = subjectId,
            subjectName = if (subjectId == "s1") "Physics" else "Maths",
            mode = "POMODORO",
            protectionMode = mode.name,
            startedAtMillis = start,
            endedAtMillis = start + minutes * 60_000L,
            durationSeconds = minutes * 60,
            targetSeconds = minutes * 60,
            completed = true,
            xpEarned = StatsCalculator.calculateXp(minutes * 60, mode, true),
        )
    }

    @Test
    fun `xp scales with protection mode`() {
        val normal = StatsCalculator.calculateXp(30 * 60, FocusProtectionMode.NORMAL, true)
        val focus = StatsCalculator.calculateXp(30 * 60, FocusProtectionMode.FOCUS, true)
        val strict = StatsCalculator.calculateXp(30 * 60, FocusProtectionMode.STRICT, true)
        assertTrue(normal < focus && focus < strict)
    }

    @Test
    fun `streak counts consecutive qualifying days including yesterday bridge`() {
        val today = LocalDate.of(2026, 12, 26)
        val sessions = listOf(
            sessionOn(today.minusDays(1), 25),
            sessionOn(today.minusDays(2), 30),
            sessionOn(today.minusDays(3), 15),
            sessionOn(today.minusDays(5), 20), // gap on minusDays(4)
        )
        assertEquals(3, StatsCalculator.calculateCurrentStreak(sessions, today, zone))
        assertEquals(3, StatsCalculator.calculateBestStreak(sessions, zone))
    }

    @Test
    fun `league tiers resolve correctly from weekly focus minutes`() {
        assertEquals(LeagueTier.BRONZE, StatsCalculator.resolveLeagueTier(60))
        assertEquals(LeagueTier.SILVER, StatsCalculator.resolveLeagueTier(5 * 60))
        assertEquals(LeagueTier.GOLD, StatsCalculator.resolveLeagueTier(16 * 60))
        assertEquals(LeagueTier.PLATINUM, StatsCalculator.resolveLeagueTier(40 * 60))
        assertEquals(LeagueTier.DIAMOND, StatsCalculator.resolveLeagueTier(80 * 60))
        assertEquals(LeagueTier.GRANDMASTER, StatsCalculator.resolveLeagueTier(160 * 60))
    }

    @Test
    fun `subject breakdown sums percentages to 1`() {
        val today = LocalDate.of(2026, 12, 26)
        val sessions = listOf(sessionOn(today, 60, "s1"), sessionOn(today, 40, "s2"))
        val subjects = listOf(
            SubjectEntity("s1", "Physics", 0xFF60A5FA, "⚛️"),
            SubjectEntity("s2", "Maths", 0xFFC084FC, "📐"),
        )
        val breakdown = StatsCalculator.buildSubjectBreakdown(sessions, subjects)
        assertEquals(2, breakdown.size)
        assertEquals("Physics", breakdown.first().name)
        assertEquals(0.6f, breakdown.first().percentage, 0.001f)
    }

    @Test
    fun `milestones unlock when thresholds are crossed`() {
        val today = LocalDate.of(2026, 12, 26)
        val sessions = listOf(sessionOn(today, 75, mode = FocusProtectionMode.STRICT))
        val events = List(55) { BlockEventEntity(packageName = "com.instagram.android", targetLabel = "Reels", reason = "REELS_SHORTS", timestampMillis = 1000L) }
        val badges = StatsCalculator.buildMilestones(sessions, events, 7, 7, zone)
        assertTrue(badges.first { it.id == "m_15m" }.unlocked)
        assertTrue(badges.first { it.id == "m_1h" }.unlocked)
        assertTrue(badges.first { it.id == "m_s7" }.unlocked)
        assertTrue(badges.first { it.id == "m_reels" }.unlocked)
        assertFalse(badges.first { it.id == "m_5h" }.unlocked)
    }

    @Test
    fun `streak freeze bridges a missed day without breaking streak`() {
        val today = LocalDate.of(2026, 12, 26)
        val sessions = listOf(
            sessionOn(today, 25),
            sessionOn(today.minusDays(2), 30),
        )
        assertEquals(1, StatsCalculator.calculateCurrentStreak(sessions, today, zone))
        val frozen = setOf(today.minusDays(1).toEpochDay())
        assertEquals(3, StatsCalculator.calculateCurrentStreak(sessions, today, zone, frozen))
        assertEquals(3, StatsCalculator.calculateBestStreak(sessions, zone, frozen))
    }

    @Test
    fun `focus score rewards focused progress and penalizes excess distracting usage`() {
        val strong = StatsCalculator.calculateFocusScore(
            todayFocusMinutes = 180,
            dailyFocusGoalMinutes = 180,
            productiveAppMinutes = 90,
            distractingAppMinutes = 15,
            blocksResistedToday = 5,
            strictSessionsToday = 2,
            currentStreak = 7,
        )
        val weak = StatsCalculator.calculateFocusScore(
            todayFocusMinutes = 10,
            dailyFocusGoalMinutes = 180,
            productiveAppMinutes = 5,
            distractingAppMinutes = 200,
            blocksResistedToday = 0,
            strictSessionsToday = 0,
            currentStreak = 0,
        )
        assertTrue(strong >= 85 && weak <= 20)
    }

    private fun assertFalse(value: Boolean) = org.junit.Assert.assertFalse(value)
}
