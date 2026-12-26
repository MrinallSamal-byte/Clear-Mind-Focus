package com.regain.clone.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.regain.clone.data.db.AppGroupEntity
import com.regain.clone.data.db.AppRuleEntity
import com.regain.clone.data.db.BlockEventEntity
import com.regain.clone.data.db.BlockedNotificationEntity
import com.regain.clone.data.db.BlockedSiteEntity
import com.regain.clone.data.db.FocusSessionEntity
import com.regain.clone.data.db.FocusTaskEntity
import com.regain.clone.data.db.RegainDatabase
import com.regain.clone.data.db.ScheduleEntity
import com.regain.clone.data.db.SubjectEntity
import com.regain.clone.data.db.YoutubeRuleEntity
import com.regain.clone.data.engine.ContentFilterLists
import com.regain.clone.data.engine.RoutinePreset
import com.regain.clone.data.engine.StatsCalculator
import com.regain.clone.data.model.AppSettings
import com.regain.clone.data.model.BlockReason
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.TimerMode
import com.regain.clone.data.prefs.SettingsStore
import com.regain.clone.util.ExportImportUtil
import com.regain.clone.util.FocusRulesetPack
import com.regain.clone.util.RegainBackupPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import java.util.UUID

class RegainRepository(
    context: Context,
    val db: RegainDatabase,
    val settingsStore: SettingsStore,
) {
    val usageStatsRepository = UsageStatsRepository(context)
    val socialRepository = SocialRepository(db.socialDao())

    val settings: StateFlow<AppSettings> = settingsStore.settings
    val subjects: Flow<List<SubjectEntity>> = db.subjectDao().observeAll()
    val sessions: Flow<List<FocusSessionEntity>> = db.focusSessionDao().observeAll()
    val appRules: Flow<List<AppRuleEntity>> = db.appRuleDao().observeAll()
    val appGroups: Flow<List<AppGroupEntity>> = db.appGroupDao().observeAll()
    val schedules: Flow<List<ScheduleEntity>> = db.scheduleDao().observeAll()
    val blockedSites: Flow<List<BlockedSiteEntity>> = db.blockedSiteDao().observeAll()
    val youtubeRules: Flow<List<YoutubeRuleEntity>> = db.youtubeRuleDao().observeAll()
    val tasks: Flow<List<FocusTaskEntity>> = db.focusTaskDao().observeAll()
    val blockedNotifications: Flow<List<BlockedNotificationEntity>> = db.blockedNotificationDao().observeRecent()
    val blockEvents: Flow<List<BlockEventEntity>> = db.blockEventDao().observeRecent()

    suspend fun ensureSeeded() {
        val existingSubjects = db.subjectDao().getAll()
        if (existingSubjects.isEmpty()) {
            db.subjectDao().upsertAll(defaultSubjects())
        }
        val existingGroups = db.appGroupDao().getAll()
        if (existingGroups.isEmpty()) {
            db.appGroupDao().upsertAll(defaultAppGroups())
        }
        val existingSchedules = db.scheduleDao().getAll()
        if (existingSchedules.isEmpty()) {
            db.scheduleDao().upsertAll(defaultSchedules())
        }
        val existingYoutube = db.youtubeRuleDao().getAll()
        if (existingYoutube.isEmpty()) {
            val allows = ContentFilterLists.defaultEducationalChannels.mapIndexed { idx, ch ->
                YoutubeRuleEntity("yt_allow_$idx", ch, "CHANNEL_ALLOW", true)
            }
            val blocks = ContentFilterLists.defaultBlockedYoutubeKeywords.mapIndexed { idx, kw ->
                YoutubeRuleEntity("yt_block_$idx", kw, "KEYWORD_BLOCK", true)
            }
            db.youtubeRuleDao().upsertAll(allows + blocks)
        }
        val existingRules = db.appRuleDao().getAll()
        if (existingRules.isEmpty()) {
            db.appRuleDao().upsertAll(defaultAppRules())
        }
        val existingSites = db.blockedSiteDao().getAll()
        if (existingSites.isEmpty()) {
            db.blockedSiteDao().upsertAll(defaultBlockedSites())
        }
        val existingTasks = db.focusTaskDao().getAll()
        if (existingTasks.isEmpty()) {
            db.focusTaskDao().upsertAll(defaultTasks())
        }
        val existingSessions = db.focusSessionDao().getAll()
        if (existingSessions.isEmpty()) {
            db.focusSessionDao().insertAll(defaultStarterSessions())
        }
        val existingBlocks = db.blockEventDao().observeRecent().first()
        if (existingBlocks.isEmpty()) {
            val now = System.currentTimeMillis()
            listOf(
                BlockEventEntity(packageName = "com.instagram.android", targetLabel = "Instagram Reels", reason = BlockReason.REELS_SHORTS.name, timestampMillis = now - 35 * 60_000L, estimatedSecondsSaved = 420),
                BlockEventEntity(packageName = "com.google.android.youtube", targetLabel = "YouTube Shorts", reason = BlockReason.REELS_SHORTS.name, timestampMillis = now - 95 * 60_000L, estimatedSecondsSaved = 360),
                BlockEventEntity(packageName = "com.instagram.android", targetLabel = "Instagram", reason = BlockReason.FOCUS_SESSION.name, timestampMillis = now - 140 * 60_000L, estimatedSecondsSaved = 300),
            ).forEach { db.blockEventDao().insert(it) }
        }

        socialRepository.seedSocialIfEmpty(
            existingFriends = db.socialDao().observeFriends().first(),
            existingRooms = db.socialDao().observeRooms().first(),
            existingChallenges = db.socialDao().observeChallenges().first(),
        )
    }

    suspend fun recordSession(
        subjectId: String,
        subjectName: String,
        tag: String,
        mode: TimerMode,
        protectionMode: FocusProtectionMode,
        startedAtMillis: Long,
        endedAtMillis: Long,
        durationSeconds: Int,
        targetSeconds: Int,
        completed: Boolean,
        linkedTaskId: String? = null,
        linkedRoomId: String? = null,
    ): Long {
        val xp = StatsCalculator.calculateXp(durationSeconds, protectionMode, completed)
        val id = db.focusSessionDao().insert(
            FocusSessionEntity(
                subjectId = subjectId,
                subjectName = subjectName,
                tag = tag,
                mode = mode.name,
                protectionMode = protectionMode.name,
                startedAtMillis = startedAtMillis,
                endedAtMillis = endedAtMillis,
                durationSeconds = durationSeconds,
                targetSeconds = targetSeconds,
                completed = completed,
                xpEarned = xp,
                linkedTaskId = linkedTaskId,
                linkedRoomId = linkedRoomId,
            ),
        )
        if (completed && linkedTaskId != null) {
            val task = db.focusTaskDao().getAll().firstOrNull { it.id == linkedTaskId }
            if (task != null) {
                val nextDone = task.completedPomodoros + 1
                db.focusTaskDao().upsert(
                    task.copy(
                        completedPomodoros = nextDone,
                        isDone = nextDone >= task.targetPomodoros,
                    ),
                )
            }
        }
        return id
    }

    suspend fun updateSessionReflection(sessionId: Long, rating: Int, note: String) {
        val existing = db.focusSessionDao().getById(sessionId) ?: return
        db.focusSessionDao().update(existing.copy(rating = rating, note = note.trim()))
    }

    suspend fun deleteSession(session: FocusSessionEntity) = db.focusSessionDao().delete(session)

    suspend fun upsertSubject(name: String, emoji: String, colorHex: Long, weeklyGoalMinutes: Int, id: String? = null) {
        val entity = SubjectEntity(
            id = id ?: "subj_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            emoji = emoji.ifEmpty { "📚" },
            colorHex = colorHex,
            weeklyGoalMinutes = weeklyGoalMinutes.coerceAtLeast(30),
        )
        db.subjectDao().upsert(entity)
    }

    suspend fun deleteSubject(subject: SubjectEntity) {
        if (!subject.isDefault) db.subjectDao().delete(subject)
    }

    suspend fun upsertAppRule(rule: AppRuleEntity) = db.appRuleDao().upsert(rule.copy(updatedAt = System.currentTimeMillis()))

    suspend fun grantTempAllow(packageName: String, appName: String, durationMinutes: Int) {
        val existing = db.appRuleDao().getByPackage(packageName)
            ?: AppRuleEntity(packageName = packageName, appName = appName, blockDuringFocus = false, muteNotifications = false)
        db.appRuleDao().upsert(existing.copy(tempAllowUntilMillis = System.currentTimeMillis() + durationMinutes * 60_000L))
    }

    suspend fun deleteAppGroup(group: AppGroupEntity) {
        db.withTransaction {
            db.appRuleDao().getAll().filter { it.groupId == group.id }.forEach { rule ->
                db.appRuleDao().upsert(rule.copy(groupId = null))
            }
            db.scheduleDao().getAll().filter { it.groupId == group.id }.forEach { sch ->
                db.scheduleDao().upsert(sch.copy(groupId = null))
            }
            db.appGroupDao().delete(group)
        }
    }

    suspend fun upsertAppGroup(group: AppGroupEntity) = db.appGroupDao().upsert(group)

    suspend fun upsertSchedule(schedule: ScheduleEntity) = db.scheduleDao().upsert(schedule)
    suspend fun deleteSchedule(schedule: ScheduleEntity) = db.scheduleDao().delete(schedule)

    suspend fun addBlockedSite(domain: String, label: String = "", category: String = "CUSTOM") {
        val clean = domain.trim().lowercase()
            .removePrefix("https://").removePrefix("http://").removePrefix("www.")
            .substringBefore("/").substringBefore("?").substringBefore("#").substringBefore(":")
        if (clean.isEmpty() || !clean.contains(".")) return
        db.blockedSiteDao().upsert(BlockedSiteEntity(domain = clean, label = label.ifBlank { clean }, category = category))
    }

    suspend fun toggleBlockedSite(site: BlockedSiteEntity) = db.blockedSiteDao().upsert(site.copy(isEnabled = !site.isEnabled))
    suspend fun deleteBlockedSite(site: BlockedSiteEntity) = db.blockedSiteDao().delete(site)

    suspend fun addYoutubeRule(value: String, ruleType: String) {
        val clean = value.trim()
        if (clean.isEmpty()) return
        val id = "${ruleType.lowercase()}_${clean.lowercase().hashCode()}"
        db.youtubeRuleDao().upsert(YoutubeRuleEntity(id = id, value = clean, ruleType = ruleType, isEnabled = true))
    }

    suspend fun toggleYoutubeRule(rule: YoutubeRuleEntity) = db.youtubeRuleDao().upsert(rule.copy(isEnabled = !rule.isEnabled))
    suspend fun deleteYoutubeRule(rule: YoutubeRuleEntity) = db.youtubeRuleDao().delete(rule)

    suspend fun importYoutubeAllowlistJson(rawJson: String): Result<Int> {
        return ExportImportUtil.decodeYoutubeList(rawJson).map { backup ->
            val allows = backup.allowedChannels.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { ch ->
                YoutubeRuleEntity("channel_allow_${ch.lowercase().hashCode()}", ch, "CHANNEL_ALLOW", true)
            }
            val blocks = backup.blockedKeywords.map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { kw ->
                YoutubeRuleEntity("keyword_block_${kw.lowercase().hashCode()}", kw, "KEYWORD_BLOCK", true)
            }
            db.youtubeRuleDao().upsertAll(allows + blocks)
            allows.size + blocks.size
        }
    }

    suspend fun upsertTask(title: String, subjectId: String, targetPomodoros: Int, priority: Int = 1) {
        if (title.isBlank()) return
        db.focusTaskDao().upsert(
            FocusTaskEntity(
                id = "task_${UUID.randomUUID().toString().take(8)}",
                title = title.trim(),
                subjectId = subjectId,
                targetPomodoros = targetPomodoros.coerceIn(1, 12),
                priority = priority,
            ),
        )
    }

    suspend fun toggleTaskDone(task: FocusTaskEntity) = db.focusTaskDao().upsert(task.copy(isDone = !task.isDone))
    suspend fun deleteTask(task: FocusTaskEntity) = db.focusTaskDao().delete(task)

    suspend fun logBlockEvent(
        packageName: String,
        targetLabel: String,
        reason: BlockReason,
        estimatedSecondsSaved: Int = 180,
        bypassed: Boolean = false,
        intentTag: String = "",
    ): Long {
        return db.blockEventDao().insert(
            BlockEventEntity(
                packageName = packageName,
                targetLabel = targetLabel,
                reason = reason.name,
                timestampMillis = System.currentTimeMillis(),
                estimatedSecondsSaved = estimatedSecondsSaved,
                bypassed = bypassed,
                intentTag = intentTag.take(40),
            ),
        )
    }

    suspend fun recordBlockIntent(packageName: String, intentTag: String, bypassed: Boolean) {
        val latest = db.blockEventDao().getLatestForPackage(packageName)
        if (latest != null && System.currentTimeMillis() - latest.timestampMillis < 5 * 60_000L) {
            db.blockEventDao().updateIntent(latest.id, intentTag.take(40), bypassed)
        }
    }

    suspend fun applyRoutinePreset(preset: RoutinePreset) {
        settingsStore.update { curr ->
            val allowedCats = if (curr.isProUnlocked) preset.blockedCategories else setOf(com.regain.clone.data.model.WebsiteCategory.ADULT)
            val nextSounds = if (preset.soundTrack != null && (!preset.soundTrack.isPro || curr.isProUnlocked)) {
                mapOf(preset.soundTrack.name to 0.45f)
            } else {
                curr.soundVolumes
            }
            curr.copy(
                activeRoutineId = preset.id,
                dailyFocusGoalMinutes = preset.dailyFocusGoalMinutes,
                defaultTimerMinutes = preset.defaultTimerMinutes,
                mindfulPauseEnabled = true,
                mindfulPauseSeconds = preset.mindfulPauseSeconds,
                escalatingPauseEnabled = preset.escalatingPause,
                cognitiveChallengeMode = preset.cognitiveMode,
                blockedWebsiteCategories = allowedCats,
                adultContentBlockEnabled = com.regain.clone.data.model.WebsiteCategory.ADULT in allowedCats,
                notificationShieldDuringFocus = preset.notificationShield,
                notificationShieldDuringSchedules = preset.notificationShield,
                soundVolumes = nextSounds,
            )
        }
        if (preset.blockSocialAlways) {
            val targetPkgs = mapOf(
                "com.instagram.android" to "Instagram",
                "com.facebook.katana" to "Facebook",
                "com.zhiliaoapp.musically" to "TikTok",
                "com.snapchat.android" to "Snapchat",
                "com.reddit.frontpage" to "Reddit",
                "com.twitter.android" to "X",
                "com.google.android.youtube" to "YouTube",
                "com.netflix.mediaclient" to "Netflix",
                "in.startv.hotstar" to "Hotstar",
            )
            val existingByPkg = db.appRuleDao().getAll().associateBy { it.packageName }
            val installedPkgs = usageStatsRepository.getInstalledApps(usageStatsRepository.queryTodayUsage())
                .map { it.packageName }.toSet()
            val now = System.currentTimeMillis()
            targetPkgs.forEach { (pkg, fallbackName) ->
                val existing = existingByPkg[pkg]
                if (existing != null) {
                    db.appRuleDao().upsert(existing.copy(isBlockedAlways = true, blockDuringFocus = true, updatedAt = now))
                } else if (pkg in installedPkgs) {
                    db.appRuleDao().upsert(
                        AppRuleEntity(
                            packageName = pkg,
                            appName = fallbackName,
                            isBlockedAlways = true,
                            blockDuringFocus = true,
                            appClassification = "DISTRACTING",
                            updatedAt = now,
                        ),
                    )
                }
            }
        }
    }

    suspend fun exportRulesetPack(name: String, compact: Boolean = false): String {
        val pack = FocusRulesetPack(
            name = name.trim().ifBlank { "Regain Focus Pack" },
            goalMinutes = settingsStore.current.dailyFocusGoalMinutes,
            blockedCategories = settingsStore.current.blockedWebsiteCategories.map { it.name }.toSet(),
            appRules = db.appRuleDao().getAll().take(if (compact) 6 else 50),
            schedules = db.scheduleDao().getAll().take(if (compact) 3 else 25),
            blockedSites = db.blockedSiteDao().getAll().take(if (compact) 8 else 100),
            youtubeRules = db.youtubeRuleDao().getAll().take(if (compact) 8 else 100),
        )
        return ExportImportUtil.encodeRulesetPack(pack, compact = compact)
    }

    suspend fun importRulesetPack(rawJson: String): Result<String> {
        return ExportImportUtil.decodeRulesetPack(rawJson).map { pack ->
            val current = settingsStore.current
            val now = System.currentTimeMillis()
            val lockedNow = current.isStrictLockedNow(now)
            val safeCats = pack.blockedCategories.mapNotNull { name ->
                runCatching { com.regain.clone.data.model.WebsiteCategory.valueOf(name) }.getOrNull()
            }.filter { !it.isPro || current.isProUnlocked }.toSet()

            val existingRules = db.appRuleDao().getAll().associateBy { it.packageName }
            val safeRules = pack.appRules.mapNotNull { rule ->
                if (rule.packageName.isBlank()) return@mapNotNull null
                val existing = existingRules[rule.packageName]
                if (lockedNow && existing?.strictLock == true) return@mapNotNull existing
                rule.copy(
                    appName = rule.appName.take(60).ifBlank { rule.packageName.substringAfterLast('.') },
                    dailyLimitMinutes = rule.dailyLimitMinutes.coerceIn(0, 1440),
                    dailyOpenLimit = rule.dailyOpenLimit.coerceIn(0, 200),
                    sessionAllowanceMinutes = rule.sessionAllowanceMinutes.coerceIn(0, 240),
                    sessionCooldownMinutes = rule.sessionCooldownMinutes.coerceIn(0, 240),
                    strictLock = rule.strictLock && current.isProUnlocked,
                    tempAllowUntilMillis = 0L,
                    updatedAt = now,
                )
            }
            val safeSchedules = pack.schedules.mapNotNull { sch ->
                if (sch.name.isBlank() || sch.daysOfWeek.isEmpty()) return@mapNotNull null
                sch.copy(
                    name = sch.name.take(60),
                    startMinuteOfDay = sch.startMinuteOfDay.coerceIn(0, 1439),
                    endMinuteOfDay = sch.endMinuteOfDay.coerceIn(0, 1439),
                    isStrictMode = sch.isStrictMode && current.isProUnlocked,
                )
            }
            val safeSites = pack.blockedSites.filter { it.domain.contains(".") }.map {
                it.copy(domain = it.domain.trim().lowercase().take(120), label = it.label.take(80))
            }

            db.withTransaction {
                if (safeRules.isNotEmpty()) db.appRuleDao().upsertAll(safeRules)
                if (safeSchedules.isNotEmpty()) db.scheduleDao().upsertAll(safeSchedules)
                if (safeSites.isNotEmpty()) db.blockedSiteDao().upsertAll(safeSites)
                if (pack.youtubeRules.isNotEmpty()) db.youtubeRuleDao().upsertAll(pack.youtubeRules)
            }
            settingsStore.update {
                val mergedCats = if (safeCats.isNotEmpty()) safeCats else it.blockedWebsiteCategories
                it.copy(
                    dailyFocusGoalMinutes = pack.goalMinutes.coerceIn(15, 720),
                    blockedWebsiteCategories = mergedCats,
                    adultContentBlockEnabled = com.regain.clone.data.model.WebsiteCategory.ADULT in mergedCats,
                )
            }
            pack.name
        }
    }

    suspend fun logBlockedNotification(packageName: String, appName: String, title: String, text: String, reason: String) {
        db.blockedNotificationDao().insert(
            BlockedNotificationEntity(
                packageName = packageName,
                appName = appName,
                title = title,
                text = text,
                timestampMillis = System.currentTimeMillis(),
                reason = reason,
            ),
        )
    }

    suspend fun markAllNotificationsReviewed() = db.blockedNotificationDao().markAllReviewed()
    suspend fun clearBlockedNotifications() = db.blockedNotificationDao().clear()

    suspend fun exportBackupJson(): String {
        val payload = RegainBackupPayload(
            settings = settingsStore.current,
            subjects = db.subjectDao().getAll(),
            sessions = db.focusSessionDao().getAll(),
            appRules = db.appRuleDao().getAll(),
            appGroups = db.appGroupDao().getAll(),
            schedules = db.scheduleDao().getAll(),
            blockedSites = db.blockedSiteDao().getAll(),
            youtubeRules = db.youtubeRuleDao().getAll(),
            tasks = db.focusTaskDao().getAll(),
        )
        return ExportImportUtil.encodeBackup(payload)
    }

    suspend fun exportSessionsCsv(): String = ExportImportUtil.sessionsToCsv(db.focusSessionDao().getAll())

    suspend fun importBackupJson(rawJson: String): Result<Unit> {
        return ExportImportUtil.decodeBackup(rawJson).map { p ->
            val current = settingsStore.current
            val preservePro = current.isProUnlocked
            val now = System.currentTimeMillis()
            val lockedNow = current.isStrictLockedNow(now)
            // Never allow an imported backup to downgrade active Strict Lock, Partner PIN, Physical Key, or Cooldown Queue
            val safeStrictLock = if (lockedNow) {
                maxOf(current.strictLockUntilEpochMillis, p.settings.strictLockUntilEpochMillis)
            } else {
                p.settings.strictLockUntilEpochMillis
            }
            val safeGrayscale = p.settings.grayscaleStrength.let {
                if (it.isNaN() || it.isInfinite()) 0.72f else it.coerceIn(0.2f, 0.85f)
            }
            val sanitizedSettings = p.settings.copy(
                isProUnlocked = preservePro,
                strictLockUntilEpochMillis = safeStrictLock,
                partnerPinEnabled = if (current.partnerPinEnabled) true else p.settings.partnerPinEnabled,
                partnerPinHash = if (current.partnerPinEnabled) current.partnerPinHash else p.settings.partnerPinHash,
                physicalKeyEnabled = if (current.physicalKeyEnabled) true else p.settings.physicalKeyEnabled,
                physicalKeyValueHash = if (current.physicalKeyEnabled) current.physicalKeyValueHash else p.settings.physicalKeyValueHash,
                physicalKeyLabel = if (current.physicalKeyEnabled) current.physicalKeyLabel else p.settings.physicalKeyLabel.take(40),
                physicalKeyEmergencyLeft = if (current.physicalKeyEnabled) current.physicalKeyEmergencyLeft.coerceIn(0, 2) else p.settings.physicalKeyEmergencyLeft.coerceIn(0, 2),
                ruleEditCooldownMinutes = maxOf(
                    if (current.ruleEditCooldownMinutes > 0) current.ruleEditCooldownMinutes else 0,
                    p.settings.ruleEditCooldownMinutes.coerceIn(0, 1440),
                ),
                pendingRuleChanges = if (current.pendingRuleChanges.isNotEmpty()) current.pendingRuleChanges else p.settings.pendingRuleChanges,
                savedDndFilter = current.savedDndFilter,
                stepUnlockTarget = p.settings.stepUnlockTarget.coerceIn(10, 200),
                bedtimeStartMinute = p.settings.bedtimeStartMinute.coerceIn(0, 1439),
                bedtimeEndMinute = p.settings.bedtimeEndMinute.coerceIn(0, 1439),
                grayscaleStrength = safeGrayscale,
                bonusGardenSeeds = p.settings.bonusGardenSeeds.coerceAtLeast(0),
                defaultTimerMinutes = p.settings.defaultTimerMinutes.coerceIn(5, 240),
                pomodoroFocusMinutes = p.settings.pomodoroFocusMinutes.coerceIn(5, 180),
                pomodoroShortBreakMinutes = p.settings.pomodoroShortBreakMinutes.coerceIn(1, 30),
                pomodoroLongBreakMinutes = p.settings.pomodoroLongBreakMinutes.coerceIn(5, 60),
                pomodoroCyclesBeforeLong = p.settings.pomodoroCyclesBeforeLong.coerceIn(1, 12),
                mindfulPauseSeconds = p.settings.mindfulPauseSeconds.coerceIn(3, 25),
                dailyFocusGoalMinutes = p.settings.dailyFocusGoalMinutes.coerceIn(15, 960),
                dailyScreenLimitMinutes = p.settings.dailyScreenLimitMinutes.coerceIn(15, 720),
                streakFreezesRemaining = p.settings.streakFreezesRemaining.coerceIn(0, 5),
                dailyShortFeedCap = p.settings.dailyShortFeedCap.coerceIn(1, 50),
                userName = p.settings.userName.take(40).ifBlank { "Focus Explorer" },
                targetExamName = p.settings.targetExamName.take(60),
            )
            db.withTransaction {
                val preservedStrictRules = if (lockedNow) db.appRuleDao().getAll().filter { it.strictLock } else emptyList()
                val preservedStrictSchedules = if (lockedNow) db.scheduleDao().getAll().filter { it.isStrictMode } else emptyList()
                db.subjectDao().clear()
                db.subjectDao().upsertAll(p.subjects.ifEmpty { defaultSubjects() })
                db.focusSessionDao().clear()
                db.focusSessionDao().insertAll(p.sessions)
                db.appRuleDao().clear()
                db.appRuleDao().upsertAll(
                    p.appRules.map {
                        it.copy(
                            dailyLimitMinutes = it.dailyLimitMinutes.coerceIn(0, 1440),
                            dailyOpenLimit = it.dailyOpenLimit.coerceIn(0, 200),
                            sessionAllowanceMinutes = it.sessionAllowanceMinutes.coerceIn(0, 240),
                            sessionCooldownMinutes = it.sessionCooldownMinutes.coerceIn(0, 240),
                        )
                    },
                )
                if (preservedStrictRules.isNotEmpty()) db.appRuleDao().upsertAll(preservedStrictRules)
                db.appGroupDao().clear()
                db.appGroupDao().upsertAll(p.appGroups)
                db.scheduleDao().clear()
                db.scheduleDao().upsertAll(p.schedules)
                if (preservedStrictSchedules.isNotEmpty()) db.scheduleDao().upsertAll(preservedStrictSchedules)
                db.blockedSiteDao().clear()
                db.blockedSiteDao().upsertAll(p.blockedSites)
                db.youtubeRuleDao().clear()
                db.youtubeRuleDao().upsertAll(p.youtubeRules)
                db.focusTaskDao().clear()
                db.focusTaskDao().upsertAll(p.tasks)
            }
            settingsStore.replace(sanitizedSettings)
        }
    }

    companion object {
        fun defaultSubjects(): List<SubjectEntity> = listOf(
            SubjectEntity("subj_general", "Deep Work", 0xFF22E58B, "🎯", 420, isDefault = true),
            SubjectEntity("subj_physics", "Physics", 0xFF60A5FA, "⚛️", 360),
            SubjectEntity("subj_maths", "Mathematics", 0xFFC084FC, "📐", 360),
            SubjectEntity("subj_coding", "Coding & DSA", 0xFFF59E0B, "💻", 480),
            SubjectEntity("subj_reading", "Reading", 0xFF2DD4BF, "📖", 210),
        )

        fun defaultAppGroups(): List<AppGroupEntity> = listOf(
            AppGroupEntity(
                id = "grp_social",
                name = "Social Media",
                emoji = "📱",
                colorHex = 0xFFFB7185,
                sharedDailyLimitMinutes = 45,
                blockDuringFocus = true,
                isEnabled = true,
                packagesCsv = "com.instagram.android,com.facebook.katana,com.snapchat.android,com.zhiliaoapp.musically,com.reddit.frontpage,com.twitter.android",
            ),
            AppGroupEntity(
                id = "grp_video",
                name = "Video & Streaming",
                emoji = "🎬",
                colorHex = 0xFFF59E0B,
                sharedDailyLimitMinutes = 60,
                blockDuringFocus = true,
                isEnabled = false,
                packagesCsv = "com.google.android.youtube,com.netflix.mediaclient,in.startv.hotstar",
            ),
        )

        fun defaultSchedules(): List<ScheduleEntity> = listOf(
            ScheduleEntity(
                id = "sch_morning",
                name = "Morning Study",
                emoji = "🌅",
                startMinuteOfDay = 6 * 60,
                endMinuteOfDay = 9 * 60,
                daysOfWeekCsv = "1,2,3,4,5,6",
                isEnabled = true,
                isStrictMode = true,
                muteNotifications = true,
                lockReelsShorts = true,
                groupId = "grp_social",
                packagesCsv = "com.instagram.android,com.google.android.youtube",
            ),
            ScheduleEntity(
                id = "sch_deepwork",
                name = "Deep Work Block",
                emoji = "💻",
                startMinuteOfDay = 10 * 60,
                endMinuteOfDay = 13 * 60,
                daysOfWeekCsv = "1,2,3,4,5",
                isEnabled = false,
                isStrictMode = false,
                muteNotifications = true,
                lockReelsShorts = true,
                groupId = "grp_social",
                packagesCsv = "com.instagram.android,com.reddit.frontpage",
            ),
        )

        fun defaultAppRules(): List<AppRuleEntity> = listOf(
            AppRuleEntity("com.instagram.android", "Instagram", blockDuringFocus = true, dailyLimitMinutes = 30, dailyOpenLimit = 10, mindfulPauseEnabled = true, groupId = "grp_social", appClassification = "DISTRACTING"),
            AppRuleEntity("com.google.android.youtube", "YouTube", blockDuringFocus = false, dailyLimitMinutes = 60, mindfulPauseEnabled = true, groupId = "grp_video", appClassification = "NEUTRAL"),
            AppRuleEntity("com.zhiliaoapp.musically", "TikTok", blockDuringFocus = true, dailyLimitMinutes = 20, mindfulPauseEnabled = true, groupId = "grp_social", appClassification = "DISTRACTING"),
            AppRuleEntity("com.snapchat.android", "Snapchat", blockDuringFocus = true, dailyLimitMinutes = 20, groupId = "grp_social", appClassification = "DISTRACTING"),
            AppRuleEntity("com.reddit.frontpage", "Reddit", blockDuringFocus = true, dailyLimitMinutes = 25, groupId = "grp_social", appClassification = "DISTRACTING"),
        )

        fun defaultBlockedSites(): List<BlockedSiteEntity> = listOf(
            BlockedSiteEntity("instagram.com", "Instagram Web", true, "SOCIAL"),
            BlockedSiteEntity("reddit.com", "Reddit Web", false, "SOCIAL"),
            BlockedSiteEntity("x.com", "X / Twitter", false, "SOCIAL"),
        )

        fun defaultTasks(): List<FocusTaskEntity> = listOf(
            FocusTaskEntity("task_1", "Solve 20 core practice problems", "subj_maths", 3, 1, false, 2),
            FocusTaskEntity("task_2", "Revise key formulas & flashcards", "subj_physics", 2, 0, false, 1),
            FocusTaskEntity("task_3", "Read 1 chapter without phone", "subj_reading", 1, 0, false, 0),
        )

        fun defaultStarterSessions(): List<FocusSessionEntity> {
            val now = System.currentTimeMillis()
            val day = 86_400_000L
            return listOf(
                FocusSessionEntity(subjectId = "subj_general", subjectName = "Deep Work", tag = "Sprint", mode = "POMODORO", protectionMode = "STRICT", startedAtMillis = now - 2 * 3600_000L, endedAtMillis = now - 90 * 60_000L, durationSeconds = 30 * 60, targetSeconds = 25 * 60, completed = true, rating = 5, xpEarned = 123, note = "Great flow state"),
                FocusSessionEntity(subjectId = "subj_coding", subjectName = "Coding & DSA", tag = "Trees", mode = "TIMER", protectionMode = "FOCUS", startedAtMillis = now - day - 3 * 3600_000L, endedAtMillis = now - day - 2 * 3600_000L, durationSeconds = 50 * 60, targetSeconds = 50 * 60, completed = true, rating = 4, xpEarned = 145),
                FocusSessionEntity(subjectId = "subj_physics", subjectName = "Physics", tag = "Optics", mode = "POMODORO", protectionMode = "FOCUS", startedAtMillis = now - 2 * day - 4 * 3600_000L, endedAtMillis = now - 2 * day - 3 * 3600_000L, durationSeconds = 45 * 60, targetSeconds = 45 * 60, completed = true, rating = 5, xpEarned = 132),
                FocusSessionEntity(subjectId = "subj_maths", subjectName = "Mathematics", tag = "Calculus", mode = "TIMER", protectionMode = "STRICT", startedAtMillis = now - 3 * day - 2 * 3600_000L, endedAtMillis = now - 3 * day - 3600_000L, durationSeconds = 60 * 60, targetSeconds = 60 * 60, completed = true, rating = 5, xpEarned = 231),
                FocusSessionEntity(subjectId = "subj_reading", subjectName = "Reading", tag = "Deep Work Book", mode = "STOPWATCH", protectionMode = "NORMAL", startedAtMillis = now - 4 * day - 3600_000L, endedAtMillis = now - 4 * day - 20 * 60_000L, durationSeconds = 35 * 60, targetSeconds = 30 * 60, completed = true, rating = 4, xpEarned = 85),
                FocusSessionEntity(subjectId = "subj_coding", subjectName = "Coding & DSA", tag = "DP", mode = "POMODORO", protectionMode = "FOCUS", startedAtMillis = now - 5 * day - 5 * 3600_000L, endedAtMillis = now - 5 * day - 4 * 3600_000L, durationSeconds = 55 * 60, targetSeconds = 50 * 60, completed = true, rating = 5, xpEarned = 158),
            )
        }
    }
}
