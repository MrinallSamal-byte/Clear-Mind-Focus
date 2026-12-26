package com.regain.clone.data.engine

import com.regain.clone.data.db.FocusSessionEntity

data class FocusWorldState(
    val stageName: String,
    val stageLevel: Int,
    val totalSeeds: Int,
    val treesGrown: Int,
    val nextStageAtSeeds: Int,
    val stageProgress: Float,
    val floraEmojis: List<String>,
    val encouragingMessage: String,
)

/**
 * Compassionate companion growth engine (Forest-inspired without guilt or dying trees).
 * Streaks and sessions permanently enrich Rega's calm sanctuary.
 */
object FocusWorldEngine {
    private data class Stage(val level: Int, val name: String, val minSeeds: Int, val icon: String)

    private val stages = listOf(
        Stage(1, "Quiet Clearing", 0, "🌱"),
        Stage(2, "Mossy Desk", 40, "🌿"),
        Stage(3, "Sunlit Grove", 120, "🌳"),
        Stage(4, "Lantern Sanctuary", 260, "🏮"),
        Stage(5, "Cloud Observatory", 500, "✨"),
        Stage(6, "Zen Citadel", 900, "🏯"),
    )

    fun compute(
        sessions: List<FocusSessionEntity>,
        currentStreak: Int,
        bonusSeeds: Int = 0,
    ): FocusWorldState {
        val completedMins = sessions.filter { it.completed }.sumOf { it.durationSeconds / 60 }
        val partialMins = sessions.filter { !it.completed }.sumOf { it.durationSeconds / 120 }
        val totalSeeds = (completedMins + partialMins + currentStreak * 5 + bonusSeeds).coerceAtLeast(0)
        val treesGrown = (sessions.count { it.completed && it.durationSeconds >= 900 }).coerceAtLeast(0)

        val currentIdx = stages.indexOfLast { totalSeeds >= it.minSeeds }.coerceAtLeast(0)
        val current = stages[currentIdx]
        val next = stages.getOrNull(currentIdx + 1)
        val progress = if (next == null) {
            1f
        } else {
            val span = (next.minSeeds - current.minSeeds).coerceAtLeast(1)
            ((totalSeeds - current.minSeeds).toFloat() / span).coerceIn(0f, 1f)
        }

        val palette = listOf("🌱", "🌿", "🌷", "🌳", "🎋", "🌸", "🌲", "🍄")
        val floraCount = (treesGrown + 1).coerceIn(1, 14)
        val flora = List(floraCount) { idx -> palette[idx % palette.size] }

        val msg = when {
            currentStreak >= 7 -> "Your sanctuary is thriving! Every calm session adds lasting roots."
            treesGrown >= 1 -> "Nothing ever wilts here — ${treesGrown} trees standing strong."
            else -> "Complete a 15m focus session to plant your first sanctuary tree."
        }

        return FocusWorldState(
            stageName = current.name,
            stageLevel = current.level,
            totalSeeds = totalSeeds,
            treesGrown = treesGrown,
            nextStageAtSeeds = next?.minSeeds ?: current.minSeeds,
            stageProgress = progress,
            floraEmojis = flora,
            encouragingMessage = msg,
        )
    }
}
