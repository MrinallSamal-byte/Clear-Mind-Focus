package com.regain.clone.ui.screens.onboarding

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/** What the head is doing: damage and healing play out through the scene's reveal. */
internal enum class HeadState { HEALTHY, DAMAGING, DAMAGED, HEALING }

/** The point the camera moves in on. */
internal const val BRAIN_X = 0.47f
internal const val BRAIN_Y = 0.36f

private const val PI_F = PI.toFloat()

/** A line through points, stored flat because building the head measures distances millions of times. */
internal class Curve(points: List<Pair<Float, Float>>) {
    val x = FloatArray(points.size) { points[it].first }
    val y = FloatArray(points.size) { points[it].second }

    fun distance(px: Float, py: Float): Float {
        var best = Float.MAX_VALUE
        for (i in 0 until x.size - 1) {
            val vx = x[i + 1] - x[i]
            val vy = y[i + 1] - y[i]
            val wx = px - x[i]
            val wy = py - y[i]
            val length = vx * vx + vy * vy
            val t = if (length == 0f) 0f else ((wx * vx + wy * vy) / length).coerceIn(0f, 1f)
            val dx = wx - vx * t
            val dy = wy - vy * t
            best = minOf(best, dx * dx + dy * dy)
        }
        return sqrt(best)
    }

    fun contains(px: Float, py: Float): Boolean {
        var hit = false
        var j = x.lastIndex
        for (i in x.indices) {
            if ((y[i] > py) != (y[j] > py) && px < (x[j] - x[i]) * (py - y[i]) / (y[j] - y[i]) + x[i]) hit = !hit
            j = i
        }
        return hit
    }

    /** Emits points every [gap] along the line, with the share of the whole length covered so far. */
    fun walk(gap: Float, emit: (Float, Float, Float) -> Unit) {
        var total = 0f
        for (i in 0 until x.size - 1) total += hypot(x[i + 1] - x[i], y[i + 1] - y[i])
        var carry = 0f
        var done = 0f
        for (i in 0 until x.size - 1) {
            val length = hypot(x[i + 1] - x[i], y[i + 1] - y[i])
            var d = carry
            while (d < length) {
                emit(x[i] + (x[i + 1] - x[i]) * d / length, y[i] + (y[i + 1] - y[i]) * d / length, (done + d) / total)
                d += gap
            }
            carry = d - length
            done += length
        }
    }
}

/** Catmull-Rom through a few anchors, so they make a flowing line. */
internal fun smooth(vararg points: Pair<Float, Float>, steps: Int = 6, closed: Boolean = false): Curve {
    val n = points.size
    fun at(i: Int) = if (closed) points[(i + n) % n] else points[i.coerceIn(0, n - 1)]
    val out = ArrayList<Pair<Float, Float>>(n * steps + 1)
    for (i in 0 until if (closed) n else n - 1) {
        val (ax, ay) = at(i - 1)
        val (bx, by) = at(i)
        val (cx, cy) = at(i + 1)
        val (dx, dy) = at(i + 2)
        for (s in 0 until steps) {
            val t = s / steps.toFloat()
            fun spline(a: Float, b: Float, c: Float, d: Float) = 0.5f * (
                2f * b + (c - a) * t + (2f * a - 5f * b + 4f * c - d) * t * t + (3f * b - a - 3f * c + d) * t * t * t
                )
            out.add(spline(ax, bx, cx, dx) to spline(ay, by, cy, dy))
        }
    }
    out.add(if (closed) out.first() else points.last())
    return Curve(out)
}

