package com.regain.clone.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.regain.clone.MainActivity
import com.regain.clone.R
import com.regain.clone.RegainApp
import com.regain.clone.data.db.AppGroupEntity
import com.regain.clone.data.db.AppRuleEntity
import com.regain.clone.data.db.BlockedSiteEntity
import com.regain.clone.data.db.ScheduleEntity
import com.regain.clone.data.db.YoutubeRuleEntity
import com.regain.clone.data.engine.BlockDecision
import com.regain.clone.data.engine.BlockingContext
import com.regain.clone.data.engine.BlockingEngine
import com.regain.clone.data.model.BlockReason
import com.regain.clone.ui.screens.overlay.BlockOverlayActivity
import com.regain.clone.util.TimeFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Privacy-first foreground app guard using ONLY Usage Access (UsageStatsManager)
 * and Display Over Other Apps (SYSTEM_ALERT_WINDOW) — ZERO Accessibility Service required.
 *
 * Enforces continuously (both on app switches AND while staying inside an app):
 * - Always Blocked apps & Active Focus / Strict sessions
 * - Expired temp breaks & newly started schedules / bedtime
 * - ScreenZen-style Paced Sessions (allowance -> mandatory rest cooldown)
 * - Daily Time Caps, Daily Open Caps, & Shared App Groups
 * - Optional Wi-Fi SSID Context Auto-Schedules
 * - Active Phone Call Guard (never interrupts ongoing calls)
 */
class UsageMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var collectorJobs: List<Job> = emptyList()

    @Volatile private var appRules: Map<String, AppRuleEntity> = emptyMap()
    @Volatile private var appGroups: List<AppGroupEntity> = emptyList()
    @Volatile private var schedules: List<ScheduleEntity> = emptyList()
    @Volatile private var blockedSites: List<BlockedSiteEntity> = emptyList()
    @Volatile private var youtubeRules: List<YoutubeRuleEntity> = emptyList()
    @Volatile private var cachedUsageMinutes: Map<String, Int> = emptyMap()
    @Volatile private var cachedLaunches: Map<String, Int> = emptyMap()

    private var lastForegroundPkg: String = ""
    private var activePkgSinceMillis: Long = 0L
    private var lastContinuousCheckMillis: Long = 0L
    private var lastBlockOverlayMillis: Long = 0L
    private var lastUsageRefreshMillis: Long = 0L
    private var lastWifiCheckMillis: Long = 0L
    private var cachedWifiSsid: String = ""
    private var trackedDate: LocalDate = LocalDate.now()
    private val todayPauseAttempts = mutableMapOf<String, Int>()
    private val sessionCooldownUntil = mutableMapOf<String, Long>()
    private val wasTempAllowedForPkg = mutableMapOf<String, Boolean>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val app = runCatching { RegainApp.instance }.getOrNull() ?: return
        val repo = app.repository
        collectorJobs = listOf(
            scope.launch { repo.appRules.collect { list -> appRules = list.associateBy { it.packageName } } },
            scope.launch { repo.appGroups.collect { appGroups = it } },
            scope.launch { repo.schedules.collect { schedules = it } },
            scope.launch { repo.blockedSites.collect { blockedSites = it } },
            scope.launch { repo.youtubeRules.collect { youtubeRules = it } },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Always call startForeground first to avoid ForegroundServiceDidNotStartInTimeException
        startForegroundCompat(buildNotification())
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val app = runCatching { RegainApp.instance }.getOrNull() ?: run {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!app.repository.usageStatsRepository.hasUsageAccess()) {
            app.updateServiceHealth { it.copy(usageMonitorRunning = false) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        app.updateServiceHealth {
            it.copy(usageMonitorRunning = true, lastMonitorPollMillis = System.currentTimeMillis())
        }
        startPollingLoop()
        return START_STICKY
    }

    private fun startPollingLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = scope.launch {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return@launch
            var lastEventTimestamp = System.currentTimeMillis() - 3_000L

            while (isActive) {
                val app = runCatching { RegainApp.instance }.getOrNull() ?: break
                val now = System.currentTimeMillis()

                if (!app.repository.usageStatsRepository.hasUsageAccess()) {
                    app.updateServiceHealth { it.copy(usageMonitorRunning = false) }
                    stopSelf()
                    break
                }

                // Midnight reset for escalating pause attempts; preserve active cooldowns spanning midnight
                val today = LocalDate.now()
                if (today != trackedDate) {
                    trackedDate = today
                    todayPauseAttempts.clear()
                }
                sessionCooldownUntil.entries.removeIf { it.value <= now }

                // Skip tracking and overlays when screen is off or keyguard is locked
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                val screenLockedOrOff = pm?.isInteractive == false || km?.isKeyguardLocked == true
                if (screenLockedOrOff) {
                    lastForegroundPkg = ""
                    activePkgSinceMillis = 0L
                    app.updateServiceHealth {
                        it.copy(usageMonitorRunning = true, lastMonitorPollMillis = now)
                    }
                    delay(1200L)
                    continue
                }

                // Refresh aggregated daily usage cache every 20s
                if (now - lastUsageRefreshMillis >= 20_000L) {
                    lastUsageRefreshMillis = now
                    val snap = runCatching { app.repository.usageStatsRepository.queryTodayUsage() }.getOrNull()
                    if (snap != null) {
                        cachedUsageMinutes = snap.appUsageMinutes
                        cachedLaunches = snap.appLaunches
                    }
                }

                // Optional Wi-Fi SSID refresh every 15s (requires Location granted by user)
                if (app.settingsStore.current.contextAutoScheduleEnabled && now - lastWifiCheckMillis >= 15_000L) {
                    lastWifiCheckMillis = now
                    cachedWifiSsid = readCurrentWifiSsid()
                }

                // Detect latest foreground app via UsageEvents (strictly newer timestamps avoid double-counting)
                val queryStart = (now - 8_000L).coerceAtLeast(lastEventTimestamp - 500L)
                var latestPkg: String? = null
                val events = runCatching { usm.queryEvents(queryStart, now) }.getOrNull()
                if (events != null) {
                    val event = UsageEvents.Event()
                    while (events.hasNextEvent()) {
                        events.getNextEvent(event)
                        if (event.eventType == UsageEvents.Event.SCREEN_NON_INTERACTIVE ||
                            event.eventType == UsageEvents.Event.KEYGUARD_SHOWN
                        ) {
                            latestPkg = ""
                            lastEventTimestamp = event.timeStamp
                        } else if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED &&
                            event.timeStamp > lastEventTimestamp
                        ) {
                            lastEventTimestamp = event.timeStamp
                            latestPkg = event.packageName
                        }
                    }
                }

                val switchedApp = latestPkg != null && latestPkg != lastForegroundPkg
                if (switchedApp) {
                    val prev = lastForegroundPkg
                    lastForegroundPkg = latestPkg
                    // Preserve active paced-session timer across Regain's own brief overlays
                    if (latestPkg != packageName && prev != packageName) {
                        activePkgSinceMillis = now
                    } else if (activePkgSinceMillis == 0L && latestPkg.isNotEmpty() && latestPkg != packageName) {
                        activePkgSinceMillis = now
                    }
                }

                app.updateServiceHealth {
                    it.copy(
                        usageMonitorRunning = true,
                        lastMonitorPollMillis = now,
                        monitorEventCount = if (!latestPkg.isNullOrEmpty()) it.monitorEventCount + 1 else it.monitorEventCount,
                        activeWifiSsid = cachedWifiSsid,
                    )
                }

                val currentPkg = lastForegroundPkg
                val inCall = app.settingsStore.current.pauseOnPhoneCall && isInActiveCall()
                val shouldContinuousRecheck = !switchedApp &&
                    currentPkg.isNotEmpty() &&
                    currentPkg != packageName &&
                    now - lastContinuousCheckMillis >= 2_500L

                if (!inCall && currentPkg.isNotEmpty() && currentPkg != packageName && (switchedApp || shouldContinuousRecheck)) {
                    lastContinuousCheckMillis = now

                    // Enforce ScreenZen-style Paced Session allowance while staying inside an app
                    val rule = appRules[currentPkg]
                    val tempAllowed = rule != null && rule.tempAllowUntilMillis > now
                    val tempJustExpired = wasTempAllowedForPkg[currentPkg] == true && !tempAllowed
                    wasTempAllowedForPkg[currentPkg] = tempAllowed

                    if (!tempAllowed && rule != null && rule.sessionAllowanceMinutes > 0 && rule.sessionCooldownMinutes > 0 && activePkgSinceMillis > 0L) {
                        val elapsedInApp = now - activePkgSinceMillis
                        if (elapsedInApp >= rule.sessionAllowanceMinutes * 60_000L) {
                            val cdUntil = now + rule.sessionCooldownMinutes * 60_000L
                            sessionCooldownUntil[currentPkg] = cdUntil
                            activePkgSinceMillis = now
                        }
                    }

                    val ctx = BlockingContext(
                        nowMillis = now,
                        minuteOfDay = TimeFormatters.currentMinuteOfDay(),
                        isoDayOfWeek = TimeFormatters.currentIsoDayOfWeek(),
                        settings = app.settingsStore.current,
                        timerState = app.timerState.value,
                        appRules = appRules,
                        appGroups = appGroups,
                        schedules = schedules,
                        blockedSites = blockedSites,
                        youtubeRules = youtubeRules,
                        todayAppUsageMinutes = cachedUsageMinutes,
                        todayAppLaunches = cachedLaunches,
                        todayPauseAttempts = todayPauseAttempts,
                        activeSessionCooldownUntil = sessionCooldownUntil,
                        activeWifiSsid = cachedWifiSsid,
                        ownPackageName = packageName,
                    )
                    val decision = BlockingEngine.evaluateAppLaunch(currentPkg, ctx)
                    // Avoid repeating Mindful Pause mid-session UNLESS a temp break just expired
                    val skipRepeatPause = !switchedApp && !tempJustExpired && decision.reason == BlockReason.MINDFUL_PAUSE
                    if (decision.shouldBlock && !skipRepeatPause) {
                        if (showBlockOverlay(currentPkg, appLabel(currentPkg), decision, now)) {
                            if (decision.reason == BlockReason.MINDFUL_PAUSE) {
                                todayPauseAttempts[currentPkg] = (todayPauseAttempts[currentPkg] ?: 0) + 1
                            }
                        }
                    }
                }

                delay(700L)
            }
        }
    }

    private fun isInActiveCall(): Boolean {
        return runCatching {
            val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
            am.mode == AudioManager.MODE_IN_CALL || am.mode == AudioManager.MODE_IN_COMMUNICATION
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun readCurrentWifiSsid(): String {
        return runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return ""
            val ssid = wm.connectionInfo?.ssid?.removeSurrounding("\"").orEmpty()
            if (ssid == "<unknown ssid>") "" else ssid
        }.getOrDefault("")
    }

    private fun showBlockOverlay(pkg: String, targetLabel: String, decision: BlockDecision, now: Long): Boolean {
        if (now - lastBlockOverlayMillis < 1200L) return false
        lastBlockOverlayMillis = now

        val reason = decision.reason ?: BlockReason.FOCUS_SESSION
        scope.launch {
            runCatching {
                RegainApp.instance.repository.logBlockEvent(
                    packageName = pkg,
                    targetLabel = targetLabel,
                    reason = reason,
                    estimatedSecondsSaved = if (reason == BlockReason.REELS_SHORTS) 420 else 240,
                )
            }
        }

        val intent = Intent(this, BlockOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(BlockOverlayActivity.EXTRA_PACKAGE, pkg)
            putExtra(BlockOverlayActivity.EXTRA_TARGET_LABEL, targetLabel)
            putExtra(BlockOverlayActivity.EXTRA_REASON, reason.name)
            putExtra(BlockOverlayActivity.EXTRA_DETAIL, decision.detail)
            putExtra(BlockOverlayActivity.EXTRA_STRICT, decision.isStrict)
            putExtra(BlockOverlayActivity.EXTRA_PAUSE_SECONDS, decision.mindfulPauseSeconds)
        }
        runCatching { startActivity(intent) }
        return true
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            51,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, RegainApp.CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notif_focus)
            .setContentTitle("Regain App Guard Active")
            .setContentText("Continuous Usage Access guard (no Accessibility needed)")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setColor(0xFF22E58B.toInt())
            .build()
    }

    private fun appLabel(pkg: String): String {
        return runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast("."))
    }

    override fun onDestroy() {
        runCatching { RegainApp.instance.updateServiceHealth { it.copy(usageMonitorRunning = false) } }
        monitorJob?.cancel()
        collectorJobs.forEach { it.cancel() }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 4202
        const val ACTION_START = "com.regain.clone.monitor.START"
        const val ACTION_STOP = "com.regain.clone.monitor.STOP"

        fun ensureStartedIfAllowed(context: Context) {
            val app = runCatching { RegainApp.instance }.getOrNull() ?: return
            if (!app.repository.usageStatsRepository.hasUsageAccess()) return
            val intent = Intent(context, UsageMonitorService::class.java).setAction(ACTION_START)
            runCatching { context.startForegroundService(intent) }
        }
    }
}
