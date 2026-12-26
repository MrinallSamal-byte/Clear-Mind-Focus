package com.regain.clone.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import com.regain.clone.MainActivity
import com.regain.clone.R
import com.regain.clone.RegainApp
import com.regain.clone.data.engine.StatsCalculator
import com.regain.clone.data.model.TimerMode
import com.regain.clone.service.FocusTimerService
import com.regain.clone.util.TimeFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RegainStreakWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        WidgetUpdater.updateStreakWidgets(context.applicationContext, appWidgetManager, appWidgetIds) {
            pending.finish()
        }
    }
}

class RegainStatsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        WidgetUpdater.updateStatsWidgets(context.applicationContext, appWidgetManager, appWidgetIds) {
            pending.finish()
        }
    }
}

class RegainQuickStartWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateQuickStartWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
    }
}

class RegainHeatmapWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        WidgetUpdater.updateHeatmapWidgets(context.applicationContext, appWidgetManager, appWidgetIds) {
            pending.finish()
        }
    }
}

object WidgetUpdater {
    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun updateAll(context: Context) {
        val appCtx = context.applicationContext
        val manager = AppWidgetManager.getInstance(appCtx) ?: return
        val streakIds = manager.getAppWidgetIds(ComponentName(appCtx, RegainStreakWidget::class.java))
        if (streakIds.isNotEmpty()) updateStreakWidgets(appCtx, manager, streakIds)
        val statsIds = manager.getAppWidgetIds(ComponentName(appCtx, RegainStatsWidget::class.java))
        if (statsIds.isNotEmpty()) updateStatsWidgets(appCtx, manager, statsIds)
        val qsIds = manager.getAppWidgetIds(ComponentName(appCtx, RegainQuickStartWidget::class.java))
        if (qsIds.isNotEmpty()) updateQuickStartWidgets(appCtx, manager, qsIds)
        val hmIds = manager.getAppWidgetIds(ComponentName(appCtx, RegainHeatmapWidget::class.java))
        if (hmIds.isNotEmpty()) updateHeatmapWidgets(appCtx, manager, hmIds)
    }