private val profile = smooth(
    0.44f to 0.050f, 0.56f to 0.062f, 0.67f to 0.112f, 0.745f to 0.200f, 0.777f to 0.300f, 0.778f to 0.372f,
    0.768f to 0.425f, 0.783f to 0.468f, 0.822f to 0.528f, 0.846f to 0.566f, 0.838f to 0.586f, 0.795f to 0.598f,
    0.791f to 0.618f, 0.812f to 0.640f, 0.806f to 0.656f, 0.788f to 0.666f, 0.806f to 0.682f, 0.802f to 0.702f,
    0.778f to 0.718f, 0.774f to 0.742f, 0.782f to 0.776f, 0.758f to 0.812f, 0.708f to 0.824f, 0.648f to 0.818f,
    0.606f to 0.838f, 0.590f to 0.884f, 0.596f to 0.945f, 0.622f to 1.000f, 0.275f to 1.000f, 0.297f to 0.930f,
    0.303f to 0.860f, 0.288f to 0.785f, 0.246f to 0.708f, 0.196f to 0.622f, 0.160f to 0.520f, 0.146f to 0.405f,
    0.164f to 0.292f, 0.215f to 0.185f, 0.305f to 0.095f,
    steps = 5,
    closed = true,
)

/** Side view of the cerebrum facing right, with the temporal lobe tucked under its front. */
private val cortex = smooth(
    0.205f to 0.350f, 0.206f to 0.262f, 0.252f to 0.178f, 0.335f to 0.120f, 0.440f to 0.094f, 0.548f to 0.102f,
    0.642f to 0.146f, 0.706f to 0.222f, 0.728f to 0.308f, 0.708f to 0.372f, 0.652f to 0.402f, 0.598f to 0.406f,
    0.596f to 0.436f, 0.566f to 0.472f, 0.502f to 0.492f, 0.424f to 0.486f, 0.350f to 0.462f, 0.276f to 0.446f,
    0.226f to 0.410f,
    steps = 6,
    closed = true,
)

/** The deep grooves every brain has: the fold above the temporal lobe, the central groove, and one behind. */
private val grooves = listOf(
    smooth(0.625f to 0.412f, 0.548f to 0.392f, 0.468f to 0.362f, 0.392f to 0.324f, 0.350f to 0.286f),
    smooth(0.462f to 0.088f, 0.452f to 0.142f, 0.478f to 0.198f, 0.462f to 0.254f, 0.492f to 0.312f, 0.500f to 0.350f),
    smooth(0.288f to 0.142f, 0.306f to 0.196f, 0.286f to 0.238f),
)

/** Where the damage starts before creeping outwards. */
private val wounds = arrayOf(floatArrayOf(0.330f, 0.215f, 0.120f), floatArrayOf(0.605f, 0.225f, 0.125f), floatArrayOf(0.440f, 0.420f, 0.095f), floatArrayOf(0.262f, 0.375f, 0.070f))

private const val DAMAGE_STEPS = 130
private const val CRACK_STEPS = 70

/** Highest reveal value used by [headShape], and the point in it where the brain cracks. */
internal const val HEAD_REVEAL = DAMAGE_STEPS + CRACK_STEPS
internal const val HEAD_CRACKS = DAMAGE_STEPS

/**
 * The height of the brain's surface. Noise is repeatedly passed through a filter that favours one
 * spacing, which settles into the winding ridges and grooves of a real cortex; the deep grooves
 * are held down throughout so the folds arrange themselves around them.
 */
private class Folds {
    private val left = 0.185f
    private val top = 0.075f
    private val step = 0.0046f
    private val w = 124
    private val h = 94
    private val height: FloatArray

    init {
        val random = Random(12)
        val size = w * h
        val inside = BooleanArray(size)
        val held = BooleanArray(size)
        for (j in 0 until h) for (i in 0 until w) {
            val x = left + i * step
            val y = top + j * step
            inside[j * w + i] = cortex.contains(x, y)
            held[j * w + i] = !inside[j * w + i] || grooves.any { it.distance(x, y) < 0.0052f }
        }
        var field = FloatArray(size) { if (held[it]) -1f else random.nextFloat() * 2f - 1f }
        val near = kernel(1.75f)
        val far = kernel(3.0f)
        repeat(18) {
            val a = blur(field, near)
            val b = blur(field, far)
            field = FloatArray(size) { k -> if (held[k]) -1f else tanh(7f * (a[k] - b[k]) + 0.10f) }
        }
        height = blur(field, kernel(0.95f))
    }

