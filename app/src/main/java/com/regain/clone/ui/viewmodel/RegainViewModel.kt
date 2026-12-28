package com.regain.clone.ui.viewmodel

import android.app.Application
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.regain.clone.RegainApp
import com.regain.clone.data.db.AppGroupEntity
import com.regain.clone.data.db.AppRuleEntity
import com.regain.clone.data.db.BlockEventEntity
import com.regain.clone.data.db.BlockedNotificationEntity
import com.regain.clone.data.db.BlockedSiteEntity
import com.regain.clone.data.db.ChallengeEntity
import com.regain.clone.data.db.FocusRoomEntity
import com.regain.clone.data.db.FocusSessionEntity
import com.regain.clone.data.db.FocusTaskEntity
import com.regain.clone.data.db.FriendEntity
import com.regain.clone.data.db.RoomMessageEntity
import com.regain.clone.data.db.ScheduleEntity
import com.regain.clone.data.db.SubjectEntity
import com.regain.clone.data.db.YoutubeRuleEntity
import com.regain.clone.data.engine.BurnoutAssessment
import com.regain.clone.data.engine.BurnoutGuardEngine
import com.regain.clone.data.engine.FocusWorldEngine
import com.regain.clone.data.engine.FocusWorldState
import com.regain.clone.data.engine.RoutinePreset
import com.regain.clone.data.engine.StatsCalculator
import com.regain.clone.data.model.AppClassification
import com.regain.clone.data.model.AppSettings
import com.regain.clone.data.model.CognitiveChallengeMode
import com.regain.clone.data.model.FeedBlockMode
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.GoalPreset
import com.regain.clone.data.model.InstalledAppInfo
import com.regain.clone.data.model.LeagueTier
import com.regain.clone.data.model.MainTab
import com.regain.clone.data.model.PendingRuleChange
import com.regain.clone.data.model.PermissionSnapshot
import com.regain.clone.data.model.RegainThemeId
import com.regain.clone.data.model.ServiceHealthState
import com.regain.clone.data.model.SessionCompleteSummary
import com.regain.clone.data.model.SoundTrackId
import com.regain.clone.data.model.TimerMode
import com.regain.clone.data.model.TimerPhase
import com.regain.clone.data.model.TimerRuntimeState
import com.regain.clone.data.model.WebsiteCategory
import com.regain.clone.data.repository.TodayUsageSnapshot
import com.regain.clone.security.PinSecurity
import com.regain.clone.service.FloatingTimerOverlay
import com.regain.clone.service.FocusTimerService
import com.regain.clone.service.PermissionHelper
import com.regain.clone.service.RegainDnsVpnService
import com.regain.clone.util.ExportImportUtil
import com.regain.clone.util.TimeFormatters
import com.regain.clone.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardMetrics(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val totalXp: Int = 0,
    val level: Int = 1,
    val levelProgress: Float = 0f,
    val todayFocusMinutes: Int = 0,
    val weekFocusMinutes: Int = 0,
    val totalFocusMinutes: Int = 0,
    val leagueTier: LeagueTier = LeagueTier.BRONZE,
    val todayBlocksCount: Int = 0,
    val todayReelsBlocked: Int = 0,
    val estimatedMinutesSavedToday: Int = 0,
    val focusScore: Int = 0,
    val streakAtRisk: Boolean = false,
)

class RegainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RegainApp
    private val repo = app.repository
    private val settingsStore = app.settingsStore

    val settings: StateFlow<AppSettings> = repo.settings
    val timerState: StateFlow<TimerRuntimeState> = app.timerState
    val serviceHealth: StateFlow<ServiceHealthState> = app.serviceHealth

    val subjects: StateFlow<List<SubjectEntity>> = repo.subjects.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sessions: StateFlow<List<FocusSessionEntity>> = repo.sessions.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val appRules: StateFlow<List<AppRuleEntity>> = repo.appRules.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val appGroups: StateFlow<List<AppGroupEntity>> = repo.appGroups.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val schedules: StateFlow<List<ScheduleEntity>> = repo.schedules.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val blockedSites: StateFlow<List<BlockedSiteEntity>> = repo.blockedSites.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val youtubeRules: StateFlow<List<YoutubeRuleEntity>> = repo.youtubeRules.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val tasks: StateFlow<List<FocusTaskEntity>> = repo.tasks.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val blockedNotifications: StateFlow<List<BlockedNotificationEntity>> = repo.blockedNotifications.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val blockEvents: StateFlow<List<BlockEventEntity>> = repo.blockEvents.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val friends: StateFlow<List<FriendEntity>> = repo.socialRepository.friends.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val rooms: StateFlow<List<FocusRoomEntity>> = repo.socialRepository.rooms.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val challenges: StateFlow<List<ChallengeEntity>> = repo.socialRepository.challenges.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _activeTab = MutableStateFlow(MainTab.FOCUS)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionSnapshot())
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _usageSnapshot = MutableStateFlow(TodayUsageSnapshot())
    val usageSnapshot: StateFlow<TodayUsageSnapshot> = _usageSnapshot.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _showPaywall = MutableStateFlow(false)
    val showPaywall: StateFlow<Boolean> = _showPaywall.asStateFlow()

    private val _paywallReason = MutableStateFlow<String?>(null)
    val paywallReason: StateFlow<String?> = _paywallReason.asStateFlow()

    private val _completedSummary = MutableStateFlow<SessionCompleteSummary?>(null)
    val completedSummary: StateFlow<SessionCompleteSummary?> = _completedSummary.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _openFocusHomeRequest = MutableStateFlow(false)
    val openFocusHomeRequest: StateFlow<Boolean> = _openFocusHomeRequest.asStateFlow()

    fun setFocusHomeOpen(open: Boolean) {
        _openFocusHomeRequest.value = open
    }

    val focusWorld: StateFlow<FocusWorldState> = combine(sessions, settings) { sList, curr ->
        val streak = StatsCalculator.calculateCurrentStreak(sList, frozenEpochDays = curr.streakFrozenEpochDays)
        FocusWorldEngine.compute(sList, streak, curr.bonusGardenSeeds)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, FocusWorldEngine.compute(emptyList(), 0, 0))

    val burnoutAssessment: StateFlow<BurnoutAssessment> = combine(sessions, settings) { sList, curr ->
        BurnoutGuardEngine.evaluate(sList, curr.dailyFocusGoalMinutes)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, BurnoutGuardEngine.evaluate(emptyList(), 180))

    val metrics: StateFlow<DashboardMetrics> = combine(
        combine(sessions, blockEvents, appRules) { sList, bList, rList -> Triple(sList, bList, rList) },
        combine(_usageSnapshot, settings, challenges) { usage, currSettings, chList -> Triple(usage, currSettings, chList) },
    ) { (sList, bList, rList), (usage, currSettings, chList) ->
        val todayStart = TimeFormatters.startOfTodayMillis()
        val weekStart = TimeFormatters.startOfDaysAgoMillis(6)
        val streak = StatsCalculator.calculateCurrentStreak(
            sList,
            frozenEpochDays = currSettings.streakFrozenEpochDays,
        )
        val best = StatsCalculator.calculateBestStreak(
            sList,
            frozenEpochDays = currSettings.streakFrozenEpochDays,
        )
        val challengeBonusXp = chList
            .filter { it.id in currSettings.claimedChallengeIds }
            .sumOf { it.rewardXp }
        val totalXp = sList.sumOf { it.xpEarned } + challengeBonusXp
        val (level, prog) = StatsCalculator.calculateLevelFromXp(totalXp)
        val todayMin = StatsCalculator.totalFocusMinutesSince(sList, todayStart)
        val weekMin = StatsCalculator.totalFocusMinutesSince(sList, weekStart)
        val totalMin = sList.sumOf { it.durationSeconds } / 60
        val todayBlocks = bList.filter { it.timestampMillis >= todayStart }
        val reelsToday = todayBlocks.count { it.reason == "REELS_SHORTS" }
        val savedMin = todayBlocks.sumOf { it.estimatedSecondsSaved } / 60
        val strictToday = sList.count {
            it.startedAtMillis >= todayStart && it.completed && it.protectionMode == FocusProtectionMode.STRICT.name
        }
        val tagByPkg = rList.associate { it.packageName to it.appClassification }
        val productiveMin = usage.appUsageMinutes.entries
            .filter { tagByPkg[it.key] == AppClassification.PRODUCTIVE.name }
            .sumOf { it.value }
        val distractingMin = usage.appUsageMinutes.entries
            .filter { tagByPkg[it.key] == AppClassification.DISTRACTING.name }
            .sumOf { it.value }
        val focusScore = StatsCalculator.calculateFocusScore(
            todayFocusMinutes = todayMin,
            dailyFocusGoalMinutes = currSettings.dailyFocusGoalMinutes,
            productiveAppMinutes = productiveMin,
            distractingAppMinutes = distractingMin,
            blocksResistedToday = todayBlocks.size,
            strictSessionsToday = strictToday,
            currentStreak = streak,
        )
        val todayEpoch = java.time.LocalDate.now().toEpochDay()
        val hour = java.time.LocalTime.now().hour
        val atRisk = streak > 0 && todayMin < 5 && hour >= 19 && todayEpoch !in currSettings.streakFrozenEpochDays
        DashboardMetrics(
            currentStreak = streak,
            bestStreak = best,
            totalXp = totalXp,
            level = level,
            levelProgress = prog,
            todayFocusMinutes = todayMin,
            weekFocusMinutes = weekMin,
            totalFocusMinutes = totalMin,
            leagueTier = StatsCalculator.resolveLeagueTier(weekMin),
            todayBlocksCount = todayBlocks.size,
            todayReelsBlocked = reelsToday,
            estimatedMinutesSavedToday = savedMin,
            focusScore = focusScore,
            streakAtRisk = atRisk,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DashboardMetrics())

    init {
        refreshSystemState()
        viewModelScope.launch {
            app.sessionCompletedEvents.collect { summary ->
                _completedSummary.value = summary
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _activeTab.value = tab
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun toast(msg: String) {
        _toastMessage.value = msg
    }

    fun syncDigestAlarms() {
        com.regain.clone.service.DigestReceiver.syncSchedules(app, settingsStore.current)
    }

    fun openPaywall(reason: String? = null) {
        _paywallReason.value = reason
        _showPaywall.value = true
    }

    fun closePaywall() {
        _showPaywall.value = false
        _paywallReason.value = null
    }

    fun requirePro(featureName: String): Boolean {
        if (settings.value.isProUnlocked) return true
        openPaywall("$featureName is a Regain Pro feature. Enable Pro below to unlock it immediately.")
        return false
    }

    fun toggleProStatus(unlocked: Boolean, planLabel: String? = null) {
        if (!unlocked) {
            val strictTimerActive = timerState.value.isRunning &&
                timerState.value.protectionMode == FocusProtectionMode.STRICT
            if (settings.value.isStrictLockedNow(System.currentTimeMillis()) || strictTimerActive) {
                toast("Cannot switch to Free while a Strict Lock or Strict Focus session is active.")
                return
            }
        }
        settingsStore.update { curr ->
            val nextTheme = if (!unlocked && curr.activeTheme.isPro) RegainThemeId.DAYLIGHT else curr.activeTheme
            val nextSounds = if (!unlocked) {
                curr.soundVolumes.filterKeys { key ->
                    SoundTrackId.entries.firstOrNull { it.name == key }?.isPro == false
                }
            } else {
                curr.soundVolumes
            }
            curr.copy(
                isProUnlocked = unlocked,
                activePlanLabel = planLabel ?: if (unlocked) "Regain Pro Lifetime (Unlocked)" else "Free Plan (Test Mode)",
                activeTheme = nextTheme,
                soundVolumes = nextSounds,
                grayscaleOverlayEnabled = if (!unlocked) false else curr.grayscaleOverlayEnabled,
                floatingBubbleEnabled = if (!unlocked) false else curr.floatingBubbleEnabled,
            )
        }
        if (!unlocked) {
            FloatingTimerOverlay.setGrayscaleDimOverlay(app, false)
            FloatingTimerOverlay.hideBubble(app)
            app.audioEngine.updateVolumes(settingsStore.current.soundVolumes)
            if (timerState.value.protectionMode == FocusProtectionMode.STRICT) {
                app.updateTimerState { it.copy(protectionMode = FocusProtectionMode.FOCUS) }
            }
        }
        toast(if (unlocked) "Regain Pro unlocked! All features active." else "Switched to Free Plan preview mode.")
    }

    fun useStreakFreezeForToday() {
        val now = java.time.LocalDate.now()
        val monthKey = now.year * 100 + now.monthValue
        val curr = settings.value
        val available = if (curr.streakFreezeResetMonthKey != monthKey) 2 else curr.streakFreezesRemaining
        if (available <= 0) {
            toast("No Streak Freezes left this month. Focus 5m to save your streak!")
            return
        }
        val todayEpoch = now.toEpochDay()
        if (todayEpoch in curr.streakFrozenEpochDays) {
            toast("Today is already protected by a Streak Freeze.")
            return
        }
        settingsStore.update {
            it.copy(
                streakFreezesRemaining = available - 1,
                streakFrozenEpochDays = it.streakFrozenEpochDays + todayEpoch,
                streakFreezeResetMonthKey = monthKey,
            )
        }
        WidgetUpdater.updateAll(app)
        toast("Streak Freeze applied! 🧊 ${available - 1} left this month.")
    }

    fun setTargetExam(name: String, daysFromToday: Int) {
        val clean = name.trim()
        val epoch = if (clean.isEmpty() || daysFromToday <= 0) 0L
        else java.time.LocalDate.now().plusDays(daysFromToday.toLong()).toEpochDay()
        settingsStore.update { it.copy(targetExamName = clean, targetExamEpochDay = epoch) }
        if (clean.isNotEmpty()) toast("Countdown set for $clean ($daysFromToday days).")
    }

    fun claimChallengeReward(challenge: ChallengeEntity) {
        if (challenge.id in settings.value.claimedChallengeIds) return
        settingsStore.update { it.copy(claimedChallengeIds = it.claimedChallengeIds + challenge.id) }
        toast("Claimed +${challenge.rewardXp} XP from ${challenge.title}! 🏆")
    }

    fun refreshSystemState() {
        viewModelScope.launch(Dispatchers.IO) {
            val perms = PermissionHelper.checkSnapshot(app, repo.usageStatsRepository)
            val usage = repo.usageStatsRepository.queryTodayUsage()
            val apps = repo.usageStatsRepository.getInstalledApps(usage)
            _permissions.value = perms
            _usageSnapshot.value = usage
            _installedApps.value = apps
            if (perms.usageStatsGranted) {
                com.regain.clone.service.UsageMonitorService.ensureStartedIfAllowed(app)
            }
            WidgetUpdater.updateAll(app)
        }
    }

    fun getAppIcon(packageName: String): Drawable? = repo.usageStatsRepository.getAppIcon(packageName)

    // --- Onboarding ---
    fun completeOnboarding(
        goal: GoalPreset,
        dailyFocusMin: Int,
        dailyScreenMin: Int,
        selectedApps: Set<String>,
        examName: String = "",
        examDays: Int = 0,
    ) {
        viewModelScope.launch {
            val examEpoch = if (examName.isNotBlank() && examDays > 0) {
                java.time.LocalDate.now().plusDays(examDays.toLong()).toEpochDay()
            } else settingsStore.current.targetExamEpochDay
            settingsStore.update {
                it.copy(
                    onboardingCompleted = true,
                    goalPreset = goal,
                    dailyFocusGoalMinutes = dailyFocusMin,
                    dailyScreenLimitMinutes = dailyScreenMin,
                    targetExamName = examName.trim().ifBlank { it.targetExamName },
                    targetExamEpochDay = examEpoch,
                )
            }
            // Only insert defaults when no rule exists yet; never overwrite user-customized caps or groups
            selectedApps.forEach { pkg ->
                val existing = repo.db.appRuleDao().getByPackage(pkg)
                if (existing == null) {
                    val info = _installedApps.value.firstOrNull { it.packageName == pkg }
                    repo.upsertAppRule(
                        AppRuleEntity(
                            packageName = pkg,
                            appName = info?.appName ?: pkg.substringAfterLast("."),
                            blockDuringFocus = true,
                            dailyLimitMinutes = 30,
                            mindfulPauseEnabled = true,
                            appClassification = "DISTRACTING",
                        ),
                    )
                }
            }
            toast("You're all set! Start your first focus win.")
        }
    }

    fun replayOnboarding() {
        settingsStore.update { it.copy(onboardingCompleted = false) }
    }

    // --- Focus Timer Controls ---
    fun selectTimerMode(mode: TimerMode) {
        if (timerState.value.isRunning || timerState.value.phase == TimerPhase.PAUSED) {
            if (timerState.value.phase == TimerPhase.PAUSED) toast("End your paused session before switching modes.")
            return
        }
        val s = settings.value
        val secs = when (mode) {
            TimerMode.TIMER -> s.defaultTimerMinutes * 60
            TimerMode.POMODORO -> s.pomodoroFocusMinutes * 60
            TimerMode.STOPWATCH -> 0
        }
        app.updateTimerState {
            it.copy(
                mode = mode,
                phase = TimerPhase.IDLE,
                pausedFromPhase = TimerPhase.FOCUS,
                totalSeconds = secs,
                remainingSeconds = secs,
                elapsedSeconds = 0,
                completedPomodoros = 0,
                sessionStartedAtMillis = 0L,
                phaseEndElapsedRealtime = 0L,
                linkedTaskId = null,
                linkedRoomId = null,
                lapSeconds = emptyList(),
            )
        }
    }

    fun setTimerDurationMinutes(minutes: Int, persistSetting: Boolean = true) {
        if (timerState.value.isRunning || timerState.value.phase == TimerPhase.PAUSED) return
        val clamped = minutes.coerceIn(1, 240)
        if (persistSetting) {
            if (timerState.value.mode == TimerMode.POMODORO) {
                settingsStore.update { it.copy(pomodoroFocusMinutes = clamped) }
            } else if (timerState.value.mode == TimerMode.TIMER) {
                settingsStore.update { it.copy(defaultTimerMinutes = clamped) }
            }
        }
        app.updateTimerState {
            it.copy(
                totalSeconds = clamped * 60,
                remainingSeconds = clamped * 60,
                elapsedSeconds = 0,
                phase = TimerPhase.IDLE,
                pausedFromPhase = TimerPhase.FOCUS,
                completedPomodoros = 0,
                sessionStartedAtMillis = 0L,
                phaseEndElapsedRealtime = 0L,
                linkedTaskId = null,
                linkedRoomId = null,
                lapSeconds = emptyList(),
            )
        }
    }

    fun selectProtectionMode(mode: FocusProtectionMode) {
        if (timerState.value.isRunning) return
        if (mode.isPro && !requirePro("Strict Mode")) return
        app.updateTimerState { it.copy(protectionMode = mode) }
    }

    fun selectSubject(subject: SubjectEntity) {
        app.updateTimerState { it.copy(subjectId = subject.id, subjectName = subject.name) }
    }

    fun updateSessionTag(tag: String) {
        app.updateTimerState { it.copy(tag = tag) }
    }

    fun linkTaskToTimer(task: FocusTaskEntity) {
        val subj = subjects.value.firstOrNull { it.id == task.subjectId }
        app.updateTimerState {
            it.copy(
                linkedTaskId = task.id,
                subjectId = subj?.id ?: it.subjectId,
                subjectName = subj?.name ?: it.subjectName,
                tag = task.title.take(24),
            )
        }
        toast("Linked task: ${task.title}")
    }

    fun startFocusInRoom(room: FocusRoomEntity) {
        val current = timerState.value
        if (current.isRunning || current.phase == TimerPhase.PAUSED) {
            toast(
                if (current.protectionMode == FocusProtectionMode.STRICT && settings.value.isProUnlocked) {
                    "Strict Mode session is locked — finish it before switching rooms."
                } else {
                    "End your current session before starting a room session."
                },
            )
            return
        }
        app.updateTimerState {
            it.copy(
                linkedRoomId = room.id,
                linkedTaskId = null,
                mode = if (room.modeLabel.contains("Stopwatch", true)) TimerMode.STOPWATCH
                else if (room.modeLabel.contains("Pomodoro", true)) TimerMode.POMODORO
                else TimerMode.TIMER,
                totalSeconds = room.targetMinutes * 60,
                remainingSeconds = room.targetMinutes * 60,
                elapsedSeconds = 0,
                completedPomodoros = 0,
                sessionStartedAtMillis = 0L,
                phaseEndElapsedRealtime = 0L,
                pausedFromPhase = TimerPhase.FOCUS,
                lapSeconds = emptyList(),
                protectionMode = if (room.isStrict && settings.value.isProUnlocked) FocusProtectionMode.STRICT else FocusProtectionMode.FOCUS,
                phase = TimerPhase.IDLE,
            )
        }
        _activeTab.value = MainTab.FOCUS
        FocusTimerService.sendAction(app, FocusTimerService.ACTION_START)
        toast("Joined ${room.name} live session!")
    }

    fun startTimer() {
        if (timerState.value.phase == TimerPhase.PAUSED) {
            FocusTimerService.sendAction(app, FocusTimerService.ACTION_RESUME)
        } else {
            FocusTimerService.sendAction(app, FocusTimerService.ACTION_START)
        }
    }

    fun pauseTimer() {
        if (timerState.value.protectionMode == FocusProtectionMode.STRICT && settings.value.isProUnlocked) {
            toast("Strict Mode is active — pause is locked!")
            return
        }
        FocusTimerService.sendAction(app, FocusTimerService.ACTION_PAUSE)
    }

    fun stopTimer() {
        if (timerState.value.protectionMode == FocusProtectionMode.STRICT &&
            settings.value.isProUnlocked &&
            timerState.value.isRunning
        ) {
            toast("Strict Mode locked! Use Emergency Vow Exit if truly urgent.")
            return
        }
        FocusTimerService.sendAction(app, FocusTimerService.ACTION_STOP)
    }

    fun emergencyStopStrictTimer() {
        FocusTimerService.sendAction(app, FocusTimerService.ACTION_EMERGENCY_STOP)
        toast("Strict session ended via emergency exit.")
    }

    fun recordStopwatchLap() {
        val elapsed = timerState.value.elapsedSeconds
        if (elapsed > 0) {
            app.updateTimerState { it.copy(lapSeconds = listOf(elapsed) + it.lapSeconds) }
        }
    }

    fun dismissCompletedSummary(rating: Int, note: String) {
        val summary = _completedSummary.value ?: return
        viewModelScope.launch {
            if (rating > 0 || note.isNotBlank()) {
                repo.updateSessionReflection(summary.sessionId, rating, note)
            }
            _completedSummary.value = null
        }
    }

    // --- Sounds & Themes ---
    fun setSoundVolume(track: SoundTrackId, volume: Float) {
        val currentVol = settings.value.soundVolumes[track.name] ?: 0f
        if (track.isPro && volume > currentVol && volume > 0.01f && !requirePro(track.label)) return
        settingsStore.update { curr ->
            val next = curr.soundVolumes.toMutableMap()
            if (volume <= 0.01f) next.remove(track.name) else next[track.name] = volume.coerceIn(0f, 1f)
            curr.copy(soundVolumes = next)
        }
        val updatedVolumes = settingsStore.current.soundVolumes
        app.audioEngine.updateVolumes(updatedVolumes)
        if (updatedVolumes.isNotEmpty()) {
            app.audioEngine.setMuted(false)
        }
    }

    fun clearAllSounds() {
        settingsStore.update { it.copy(soundVolumes = emptyMap()) }
        app.audioEngine.stop()
    }

    fun selectTheme(themeId: RegainThemeId) {
        if (themeId.isPro && !requirePro("${themeId.label} Theme")) return
        settingsStore.update { it.copy(activeTheme = themeId) }
    }

    fun toggleFloatingBubble(enabled: Boolean) {
        if (enabled && !requirePro("Floating Timer Bubble")) return
        if (enabled && !PermissionHelper.checkSnapshot(app, repo.usageStatsRepository).overlayGranted) {
            PermissionHelper.openOverlaySettings(app)
            toast("Grant 'Display over other apps' for the floating timer bubble.")
            return
        }
        settingsStore.update { it.copy(floatingBubbleEnabled = enabled) }
        FocusTimerService.sendAction(app, FocusTimerService.ACTION_SYNC_BUBBLE)
    }

    fun toggleGrayscaleOverlay(enabled: Boolean) {
        if (enabled && !requirePro("Grayscale Dim Overlay")) return
        if (enabled && !PermissionHelper.checkSnapshot(app, repo.usageStatsRepository).overlayGranted) {
            PermissionHelper.openOverlaySettings(app)
            toast("Grant overlay permission to apply the grayscale tint filter.")
            return
        }
        settingsStore.update { it.copy(grayscaleOverlayEnabled = enabled) }
        FloatingTimerOverlay.setGrayscaleDimOverlay(app, enabled, settingsStore.current.grayscaleStrength)
    }

    fun setGrayscaleStrength(strength: Float) {
        settingsStore.update { it.copy(grayscaleStrength = strength.coerceIn(0.2f, 0.85f)) }
        if (settingsStore.current.grayscaleOverlayEnabled) {
            FloatingTimerOverlay.setGrayscaleDimOverlay(app, true, strength)
        }
    }

    // --- Subjects & Tasks ---
    fun addOrUpdateSubject(name: String, emoji: String, colorHex: Long, weeklyGoalMin: Int, id: String? = null) {
        if (id == null && subjects.value.size >= 3 && !requirePro("Unlimited Subjects")) return
        if (name.isBlank()) return
        viewModelScope.launch { repo.upsertSubject(name, emoji, colorHex, weeklyGoalMin, id) }
    }

    fun deleteSubject(subject: SubjectEntity) {
        viewModelScope.launch {
            repo.deleteSubject(subject)
            if (timerState.value.subjectId == subject.id) {
                val fallback = subjects.value.firstOrNull { it.isDefault }
                app.updateTimerState {
                    it.copy(
                        subjectId = fallback?.id ?: "subj_general",
                        subjectName = fallback?.name ?: "Deep Work",
                    )
                }
            }
        }
    }

    fun addTask(title: String, subjectId: String, targetPomodoros: Int, priority: Int) {
        viewModelScope.launch { repo.upsertTask(title, subjectId, targetPomodoros, priority) }
    }

    fun toggleTaskDone(task: FocusTaskEntity) {
        viewModelScope.launch { repo.toggleTaskDone(task) }
    }

    fun deleteTask(task: FocusTaskEntity) {
        viewModelScope.launch { repo.deleteTask(task) }
    }

    fun deleteSession(session: FocusSessionEntity) {
        viewModelScope.launch { repo.deleteSession(session) }
    }

    // --- Blocking Rules ---
    fun setFeedBlockMode(packageName: String, mode: FeedBlockMode) {
        settingsStore.update { curr ->
            val next = curr.feedBlockModes.toMutableMap()
            next[packageName] = mode
            curr.copy(feedBlockModes = next)
        }
    }

    fun setDailyShortFeedCap(cap: Int) {
        settingsStore.update { it.copy(dailyShortFeedCap = cap.coerceIn(1, 50)) }
    }

    fun saveAppRule(rule: AppRuleEntity, assignedGroupId: String? = rule.groupId) {
        val currentRules = appRules.value
        val existing = currentRules.firstOrNull { it.packageName == rule.packageName }
        if (existing?.strictLock == true &&
            settings.value.isProUnlocked &&
            settings.value.isStrictLockedNow(System.currentTimeMillis()) &&
            settings.value.preventLimitEditDuringBlock
        ) {
            toast("Strict Mode lock prevents editing this rule right now.")
            return
        }
        // Delayed cooldown guard when weakening ANY restriction field on an existing rule
        val isWeakening = existing != null && (
            (existing.isBlockedAlways && !rule.isBlockedAlways) ||
                (existing.blockDuringFocus && !rule.blockDuringFocus) ||
                (existing.mindfulPauseEnabled && !rule.mindfulPauseEnabled) ||
                (existing.strictLock && !rule.strictLock) ||
                (existing.dailyLimitMinutes > 0 && (rule.dailyLimitMinutes == 0 || rule.dailyLimitMinutes > existing.dailyLimitMinutes)) ||
                (existing.dailyOpenLimit > 0 && (rule.dailyOpenLimit == 0 || rule.dailyOpenLimit > existing.dailyOpenLimit)) ||
                (existing.sessionAllowanceMinutes > 0 && (rule.sessionAllowanceMinutes == 0 || rule.sessionAllowanceMinutes > existing.sessionAllowanceMinutes)) ||
                (existing.sessionCooldownMinutes > 0 && rule.sessionCooldownMinutes < existing.sessionCooldownMinutes)
            )
        if (isWeakening && settings.value.ruleEditCooldownMinutes > 0) {
            queuePendingCooldown(
                label = "Weaken rule: ${rule.appName}",
                actionType = "WEAKEN_RULE",
                targetId = rule.packageName,
                payloadJson = ExportImportUtil.encodeAppRule(rule.copy(groupId = assignedGroupId)),
            )
            return
        }
        val activeLimitedCount = currentRules.count {
            it.dailyLimitMinutes > 0 || it.isBlockedAlways || it.dailyOpenLimit > 0 || it.mindfulPauseEnabled
        }
        val wasLimited = existing != null && (
            existing.dailyLimitMinutes > 0 || existing.isBlockedAlways ||
                existing.dailyOpenLimit > 0 || existing.mindfulPauseEnabled
            )
        val willBeLimited = rule.dailyLimitMinutes > 0 || rule.isBlockedAlways ||
            rule.dailyOpenLimit > 0 || rule.mindfulPauseEnabled
        val isAddingNewLimit = !wasLimited && willBeLimited
        if (isAddingNewLimit && activeLimitedCount >= 3 && !requirePro("Unlimited App Limits")) return
        if (rule.strictLock && existing?.strictLock != true && !requirePro("Strict Limit Lock")) return
        viewModelScope.launch {
            repo.upsertAppRule(rule.copy(groupId = assignedGroupId))
            // Keep AppGroupEntity.packagesCsv synchronized with app rule group assignment
            appGroups.value.forEach { group ->
                val hasPkg = rule.packageName in group.packages
                if (group.id == assignedGroupId && !hasPkg) {
                    val updated = (group.packages + rule.packageName).joinToString(",")
                    repo.upsertAppGroup(group.copy(packagesCsv = updated))
                } else if (group.id != assignedGroupId && hasPkg) {
                    val updated = (group.packages - rule.packageName).joinToString(",")
                    repo.upsertAppGroup(group.copy(packagesCsv = updated))
                }
            }
        }
    }

    fun saveAppGroup(group: AppGroupEntity) {
        val isNew = appGroups.value.none { it.id == group.id }
        if (isNew && appGroups.value.isNotEmpty() && !requirePro("Unlimited App Groups")) return
        viewModelScope.launch {
            repo.upsertAppGroup(group)
            val members = group.packages
            // Strip moved packages from every other group so memberships stay unique
            appGroups.value.filter { it.id != group.id }.forEach { other ->
                val overlap = other.packages.intersect(members)
                if (overlap.isNotEmpty()) {
                    repo.upsertAppGroup(other.copy(packagesCsv = (other.packages - overlap).joinToString(",")))
                }
            }
            appRules.value.forEach { rule ->
                if (rule.packageName in members && rule.groupId != group.id) {
                    repo.upsertAppRule(rule.copy(groupId = group.id))
                } else if (rule.packageName !in members && rule.groupId == group.id) {
                    repo.upsertAppRule(rule.copy(groupId = null))
                }
            }
        }
    }

    fun deleteAppGroup(group: AppGroupEntity) {
        if (settings.value.isStrictLockedNow(System.currentTimeMillis())) {
            toast("Strict Mode lock prevents deleting app groups right now.")
            return
        }
        viewModelScope.launch { repo.deleteAppGroup(group) }
    }

    fun saveSchedule(schedule: ScheduleEntity) {
        val isNew = schedules.value.none { it.id == schedule.id }
        if (isNew && schedules.value.size >= 1 && !requirePro("Unlimited Smart Schedules")) return
        val existing = schedules.value.firstOrNull { it.id == schedule.id }
        if (existing?.isStrictMode == true && settings.value.isStrictLockedNow(System.currentTimeMillis())) {
            toast("Strict Mode lock prevents modifying this schedule right now.")
            return
        }
        if (schedule.isStrictMode && existing?.isStrictMode != true && !requirePro("Strict Schedule Mode")) return
        viewModelScope.launch { repo.upsertSchedule(schedule) }
    }

    fun deleteSchedule(schedule: ScheduleEntity) {
        if (schedule.isStrictMode && settings.value.isStrictLockedNow(System.currentTimeMillis())) {
            toast("Strict Mode lock prevents deleting this schedule right now.")
            return
        }
        viewModelScope.launch { repo.deleteSchedule(schedule) }
    }

    fun toggleYoutubeStudyMode(enabled: Boolean) {
        settingsStore.update { it.copy(youtubeStudyModeEnabled = enabled) }
    }

    fun addYoutubeRule(value: String, ruleType: String) {
        if (ruleType == "CHANNEL_ALLOW" && !requirePro("YouTube Channel Allowlist")) return
        viewModelScope.launch { repo.addYoutubeRule(value, ruleType) }
    }

    fun toggleYoutubeRule(rule: YoutubeRuleEntity) {
        viewModelScope.launch { repo.toggleYoutubeRule(rule) }
    }

    fun deleteYoutubeRule(rule: YoutubeRuleEntity) {
        viewModelScope.launch { repo.deleteYoutubeRule(rule) }
    }

    fun exportYoutubeJson(): String = ExportImportUtil.encodeYoutubeList(youtubeRules.value)

    fun importYoutubeJson(rawJson: String) {
        if (!requirePro("Import YouTube Allowlist")) return
        viewModelScope.launch {
            repo.importYoutubeAllowlistJson(rawJson)
                .onSuccess { count -> toast("Imported $count Study Mode rules.") }
                .onFailure { toast("Invalid Study Mode JSON.") }
        }
    }

    fun addBlockedSite(domain: String, label: String = "") {
        if (blockedSites.value.size >= 3 && !requirePro("Unlimited Blocked Websites")) return
        viewModelScope.launch { repo.addBlockedSite(domain, label) }
    }

    fun toggleBlockedSite(site: BlockedSiteEntity) {
        if (site.isEnabled && settings.value.isStrictLockedNow(System.currentTimeMillis())) {
            toast("Strict Mode lock prevents disabling blocked sites right now.")
            return
        }
        viewModelScope.launch { repo.toggleBlockedSite(site) }
    }

    fun deleteBlockedSite(site: BlockedSiteEntity) {
        if (settings.value.isStrictLockedNow(System.currentTimeMillis())) {
            toast("Strict Mode lock prevents removing blocked sites right now.")
            return
        }
        viewModelScope.launch { repo.deleteBlockedSite(site) }
    }

    fun toggleWebsiteCategory(category: WebsiteCategory) {
        if (category in settings.value.blockedWebsiteCategories && settings.value.isStrictLockedNow(System.currentTimeMillis())) {
            toast("Strict Mode lock prevents disabling category shields right now.")
            return
        }
        if (category.isPro && !requirePro("${category.label} Web Filter")) return
        settingsStore.update { curr ->
            val next = curr.blockedWebsiteCategories.toMutableSet()
            if (category in next) next.remove(category) else next.add(category)
            curr.copy(
                blockedWebsiteCategories = next,
                adultContentBlockEnabled = if (category == WebsiteCategory.ADULT) category in next else curr.adultContentBlockEnabled,
            )
        }
    }

    fun activateStrictLockForHours(hours: Int) {
        if (!requirePro("Strict Anti-Cheat Lock")) return
        val until = System.currentTimeMillis() + hours * 3600_000L
        settingsStore.update { it.copy(strictLockUntilEpochMillis = until) }
        toast("Strict Lock engaged until ${TimeFormatters.formatDateTime(until)}")
    }

    fun clearStrictLock() {
        settingsStore.update { it.copy(strictLockUntilEpochMillis = 0L) }
        toast("Strict Lock released.")
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settingsStore.update(transform)
    }

    fun markNotificationsReviewed() {
        viewModelScope.launch { repo.markAllNotificationsReviewed() }
    }

    fun clearNotifications() {
        viewModelScope.launch { repo.clearBlockedNotifications() }
    }

    // --- Social ---
    fun toggleJoinRoom(room: FocusRoomEntity) {
        viewModelScope.launch { repo.socialRepository.toggleJoinRoom(room) }
    }

    fun createRoom(name: String, category: String, emoji: String, modeLabel: String, targetMin: Int, isStrict: Boolean, isPrivate: Boolean) {
        if (!requirePro("Create Custom Focus Rooms")) return
        if (name.isBlank()) return
        viewModelScope.launch {
            val room = repo.socialRepository.createRoom(
                name, category, emoji, modeLabel, targetMin, isStrict, isPrivate, settings.value.userName,
            )
            toast("Created ${room.name} (${room.inviteCode})")
        }
    }

    fun joinRoomByCode(code: String) {
        viewModelScope.launch {
            val match = repo.socialRepository.joinByInviteCode(code, rooms.value)
            if (match != null) toast("Joined ${match.name}!") else toast("No room found for code $code")
        }
    }

    fun observeRoomMessages(roomId: String): Flow<List<RoomMessageEntity>> =
        repo.socialRepository.observeRoomMessages(roomId)

    fun sendRoomMessage(roomId: String, text: String) {
        viewModelScope.launch {
            repo.socialRepository.sendRoomMessage(roomId, settings.value.userName, settings.value.userAvatarEmoji, text)
        }
    }

    fun addFriend(name: String, code: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.socialRepository.addFriend(name, code)
            toast("Added $name as a study partner!")
        }
    }

    fun nudgeFriend(friend: FriendEntity) {
        viewModelScope.launch {
            repo.socialRepository.nudgeFriend(friend)
            toast("Sent a wake-up nudge to ${friend.name}! 👋")
        }
    }

    fun removeFriend(friend: FriendEntity) {
        viewModelScope.launch { repo.socialRepository.removeFriend(friend) }
    }

    fun toggleChallenge(challenge: ChallengeEntity) {
        viewModelScope.launch { repo.socialRepository.toggleChallenge(challenge) }
    }

    // --- Pro+ Upgrades (Features 1..16) ---
    fun applyPreset(preset: RoutinePreset) {
        if (settings.value.isStrictLockedNow(System.currentTimeMillis())) {
            toast("Strict Mode lock prevents changing presets right now.")
            return
        }
        viewModelScope.launch {
            repo.applyRoutinePreset(preset)
            app.audioEngine.updateVolumes(settingsStore.current.soundVolumes)
            toast("${preset.emoji} ${preset.name} routine applied!")
        }
    }

    fun startQuickFocus(minutes: Int, mode: TimerMode) {
        if (!settings.value.onboardingCompleted) {
            toast("Finish quick onboarding first.")
            return
        }
        if (timerState.value.isRunning || timerState.value.phase == TimerPhase.PAUSED) {
            _activeTab.value = MainTab.FOCUS
            if (timerState.value.phase == TimerPhase.PAUSED) toast("Resume or end your paused session first.")
            return
        }
        selectTimerMode(mode)
        setTimerDurationMinutes(minutes, persistSetting = false)
        _activeTab.value = MainTab.FOCUS
        startTimer()
    }

    fun setRuleEditCooldownMinutes(minutes: Int) {
        val curr = settings.value.ruleEditCooldownMinutes
        val clamped = minutes.coerceIn(0, 1440)
        if (clamped < curr && curr > 0) {
            queuePendingCooldown(
                label = if (clamped == 0) "Disable cooldown" else "Lower cooldown to ${clamped}m",
                actionType = "DISABLE_COOLDOWN",
                targetId = clamped.toString(),
            )
            return
        }
        settingsStore.update { it.copy(ruleEditCooldownMinutes = clamped) }
        toast(if (clamped == 0) "Rule cooldown off." else "Rule cooldown set to ${clamped}m.")
    }

    fun setPartnerPin(pin: String) {
        if (pin.trim().length < 4) {
            toast("Partner PIN must be at least 4 characters.")
            return
        }
        settingsStore.update {
            it.copy(partnerPinEnabled = true, partnerPinHash = PinSecurity.hashSecret(pin))
        }
        toast("Offline Accountability Partner PIN saved securely (salted hash).")
    }

    fun verifyAndDisablePartnerPin(pin: String): Boolean {
        val ok = PinSecurity.verifySecret(pin, settings.value.partnerPinHash)
        if (ok) {
            settingsStore.update { it.copy(partnerPinEnabled = false, partnerPinHash = "") }
            toast("Partner PIN cleared.")
        } else {
            toast("Incorrect Partner PIN.")
        }
        return ok
    }

    fun verifyPartnerPin(pin: String): Boolean =
        !settings.value.partnerPinEnabled || PinSecurity.verifySecret(pin, settings.value.partnerPinHash)

    fun queuePendingCooldown(label: String, actionType: String, targetId: String, payloadJson: String = "") {
        val mins = settings.value.ruleEditCooldownMinutes.coerceAtLeast(1)
        val item = PendingRuleChange(
            id = "cd_${java.util.UUID.randomUUID().toString().take(8)}",
            label = label,
            actionType = actionType,
            targetId = targetId,
            unlockAtMillis = System.currentTimeMillis() + mins * 60_000L,
            payloadJson = payloadJson,
        )
        settingsStore.update { it.copy(pendingRuleChanges = it.pendingRuleChanges + item) }
        toast("Cooldown queued: unlocks in ${mins}m.")
    }

    fun cancelPendingCooldown(id: String) {
        settingsStore.update { it.copy(pendingRuleChanges = it.pendingRuleChanges.filterNot { c -> c.id == id }) }
        toast("Cooldown canceled — keeping your rules strong!")
    }

    fun executePendingCooldown(change: PendingRuleChange) {
        if (System.currentTimeMillis() < change.unlockAtMillis) {
            toast("Still cooling down — wait until timer hits zero.")
            return
        }
        viewModelScope.launch {
            when (change.actionType) {
                "WEAKEN_RULE" -> {
                    val decoded = if (change.payloadJson.isNotBlank()) {
                        ExportImportUtil.decodeAppRule(change.payloadJson)
                    } else null
                    if (decoded != null) {
                        repo.upsertAppRule(decoded)
                        appGroups.value.forEach { group ->
                            val hasPkg = decoded.packageName in group.packages
                            if (group.id == decoded.groupId && !hasPkg) {
                                repo.upsertAppGroup(group.copy(packagesCsv = (group.packages + decoded.packageName).joinToString(",")))
                            } else if (group.id != decoded.groupId && hasPkg) {
                                repo.upsertAppGroup(group.copy(packagesCsv = (group.packages - decoded.packageName).joinToString(",")))
                            }
                        }
                    } else {
                        val existing = repo.db.appRuleDao().getByPackage(change.targetId)
                        if (existing != null) repo.upsertAppRule(existing.copy(isBlockedAlways = false, dailyLimitMinutes = 0))
                    }
                }
                "DISABLE_COOLDOWN" -> {
                    val nextMins = change.targetId.toIntOrNull()?.coerceIn(0, 1440) ?: 0
                    settingsStore.update { it.copy(ruleEditCooldownMinutes = nextMins) }
                }
                "RELEASE_STRICT" -> clearStrictLock()
                "DISABLE_PHYSICAL_KEY" -> {
                    settingsStore.update { it.copy(physicalKeyEnabled = false, physicalKeyValueHash = "", physicalKeyLabel = "") }
                }
            }
            settingsStore.update { it.copy(pendingRuleChanges = it.pendingRuleChanges.filterNot { c -> c.id == change.id }) }
            toast("Executed: ${change.label}")
        }
    }

    fun savePhysicalKey(rawKeyValue: String, label: String, authorized: Boolean = false) {
        val clean = rawKeyValue.trim()
        if (clean.isEmpty()) {
            toast("Empty tag/QR value.")
            return
        }
        if (settings.value.physicalKeyEnabled && !authorized) {
            toast("Verify your current key or Partner PIN before replacing it.")
            return
        }
        val now = java.time.LocalDate.now()
        val monthKey = now.year * 100 + now.monthValue
        settingsStore.update {
            it.copy(
                physicalKeyEnabled = true,
                physicalKeyValueHash = PinSecurity.hashSecret(clean),
                physicalKeyLabel = label.trim().ifBlank { "Physical Focus Key" },
                physicalKeyEmergencyLeft = if (it.physicalKeyResetMonthKey != monthKey) 2 else it.physicalKeyEmergencyLeft,
                physicalKeyResetMonthKey = monthKey,
            )
        }
        toast("Physical Key paired! Keep it away from your desk.")
    }

    fun verifyPhysicalKey(rawValue: String): Boolean {
        return PinSecurity.verifySecret(rawValue, settings.value.physicalKeyValueHash)
    }

    fun usePhysicalKeyEmergencyBypass(): Boolean {
        val now = java.time.LocalDate.now()
        val monthKey = now.year * 100 + now.monthValue
        val curr = settings.value
        val left = if (curr.physicalKeyResetMonthKey != monthKey) 2 else curr.physicalKeyEmergencyLeft
        if (left <= 0) {
            toast("No emergency bypasses remaining this month.")
            return false
        }
        settingsStore.update {
            it.copy(physicalKeyEmergencyLeft = left - 1, physicalKeyResetMonthKey = monthKey)
        }
        clearStrictLock()
        toast("Emergency bypass used ($left → ${left - 1} left this month).")
        return true
    }

    fun clearPhysicalKey(authorized: Boolean = false) {
        if (settings.value.physicalKeyEnabled && !authorized && settings.value.ruleEditCooldownMinutes > 0) {
            queuePendingCooldown("Unpair Physical Key", "DISABLE_PHYSICAL_KEY", "")
            return
        }
        if (settings.value.physicalKeyEnabled && !authorized && settings.value.isStrictLockedNow(System.currentTimeMillis())) {
            toast("Scan your key or use Emergency Bypass while Strict Lock is active.")
            return
        }
        settingsStore.update {
            it.copy(physicalKeyEnabled = false, physicalKeyValueHash = "", physicalKeyLabel = "")
        }
        toast("Physical Key unpaired.")
    }

    fun setDnsVpnState(enabled: Boolean) {
        settingsStore.update { it.copy(dnsVpnEnabled = enabled) }
        if (enabled) RegainDnsVpnService.start(app) else RegainDnsVpnService.stop(app)
    }

    fun applySuggestedGoal(minutes: Int) {
        settingsStore.update { it.copy(dailyFocusGoalMinutes = minutes.coerceIn(30, 600)) }
        toast("Daily focus goal updated to ${TimeFormatters.formatDurationShort(minutes)}!")
    }

    fun exportRulesetPackJson(name: String, compact: Boolean = false, onReady: (String) -> Unit) {
        viewModelScope.launch { onReady(repo.exportRulesetPack(name, compact = compact)) }
    }

    fun importRulesetPackJson(rawJson: String) {
        viewModelScope.launch {
            repo.importRulesetPack(rawJson)
                .onSuccess { packName -> toast("Imported ruleset: $packName") }
                .onFailure { toast("Invalid Focus Ruleset JSON.") }
        }
    }

    fun setCognitiveChallengeMode(mode: CognitiveChallengeMode) {
        settingsStore.update { it.copy(cognitiveChallengeMode = mode) }
    }

    // --- Export / Import ---
    fun exportJsonBackup(onReady: (String) -> Unit) {
        if (!requirePro("JSON Backup Export")) return
        viewModelScope.launch { onReady(repo.exportBackupJson()) }
    }

    fun exportCsvSessions(onReady: (String) -> Unit) {
        if (!requirePro("CSV Analytics Export")) return
        viewModelScope.launch { onReady(repo.exportSessionsCsv()) }
    }

    fun importJsonBackup(rawJson: String) {
        if (!requirePro("JSON Backup Restore")) return
        viewModelScope.launch {
            repo.importBackupJson(rawJson)
                .onSuccess {
                    val restored = settingsStore.current
                    app.audioEngine.updateVolumes(restored.soundVolumes)
                    FloatingTimerOverlay.setGrayscaleDimOverlay(
                        app,
                        restored.isProUnlocked && restored.grayscaleOverlayEnabled,
                        restored.grayscaleStrength,
                    )
                    if (!timerState.value.isRunning && timerState.value.phase != TimerPhase.PAUSED) {
                        val secs = when (timerState.value.mode) {
                            TimerMode.TIMER -> restored.defaultTimerMinutes * 60
                            TimerMode.POMODORO -> restored.pomodoroFocusMinutes * 60
                            TimerMode.STOPWATCH -> 0
                        }
                        app.updateTimerState {
                            it.copy(
                                phase = TimerPhase.IDLE,
                                pausedFromPhase = TimerPhase.FOCUS,
                                totalSeconds = secs,
                                remainingSeconds = secs,
                                elapsedSeconds = 0,
                                completedPomodoros = 0,
                                sessionStartedAtMillis = 0L,
                                phaseEndElapsedRealtime = 0L,
                                linkedTaskId = null,
                                linkedRoomId = null,
                                lapSeconds = emptyList(),
                            )
                        }
                    }
                    refreshSystemState()
                    toast("Backup restored successfully!")
                }
                .onFailure { toast("Could not restore backup: invalid JSON.") }
        }
    }
}
