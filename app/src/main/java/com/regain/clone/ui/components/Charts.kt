package com.regain.clone.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.regain.clone.data.model.DailyTrendPoint
import com.regain.clone.data.model.HourlyUsagePoint
import com.regain.clone.data.model.SubjectBreakdownItem
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.util.TimeFormatters
import java.time.LocalDate

@Composable
fun GoalProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    strokeWidth: Dp = 5.dp,
    color: Color? = null,
    centerText: String = "",
) {
    val p = RegainColors.palette
    val ringColor = color ?: p.primary
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = strokeWidth.toPx()
            drawArc(
                color = p.surfaceBorder,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(this.size.width - stroke, this.size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = progress.coerceIn(0f, 1f) * 360f,
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(this.size.width - stroke, this.size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        if (centerText.isNotEmpty()) {
            Text(
                text = centerText,
                style = MaterialTheme.typography.labelMedium,
                color = p.textPrimary,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
fun HourlyBarChart(
    points: List<HourlyUsagePoint>,
    modifier: Modifier = Modifier,
) {
    val p = RegainColors.palette
    val maxVal = (points.maxOfOrNull { maxOf(it.screenMinutes, it.focusMinutes) } ?: 30).coerceAtLeast(10)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp),
        ) {
            val count = points.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.36f).coerceAtLeast(2f)

            points.forEachIndexed { idx, pt ->
                val baseX = idx * slotW
                val screenH = (pt.screenMinutes.toFloat() / maxVal) * size.height * 0.9f
                val focusH = (pt.focusMinutes.toFloat() / maxVal) * size.height * 0.9f

                if (screenH > 1f) {
                    drawRoundRect(
                        color = p.warning.copy(alpha = 0.7f),
                        topLeft = Offset(baseX + slotW * 0.1f, size.height - screenH),
                        size = Size(barW, screenH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                }
                if (focusH > 1f) {
                    drawRoundRect(
                        color = p.primary,
                        topLeft = Offset(baseX + slotW * 0.5f, size.height - focusH),
                        size = Size(barW, focusH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("0h", "6h", "12h", "18h", "23h").forEach { lbl ->
                Text(lbl, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendDot("Focus", p.primary)
            LegendDot("Screen time", p.warning.copy(alpha = 0.8f))
        }
    }
}

@Composable
fun DailyTrendChart(
    points: List<DailyTrendPoint>,
    modifier: Modifier = Modifier,
) {
    val p = RegainColors.palette
    val maxVal = (points.maxOfOrNull { maxOf(it.screenMinutes, it.focusMinutes) } ?: 60).coerceAtLeast(30)
    val showAllLabels = points.size <= 7

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            val count = points.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.32f).coerceAtLeast(3f)

            points.forEachIndexed { idx, pt ->
                val x = idx * slotW
                val screenH = (pt.screenMinutes.toFloat() / maxVal) * size.height * 0.9f
                val focusH = (pt.focusMinutes.toFloat() / maxVal) * size.height * 0.9f

                // subtle guide track
                drawRoundRect(
                    color = p.surfaceBorder.copy(alpha = 0.35f),
                    topLeft = Offset(x + slotW * 0.14f, 0f),
                    size = Size(slotW * 0.72f, size.height),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                if (screenH > 1f) {
                    drawRoundRect(
                        color = p.warning.copy(alpha = 0.78f),
                        topLeft = Offset(x + slotW * 0.14f, size.height - screenH),
                        size = Size(barW, screenH),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                }
                if (focusH > 1f) {
                    drawRoundRect(
                        color = p.primary,
                        topLeft = Offset(x + slotW * 0.52f, size.height - focusH),
                        size = Size(barW, focusH),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            points.forEachIndexed { idx, pt ->
                if (showAllLabels || idx == 0 || idx == points.size / 2 || idx == points.lastIndex || idx % 5 == 0) {
                    Text(pt.label, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
            }
        }
    }
}

@Composable
fun SubjectDonutChart(
    items: List<SubjectBreakdownItem>,
    modifier: Modifier = Modifier,
) {
    val p = RegainColors.palette
    val totalMin = items.sumOf { it.minutes }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val stroke = 16.dp.toPx()
                if (items.isEmpty()) {
                    drawArc(
                        color = p.surfaceBorder,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(stroke),
                    )
                } else {
                    var start = -90f
                    val rawTotal = items.sumOf { (it.percentage * 360f).toDouble() }.toFloat().coerceAtLeast(1f)
                    items.forEach { item ->
                        val sweep = ((item.percentage * 360f) / rawTotal) * 360f
                        drawArc(
                            color = Color(item.colorHex),
                            startAngle = start,
                            sweepAngle = (sweep - 1.5f).coerceAtLeast(0.8f),
                            useCenter = false,
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(stroke, cap = StrokeCap.Butt),
                        )
                        start += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    TimeFormatters.formatDurationShort(totalMin),
                    style = MaterialTheme.typography.titleMedium,
                    color = p.textPrimary,
                    fontWeight = FontWeight.Medium,
                )
                Text("Total", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (items.isEmpty()) {
                Text("Start a focus session to see subject breakdown.", style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
            } else {
                items.take(6).forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(item.colorHex)),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.textPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        Text(
                            "${TimeFormatters.formatDurationShort(item.minutes)} · ${(item.percentage * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.textMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StreakHeatmap(
    days: List<Pair<LocalDate, Int>>,
    modifier: Modifier = Modifier,
) {
    val p = RegainColors.palette
    val columns = days.chunked(7)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            columns.forEach { week ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    week.forEach { (_, mins) ->
                        val cellColor = when {
                            mins <= 0 -> p.surfaceBorder.copy(alpha = 0.45f)
                            mins < 25 -> p.primary.copy(alpha = 0.30f)
                            mins < 60 -> p.primary.copy(alpha = 0.55f)
                            mins < 120 -> p.primary.copy(alpha = 0.80f)
                            else -> p.primary
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(13.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(cellColor),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Less ", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            listOf(0.25f, 0.45f, 0.72f, 1f).forEach { alpha ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .size(10.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(p.primary.copy(alpha = alpha)),
                )
            }
            Text(" More", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    val p = RegainColors.palette
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
    }
}