    private fun kernel(sigma: Float): FloatArray {
        val reach = (sigma * 2.6f).toInt() + 1
        val k = FloatArray(reach * 2 + 1) { exp(-(it - reach) * (it - reach) / (2f * sigma * sigma)) }
        val sum = k.sum()
        return FloatArray(k.size) { k[it] / sum }
    }

    private fun blur(from: FloatArray, k: FloatArray): FloatArray {
        val reach = k.size / 2
        val across = FloatArray(from.size)
        val out = FloatArray(from.size)
        for (j in 0 until h) for (i in 0 until w) {
            var sum = 0f
            for (n in k.indices) sum += k[n] * from[j * w + (i + n - reach).coerceIn(0, w - 1)]
            across[j * w + i] = sum
        }
        for (j in 0 until h) for (i in 0 until w) {
            var sum = 0f
            for (n in k.indices) sum += k[n] * across[(j + n - reach).coerceIn(0, h - 1) * w + i]
            out[j * w + i] = sum
        }
        return out
    }

    /** -1 in the bottom of a groove, up to 1 on the crest of a fold. */
    fun at(x: Float, y: Float): Float {
        val gx = ((x - left) / step).coerceIn(0f, w - 1.001f)
        val gy = ((y - top) / step).coerceIn(0f, h - 1.001f)
        val i = gx.toInt()
        val j = gy.toInt()
        val u = gx - i
        val v = gy - j
        fun row(r: Int) = height[r * w + i] * (1f - u) + height[r * w + i + 1] * u
        return row(j) * (1f - v) + row(j + 1) * v
    }

    fun slopeX(x: Float, y: Float) = (at(x + step, y) - at(x - step, y)) / 2f
    fun slopeY(x: Float, y: Float) = (at(x, y + step) - at(x, y - step)) / 2f
}

/** Everything about the head that does not change with its state, worked out once off the main thread. */
private class Anatomy {
    private val folds = Folds()
    private val random = Random(4)

    val skin = ArrayList<Dot>()

    /** Brain dots; [Dot.order] holds the step at which damage reaches them, or -1. */
    val brain = ArrayList<Dot>()
    val cracks = ArrayList<Dot>()
    val nerves = ArrayList<Nerve>()

    init {
        drawSkin()
        brain.addAll(tissue(0.0083f))
        drawCracks()
        traceNerves()
    }

    /** How far the surface bulges towards the viewer. */
    private fun depth(x: Float, y: Float): Float {
        val u = (x - 0.465f) / 0.29f
        val v = (y - 0.30f) / 0.23f
        return 0.15f * sqrt((1f - u * u - v * v).coerceAtLeast(0f))
    }

