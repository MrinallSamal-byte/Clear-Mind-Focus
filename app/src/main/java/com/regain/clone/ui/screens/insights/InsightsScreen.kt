package com.regain.clone.ui.screens.insights

import android.content.Intent
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.regain.clone.ui.components.ExpandableRow
import com.regain.clone.ui.components.GoalProgressRing
import com.regain.clone.ui.components.GroupDivider
import com.regain.clone.ui.components.GroupedSection
import com.regain.clone.ui.components.NoticeBar
import com.regain.clone.ui.components.ScreenHeader
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.regain.clone.data.engine.BurnoutStatus
import com.regain.clone.data.engine.StatsCalculator
import com.regain.clone.data.model.InsightsRange
import com.regain.clone.util.QrCodeUtil
import com.regain.clone.util.ShareCardGenerator
import com.regain.clone.ui.components.AppIconBadge
import com.regain.clone.ui.components.DailyTrendChart
import com.regain.clone.ui.components.GlassCard
import com.regain.clone.ui.components.HourlyBarChart
import com.regain.clone.ui.components.ProBadge
import com.regain.clone.ui.components.RegainSegmentedControl
import com.regain.clone.ui.components.StreakHeatmap
import com.regain.clone.ui.components.SubjectDonutChart
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.ui.viewmodel.RegainViewModel
import com.regain.clone.util.TimeFormatters

