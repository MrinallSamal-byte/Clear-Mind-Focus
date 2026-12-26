package com.regain.clone.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.regain.clone.RegainApp
import com.regain.clone.data.db.AppGroupEntity
import com.regain.clone.data.db.AppRuleEntity
import com.regain.clone.data.db.ScheduleEntity
import com.regain.clone.data.engine.BlockingContext
import com.regain.clone.data.engine.BlockingEngine
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.TimerPhase
import com.regain.clone.util.TimeFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Silences distracting app notifications during active Focus Sessions or Schedules
 * and archives them safely inside the local Notification Digest Vault.
 * Exempts Calls, Alarms, ongoing notifications, and group summaries.
 */
class RegainNotificationListenerService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var collectorJobs: List<Job> = emptyList()

    @Volatile private var appRules: Map<String, AppRuleEntity> = emptyMap()
    @Volatile private var appGroups: List<AppGroupEntity> = emptyList()
    @Volatile private var schedules: List<ScheduleEntity> = emptyList()

    override fun onListenerConnected() {
        super.onListenerConnected()
        collectorJobs.forEach { it.cancel() }
        val app = runCatching { RegainApp.instance }.getOrNull() ?: return
        app.updateServiceHealth { it.copy(notificationListenerConnected = true) }
        val repo = app.repository
        collectorJobs = listOf(
            scope.launch { repo.appRules.collect { list -> appRules = list.associateBy { it.packageName } } },
            scope.launch { repo.appGroups.collect { appGroups = it } },
            scope.launch { repo.schedules.collect { schedules = it } },
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.isOngoing) return
        val notification = sbn.notification ?: return
        // Skip group summaries, phone calls, and alarms
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if (notification.category == Notification.CATEGORY_CALL || notification.category == Notification.CATEGORY_ALARM) return

        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        // Never intercept authenticators, banking, or UPI payment notifications
        if (pkg in com.regain.clone.data.engine.ContentFilterLists.sensitiveNeverMutePackages) return

        val app = runCatching { RegainApp.instance }.getOrNull() ?: return
        val ctx = BlockingContext(
            nowMillis = System.currentTimeMillis(),
            minuteOfDay = TimeFormatters.currentMinuteOfDay(),
            isoDayOfWeek = TimeFormatters.currentIsoDayOfWeek(),
            settings = app.settingsStore.current,
            timerState = app.timerState.value,
            appRules = appRules,
            appGroups = appGroups,
            schedules = schedules,
            blockedSites = emptyList(),
            youtubeRules = emptyList(),
            todayAppUsageMinutes = emptyMap(),
            todayAppLaunches = emptyMap(),
            ownPackageName = packageName,
        )

        if (!BlockingEngine.shouldMuteNotification(pkg, ctx)) return

        val extras = notification.extras
        val rawTitle = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val rawText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val combinedLower = "$rawTitle $rawText".lowercase()
        val isSensitiveContent = notification.visibility == Notification.VISIBILITY_SECRET ||
            com.regain.clone.data.engine.ContentFilterLists.sensitiveOtpPatterns.any { combinedLower.contains(it) }
        // Never cancel or store OTP / security / secret notifications
        if (isSensitiveContent) return

        val title = rawTitle.take(120)
        val text = rawText.take(300)
        val appName = runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast("."))

        runCatching { cancelNotification(sbn.key) }

        val focusActive = app.timerState.value.isRunning &&
            app.timerState.value.phase == TimerPhase.FOCUS &&
            app.timerState.value.protectionMode != FocusProtectionMode.NORMAL
        val reason = if (focusActive) {
            "Focus Session (${app.timerState.value.subjectName})"
        } else {
            "Active Schedule"
        }

        scope.launch {
            runCatching {
                app.repository.logBlockedNotification(
                    packageName = pkg,
                    appName = appName,
                    title = title.ifBlank { appName },
                    text = text.ifBlank { "Muted notification" },
                    reason = reason,
                )
            }
        }
    }

    override fun onListenerDisconnected() {
        runCatching { RegainApp.instance.updateServiceHealth { it.copy(notificationListenerConnected = false) } }
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        runCatching { RegainApp.instance.updateServiceHealth { it.copy(notificationListenerConnected = false) } }
        collectorJobs.forEach { it.cancel() }
        scope.cancel()
        super.onDestroy()
    }
}