    private fun drawSkin() {
        profile.walk(0.0056f) { x, y, along ->
            val neck = ((1.0f - y) / 0.16f).coerceIn(0f, 1f)
            // light falls on the face; the back of the head is dimmer
            val light = 0.62f + 0.38f * ((x - 0.2f) / 0.5f).coerceIn(0f, 1f)
            if (y < 0.985f) {
                skin.add(Dot(x, y, shade = light * neck, size = 0.95f, move = Move.FLOW, phase = along * 2f, swing = 0.9f))
            }
        }
        // rows of dots following the profile inwards, so the head reads as rounded rather than flat
        val offsets = floatArrayOf(0.013f, 0.029f, 0.049f, 0.074f, 0.105f)
        offsets.forEachIndexed { row, inset ->
            val n = profile.x.size
            val shifted = ArrayList<Pair<Float, Float>>()
            for (i in 0 until n) {
                val before = (i + n - 2) % (n - 1)
                val after = (i + 1) % (n - 1)
                val tx = profile.x[after] - profile.x[before]
                val ty = profile.y[after] - profile.y[before]
                val length = hypot(tx, ty).coerceAtLeast(1e-5f)
                shifted.add(profile.x[i] - ty / length * inset to profile.y[i] + tx / length * inset)
            }
            Curve(shifted).walk(0.0088f + row * 0.0014f) { x, y, _ ->
                val clear = profile.contains(x, y) && profile.distance(x, y) > inset * 0.93f
                if (clear && y < 0.975f && cortexGap(x, y) > 0.016f && !nearStem(x, y)) {
                    val neck = ((1.0f - y) / 0.22f).coerceIn(0f, 1f)
                    val light = 0.55f + 0.45f * ((x - 0.25f) / 0.45f).coerceIn(0f, 1f)
                    skin.add(Dot(x, y, shade = (0.60f - row * 0.095f) * neck * light, size = 0.62f, z = sqrt(inset) * 0.32f))
                }
            }
        }
        // the closed eye, and the edge of the jaw
        smooth(0.708f to 0.478f, 0.724f to 0.490f, 0.744f to 0.490f, 0.760f to 0.476f).walk(0.0056f) { x, y, _ ->
            skin.add(Dot(x, y, shade = 0.85f, size = 0.8f, z = 0.04f))
        }
        smooth(0.700f to 0.448f, 0.728f to 0.436f, 0.756f to 0.442f).walk(0.0062f) { x, y, _ ->
            skin.add(Dot(x, y, shade = 0.5f, size = 0.7f, z = 0.04f))
        }
        smooth(0.500f to 0.640f, 0.520f to 0.715f, 0.572f to 0.772f, 0.640f to 0.800f).walk(0.0085f) { x, y, along ->
            skin.add(Dot(x, y, shade = 0.42f * (0.5f + along * 0.5f), size = 0.65f, z = 0.09f))
        }
        // loose dots in between
        var placed = 0
        while (placed < 430) {
            val x = 0.15f + random.nextFloat() * 0.70f
            val y = 0.06f + random.nextFloat() * 0.92f
            if (!profile.contains(x, y) || cortexGap(x, y) < 0.018f || nearStem(x, y)) continue
            val neck = ((1.0f - y) / 0.25f).coerceIn(0f, 1f)
            skin.add(
                Dot(
                    x, y, shade = (0.16f + 0.22f * random.nextFloat()) * neck, size = 0.55f, z = 0.10f * random.nextFloat(),
                    move = Move.TWINKLE, phase = random.nextFloat(), swing = 0.6f,
                ),
            )
            placed++
        }
    }

    private fun cortexGap(x: Float, y: Float) = if (cortex.contains(x, y)) 0f else cortex.distance(x, y)

    private fun nearStem(x: Float, y: Float) =
        (x in 0.22f..0.43f && y in 0.42f..0.575f && cerebellum(x, y) < 1.25f) || (y in 0.46f..0.98f && abs(x - stemX(y)) < 0.036f)

    /** Below 1 inside the cerebellum. */
    private fun cerebellum(x: Float, y: Float) = hypot((x - 0.318f) / 0.092f, (y - 0.505f) / 0.056f)

    private fun stemX(y: Float) = 0.428f + 0.030f * ((y - 0.50f) / 0.2f).coerceIn(0f, 1f) - 0.006f * ((y - 0.70f) / 0.2f).coerceIn(0f, 1f)

    private fun damageAt(x: Float, y: Float): Int {
        var best = 9f
        for ((wx, wy, reach) in wounds.map { Triple(it[0], it[1], it[2]) }) best = minOf(best, hypot(x - wx, y - wy) / reach)
        // it eats along the folds, so the front is ragged
        best += 0.16f * folds.at(x, y) + (random.nextFloat() - 0.5f) * 0.10f
        return if (best < 1f) (best.coerceAtLeast(0f) * DAMAGE_STEPS).toInt() else -1
    }

