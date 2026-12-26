package com.regain.clone.service

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.regain.clone.MainActivity
import com.regain.clone.R
import com.regain.clone.RegainApp
import com.regain.clone.data.engine.StatsCalculator
import com.regain.clone.util.TimeFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Fires optional on-device Morning Focus Briefing & Weekly Wrap notifications
 * using non-exact AlarmManager (no SCHEDULE_EXACT_ALARM permission needed).
 */
class DigestReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val kind = intent?.action ?: return
        val pending = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val app = runCatching { RegainApp.instance }.getOrNull() ?: return@launch
                val settings = app.settingsStore.current
                val sessions = app.repository.sessions.first()
                val streak = StatsCalculator.calculateCurrentStreak(sessions, frozenEpochDays = settings.streakFrozenEpochDays)
                val openIntent = PendingIntent.getActivity(
                    context,
                    90,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val (title, body, notifId) = when (kind) {
                    ACTION_MORNING_BRIEFING -> {
                        if (!settings.morningBriefingEnabled) return@launch
                        Triple(
                            "Morning Focus Briefing",
                            "Streak: ${streak}d · Goal today: ${TimeFormatters.formatDurationShort(settings.dailyFocusGoalMinutes)}. Ready for block #1?",
                            9101,
                        )
                    }
                    ACTION_WEEKLY_DIGEST -> {
                        if (!settings.weeklyDigestEnabled) return@launch
                        val weekMin = StatsCalculator.totalFocusMinutesSince(sessions, TimeFormatters.startOfDaysAgoMillis(6))
                        Triple(
                            "Weekly Focus Wrap Ready",
                            "You focused ${TimeFormatters.formatDurationShort(weekMin)} this week (${streak}d streak). Open Insights to share your card!",
                            9102,
                        )
                    }
                    else -> return@launch
                }

                val notif = NotificationCompat.Builder(context, RegainApp.CHANNEL_ALERTS)
                    .setSmallIcon(R.drawable.ic_notif_focus)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setContentIntent(openIntent)
                    .setAutoCancel(true)
                    .setColor(0xFF22E58B.toInt())
                    .build()
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    NotificationManagerCompat.from(context).notify(notifId, notif)
                }
            } catch (_: Exception) {
                // Prevent BroadcastReceiver crash on unexpected storage/notification errors
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_MORNING_BRIEFING = "com.regain.clone.digest.MORNING"
        const val ACTION_WEEKLY_DIGEST = "com.regain.clone.digest.WEEKLY"

        fun syncSchedules(context: Context, settings: com.regain.clone.data.model.AppSettings) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val morningIntent = PendingIntent.getBroadcast(
                context,
                91,
                Intent(context, DigestReceiver::class.java).setAction(ACTION_MORNING_BRIEFING),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            if (settings.morningBriefingEnabled) {
                val morningCal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 8)
                    set(Calendar.MINUTE, 30)
                    set(Calendar.SECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                }
                am.setInexactRepeating(AlarmManager.RTC_WAKEUP, morningCal.timeInMillis, AlarmManager.INTERVAL_DAY, morningIntent)
            } else {
                am.cancel(morningIntent)
            }

            val weeklyIntent = PendingIntent.getBroadcast(
                context,
                92,
                Intent(context, DigestReceiver::class.java).setAction(ACTION_WEEKLY_DIGEST),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            if (settings.weeklyDigestEnabled) {
                val weeklyCal = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
                    set(Calendar.HOUR_OF_DAY, 20)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 7)
                }
                am.setInexactRepeating(AlarmManager.RTC_WAKEUP, weeklyCal.timeInMillis, AlarmManager.INTERVAL_DAY * 7, weeklyIntent)
            } else {
                am.cancel(weeklyIntent)
            }
        }

        fun scheduleAll(context: Context) {
            val settings = runCatching { RegainApp.instance.settingsStore.current }.getOrNull() ?: return
            syncSchedules(context, settings)
        }
    }
}
