package com.regain.clone.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The dock's own icon set: drawn on a 24-unit grid with one stroke weight and rounded ends. */
internal enum class NavGlyph { FOCUS, BLOCKS, INSIGHTS, ROOMS, OWL }

/**
 * [ink] draws the lines, [wash] tints the body behind them and [cut] is whatever lies underneath,
 * for shapes that overlap. [play] runs from 0 to 1 once when the tab is chosen: the hand sweeps,
 * the tick is drawn, the bars grow, the friends step in and the owl blinks. At 0 and 1 every icon
 * is at rest.
 */
internal fun DrawScope.navGlyph(
    glyph: NavGlyph,
    topLeft: Offset,
    side: Float,
    ink: Color,
    wash: Color,
    cut: Color,
    play: Float,
) {
    val t = play.coerceIn(0f, 1f)
    val moving = if (t <= 0f) 1f else t
    translate(topLeft.x, topLeft.y) {
        scale(side / 24f, pivot = Offset.Zero) {
            val line = Stroke(width = 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (glyph) {
                NavGlyph.FOCUS -> focus(ink, wash, line, moving)
                NavGlyph.BLOCKS -> shield(ink, wash, line, moving)
                NavGlyph.INSIGHTS -> bars(ink, wash, line, moving)
                NavGlyph.ROOMS -> friends(ink, wash, cut, line, moving)
                NavGlyph.OWL -> owl(ink, wash, line, moving)
            }
        }
    }
}

/** A stopwatch whose hand goes once round. */
private fun DrawScope.focus(ink: Color, wash: Color, line: Stroke, t: Float) {
    val centre = Offset(12f, 13.4f)
    drawCircle(wash, radius = 8.4f, center = centre)
    drawCircle(ink, radius = 8.4f, center = centre, style = line)
    drawLine(ink, Offset(10f, 2.2f), Offset(14f, 2.2f), line.width, StrokeCap.Round)
    drawLine(ink, Offset(12f, 2.4f), Offset(12f, 4.8f), line.width, StrokeCap.Round)
    drawLine(ink, Offset(18.4f, 6f), Offset(19.8f, 4.8f), line.width, StrokeCap.Round)
    val angle = (-50f + 360f * t) * PI.toFloat() / 180f
    drawLine(ink, centre, Offset(centre.x + 4.8f * cos(angle), centre.y + 4.8f * sin(angle)), line.width, StrokeCap.Round)
    drawCircle(ink, radius = 1.5f, center = centre)
}

/** A shield whose tick is written in. */
private fun DrawScope.shield(ink: Color, wash: Color, line: Stroke, t: Float) {
    val body = Path().apply {
        moveTo(12f, 2.4f)
        cubicTo(14.6f, 4.3f, 17.4f, 5.1f, 20.2f, 5.3f)
        lineTo(20.2f, 11.4f)
        cubicTo(20.2f, 16.6f, 16.8f, 20.1f, 12f, 21.8f)
        cubicTo(7.2f, 20.1f, 3.8f, 16.6f, 3.8f, 11.4f)
        lineTo(3.8f, 5.3f)
        cubicTo(6.6f, 5.1f, 9.4f, 4.3f, 12f, 2.4f)
        close()
    }
    drawPath(body, wash)
    drawPath(body, ink, style = line)
    val tick = Path().apply {
        moveTo(8.3f, 11.9f)
        lineTo(11f, 14.6f)
        lineTo(15.9f, 9.4f)
    }
    val measure = PathMeasure().apply { setPath(tick, false) }
    val written = Path()
    measure.getSegment(0f, measure.length * t, written, true)
    drawPath(written, ink, style = line)
}

/** Three columns that rise one after another. */
private fun DrawScope.bars(ink: Color, wash: Color, line: Stroke, t: Float) {
    val heights = floatArrayOf(7f, 11.5f, 15.5f)
    for (i in 0..2) {
        val grown = ((t - i * 0.18f) / 0.64f).coerceIn(0f, 1f)
        val height = 3f + (heights[i] - 3f) * grown
        val left = 3f + i * 6.8f
        val corner = CornerRadius(2.2f, 2.2f)
        drawRoundRect(wash, Offset(left, 21f - height), Size(4.4f, height), corner)
        drawRoundRect(ink, Offset(left, 21f - height), Size(4.4f, height), corner, style = line)
    }
}

/** Three people; the two behind step out from the one in front. */
private fun DrawScope.friends(ink: Color, wash: Color, cut: Color, line: Stroke, t: Float) {
    val out = 4f + 3.4f * t
    for (direction in floatArrayOf(-1f, 1f)) {
        val x = 12f + direction * out
        drawCircle(ink, radius = 2.5f, center = Offset(x, 8.6f), style = line)
        drawArc(
            ink, 180f, 180f, false,
            topLeft = Offset(x - 3.8f, 14.2f), size = Size(7.6f, 8f), style = line,
        )
    }
    // the one in front hides what passes behind it
    drawCircle(cut, radius = 4.6f, center = Offset(12f, 7.8f))
    drawCircle(wash, radius = 3.4f, center = Offset(12f, 7.8f))
    drawCircle(ink, radius = 3.4f, center = Offset(12f, 7.8f), style = line)
    val shoulders = Path().apply {
        moveTo(6.2f, 20.4f)
        cubicTo(6.2f, 16.3f, 8.8f, 14.1f, 12f, 14.1f)
        cubicTo(15.2f, 14.1f, 17.8f, 16.3f, 17.8f, 20.4f)
    }
    drawPath(shoulders, cut, style = Stroke(width = 4.6f, cap = StrokeCap.Round))
    drawPath(shoulders, wash)
    drawPath(shoulders, ink, style = line)
}

/** The app's owl, which blinks. */
private fun DrawScope.owl(ink: Color, wash: Color, line: Stroke, t: Float) {
    val head = Path().apply {
        moveTo(4.2f, 2.8f)
        lineTo(8.8f, 6.1f)
        cubicTo(10.8f, 5.3f, 13.2f, 5.3f, 15.2f, 6.1f)
        lineTo(19.8f, 2.8f)
        lineTo(20.2f, 10f)
        cubicTo(21f, 16.8f, 17.2f, 21.2f, 12f, 21.2f)
        cubicTo(6.8f, 21.2f, 3f, 16.8f, 3.8f, 10f)
        close()
    }
    drawPath(head, wash)
    drawPath(head, ink, style = line)
    // one quick blink two thirds of the way through
    val open = (abs(t - 0.66f) / 0.14f).coerceIn(0.12f, 1f)
    for (x in floatArrayOf(8.6f, 15.4f)) {
        drawOval(ink, Offset(x - 1.9f, 11.6f - 1.9f * open), Size(3.8f, 3.8f * open))
    }
    val beak = Path().apply {
        moveTo(10.4f, 14.9f)
        lineTo(13.6f, 14.9f)
        lineTo(12f, 17.4f)
        close()
    }
    drawPath(beak, ink)
}