    /** The brain itself, with one dot about every [gap]. */
    fun tissue(gap: Float): List<Dot> = buildList {
        fun add(x: Float, y: Float, light: Float, size: Float, z: Float) {
            val hurt = damageAt(x, y)
            // the middle of a wound burns out; its rim keeps glowing
            val left = if (hurt < 0) light else light * (0.30f + 0.70f * (hurt / DAMAGE_STEPS.toFloat()).pow(1.3f))
            val drips = hurt > 25 && random.nextFloat() < 0.075f
            add(
                Dot(
                    x, y, if (light > 0.80f) Tone.SHINE else Tone.GREEN, order = hurt, lit = Tone.RED, shade = light, litShade = left, size = size, z = z,
                    move = if (drips) Move.DRIP else Move.TWINKLE,
                    phase = if (drips) random.nextFloat() else x * 2.3f + y * 1.7f,
                    swing = if (drips) 0.14f + 0.22f * random.nextFloat() else 0.22f,
                ),
            )
        }

        var y = 0.09f
        var row = 0
        while (y < 0.50f) {
            var x = 0.20f + if (row % 2 == 0) 0f else gap / 2f
            while (x < 0.735f) {
                if (cortex.contains(x, y)) {
                    val fold = folds.at(x, y)
                    if (fold > -0.24f) {
                        // Light from the upper front: each fold is a rounded ridge on a rounded brain.
                        val nx = -folds.slopeX(x, y) * 2.6f + (x - 0.465f) * 1.5f
                        val ny = -folds.slopeY(x, y) * 2.6f + (y - 0.30f) * 1.5f
                        val steep = 1f / sqrt(1f + nx * nx + ny * ny)
                        val lit = ((nx * 0.46f - ny * 0.60f + 0.655f) * steep).coerceIn(0f, 1f)
                        val light = (0.16f + 0.92f * lit.pow(1.6f)) * (0.62f + 0.38f * ((fold + 0.24f) / 0.9f).coerceIn(0f, 1f))
                        add(x, y, light.coerceIn(0.12f, 1f), (0.62f + 0.36f * light) * gap / 0.0083f, depth(x, y) + 0.018f * fold)
                    }
                }
                x += gap
            }
            y += gap * 0.866f
            row++
        }
        cortex.walk(gap * 0.80f) { x, y2, _ -> add(x, y2, 0.62f + 0.3f * ((x - 0.2f) / 0.5f), 0.80f * gap / 0.0083f, 0.01f) }

        // cerebellum: narrow bands across a rounded outline
        for (band in -5..5) {
            var x = 0.226f
            while (x < 0.412f) {
                val y3 = 0.505f + band * 0.0108f + 0.55f * (x - 0.318f) * (x - 0.318f) * (if (band < 0) 1f else -1f) * abs(band)
                if (cerebellum(x, y3) < 0.93f && cortexGap(x, y3) > 0.007f) {
                    val u = (x - 0.318f) / 0.092f
                    val light = (0.74f + 0.16f * u - band * 0.045f) * sqrt((1.15f - u * u).coerceAtLeast(0.1f))
                    add(x, y3, light.coerceIn(0.2f, 0.95f), 0.74f * gap / 0.0083f, 0.05f)
                }
                x += gap * 0.94f
            }
        }
        for (k in 0 until (0.47f / gap).toInt()) {
            val a = k * gap / 0.47f * 2f * PI_F
            val x = 0.318f + 0.092f * cos(a)
            val y3 = 0.505f + 0.056f * sin(a)
            if (cortexGap(x, y3) > 0.007f && abs(x - stemX(y3)) > 0.026f) add(x, y3, 0.75f, 0.85f * gap / 0.0083f, 0.04f)
        }
        // stem, running down into the neck
        for (strand in 0..4) {
            var y4 = 0.499f
            while (y4 < 0.86f) {
                val narrow = 1f - 0.45f * ((y4 - 0.5f) / 0.14f).coerceIn(0f, 1f)
                val fade = (1f - (y4 - 0.53f) / 0.33f).coerceIn(0f, 1f)
                add(
                    Dot(
                        stemX(y4) + (strand - 2) * 0.0102f * narrow, y4, Tone.GREEN, shade = (0.80f - abs(strand - 2) * 0.14f) * fade, size = 0.72f * gap / 0.0083f,
                        z = 0.03f, move = Move.FLOW, phase = -(y4 - 0.5f) * 2.2f, swing = 1f,
                    ),
                )
                y4 += gap
            }
        }
    }