@Composable
fun InsightsScreen(
    vm: RegainViewModel,
    contentPadding: PaddingValues,
) {
    val p = RegainColors.palette
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val subjects by vm.subjects.collectAsState()
    val blockEvents by vm.blockEvents.collectAsState()
    val usage by vm.usageSnapshot.collectAsState()
    val apps by vm.installedApps.collectAsState()
    val metrics by vm.metrics.collectAsState()
    val perms by vm.permissions.collectAsState()
    val world by vm.focusWorld.collectAsState()
    val burnout by vm.burnoutAssessment.collectAsState()

    var range by remember { mutableStateOf(InsightsRange.WEEK) }
    val effectiveRange = if (!settings.isProUnlocked && range.isPro) InsightsRange.WEEK else range
    val uiScope = rememberCoroutineScope()

    val filteredSessions = remember(sessions, effectiveRange) {
        val cutoff = when (effectiveRange) {
            InsightsRange.TODAY -> TimeFormatters.startOfTodayMillis()
            InsightsRange.WEEK -> TimeFormatters.startOfDaysAgoMillis(6)
            InsightsRange.MONTH -> TimeFormatters.startOfDaysAgoMillis(29)
            InsightsRange.ALL -> 0L
        }
        sessions.filter { it.startedAtMillis >= cutoff }
    }

    val hourlyPoints = remember(sessions, usage.hourlyScreenMinutes) {
        StatsCalculator.buildHourlyPoints(sessions, usage.hourlyScreenMinutes)
    }
    val trendPoints = remember(sessions, blockEvents, usage.screenMinutesByDay, effectiveRange) {
        val days = when (effectiveRange) {
            InsightsRange.TODAY, InsightsRange.WEEK -> 7
            InsightsRange.MONTH, InsightsRange.ALL -> 30
        }
        StatsCalculator.buildDailyTrend(sessions, blockEvents, usage.screenMinutesByDay, days)
    }
    val subjectBreakdown = remember(filteredSessions, subjects) {
        StatsCalculator.buildSubjectBreakdown(filteredSessions, subjects)
    }
    val heatmapDays = remember(sessions) {
        StatsCalculator.buildHeatmapDays(sessions, weeks = 12)
    }
    val milestones = remember(sessions, blockEvents, metrics.currentStreak, metrics.bestStreak) {
        StatsCalculator.buildMilestones(sessions, blockEvents, metrics.currentStreak, metrics.bestStreak)
    }
    val urgeBreakdown = remember(blockEvents) { StatsCalculator.buildUrgeBreakdown(blockEvents) }
    val peakHour = remember(blockEvents) { StatsCalculator.findPeakTemptationHour(blockEvents) }

    val screenDelta = when {
        !perms.usageStatsGranted -> "Enable Usage Access"
        usage.yesterdayScreenMinutes > 0 -> {
            val diff = ((usage.totalScreenMinutes - usage.yesterdayScreenMinutes) * 100) / usage.yesterdayScreenMinutes
            if (diff <= 0) "${diff}% vs yesterday" else "+${diff}% vs yesterday"
        }
        else -> "First tracked day"
    }

    var menuOpen by remember { mutableStateOf(false) }

    fun shareWeeklyWrap() {
        uiScope.launch {
            val ok = withContext(Dispatchers.IO) {
                val card = ShareCardGenerator.generateWeeklyWrapCard(
                    userName = settings.userName,
                    focusScore = metrics.focusScore,
                    weekFocusMinutes = metrics.weekFocusMinutes,
                    streakDays = metrics.currentStreak,
                    blocksSaved = blockEvents.count { it.timestampMillis >= TimeFormatters.startOfDaysAgoMillis(6) },
                    leagueName = metrics.leagueTier.label,
                    topSubject = subjectBreakdown.firstOrNull()?.name ?: "Deep Work",
                )
                QrCodeUtil.shareBitmapPng(context, card, "regain_weekly_wrap.png", "Share Weekly Focus Wrap")
            }
            if (!ok) vm.toast("Could not open share sheet.")
        }
    }

    fun exportCsv() {
        vm.exportCsvSessions { csv ->
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, "Regain Focus Sessions CSV")
                putExtra(Intent.EXTRA_TEXT, csv)
            }
            runCatching { context.startActivity(Intent.createChooser(send, "Export Focus CSV")) }
                .onFailure { vm.toast("No share app found.") }
        }
    }

    val longRange = effectiveRange == InsightsRange.MONTH || effectiveRange == InsightsRange.ALL

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") {
            ScreenHeader("Insights", "How your focus is going") {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share or export", tint = p.textSecondary)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Share weekly summary") }, onClick = { menuOpen = false; shareWeeklyWrap() })
                        DropdownMenuItem(text = { Text("Export sessions (CSV)") }, onClick = { menuOpen = false; exportCsv() })
                    }
                }
            }
        }

        if (settings.burnoutGuardEnabled && burnout.status != BurnoutStatus.HEALTHY) {
            item(key = "burnout") {
                val canApply = burnout.status == BurnoutStatus.LOWER_GOAL || burnout.status == BurnoutStatus.STRETCH_GOAL
                NoticeBar(
                    title = burnout.headline,
                    message = burnout.recommendation,
                    accent = p.secondary,
                    actionLabel = if (canApply) "Set ${burnout.suggestedGoalMinutes}m" else null,
                    onClick = if (canApply) ({ vm.applySuggestedGoal(burnout.suggestedGoalMinutes) }) else null,
                )
            }
        }

        item(key = "today") {
            val scoreColor = when {
                metrics.focusScore >= 75 -> p.primary
                metrics.focusScore >= 45 -> p.warning
                else -> p.danger
            }
            GlassCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Today", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                        Text(
                            when {
                                metrics.focusScore >= 80 -> "Excellent focus today."
                                metrics.focusScore >= 60 -> "Good momentum. Keep going."
                                metrics.focusScore >= 35 -> "Warming up. One more session helps."
                                else -> "Start a session to build your score."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.textMuted,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GoalProgressRing(
                            progress = metrics.focusScore / 100f,
                            size = 58.dp,
                            strokeWidth = 5.dp,
                            color = scoreColor,
                            centerText = "${metrics.focusScore}",
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("Score", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth()) {
                    Stat("Focused", TimeFormatters.formatDurationShort(metrics.todayFocusMinutes), "of ${TimeFormatters.formatDurationShort(settings.dailyFocusGoalMinutes)} goal", Modifier.weight(1f))
                    Stat("Screen time", TimeFormatters.formatDurationShort(usage.totalScreenMinutes), screenDelta, Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth()) {
                    Stat("Distractions blocked", "${metrics.todayBlocksCount}", "today", Modifier.weight(1f))
                    Stat("Times opened", "${usage.totalLaunches}", "apps launched today", Modifier.weight(1f))
                }
            }
        }

        item(key = "trend") {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (longRange) "Last 30 days" else "Last 7 days", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    if (longRange) ProBadge(unlocked = settings.isProUnlocked)
                }
                Spacer(Modifier.height(10.dp))
                RegainSegmentedControl(
                    options = InsightsRange.entries,
                    selected = effectiveRange,
                    labelOf = { it.label },
                    onSelect = { r ->
                        if (r.isPro && !vm.requirePro("${r.label} Analytics")) return@RegainSegmentedControl
                        range = r
                    },
                )
                Spacer(Modifier.height(14.dp))
                DailyTrendChart(points = trendPoints)
            }
        }

        item(key = "apps") {
            GlassCard {
                Text("Most used apps today", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Spacer(Modifier.height(10.dp))
                val topApps = apps.filter { it.todayUsageMinutes > 0 }.sortedByDescending { it.todayUsageMinutes }.take(4)
                if (topApps.isEmpty()) {
                    Text(
                        if (perms.usageStatsGranted) "Nothing to show yet." else "Allow usage access to see this.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textMuted,
                    )
                }
                val maxMin = (topApps.maxOfOrNull { it.todayUsageMinutes } ?: 1).coerceAtLeast(1)
                topApps.forEach { app ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIconBadge(app.appName, vm.getAppIcon(app.packageName), size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(app.appName, style = MaterialTheme.typography.bodyLarge, color = p.textPrimary)
                                Text(TimeFormatters.formatDurationShort(app.todayUsageMinutes), style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Meter((app.todayUsageMinutes.toFloat() / maxMin), p.warning)
                        }
                    }
                }
            }
        }

        item(key = "more") {
            GroupedSection(title = "More details") {
                ExpandableRow(Icons.Rounded.Schedule, "Time of day", "When you focus and use your phone") {
                    HourlyBarChart(points = hourlyPoints)
                }
                GroupDivider()
                ExpandableRow(
                    Icons.Rounded.DonutLarge,
                    "Subjects",
                    subjectBreakdown.firstOrNull()?.let { "Most time on ${it.name}" } ?: "No sessions in this range",
                ) {
                    SubjectDonutChart(items = subjectBreakdown)
                }
                GroupDivider()
                ExpandableRow(
                    Icons.Rounded.LocalFireDepartment,
                    "Streak calendar",
                    "${metrics.currentStreak} day streak · best ${metrics.bestStreak}",
                ) {
                    Text(
                        "${TimeFormatters.formatDurationShort(metrics.totalFocusMinutes)} focused in total · last 12 weeks",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textMuted,
                    )
                    Spacer(Modifier.height(10.dp))
                    StreakHeatmap(days = heatmapDays)
                }
                GroupDivider()
                ExpandableRow(Icons.Rounded.Park, "Focus World", "${world.stageName} · level ${world.stageLevel}") {
                    Text(world.encouragingMessage, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Text(world.floraEmojis.joinToString(" "), fontSize = 22.sp)
                    Spacer(Modifier.height(8.dp))
                    Meter(world.stageProgress, p.primary)
                    Spacer(Modifier.height(4.dp))
                    Text("${world.totalSeeds} seeds · ${world.treesGrown} trees · next stage at ${world.nextStageAtSeeds}", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
                if (urgeBreakdown.isNotEmpty()) {
                    GroupDivider()
                    ExpandableRow(
                        Icons.Rounded.Psychology,
                        "What pulls you in",
                        peakHour?.let { "Hardest around ${"%02d:00".format(it)}" } ?: "Why you reached for blocked apps",
                    ) {
                        urgeBreakdown.take(5).forEach { item ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(item.label, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary, modifier = Modifier.weight(1f))
                                Text("${(item.fraction * 100).toInt()}% (${item.count})", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                            }
                            Meter(item.fraction, if (item.label.contains("Boredom", true)) p.danger else p.secondary)
                        }
                    }
                }
                GroupDivider()
                ExpandableRow(
                    Icons.Rounded.EmojiEvents,
                    "Badges",
                    "${milestones.count { it.unlocked }} of ${milestones.size} earned",
                ) {
                    milestones.forEach { badge ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(badge.emoji, fontSize = 22.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(badge.title, style = MaterialTheme.typography.titleMedium, color = if (badge.unlocked) p.primary else p.textPrimary)
                                Text(badge.subtitle, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                                Spacer(Modifier.height(4.dp))
                                Meter(badge.current.toFloat() / badge.target.coerceAtLeast(1), if (badge.unlocked) p.primary else p.secondary)
                            }
                        }
                    }
                }
                GroupDivider()
                ExpandableRow(
                    Icons.Rounded.History,
                    "Session history",
                    if (filteredSessions.size == 1) "1 session in this range" else "${filteredSessions.size} sessions in this range",
                ) {
                    filteredSessions.take(20).forEach { s ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${s.subjectName}${if (s.tag.isNotBlank()) " · ${s.tag}" else ""}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = p.textPrimary,
                                )
                                Text(TimeFormatters.formatDateTime(s.startedAtMillis), style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                                if (s.note.isNotBlank()) {
                                    Text("“${s.note}”", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(TimeFormatters.formatDurationShort(s.durationSeconds / 60), style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                if (s.rating > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Star, null, tint = p.proGold, modifier = Modifier.size(12.dp))
                                        Text("${s.rating}", style = MaterialTheme.typography.labelSmall, color = p.proGold)
                                    }
                                }
                            }
                            IconButton(onClick = { vm.deleteSession(s) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete session", tint = p.textMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, note: String, modifier: Modifier = Modifier) {
    val p = RegainColors.palette
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
        Text(value, style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
        Text(note, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
    }
}

@Composable
private fun Meter(fraction: Float, color: Color) {
    val p = RegainColors.palette
    LinearProgressIndicator(
        progress = { fraction.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
        color = color,
        trackColor = p.surfaceBorder,
        drawStopIndicator = {},
        gapSize = 0.dp,
    )
}
