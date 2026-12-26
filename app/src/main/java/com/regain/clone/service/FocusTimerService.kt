package com.regain.clone.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.regain.clone.MainActivity
import com.regain.clone.R
import com.regain.clone.RegainApp
import com.regain.clone.data.engine.StatsCalculator
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.SessionCompleteSummary
import com.regain.clone.data.model.SoundTrackId
import com.regain.clone.data.model.TimerMode
import com.regain.clone.data.model.TimerPhase
import com.regain.clone.util.TimeFormatters
import com.regain.clone.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null
    private var phaseStartElapsedRealtime: Long = 0L
    private var elapsedBeforePause: Int = 0
    private var previousDndFilter: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startSession()
            ACTION_PAUSE -> pauseSession()
            ACTION_RESUME -> resumeSession()
            ACTION_STOP -> stopAndSave(completed = false)
            ACTION_EMERGENCY_STOP -> stopAndSave(completed = false, forceStrict = true)
            ACTION_SYNC_BUBBLE -> {
                syncFloatingBubble()
                val st = RegainApp.instance.timerState.value
                if (!st.isRunning && st.phase != TimerPhase.PAUSED) stopSelf()
            }
            ACTION_START_QUICK -> {
                val app = RegainApp.instance
                val st = app.timerState.value
                when {
                    st.isRunning -> startForegroundCompat(buildNotification())
                    st.phase == TimerPhase.PAUSED -> resumeSession()
                    else -> {
                        val mins = app.settingsStore.current.pomodoroFocusMinutes.coerceAtLeast(5)
                        app.updateTimerState {
                            it.copy(
                                mode = TimerMode.POMODORO,
                                phase = TimerPhase.IDLE,
                                pausedFromPhase = TimerPhase.FOCUS,
                                protectionMode = FocusProtectionMode.FOCUS,
                                totalSeconds = mins * 60,
                                remainingSeconds = mins * 60,
                                elapsedSeconds = 0,
                                completedPomodoros = 0,
                                sessionStartedAtMillis = 0L,
                                phaseEndElapsedRealtime = 0L,
                                linkedTaskId = null,
                                linkedRoomId = null,
                                lapSeconds = emptyList(),
                            )
                        }
                        startSession()
                    }
                }
            }
            null -> {
                if (!RegainApp.instance.timerState.value.isRunning) stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun filteredSoundVolumes(): Map<String, Float> {
        val settings = RegainApp.instance.settingsStore.current
        return if (settings.isProUnlocked) {
            settings.soundVolumes
        } else {
            settings.soundVolumes.filterKeys { key ->
                SoundTrackId.entries.firstOrNull { it.name == key }?.isPro == false
            }
        }
    }

    private fun startSession() {
        val app = RegainApp.instance
        val current = app.timerState.value
        if (current.isRunning) {
            startForegroundCompat(buildNotification())
            return
        }
        val nextPhase = when (current.phase) {
            TimerPhase.IDLE -> TimerPhase.FOCUS
            TimerPhase.PAUSED -> current.pausedFromPhase
            else -> current.phase
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        elapsedBeforePause = if (current.phase == TimerPhase.PAUSED) current.elapsedSeconds else 0
        phaseStartElapsedRealtime = nowElapsed
        val endElapsed = if (current.mode == TimerMode.STOPWATCH) 0L else nowElapsed + current.remainingSeconds * 1000L

        app.updateTimerState {
            it.copy(
                phase = nextPhase,
                pausedFromPhase = nextPhase,
                isRunning = true,
                sessionStartedAtMillis = if (it.sessionStartedAtMillis == 0L) System.currentTimeMillis() else it.sessionStartedAtMillis,
                phaseEndElapsedRealtime = endElapsed,
            )
        }
        val playable = filteredSoundVolumes()
        if (playable.isNotEmpty()) {
            app.audioEngine.setMuted(false)
            app.audioEngine.updateVolumes(playable)
        }
        applyAutoDnd(nextPhase == TimerPhase.FOCUS)
        startForegroundCompat(buildNotification())
        launchTicker()
        syncFloatingBubble()
        WidgetUpdater.updateAll(this)
        RegainQuickSettingsTile.requestRefresh(this)
    }

    private fun pauseSession() {
        val app = RegainApp.instance
        val st = app.timerState.value
        if (st.protectionMode == FocusProtectionMode.STRICT && app.settingsStore.current.isProUnlocked) return
        tickJob?.cancel()
        elapsedBeforePause = st.elapsedSeconds
        app.updateTimerState {
            it.copy(
                isRunning = false,
                pausedFromPhase = if (it.phase != TimerPhase.PAUSED) it.phase else it.pausedFromPhase,
                phase = TimerPhase.PAUSED,
                phaseEndElapsedRealtime = 0L,
            )
        }
        app.audioEngine.setMuted(true)
        restoreAutoDnd()
        updateNotification()
        syncFloatingBubble()
        WidgetUpdater.updateAll(this)
        RegainQuickSettingsTile.requestRefresh(this)
    }

    private fun resumeSession() {
        val app = RegainApp.instance
        val st = app.timerState.value
        val restoredPhase = if (st.pausedFromPhase == TimerPhase.PAUSED || st.pausedFromPhase == TimerPhase.IDLE) {
            TimerPhase.FOCUS
        } else {
            st.pausedFromPhase
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        elapsedBeforePause = st.elapsedSeconds
        phaseStartElapsedRealtime = nowElapsed
        val endElapsed = if (st.mode == TimerMode.STOPWATCH) 0L else nowElapsed + st.remainingSeconds * 1000L

        app.updateTimerState {
            it.copy(
                isRunning = true,
                phase = restoredPhase,
                phaseEndElapsedRealtime = endElapsed,
            )
        }
        val playable = filteredSoundVolumes()
        if (playable.isNotEmpty()) {
            app.audioEngine.setMuted(false)
            app.audioEngine.updateVolumes(playable)
        }
        applyAutoDnd(restoredPhase == TimerPhase.FOCUS)
        startForegroundCompat(buildNotification())
        launchTicker()
        syncFloatingBubble()
        WidgetUpdater.updateAll(this)
        RegainQuickSettingsTile.requestRefresh(this)
    }

    /**
     * Uses monotonic SystemClock.elapsedRealtime() so timers never drift during Doze / screen off.
     */
    private fun launchTicker() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (true) {
                delay(1000L)
                val app = RegainApp.instance
                val st = app.timerState.value
                if (!st.isRunning) break

                val nowElapsed = SystemClock.elapsedRealtime()
                app.updateServiceHealth { it.copy(lastTimerTickMillis = System.currentTimeMillis()) }

                val totalElapsed = elapsedBeforePause + ((nowElapsed - phaseStartElapsedRealtime) / 1000L).toInt().coerceAtLeast(0)
                if (st.mode == TimerMode.STOPWATCH) {
                    app.updateTimerState { it.copy(elapsedSeconds = totalElapsed) }
                } else {
                    val rem = if (st.phaseEndElapsedRealtime > 0L) {
                        ((st.phaseEndElapsedRealtime - nowElapsed + 999L) / 1000L).toInt().coerceAtLeast(0)
                    } else {
                        (st.remainingSeconds - 1).coerceAtLeast(0)
                    }
                    app.updateTimerState {
                        it.copy(remainingSeconds = rem, elapsedSeconds = totalElapsed)
                    }
                    if (rem == 0) {
                        handlePhaseFinished()
                        break
                    }
                }
                updateNotification()
                syncFloatingBubble()
            }
        }
    }

    private fun handlePhaseFinished() {
        val app = RegainApp.instance
        val st = app.timerState.value
        val settings = app.settingsStore.current
        triggerCompletionAlert()

        val activePhase = if (st.phase == TimerPhase.PAUSED) st.pausedFromPhase else st.phase
        if (activePhase == TimerPhase.FOCUS) {
            stopAndSave(completed = true, keepBreakReady = true)
        } else {
            val focusSecs = settings.pomodoroFocusMinutes.coerceAtLeast(5) * 60
            app.updateTimerState {
                it.copy(
                    phase = TimerPhase.IDLE,
                    pausedFromPhase = TimerPhase.FOCUS,
                    isRunning = false,
                    totalSeconds = focusSecs,
                    remainingSeconds = focusSecs,
                    elapsedSeconds = 0,
                    sessionStartedAtMillis = 0L,
                    phaseEndElapsedRealtime = 0L,
                )
            }
            if (settings.autoStartNextFocus && st.mode == TimerMode.POMODORO) {
                startSession()
            } else {
                app.audioEngine.setMuted(true)
                FloatingTimerOverlay.hideBubble(this)
                WidgetUpdater.updateAll(this)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun stopAndSave(completed: Boolean, forceStrict: Boolean = false, keepBreakReady: Boolean = false) {
        val app = RegainApp.instance
        val st = app.timerState.value
        val settings = app.settingsStore.current
        if (!completed && !forceStrict &&
            st.protectionMode == FocusProtectionMode.STRICT &&
            settings.isProUnlocked &&
            st.isRunning
        ) {
            return
        }

        tickJob?.cancel()
        val effectivePhase = if (st.phase == TimerPhase.PAUSED) st.pausedFromPhase else st.phase
        val duration = st.elapsedSeconds
        val started = if (st.sessionStartedAtMillis > 0L) st.sessionStartedAtMillis else System.currentTimeMillis() - duration * 1000L
        val ended = System.currentTimeMillis()
        val shouldRecord = (completed || duration >= 60) &&
            effectivePhase != TimerPhase.SHORT_BREAK &&
            effectivePhase != TimerPhase.LONG_BREAK

        app.appScope.launch {
            if (shouldRecord) {
                val recordedSecs = if (completed && st.mode != TimerMode.STOPWATCH) maxOf(duration, st.totalSeconds) else duration
                val id = app.repository.recordSession(
                    subjectId = st.subjectId,
                    subjectName = st.subjectName,
                    tag = st.tag,
                    mode = st.mode,
                    protectionMode = st.protectionMode,
                    startedAtMillis = started,
                    endedAtMillis = ended,
                    durationSeconds = recordedSecs,
                    targetSeconds = st.totalSeconds,
                    completed = completed,
                    linkedTaskId = st.linkedTaskId,
                    linkedRoomId = st.linkedRoomId,
                )
                val allSessions = app.repository.sessions.first()
                val streak = StatsCalculator.calculateCurrentStreak(
                    allSessions,
                    frozenEpochDays = settings.streakFrozenEpochDays,
                )
                val xp = StatsCalculator.calculateXp(recordedSecs, st.protectionMode, completed)
                if (completed) {
                    app.emitSessionComplete(
                        SessionCompleteSummary(
                            sessionId = id,
                            subjectName = st.subjectName,
                            durationMinutes = (recordedSecs / 60).coerceAtLeast(1),
                            mode = st.mode,
                            protectionMode = st.protectionMode,
                            xpEarned = xp,
                            streakDays = streak,
                        ),
                    )
                }
            }
            WidgetUpdater.updateAll(this@FocusTimerService)
        }

        if (keepBreakReady && st.mode == TimerMode.POMODORO) {
            val nextCompleted = st.completedPomodoros + 1
            val cycles = settings.pomodoroCyclesBeforeLong.coerceAtLeast(1)
            val isLong = nextCompleted % cycles == 0
            val breakSecs = (if (isLong) settings.pomodoroLongBreakMinutes else settings.pomodoroShortBreakMinutes).coerceAtLeast(1) * 60
            val breakPhase = if (isLong) TimerPhase.LONG_BREAK else TimerPhase.SHORT_BREAK
            app.updateTimerState {
                it.copy(
                    phase = breakPhase,
                    pausedFromPhase = breakPhase,
                    isRunning = false,
                    completedPomodoros = nextCompleted,
                    totalSeconds = breakSecs,
                    remainingSeconds = breakSecs,
                    elapsedSeconds = 0,
                    sessionStartedAtMillis = 0L,
                    phaseEndElapsedRealtime = 0L,
                )
            }
            if (settings.autoStartBreaks) {
                startSession()
                return
            }
        } else {
            val resetSecs = when (st.mode) {
                TimerMode.TIMER -> settings.defaultTimerMinutes * 60
                TimerMode.POMODORO -> settings.pomodoroFocusMinutes * 60
                TimerMode.STOPWATCH -> 0
            }
            app.updateTimerState {
                it.copy(
                    phase = TimerPhase.IDLE,
                    pausedFromPhase = TimerPhase.FOCUS,
                    isRunning = false,
                    completedPomodoros = 0,
                    totalSeconds = resetSecs,
                    remainingSeconds = resetSecs,
                    elapsedSeconds = 0,
                    sessionStartedAtMillis = 0L,
                    phaseEndElapsedRealtime = 0L,
                    lapSeconds = emptyList(),
                )
            }
        }

        app.audioEngine.setMuted(true)
        restoreAutoDnd()
        FloatingTimerOverlay.hideBubble(this)
        RegainQuickSettingsTile.requestRefresh(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun applyAutoDnd(isFocusPhase: Boolean) {
        val app = RegainApp.instance
        val settings = app.settingsStore.current
        if (!isFocusPhase) {
            restoreAutoDnd()
            return
        }
        if (!settings.autoDndDuringFocus) return
        val nm = getSystemService(android.app.NotificationManager::class.java) ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        if (previousDndFilter == null && settings.savedDndFilter == null) {
            val prev = nm.currentInterruptionFilter
            previousDndFilter = prev
            app.settingsStore.update { it.copy(savedDndFilter = prev) }
        } else if (previousDndFilter == null) {
            previousDndFilter = settings.savedDndFilter
        }
        runCatching { nm.setInterruptionFilter(android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY) }
    }

    private fun restoreAutoDnd() {
        val app = RegainApp.instance
        val prev = previousDndFilter ?: app.settingsStore.current.savedDndFilter ?: return
        previousDndFilter = null
        app.settingsStore.update { it.copy(savedDndFilter = null) }
        val nm = getSystemService(android.app.NotificationManager::class.java) ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        runCatching { nm.setInterruptionFilter(prev) }
    }

    private fun syncFloatingBubble() {
        val app = RegainApp.instance
        val st = app.timerState.value
        val settings = app.settingsStore.current
        if (settings.isProUnlocked && settings.floatingBubbleEnabled && (st.isRunning || st.phase == TimerPhase.PAUSED)) {
            val secs = if (st.mode == TimerMode.STOPWATCH) st.elapsedSeconds else st.remainingSeconds
            FloatingTimerOverlay.showOrUpdateBubble(
                context = applicationContext,
                timeText = TimeFormatters.formatClock(secs),
                label = if (st.protectionMode == FocusProtectionMode.STRICT) "STRICT · ${st.subjectName}" else st.subjectName,
            )
        } else {
            FloatingTimerOverlay.hideBubble(applicationContext)
        }
    }

    private fun triggerCompletionAlert() {
        val settings = RegainApp.instance.settingsStore.current
        if (settings.vibrationEnabled) {
            runCatching {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                }
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 220, 120, 260), -1))
            }
        }
        if (settings.completionSoundEnabled) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(this, uri)?.play()
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(android.app.NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val app = RegainApp.instance
        val st = app.timerState.value
        val displaySecs = if (st.mode == TimerMode.STOPWATCH) st.elapsedSeconds else st.remainingSeconds
        val strictLocked = st.protectionMode == FocusProtectionMode.STRICT && app.settingsStore.current.isProUnlocked

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(this, RegainApp.CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notif_focus)
            .setContentTitle("${st.phase.label} · ${st.subjectName}")
            .setContentText(
                if (strictLocked) "${TimeFormatters.formatClock(displaySecs)} · Strict Mode locked"
                else "${TimeFormatters.formatClock(displaySecs)} · ${st.mode.label}",
            )
            .setContentIntent(openIntent)
            .setOngoing(st.isRunning)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setColor(0xFF22E58B.toInt())

        if (st.mode != TimerMode.STOPWATCH && st.totalSeconds > 0) {
            val done = (st.totalSeconds - st.remainingSeconds).coerceIn(0, st.totalSeconds)
            builder.setProgress(st.totalSeconds, done, false)
            if (st.isRunning && st.phaseEndElapsedRealtime > 0L) {
                val targetWall = System.currentTimeMillis() +
                    (st.phaseEndElapsedRealtime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                builder.setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setWhen((targetWall / 1000L) * 1000L)
            }
        }
        if (Build.VERSION.SDK_INT >= 36) {
            val nm = getSystemService(android.app.NotificationManager::class.java)
            if (nm?.canPostPromotedNotifications() == true) {
                builder.extras.putBoolean("android.requestPromotedOngoing", true)
            }
        }

        if (!strictLocked) {
            val pauseOrResume = PendingIntent.getService(
                this,
                1,
                Intent(this, FocusTimerService::class.java).setAction(if (st.isRunning) ACTION_PAUSE else ACTION_RESUME),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val stopIntent = PendingIntent.getService(
                this,
                2,
                Intent(this, FocusTimerService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, if (st.isRunning) "Pause" else "Resume", pauseOrResume)
            builder.addAction(0, "End", stopIntent)
        }

        return builder.build()
    }

    override fun onDestroy() {
        tickJob?.cancel()
        restoreAutoDnd()
        FloatingTimerOverlay.hideBubble(applicationContext)
        RegainQuickSettingsTile.requestRefresh(this)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.regain.clone.action.START"
        const val ACTION_START_QUICK = "com.regain.clone.action.START_QUICK"
        const val ACTION_PAUSE = "com.regain.clone.action.PAUSE"
        const val ACTION_RESUME = "com.regain.clone.action.RESUME"
        const val ACTION_STOP = "com.regain.clone.action.STOP"
        const val ACTION_EMERGENCY_STOP = "com.regain.clone.action.EMERGENCY_STOP"
        const val ACTION_SYNC_BUBBLE = "com.regain.clone.action.SYNC_BUBBLE"

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, FocusTimerService::class.java).setAction(action)
            if (action == ACTION_START || action == ACTION_RESUME || action == ACTION_START_QUICK) {
                runCatching { context.startForegroundService(intent) }
            } else {
                runCatching { context.startService(intent) }
            }
        }
    }
}