    /** Forked bolts, dense enough to read as light rather than as dots. */
    private fun drawCracks() {
        val jag = Random(9)
        fun split(anchors: List<Pair<Float, Float>>, wide: Float): List<Pair<Float, Float>> {
            var line = anchors
            var spread = wide
            repeat(3) {
                val next = ArrayList<Pair<Float, Float>>()
                for (i in 0 until line.size - 1) {
                    val (ax, ay) = line[i]
                    val (bx, by) = line[i + 1]
                    next.add(ax to ay)
                    next.add((ax + bx) / 2 + (jag.nextFloat() - 0.5f) * spread to (ay + by) / 2 + (jag.nextFloat() - 0.5f) * spread)
                }
                next.add(line.last())
                line = next
                spread *= 0.55f
            }
            return line
        }

        fun bolt(anchors: List<Pair<Float, Float>>, from: Int, to: Int, weight: Float, forks: Int) {
            val path = split(anchors, 0.036f * (0.5f + weight / 2f))
            Curve(path).walk(0.0046f) { x, y, along ->
                val step = DAMAGE_STEPS + (from + (to - from) * along).toInt()
                val taper = weight * (1.15f - 0.55f * along)
                cracks.add(
                    Dot(
                        x, y, Tone.RED, order = step, lit = Tone.RED, shade = 1f, size = taper, z = depth(x, y) + 0.02f,
                        move = Move.CRACK, phase = along + from * 0.13f, swing = 1f,
                    ),
                )
            }
            repeat(forks) { k ->
                val root = path[path.size * (k + 1) / (forks + 1)]
                val beyond = path[minOf(path.size * (k + 1) / (forks + 1) + 2, path.lastIndex)]
                val turn = if (k % 2 == 0) 0.8f else -0.8f
                val dx = beyond.first - root.first
                val dy = beyond.second - root.second
                val length = hypot(dx, dy).coerceAtLeast(1e-4f)
                val ux = (dx * cos(turn) - dy * sin(turn)) / length
                val uy = (dx * sin(turn) + dy * cos(turn)) / length
                val reach = 0.045f + 0.045f * jag.nextFloat()
                val start = from + (to - from) * (k + 1) / (forks + 1)
                bolt(listOf(root, root.first + ux * reach to root.second + uy * reach), start, minOf(start + 18, CRACK_STEPS - 1), weight * 0.62f, 0)
            }
        }
        bolt(listOf(0.350f to 0.118f, 0.322f to 0.190f, 0.372f to 0.262f, 0.330f to 0.330f, 0.372f to 0.420f), 0, 34, 1.05f, 4)
        bolt(listOf(0.628f to 0.140f, 0.590f to 0.205f, 0.640f to 0.262f, 0.588f to 0.322f, 0.622f to 0.392f), 8, 44, 1.10f, 4)
        bolt(listOf(0.372f to 0.262f, 0.432f to 0.300f, 0.498f to 0.282f, 0.590f to 0.322f), 22, 52, 0.80f, 3)
        bolt(listOf(0.214f to 0.318f, 0.262f to 0.352f, 0.318f to 0.350f), 26, 48, 0.75f, 1)
        bolt(listOf(0.432f to 0.300f, 0.418f to 0.372f, 0.462f to 0.428f, 0.436f to 0.484f), 34, 66, 0.90f, 3)
    }

