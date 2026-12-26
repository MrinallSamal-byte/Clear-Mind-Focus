package com.regain.clone.data.engine

import com.regain.clone.data.db.BlockEventEntity
import com.regain.clone.data.db.ChallengeEntity
import com.regain.clone.data.db.FocusSessionEntity
import com.regain.clone.data.db.SubjectEntity
import com.regain.clone.data.model.DailyTrendPoint
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.HourlyUsagePoint
import com.regain.clone.data.model.LeagueTier
import com.regain.clone.data.model.MilestoneBadge
import com.regain.clone.data.model.SubjectBreakdownItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

object StatsCalculator {

    private val zoneId: ZoneId get() = ZoneId.systemDefault()

    fun calculateXp(durationSeconds: Int, protectionMode: FocusProtectionMode, completed: Boolean): Int {
        val mins = durationSeconds / 60
        if (mins <= 0) return 0
        val multiplier = when (protectionMode) {
            FocusProtectionMode.NORMAL -> 1.0
            FocusProtectionMode.FOCUS -> 1.3
            FocusProtectionMode.STRICT -> 1.8
        }
        val completionBonus = if (completed) 15 else 0
        return (mins * 2 * multiplier).toInt() + completionBonus
    }

    fun calculateLevelFromXp(totalXp: Int): Pair<Int, Float> {
        var level = 1
        var remaining = totalXp.coerceAtLeast(0)
        while (remaining >= level * 150) {
            remaining -= level * 150
            level++
        }
        val progress = remaining.toFloat() / (level * 150).toFloat()
        return level to progress.coerceIn(0f, 1f)
    }

    fun resolveLeagueTier(weekFocusMinutes: Int): LeagueTier {
        val hours = weekFocusMinutes / 60
        return LeagueTier.entries.lastOrNull { hours >= it.minHours } ?: LeagueTier.BRONZE
    }

    /**
     * Opal-inspired composite daily Focus Score (0..100).
     */
    fun calculateFocusScore(
        todayFocusMinutes: Int,
        dailyFocusGoalMinutes: Int,
        productiveAppMinutes: Int,
        distractingAppMinutes: Int,
        blocksResistedToday: Int,
        strictSessionsToday: Int,
        currentStreak: Int,
    ): Int {
        val goal = dailyFocusGoalMinutes.coerceAtLeast(15).toFloat()
        val focusPart = ((todayFocusMinutes.toFloat() / goal).coerceIn(0f, 1.25f) * 44f).coerceAtMost(45f)
        val totalTagged = (productiveAppMinutes + distractingAppMinutes).coerceAtLeast(0)
        val ratioPart = if (totalTagged > 0) {
            ((productiveAppMinutes.toFloat() / totalTagged.toFloat()) * 25f)
        } else {
            15f
        }
        val blockPart = (blocksResistedToday * 3f).coerceAtMost(15f)
        val streakPart = (currentStreak * 1.2f).coerceAtMost(8f)
        val strictPart = (strictSessionsToday * 4f).coerceAtMost(7f)
        val penalty = ((distractingAppMinutes - 60).coerceAtLeast(0) / 10f).coerceAtMost(18f)
        return (focusPart + ratioPart + blockPart + streakPart + strictPart - penalty).toInt().coerceIn(0, 100)
    }

