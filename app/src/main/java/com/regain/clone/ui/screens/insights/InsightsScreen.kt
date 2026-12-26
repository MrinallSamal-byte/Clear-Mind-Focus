package com.regain.clone.ui.screens.insights

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.regain.clone.ui.components.SectionHeader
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 100.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + Export CSV
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Insights", style = MaterialTheme.typography.headlineLarge, color = p.textPrimary)
                    Text("Screen time, focus trends & milestones", style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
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
                    }) {
                        Icon(Icons.Rounded.Share, null, tint = p.secondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Wrap", color = p.secondary, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = {
                        vm.exportCsvSessions { csv ->
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "Regain Focus Sessions CSV")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            runCatching { context.startActivity(Intent.createChooser(send, "Export Focus CSV")) }
                                .onFailure { vm.toast("No share app found.") }
                        }
                    }) {
                        Icon(Icons.Rounded.Download, null, tint = p.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV", color = p.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Animated Range Segmented Control
        item {
            RegainSegmentedControl(
                options = InsightsRange.entries,
                selected = effectiveRange,
                labelOf = { it.label },
                onSelect = { r ->
                    if (r.isPro && !vm.requirePro("${r.label} Analytics")) return@RegainSegmentedControl
                    range = r
                },
            )
        }

        // Opal-style Daily Focus Score Hero Card
        item {
            val scoreColor = when {
                metrics.focusScore >= 75 -> p.primary
                metrics.focusScore >= 45 -> p.warning
                else -> p.danger
            }
            GlassCard(borderColor = scoreColor.copy(alpha = 0.55f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Daily Focus Score", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                        Text(
                            when {
                                metrics.focusScore >= 80 -> "Elite deep-work flow today!"
                                metrics.focusScore >= 60 -> "Solid momentum — keep guarding attention."
                                metrics.focusScore >= 35 -> "Warming up — knock out one focused block."
                                else -> "Fresh slate — start a 25m Pomodoro."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.textSecondary,
                        )
                    }
                    com.regain.clone.ui.components.GoalProgressRing(
                        progress = metrics.focusScore / 100f,
                        size = 64.dp,
                        strokeWidth = 7.dp,
                        color = scoreColor,
                        centerText = "${metrics.focusScore}",
                    )
                }
            }
        }

        // 2x2 KPI Summary
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Focus Today", TimeFormatters.formatDurationShort(metrics.todayFocusMinutes), "Goal ${TimeFormatters.formatDurationShort(settings.dailyFocusGoalMinutes)}", p.primary, Modifier.weight(1f))
                KpiCard("Screen Time", TimeFormatters.formatDurationShort(usage.totalScreenMinutes), screenDelta, p.warning, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Blocks Saved", "${metrics.todayBlocksCount}", "${metrics.todayReelsBlocked} Reels/Shorts", p.secondary, Modifier.weight(1f))
                KpiCard("Phone Pickups", "${usage.totalLaunches}", "Best streak ${metrics.bestStreak}d", p.proGold, Modifier.weight(1f))
            }
        }

        // Trend Chart
        item {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (effectiveRange == InsightsRange.MONTH || effectiveRange == InsightsRange.ALL) "30-Day Trend" else "7-Day Focus vs Screen", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    if (effectiveRange == InsightsRange.MONTH || effectiveRange == InsightsRange.ALL) ProBadge(unlocked = settings.isProUnlocked)
                }
                Spacer(Modifier.height(12.dp))
                DailyTrendChart(points = trendPoints)
            }
        }

        // Hourly Distribution
        item {
            GlassCard {
                Text("Today's Hourly Rhythm", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Spacer(Modifier.height(12.dp))
                HourlyBarChart(points = hourlyPoints)
            }
        }

        // Subject Donut Breakdown
        item {
            GlassCard {
                Text("Subject Breakdown", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Spacer(Modifier.height(12.dp))
                SubjectDonutChart(items = subjectBreakdown)
            }
        }

        // Focus World Companion Sanctuary Card
        item {
            GlassCard(borderColor = p.primary.copy(alpha = 0.45f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Focus World · ${world.stageName}", style = MaterialTheme.typography.titleMedium, color = p.primary, fontWeight = FontWeight.Bold)
                        Text(world.encouragingMessage, style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                    }
                    Text("Lv ${world.stageLevel}", style = MaterialTheme.typography.titleLarge, color = p.primary, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Text(world.floraEmojis.joinToString(" "), fontSize = 22.sp)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { world.stageProgress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                    color = p.primary,
                    trackColor = p.surfaceBorder,
                )
                Spacer(Modifier.height(4.dp))
                Text("${world.totalSeeds} seeds · ${world.treesGrown} trees standing · Next stage at ${world.nextStageAtSeeds}", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            }
        }

        // Urge & Trigger Analytics Card
        if (urgeBreakdown.isNotEmpty()) {
            item {
                GlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Urge & Trigger Analytics", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        if (peakHour != null) {
                            Text("Peak: ${"%02d:00".format(peakHour)}", style = MaterialTheme.typography.labelMedium, color = p.warning, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    urgeBreakdown.take(5).forEach { item ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(item.label, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary, modifier = Modifier.weight(1f))
                            Text("${(item.fraction * 100).toInt()}% (${item.count})", style = MaterialTheme.typography.labelMedium, color = p.primary)
                        }
                        LinearProgressIndicator(
                            progress = { item.fraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                            color = if (item.label.contains("Boredom", true)) p.danger else p.secondary,
                            trackColor = p.surfaceBorder,
                        )
                    }
                }
            }
        }

        // Burnout Guard & Adaptive Goal Card
        item {
            GlassCard(borderColor = if (burnout.status == BurnoutStatus.HEALTHY) p.surfaceBorder else p.secondary.copy(alpha = 0.6f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Burnout Guard · ${burnout.headline}", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text(burnout.recommendation, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    }
                    if (burnout.status == BurnoutStatus.LOWER_GOAL || burnout.status == BurnoutStatus.STRETCH_GOAL) {
                        TextButton(onClick = { vm.applySuggestedGoal(burnout.suggestedGoalMinutes) }) {
                            Text("Set ${burnout.suggestedGoalMinutes}m", color = p.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 12-Week Streak Heatmap
        item {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Focus Heatmap (12 Weeks)", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text("${TimeFormatters.formatDurationShort(metrics.totalFocusMinutes)} total lifetime focus", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    }
                    Text("🔥 ${metrics.currentStreak}d", style = MaterialTheme.typography.titleLarge, color = p.primary, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                StreakHeatmap(days = heatmapDays)
            }
        }

        // Top App Usage
        item {
            GlassCard {
                Text("Most Used Apps Today", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Spacer(Modifier.height(10.dp))
                val topApps = apps.filter { it.todayUsageMinutes > 0 }.ifEmpty { apps.take(5) }.take(6)
                val maxMin = (topApps.maxOfOrNull { it.todayUsageMinutes } ?: 1).coerceAtLeast(1)
                topApps.forEach { app ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIconBadge(app.appName, vm.getAppIcon(app.packageName), size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(app.appName, style = MaterialTheme.typography.bodyLarge, color = p.textPrimary)
                                Text(TimeFormatters.formatDurationShort(app.todayUsageMinutes), style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { (app.todayUsageMinutes.toFloat() / maxMin).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                                color = p.warning,
                                trackColor = p.surfaceBorder,
                            )
                        }
                    }
                }
            }
        }

        // Milestones & Badges (15m to 1000h)
        item {
            SectionHeader(
                title = "Milestones (${milestones.count { it.unlocked }}/${milestones.size})",
                subtitle = "Climb from First Spark to 1000-Hour Regain Legend",
            )
        }
        items(milestones.chunked(2)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { badge ->
                    GlassCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = 12.dp,
                        borderColor = if (badge.unlocked) p.primary.copy(alpha = 0.65f) else p.surfaceBorder,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(badge.emoji, fontSize = 24.sp)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(badge.title, style = MaterialTheme.typography.titleMedium, color = if (badge.unlocked) p.primary else p.textPrimary)
                                Text(badge.subtitle, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (badge.current.toFloat() / badge.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                            color = if (badge.unlocked) p.primary else p.secondary,
                            trackColor = p.surfaceBorder,
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // Session History Log
        item {
            SectionHeader(title = "Recent Focus Sessions", subtitle = "${filteredSessions.size} sessions in selected range")
        }
        items(filteredSessions.take(20), key = { it.id }) { s ->
            GlassCard(contentPadding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${s.subjectName}${if (s.tag.isNotBlank()) " · ${s.tag}" else ""}",
                            style = MaterialTheme.typography.titleMedium,
                            color = p.textPrimary,
                        )
                        Text(
                            "${TimeFormatters.formatDateTime(s.startedAtMillis)} · ${s.mode} · ${s.protectionMode}",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.textMuted,
                        )
                        if (s.note.isNotBlank()) {
                            Text("“${s.note}”", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            TimeFormatters.formatDurationShort(s.durationSeconds / 60),
                            style = MaterialTheme.typography.titleMedium,
                            color = p.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        if (s.rating > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Star, null, tint = p.proGold, modifier = Modifier.size(12.dp))
                                Text("${s.rating}", style = MaterialTheme.typography.labelSmall, color = p.proGold)
                            }
                        }
                    }
                    IconButton(onClick = { vm.deleteSession(s) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Delete, null, tint = p.textMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, subtitle: String, accent: Color, modifier: Modifier = Modifier) {
    val p = RegainColors.palette
    GlassCard(modifier = modifier, contentPadding = 14.dp) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.headlineMedium, color = accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = p.textSecondary, textAlign = TextAlign.Start)
    }
}