    /** Follows the crests of the folds; sparks run along these. */
    private fun traceNerves() {
        val seed = Random(31)
        var tries = 0
        while (nerves.size < 54 && tries++ < 900) {
            var x = 0.21f + seed.nextFloat() * 0.51f
            var y = 0.10f + seed.nextFloat() * 0.39f
            if (!cortex.contains(x, y) || folds.at(x, y) < 0.35f) continue
            val xs = ArrayList<Float>()
            val ys = ArrayList<Float>()
            var headingX = seed.nextFloat() - 0.5f
            var headingY = seed.nextFloat() - 0.5f
            while (xs.size < 34) {
                val gx = folds.slopeX(x, y)
                val gy = folds.slopeY(x, y)
                val steep = hypot(gx, gy).coerceAtLeast(1e-4f)
                // along the ridge, keeping to the same direction, with a nudge back up to the crest
                var tx = -gy / steep
                var ty = gx / steep
                if (tx * headingX + ty * headingY < 0f) {
                    tx = -tx
                    ty = -ty
                }
                headingX = headingX * 0.55f + tx * 0.45f
                headingY = headingY * 0.55f + ty * 0.45f
                val speed = hypot(headingX, headingY).coerceAtLeast(1e-4f)
                x += headingX / speed * 0.0058f + gx * 0.007f
                y += headingY / speed * 0.0058f + gy * 0.007f
                if (!cortex.contains(x, y) || folds.at(x, y) < -0.05f) break
                xs.add(x)
                ys.add(y)
            }
            if (xs.size < 16) continue
            nerves.add(nerve(xs, ys))
        }
        // up the spine and into the brain
        repeat(4) { k ->
            val xs = ArrayList<Float>()
            val ys = ArrayList<Float>()
            var y = 0.86f
            while (y > 0.46f) {
                xs.add(stemX(y) + (k - 1.5f) * 0.008f)
                ys.add(y)
                y -= 0.012f
            }
            nerves.add(nerve(xs, ys))
        }
    }

    private fun nerve(xs: List<Float>, ys: List<Float>) = Nerve(
        xs.toFloatArray(), ys.toFloatArray(),
        FloatArray(xs.size) { depth(xs[it], ys[it]) + 0.02f },
        IntArray(xs.size) { damageAt(xs[it], ys[it]) },
    )
}

private val anatomy by lazy { Anatomy() }

/** Builds the head's geometry ahead of time; slow enough to be worth doing off the main thread. */
internal fun prepareHead() {
    anatomy
}

/** A mortarboard, worn on the back of the crown. Hidden, it waits high above the head. */
private fun capDots(worn: Boolean): List<Dot> {
    val dots = ArrayList<Dot>()
    val lift = if (worn) 0f else -0.42f
    // corners of the board: left, back, right, front
    val lx = 0.250f
    val ly = 0.020f
    val rx = 0.640f
    val ry = -0.022f
    val bx = 0.418f
    val by = -0.066f
    val fx = 0.468f
    val fy = 0.066f
    fun put(x: Float, y: Float, tone: Tone, shade: Float, size: Float = 0.9f, z: Float = 0.12f, move: Move = Move.STILL, phase: Float = 0f, swing: Float = 0f) {
        dots.add(Dot(x, y + lift, if (worn) tone else Tone.NONE, shade = shade, size = size, z = z, move = move, phase = phase, swing = swing))
    }
    // the band around the head, then the board over it
    for (row in 0..5) {
        var a = 0.08f
        while (a < 0.93f) {
            val turn = PI_F * a
            val x = 0.455f - 0.118f * cos(turn) + row * 0.001f
            put(x, 0.030f + 0.030f * sin(turn) + row * 0.0095f - (x - 0.455f) * 0.10f, Tone.GREEN, 0.35f + 0.45f * a, 0.8f, 0.10f)
            a += 0.026f
        }
    }
    val rows = 21
    for (i in 0..rows) for (j in 0..rows) {
        val u = i / rows.toFloat()
        val v = j / rows.toFloat()
        // u runs from the left corner to the back one, v from the left corner to the front one
        val x = lx + (bx - lx) * u + (fx - lx) * v + (rx - bx - fx + lx) * u * v
        val y = ly + (by - ly) * u + (fy - ly) * v + (ry - by - fy + ly) * u * v
        val edge = i == 0 || j == 0 || i == rows || j == rows
        put(x, y, if (edge) Tone.SHINE else Tone.GREEN, if (edge) 1f else 0.42f + 0.34f * u, if (edge) 1f else 0.85f)
    }
    // tassel
    val cx = (lx + rx + bx + fx) / 4f
    val cy = (ly + ry + by + fy) / 4f
    val cord = smooth(cx to cy, 0.540f to 0.002f, 0.606f to 0.004f, 0.628f to 0.040f, 0.632f to 0.092f)
    cord.walk(0.0052f) { x, y, along -> put(x, y, Tone.SHINE, 1f, 0.85f, 0.14f, Move.SWAY, 0f, 0.010f * along * along) }
    for (strand in -3..3) for (k in 0 until 8) {
        put(0.632f + strand * 0.0040f * (0.5f + k * 0.12f), 0.094f + k * 0.0056f, Tone.EMBER, 0.95f, 0.75f, 0.14f, Move.SWAY, 0f, 0.010f + k * 0.0011f)
    }
    return dots
}

