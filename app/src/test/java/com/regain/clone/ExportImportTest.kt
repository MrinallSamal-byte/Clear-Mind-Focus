package com.regain.clone

import com.regain.clone.data.db.FocusSessionEntity
import com.regain.clone.data.db.SubjectEntity
import com.regain.clone.data.db.YoutubeRuleEntity
import com.regain.clone.data.model.AppSettings
import com.regain.clone.util.ExportImportUtil
import com.regain.clone.util.RegainBackupPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportImportTest {

    @Test
    fun `backup json round trips cleanly`() {
        val payload = RegainBackupPayload(
            settings = AppSettings(userName = "Mrinall", dailyFocusGoalMinutes = 240),
            subjects = listOf(SubjectEntity("s1", "DSA", 0xFF22E58B, "💻")),
            sessions = listOf(
                FocusSessionEntity(
                    id = 7,
                    subjectId = "s1",
                    subjectName = "DSA",
                    mode = "POMODORO",
                    protectionMode = "STRICT",
                    startedAtMillis = 1_700_000_000_000L,
                    endedAtMillis = 1_700_001_500_000L,
                    durationSeconds = 1500,
                    targetSeconds = 1500,
                    completed = true,
                    rating = 5,
                    note = "Solved \"hard\" graph problem",
                    xpEarned = 105,
                ),
            ),
            appRules = emptyList(),
            appGroups = emptyList(),
            schedules = emptyList(),
            blockedSites = emptyList(),
            youtubeRules = listOf(YoutubeRuleEntity("y1", "MIT OpenCourseWare", "CHANNEL_ALLOW")),
            tasks = emptyList(),
        )
        val encoded = ExportImportUtil.encodeBackup(payload)
        val decoded = ExportImportUtil.decodeBackup(encoded).getOrThrow()
        assertEquals("Mrinall", decoded.settings.userName)
        assertEquals(240, decoded.settings.dailyFocusGoalMinutes)
        assertEquals(1, decoded.sessions.size)
        assertEquals("MIT OpenCourseWare", decoded.youtubeRules.first().value)
    }

    @Test
    fun `csv escapes quotes properly`() {
        val csv = ExportImportUtil.sessionsToCsv(
            listOf(
                FocusSessionEntity(
                    id = 1,
                    subjectId = "s1",
                    subjectName = "Physics \"Core\"",
                    mode = "TIMER",
                    protectionMode = "FOCUS",
                    startedAtMillis = 1000L,
                    endedAtMillis = 2000L,
                    durationSeconds = 1800,
                    targetSeconds = 1800,
                    completed = true,
                    note = "Line, with comma",
                ),
            ),
        )
        assertTrue(csv.contains("\"Physics \"\"Core\"\"\""))
        assertTrue(csv.contains("\"Line, with comma\""))
    }

    @Test
    fun `youtube allowlist json round trips cleanly`() {
        val rules = listOf(
            YoutubeRuleEntity("a1", "Khan Academy", "CHANNEL_ALLOW"),
            YoutubeRuleEntity("b1", "prank", "KEYWORD_BLOCK"),
        )
        val raw = ExportImportUtil.encodeYoutubeList(rules)
        val parsed = ExportImportUtil.decodeYoutubeList(raw).getOrThrow()
        assertEquals(listOf("Khan Academy"), parsed.allowedChannels)
        assertEquals(listOf("prank"), parsed.blockedKeywords)
    }

    @Test
    fun `csv neutralizes formula injection prefixes`() {
        val csv = ExportImportUtil.sessionsToCsv(
            listOf(
                FocusSessionEntity(
                    id = 2,
                    subjectId = "s1",
                    subjectName = "=HYPERLINK(\"http://evil\")",
                    mode = "TIMER",
                    protectionMode = "FOCUS",
                    startedAtMillis = 1000L,
                    endedAtMillis = 2000L,
                    durationSeconds = 600,
                    targetSeconds = 600,
                    completed = true,
                    note = "+SUM(A1:A2)",
                ),
            ),
        )
        assertTrue(csv.contains("\"'=HYPERLINK"))
        assertTrue(csv.contains("\"'+SUM(A1:A2)\""))
    }

    @Test
    fun `oversized json backup is rejected safely`() {
        val huge = "a".repeat(2 * 1024 * 1024 + 10)
        assertTrue(ExportImportUtil.decodeBackup(huge).isFailure)
        assertTrue(ExportImportUtil.decodeYoutubeList(huge).isFailure)
    }
}