    fun updateQuickStartWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val appCtx = context.applicationContext
        val pomoIntent = PendingIntent.getActivity(
            appCtx,
            30,
            Intent(appCtx, MainActivity::class.java).setAction("com.regain.clone.shortcut.POMO_25")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val deepIntent = PendingIntent.getActivity(
            appCtx,
            31,
            Intent(appCtx, MainActivity::class.java).setAction("com.regain.clone.shortcut.DEEP_45")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val homeIntent = PendingIntent.getActivity(
            appCtx,
            32,
            Intent(appCtx, MainActivity::class.java).setAction("com.regain.clone.shortcut.FOCUS_HOME")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        ids.forEach { id ->
            val views = RemoteViews(appCtx.packageName, R.layout.widget_quickstart).apply {
                setOnClickPendingIntent(R.id.widget_qs_25, pomoIntent)
                setOnClickPendingIntent(R.id.widget_qs_45, deepIntent)
                setOnClickPendingIntent(R.id.widget_qs_home, homeIntent)
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun updateHeatmapWidgets(context: Context, manager: AppWidgetManager, ids: IntArray, onDone: (() -> Unit)? = null) {
        val appCtx = context.applicationContext
        widgetScope.launch {
            try {
                val app = runCatching { RegainApp.instance }.getOrNull() ?: return@launch
                val sessions = runCatching { app.repository.sessions.first() }.getOrDefault(emptyList())
                val streak = StatsCalculator.calculateCurrentStreak(sessions, frozenEpochDays = app.settingsStore.current.streakFrozenEpochDays)
                val days = StatsCalculator.buildHeatmapDays(sessions, weeks = 12)
                val bitmap = renderHeatmapBitmap(days.map { it.second })
                val openIntent = PendingIntent.getActivity(
                    appCtx,
                    40,
                    Intent(appCtx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                ids.forEach { id ->
                    val views = RemoteViews(appCtx.packageName, R.layout.widget_heatmap).apply {
                        setTextViewText(R.id.widget_hm_streak, "🔥 ${streak}d")
                        setImageViewBitmap(R.id.widget_hm_image, bitmap)
                        setOnClickPendingIntent(R.id.widget_hm_root, openIntent)
                    }
                    manager.updateAppWidget(id, views)
                }
            } catch (_: Exception) {
                // Keep widget receiver crash-free on transient storage issues
            } finally {
                onDone?.invoke()
            }
        }
    }

    private fun renderHeatmapBitmap(minutesList: List<Int>): Bitmap {
        val cols = 12
        val rows = 7
        val cell = 24
        val gap = 6
        val bmp = Bitmap.createBitmap(cols * (cell + gap), rows * (cell + gap), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        minutesList.forEachIndexed { idx, mins ->
            val col = idx / rows
            val row = idx % rows
            if (col >= cols) return@forEachIndexed
            paint.color = when {
                mins <= 0 -> 0xFF1A2330.toInt()
                mins < 25 -> 0xFF16573D.toInt()
                mins < 60 -> 0xFF1CA169.toInt()
                else -> 0xFF22E58B.toInt()
            }
            val left = (col * (cell + gap)).toFloat()
            val top = (row * (cell + gap)).toFloat()
            canvas.drawRoundRect(RectF(left, top, left + cell, top + cell), 5f, 5f, paint)
        }
        return bmp
    }

    fun updateStreakWidgets(context: Context, manager: AppWidgetManager, ids: IntArray, onDone: (() -> Unit)? = null) {
        val appCtx = context.applicationContext
        widgetScope.launch {
            try {
                val app = runCatching { RegainApp.instance }.getOrNull() ?: return@launch
                val sessions = runCatching { app.repository.sessions.first() }.getOrDefault(emptyList())
                val settings = app.settingsStore.current
                val streak = StatsCalculator.calculateCurrentStreak(sessions, frozenEpochDays = settings.streakFrozenEpochDays)
                val todayFocusMin = StatsCalculator.totalFocusMinutesSince(sessions, TimeFormatters.startOfTodayMillis())
                val goalMin = settings.dailyFocusGoalMinutes.coerceAtLeast(15)
                val pct = ((todayFocusMin * 100) / goalMin).coerceIn(0, 100)

                val openIntent = PendingIntent.getActivity(
                    appCtx,
                    10,
                    Intent(appCtx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                // Use getForegroundService so starting from home screen works on Android 8–16
                val startIntent = PendingIntent.getForegroundService(
                    appCtx,
                    11,
                    Intent(appCtx, FocusTimerService::class.java).setAction(FocusTimerService.ACTION_START_QUICK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                ids.forEach { id ->
                    val views = RemoteViews(appCtx.packageName, R.layout.widget_streak).apply {
                        setTextViewText(R.id.widget_streak_value, "🔥 ${streak}d streak")
                        setTextViewText(R.id.widget_goal_pct, "$pct%")
                        setTextViewText(R.id.widget_focus_today, "${TimeFormatters.formatDurationShort(todayFocusMin)} focused")
                        setProgressBar(R.id.widget_goal_progress, 100, pct, false)
                        setOnClickPendingIntent(R.id.widget_root, openIntent)
                        setOnClickPendingIntent(R.id.widget_start_btn, startIntent)
                    }
                    manager.updateAppWidget(id, views)
                }
            } catch (_: Exception) {
                // Keep widget receiver crash-free on transient storage issues
            } finally {
                onDone?.invoke()
            }
        }
    }

    fun updateStatsWidgets(context: Context, manager: AppWidgetManager, ids: IntArray, onDone: (() -> Unit)? = null) {
        val appCtx = context.applicationContext
        widgetScope.launch {
            try {
                val app = runCatching { RegainApp.instance }.getOrNull() ?: return@launch
                val usage = runCatching { app.repository.usageStatsRepository.queryTodayUsage() }.getOrNull()
                val blocks = runCatching {
                    app.repository.db.blockEventDao().countSince(TimeFormatters.startOfTodayMillis())
                }.getOrDefault(0)
                val timer = app.timerState.value

                val openIntent = PendingIntent.getActivity(
                    appCtx,
                    20,
                    Intent(appCtx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val quickLockIntent = PendingIntent.getForegroundService(
                    appCtx,
                    21,
                    Intent(appCtx, FocusTimerService::class.java).setAction(FocusTimerService.ACTION_START_QUICK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                ids.forEach { id ->
                    val secs = if (timer.mode == TimerMode.STOPWATCH) timer.elapsedSeconds else timer.remainingSeconds
                    val views = RemoteViews(appCtx.packageName, R.layout.widget_stats).apply {
                        setTextViewText(R.id.widget_screen_time, TimeFormatters.formatDurationShort(usage?.totalScreenMinutes ?: 0))
                        setTextViewText(R.id.widget_blocks_today, "$blocks")
                        setTextViewText(
                            R.id.widget_timer_state,
                            if (timer.isRunning) "Focusing · ${TimeFormatters.formatClock(secs)}"
                            else "Ready to focus",
                        )
                        setOnClickPendingIntent(R.id.widget_stats_root, openIntent)
                        setOnClickPendingIntent(R.id.widget_lock_btn, quickLockIntent)
                    }
                    manager.updateAppWidget(id, views)
                }
            } catch (_: Exception) {
                // Keep widget receiver crash-free on transient storage issues
            } finally {
                onDone?.invoke()
            }
        }
    }
}