/**
 * A head in profile with a folded brain. Every state lists the same dots in the same order, so
 * moving between states changes colour without the picture flying apart.
 */
internal fun headShape(state: HeadState, cap: Boolean = false): Picture {
    val body = anatomy
    val dots = ArrayList<Dot>(MAX_DOTS)
    dots.addAll(body.skin)
    body.brain.forEach { dot ->
        val hurt = dot.order
        dots.add(
            when {
                state == HeadState.HEALTHY || hurt < 0 ->
                    dot.copy(order = -1, move = if (dot.move == Move.DRIP) Move.TWINKLE else dot.move, swing = if (dot.move == Move.DRIP) 0.2f else dot.swing)
                state == HeadState.DAMAGING -> dot.copy(moveWhen = When.ONCE_LIT)
                state == HeadState.DAMAGED -> dot.copy(tone = Tone.RED, shade = dot.litShade ?: 1f, order = -1)
                // a wave of repair spreads from the stem
                else -> dot.copy(
                    tone = Tone.RED, shade = dot.litShade ?: 1f, order = healingAt(dot.x, dot.y),
                    lit = dot.tone, litShade = dot.shade, moveWhen = When.UNTIL_LIT,
                )
            },
        )
    }
    body.cracks.forEach { dot ->
        dots.add(
            when (state) {
                HeadState.HEALTHY -> dot.copy(tone = Tone.NONE, order = -1)
                HeadState.DAMAGING -> dot.copy(tone = Tone.NONE)
                HeadState.DAMAGED -> dot.copy(order = -1)
                HeadState.HEALING -> dot.copy(order = healingAt(dot.x, dot.y), lit = Tone.NONE)
            },
        )
    }
    dots.addAll(capDots(cap))
    val nerves = if (state == HeadState.HEALING) {
        body.nerves.map { n -> Nerve(n.x, n.y, n.z, IntArray(n.x.size) { healingAt(n.x[it], n.y[it]) }) }
    } else {
        body.nerves
    }
    return Picture(dots, "head", nerves)
}

/** Steps in the healing wave. */
internal const val HEALING_STEPS = 120

private fun healingAt(x: Float, y: Float): Int = (hypot(x - 0.43f, y - 0.50f) / 0.43f * HEALING_STEPS).toInt().coerceIn(1, HEALING_STEPS)

/** The healthy head made smaller, with fewer dots, so a shield can close around it. */
internal fun smallHeadDots(scale: Float): List<Dot> {
    val body = anatomy
    val all = body.skin.filterIndexed { i, _ -> i % 5 != 4 } + body.tissue(0.0108f).map { it.copy(order = -1, size = it.size * 0.72f, move = Move.TWINKLE, swing = 0.25f) }
    return all.map { it.copy(x = 0.5f + (it.x - 0.495f) * scale, y = 0.485f + (it.y - 0.52f) * scale, z = it.z * scale) }
}

internal fun smallNerves(scale: Float): List<Nerve> = anatomy.nerves.map { n ->
    Nerve(
        FloatArray(n.x.size) { 0.5f + (n.x[it] - 0.495f) * scale },
        FloatArray(n.x.size) { 0.485f + (n.y[it] - 0.52f) * scale },
        FloatArray(n.x.size) { n.z[it] * scale },
        IntArray(n.x.size) { -1 },
    )
}
