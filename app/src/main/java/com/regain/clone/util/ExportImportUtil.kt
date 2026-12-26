package com.regain.clone.util

import com.regain.clone.data.db.AppGroupEntity
import com.regain.clone.data.db.AppRuleEntity
import com.regain.clone.data.db.BlockedSiteEntity
import com.regain.clone.data.db.FocusSessionEntity
import com.regain.clone.data.db.FocusTaskEntity
import com.regain.clone.data.db.ScheduleEntity
import com.regain.clone.data.db.SubjectEntity
import com.regain.clone.data.db.YoutubeRuleEntity
import com.regain.clone.data.model.AppSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class RegainBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val settings: AppSettings,
    val subjects: List<SubjectEntity>,
    val sessions: List<FocusSessionEntity>,
    val appRules: List<AppRuleEntity>,
    val appGroups: List<AppGroupEntity>,
    val schedules: List<ScheduleEntity>,
    val blockedSites: List<BlockedSiteEntity>,
    val youtubeRules: List<YoutubeRuleEntity>,
    val tasks: List<FocusTaskEntity>,
)

@Serializable
data class YoutubeAllowlistBackup(
    val allowedChannels: List<String>,
    val blockedKeywords: List<String>,
)

@Serializable
data class FocusRulesetPack(
    val schemaVersion: Int = 1,
    val name: String = "Regain Ruleset Pack",
    val goalMinutes: Int = 180,
    val blockedCategories: Set<String> = emptySet(),
    val appRules: List<AppRuleEntity> = emptyList(),
    val schedules: List<ScheduleEntity> = emptyList(),
    val blockedSites: List<BlockedSiteEntity> = emptyList(),
    val youtubeRules: List<YoutubeRuleEntity> = emptyList(),
)

object ExportImportUtil {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val compactJson = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    private const val MAX_IMPORT_BYTES = 2 * 1024 * 1024 // 2 MB DoS guard

    fun encodeRulesetPack(pack: FocusRulesetPack, compact: Boolean = false): String =
        if (compact) compactJson.encodeToString(pack) else json.encodeToString(pack)

    fun decodeRulesetPack(rawJson: String): Result<FocusRulesetPack> {
        if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_IMPORT_BYTES) {
            return Result.failure(IllegalArgumentException("Ruleset pack exceeds 2 MB limit."))
        }
        return runCatching { json.decodeFromString<FocusRulesetPack>(rawJson) }
    }

    fun encodeAppRule(rule: AppRuleEntity): String = compactJson.encodeToString(rule)

    fun decodeAppRule(rawJson: String): AppRuleEntity? =
        runCatching { json.decodeFromString<AppRuleEntity>(rawJson) }.getOrNull()

    fun encodeBackup(payload: RegainBackupPayload): String = json.encodeToString(payload)

    fun decodeBackup(rawJson: String): Result<RegainBackupPayload> {
        if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_IMPORT_BYTES) {
            return Result.failure(IllegalArgumentException("Backup payload exceeds 2 MB limit."))
        }
        return runCatching { json.decodeFromString<RegainBackupPayload>(rawJson) }
    }

    fun encodeYoutubeList(rules: List<YoutubeRuleEntity>): String {
        val payload = YoutubeAllowlistBackup(
            allowedChannels = rules.filter { it.ruleType == "CHANNEL_ALLOW" }.map { it.value },
            blockedKeywords = rules.filter { it.ruleType == "KEYWORD_BLOCK" }.map { it.value },
        )
        return json.encodeToString(payload)
    }

    fun decodeYoutubeList(rawJson: String): Result<YoutubeAllowlistBackup> {
        if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_IMPORT_BYTES) {
            return Result.failure(IllegalArgumentException("Allowlist JSON exceeds 2 MB limit."))
        }
        return runCatching { json.decodeFromString<YoutubeAllowlistBackup>(rawJson) }
    }

    fun sessionsToCsv(sessions: List<FocusSessionEntity>): String {
        val header = "id,subject,tag,mode,protection_mode,started_at,duration_seconds,target_seconds,completed,rating,xp_earned,note"
        val rows = sessions.map { s ->
            listOf(
                s.id.toString(),
                csvEscape(s.subjectName),
                csvEscape(s.tag),
                s.mode,
                s.protectionMode,
                s.startedAtMillis.toString(),
                s.durationSeconds.toString(),
                s.targetSeconds.toString(),
                s.completed.toString(),
                s.rating.toString(),
                s.xpEarned.toString(),
                csvEscape(s.note),
            ).joinToString(",")
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    private fun csvEscape(raw: String): String {
        // Defuse CSV formula injection (=, +, -, @, tab, CR) when opened in Excel/Sheets
        val neutralized = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else {
            raw
        }
        val escaped = neutralized.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
