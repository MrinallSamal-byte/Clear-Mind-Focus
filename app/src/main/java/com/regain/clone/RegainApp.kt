package com.regain.clone

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.regain.clone.data.db.RegainDatabase
import com.regain.clone.data.model.ServiceHealthState
import com.regain.clone.data.model.SessionCompleteSummary
import com.regain.clone.data.model.TimerRuntimeState
import com.regain.clone.data.prefs.SettingsStore
import com.regain.clone.data.repository.RegainRepository
import com.regain.clone.service.FocusAudioEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RegainApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: RegainDatabase
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var repository: RegainRepository
        private set
    lateinit var audioEngine: FocusAudioEngine
        private set

    private val _timerState = MutableStateFlow(TimerRuntimeState())
    val timerState: StateFlow<TimerRuntimeState> = _timerState.asStateFlow()

    private val _serviceHealth = MutableStateFlow(ServiceHealthState())
    val serviceHealth: StateFlow<ServiceHealthState> = _serviceHealth.asStateFlow()

    private val _sessionCompletedEvents = MutableSharedFlow<SessionCompleteSummary>(extraBufferCapacity = 4)
    val sessionCompletedEvents: SharedFlow<SessionCompleteSummary> = _sessionCompletedEvents.asSharedFlow()

    private val _scannedNfcTagEvents = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val scannedNfcTagEvents: SharedFlow<String> = _scannedNfcTagEvents.asSharedFlow()

    fun emitNfcTag(tagHex: String) {
        if (tagHex.isNotBlank()) _scannedNfcTagEvents.tryEmit(tagHex)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = RegainDatabase.getInstance(this)
        settingsStore = SettingsStore(this)
        repository = RegainRepository(this, database, settingsStore)
        audioEngine = FocusAudioEngine()

        // Apply saved default timer duration to idle state
        val defaultSecs = settingsStore.current.pomodoroFocusMinutes * 60
        _timerState.value = _timerState.value.copy(totalSeconds = defaultSecs, remainingSeconds = defaultSecs)

        createNotificationChannels()
        // Restore DND if the process was killed mid-session while Auto-DND was active
        settingsStore.current.savedDndFilter?.let { prevFilter ->
            val nm = getSystemService(NotificationManager::class.java)
            if (nm?.isNotificationPolicyAccessGranted == true) {
                runCatching { nm.setInterruptionFilter(prevFilter) }
            }
            settingsStore.update { it.copy(savedDndFilter = null) }
        }
        runCatching { com.regain.clone.service.DigestReceiver.syncSchedules(this, settingsStore.current) }
        appScope.launch { repository.ensureSeeded() }
    }

    fun updateTimerState(transform: (TimerRuntimeState) -> TimerRuntimeState) {
        _timerState.update(transform)
    }

    fun updateServiceHealth(transform: (ServiceHealthState) -> ServiceHealthState) {
        _serviceHealth.update(transform)
    }

    fun emitSessionComplete(summary: SessionCompleteSummary) {
        _sessionCompletedEvents.tryEmit(summary)
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val timerChannel = NotificationChannel(
            CHANNEL_TIMER,
            "Active Focus Timer",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Displays the live Regain focus countdown and controls."
            setShowBadge(false)
        }
        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Focus Alerts & Milestones",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Alerts when a focus session finishes, a break ends, or a streak is saved."
        }
        nm.createNotificationChannel(timerChannel)
        nm.createNotificationChannel(alertChannel)
    }

    companion object {
        const val CHANNEL_TIMER = "regain_focus_timer"
        const val CHANNEL_ALERTS = "regain_focus_alerts"

        @Volatile
        lateinit var instance: RegainApp
            private set
    }
}
