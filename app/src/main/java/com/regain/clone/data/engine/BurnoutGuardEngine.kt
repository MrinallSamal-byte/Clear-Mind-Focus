package com.regain.clone.data.engine

import com.regain.clone.data.db.FocusSessionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class BurnoutStatus {
    HEALTHY,
    TAKE_BREAK,
    LOWER_GOAL,
    STRETCH_GOAL,
}

data class BurnoutAssessment(
    val status: BurnoutStatus,
    val headline: String,
    val recommendation: String,
    val suggestedGoalMinutes: Int,
)

object BurnoutGuardEngine {
    fun evaluate(
        sessions: List<FocusSessionEntity>,
        currentDailyGoalMinutes: Int,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): BurnoutAssessment {
        val byDay = sessions.groupBy {
            Instant.ofEpochMilli(it.startedAtMillis).atZone(zone).toLocalDate()
        }.mapValues { (_, list) -> list.sumOf { it.durationSeconds / 60 } }

        val todayMin = byDay[today] ?: 0
        val recent3Days = (1..3).map { byDay[today.minusDays(it.toLong())] ?: 0 }
        val avgRecent = recent3Days.average()

        // Heavy overwork guard (> 6h today)
        if (todayMin >= 360) {
            return BurnoutAssessment(
                status = BurnoutStatus.TAKE_BREAK,
                headline = "Rest is part of focus",
                recommendation = "You've logged ${todayMin / 60}h+ today. Take a real walk and hydrate before another block.",
                suggestedGoalMinutes = currentDailyGoalMinutes,
            )
        }

        // Compassionately step down goal after 3 missed days well under target
        if (currentDailyGoalMinutes >= 90 && recent3Days.all { it < currentDailyGoalMinutes * 0.55 }) {
            val gentler = ((currentDailyGoalMinutes * 0.75).toInt() / 15) * 15
            return BurnoutAssessment(
                status = BurnoutStatus.LOWER_GOAL,
                headline = "Consider a lighter goal",
                recommendation = "3 light days in a row. Stepping down to ${gentler}m helps rebuild unstoppable momentum.",
                suggestedGoalMinutes = gentler.coerceAtLeast(30),
            )
        }

        // Gently stretch goal when consistently crushing it
        if (currentDailyGoalMinutes < 420 && recent3Days.all { it >= currentDailyGoalMinutes }) {
            val higher = ((avgRecent * 1.1).toInt() / 15) * 15
            val target = higher.coerceIn(currentDailyGoalMinutes + 15, 480)
            return BurnoutAssessment(
                status = BurnoutStatus.STRETCH_GOAL,
                headline = "Ready to level up?",
                recommendation = "You beat your goal 3 days straight! Try stretching to ${target}m.",
                suggestedGoalMinutes = target,
            )
        }

        return BurnoutAssessment(
            status = BurnoutStatus.HEALTHY,
            headline = "Pace looks sustainable",
            recommendation = "Keep pairing deep focus blocks with short screen-free breaks.",
            suggestedGoalMinutes = currentDailyGoalMinutes,
        )
    }
}