    /**
     * Calculates consecutive days with >= 5 focused minutes (or a Streak Freeze day) ending today (or yesterday if today is still in progress).
     */
    fun calculateCurrentStreak(
        sessions: List<FocusSessionEntity>,
        today: LocalDate = LocalDate.now(zoneId),
        zone: ZoneId = zoneId,
        frozenEpochDays: Set<Long> = emptySet(),
    ): Int {
        val minutesByDay = mutableMapOf<LocalDate, Int>()
        for (s in sessions) {
            if (!s.completed && s.durationSeconds < 300) continue
            val day = Instant.ofEpochMilli(s.startedAtMillis).atZone(zone).toLocalDate()
            minutesByDay[day] = (minutesByDay[day] ?: 0) + (s.durationSeconds / 60)
        }
        val qualifyingDays = minutesByDay.filterValues { it >= 5 }.keys +
            frozenEpochDays.map { LocalDate.ofEpochDay(it) }.toSet()
        if (qualifyingDays.isEmpty()) return 0

        var cursor = if (today in qualifyingDays) today else today.minusDays(1)
        if (cursor !in qualifyingDays) return 0

        var streak = 0
        while (cursor in qualifyingDays) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun calculateBestStreak(
        sessions: List<FocusSessionEntity>,
        zone: ZoneId = zoneId,
        frozenEpochDays: Set<Long> = emptySet(),
    ): Int {
        val sessionDays = sessions
            .filter { it.completed || it.durationSeconds >= 300 }
            .groupBy { Instant.ofEpochMilli(it.startedAtMillis).atZone(zone).toLocalDate() }
            .filterValues { list -> list.sumOf { it.durationSeconds / 60 } >= 5 }
            .keys
        val days = (sessionDays + frozenEpochDays.map { LocalDate.ofEpochDay(it) }).sorted()
        if (days.isEmpty()) return 0
        var best = 1
        var current = 1
        for (i in 1 until days.size) {
            if (days[i] == days[i - 1].plusDays(1)) {
                current++
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }

    fun totalFocusMinutesSince(sessions: List<FocusSessionEntity>, sinceMillis: Long): Int {
        return sessions.asSequence()
            .filter { it.startedAtMillis >= sinceMillis }
            .sumOf { it.durationSeconds } / 60
    }

    fun buildHourlyPoints(
        sessions: List<FocusSessionEntity>,
        hourlyScreenMinutes: Map<Int, Int>,
        targetDate: LocalDate = LocalDate.now(zoneId),
        zone: ZoneId = zoneId,
    ): List<HourlyUsagePoint> {
        val focusByHour = mutableMapOf<Int, Int>()
        for (s in sessions) {
            val zdt = Instant.ofEpochMilli(s.startedAtMillis).atZone(zone)
            if (zdt.toLocalDate() == targetDate) {
                val h = zdt.hour
                focusByHour[h] = (focusByHour[h] ?: 0) + (s.durationSeconds / 60)
            }
        }
        return (0..23).map { hour ->
            HourlyUsagePoint(
                hour = hour,
                screenMinutes = hourlyScreenMinutes[hour] ?: 0,
                focusMinutes = focusByHour[hour] ?: 0,
            )
        }
    }

    fun buildDailyTrend(
        sessions: List<FocusSessionEntity>,
        blockEvents: List<BlockEventEntity>,
        screenMinutesByDay: Map<LocalDate, Int>,
        days: Int,
        today: LocalDate = LocalDate.now(zoneId),
        zone: ZoneId = zoneId,
    ): List<DailyTrendPoint> {
        val focusByDay = sessions.groupBy {
            Instant.ofEpochMilli(it.startedAtMillis).atZone(zone).toLocalDate()
        }.mapValues { (_, list) -> list.sumOf { it.durationSeconds } / 60 }

        val blocksByDay = blockEvents.groupBy {
            Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate()
        }.mapValues { (_, list) -> list.size }

        return (days - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val label = if (days <= 7) {
                date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ROOT)
            } else {
                "${date.dayOfMonth}"
            }
            DailyTrendPoint(
                dayEpoch = date.toEpochDay(),
                label = label,
                screenMinutes = screenMinutesByDay[date] ?: 0,
                focusMinutes = focusByDay[date] ?: 0,
                blocksCount = blocksByDay[date] ?: 0,
            )
        }
    }

    fun buildHeatmapDays(
        sessions: List<FocusSessionEntity>,
        weeks: Int = 12,
        today: LocalDate = LocalDate.now(zoneId),
        zone: ZoneId = zoneId,
    ): List<Pair<LocalDate, Int>> {
        val focusByDay = sessions.groupBy {
            Instant.ofEpochMilli(it.startedAtMillis).atZone(zone).toLocalDate()
        }.mapValues { (_, list) -> list.sumOf { it.durationSeconds } / 60 }

        val totalDays = weeks * 7
        return (totalDays - 1 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            d to (focusByDay[d] ?: 0)
        }
    }

    fun buildSubjectBreakdown(
        sessions: List<FocusSessionEntity>,
        subjects: List<SubjectEntity>,
    ): List<SubjectBreakdownItem> {
        val total = sessions.sumOf { it.durationSeconds }
        if (total <= 0) return emptyList()
        val subjectMap = subjects.associateBy { it.id }
        return sessions.groupBy { it.subjectId }
            .map { (subjId, list) ->
                val secs = list.sumOf { it.durationSeconds }
                val meta = subjectMap[subjId]
                SubjectBreakdownItem(
                    subjectId = subjId,
                    name = meta?.name ?: list.firstOrNull()?.subjectName ?: "General",
                    colorHex = meta?.colorHex ?: 0xFF22E58B,
                    minutes = secs / 60,
                    percentage = secs.toFloat() / total.toFloat(),
                )
            }
            .sortedByDescending { it.minutes }
    }

    fun buildMilestones(
        sessions: List<FocusSessionEntity>,
        blockEvents: List<BlockEventEntity>,
        currentStreak: Int,
        bestStreak: Int,
        zone: ZoneId = zoneId,
    ): List<MilestoneBadge> {
        val totalMinutes = sessions.sumOf { it.durationSeconds } / 60
        val totalHours = totalMinutes / 60
        val strictSessions = sessions.count { it.completed && it.protectionMode == FocusProtectionMode.STRICT.name }
        val reelsBlocked = blockEvents.count { it.reason == "REELS_SHORTS" }
        val earlyBird = sessions.any {
            Instant.ofEpochMilli(it.startedAtMillis).atZone(zone).hour in 4..6 && it.completed
        }
        val nightOwl = sessions.any {
            Instant.ofEpochMilli(it.startedAtMillis).atZone(zone).hour >= 22 && it.completed
        }
        val streakPeak = maxOf(currentStreak, bestStreak)

        return listOf(
            MilestoneBadge("m_15m", "First Spark", "Focus 15 minutes", "✨", totalMinutes, 15, totalMinutes >= 15),
            MilestoneBadge("m_1h", "1 Hour", "Total deep focus", "⏱️", totalHours, 1, totalHours >= 1),
            MilestoneBadge("m_5h", "5 Hours", "Momentum rising", "🔥", totalHours, 5, totalHours >= 5),
            MilestoneBadge("m_10h", "10 Hours", "Steady builder", "💎", totalHours, 10, totalHours >= 10),
            MilestoneBadge("m_25h", "25 Hours", "Focused mind", "🎯", totalHours, 25, totalHours >= 25),
            MilestoneBadge("m_50h", "50 Hours", "Deep worker", "⚡", totalHours, 50, totalHours >= 50),
            MilestoneBadge("m_100h", "100 Hours", "Centurion scholar", "🏆", totalHours, 100, totalHours >= 100),
            MilestoneBadge("m_250h", "250 Hours", "Monk mode", "🧘", totalHours, 250, totalHours >= 250),
            MilestoneBadge("m_500h", "500 Hours", "Mastery path", "👑", totalHours, 500, totalHours >= 500),
            MilestoneBadge("m_1000h", "1000 Hours", "Regain Legend", "🌟", totalHours, 1000, totalHours >= 1000),
            MilestoneBadge("m_s7", "7-Day Streak", "One solid week", "📅", streakPeak, 7, streakPeak >= 7),
            MilestoneBadge("m_s30", "30-Day Streak", "Habit forged", "🛡️", streakPeak, 30, streakPeak >= 30),
            MilestoneBadge("m_reels", "Reel Slayer", "Block 50 Shorts/Reels", "✂️", reelsBlocked, 50, reelsBlocked >= 50),
            MilestoneBadge("m_strict", "Iron Will", "10 Strict sessions", "🔒", strictSessions, 10, strictSessions >= 10),
            MilestoneBadge("m_early", "Early Bird", "Session before 7 AM", "🌅", if (earlyBird) 1 else 0, 1, earlyBird),
            MilestoneBadge("m_night", "Night Owl", "Session after 10 PM", "🦉", if (nightOwl) 1 else 0, 1, nightOwl),
        )
    }

    fun calculateChallengeProgress(
        challenge: ChallengeEntity,
        sessions: List<FocusSessionEntity>,
        blockEvents: List<BlockEventEntity>,
        currentStreak: Int,
        weekSinceMillis: Long,
        zone: ZoneId = zoneId,
    ): Int {
        return when (challenge.metricType) {
            "FOCUS_MINUTES" -> totalFocusMinutesSince(sessions, weekSinceMillis)
            "STREAK_DAYS" -> currentStreak
            "BLOCKS_SAVED" -> blockEvents.count { it.timestampMillis >= weekSinceMillis }
            "STRICT_SESSIONS" -> sessions.count {
                it.completed && it.protectionMode == FocusProtectionMode.STRICT.name && it.startedAtMillis >= weekSinceMillis
            }
            "BEDTIME_NIGHTS" -> sessions
                .filter { it.completed && it.durationSeconds >= 900 && it.startedAtMillis >= weekSinceMillis }
                .map { Instant.ofEpochMilli(it.startedAtMillis).atZone(zone) }
                .filter { it.hour >= 21 || it.hour < 6 }
                .map { it.toLocalDate() }
                .distinct()
                .count()
            else -> 0
        }.coerceAtLeast(0)
    }

    data class UrgeBreakdownItem(
        val label: String,
        val count: Int,
        val fraction: Float,
    )

    fun buildUrgeBreakdown(blockEvents: List<BlockEventEntity>): List<UrgeBreakdownItem> {
        val tagged = blockEvents.map { it.intentTag.trim().ifEmpty { "Walked Away" } }
        if (tagged.isEmpty()) return emptyList()
        val total = tagged.size.toFloat()
        return tagged.groupingBy { it }.eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { (label, count) ->
                UrgeBreakdownItem(label = label, count = count, fraction = count / total)
            }
    }

    fun findPeakTemptationHour(blockEvents: List<BlockEventEntity>, zone: ZoneId = zoneId): Int? {
        if (blockEvents.isEmpty()) return null
        return blockEvents
            .groupingBy { Instant.ofEpochMilli(it.timestampMillis).atZone(zone).hour }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
    }
}
