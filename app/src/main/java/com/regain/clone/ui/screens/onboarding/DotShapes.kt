package com.regain.clone.ui.screens.onboarding

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Dot colours. ACCENT follows the scene mood, SHINE and EMBER are the bright ends of GREEN and
 * RED, GHOST is a faint trace and NONE is not drawn.
 */
internal enum class Tone { INK, ACCENT, RED, GREEN, SHINE, EMBER, GHOST, NONE }

/** What a dot does once it has arrived. [Dot.phase] offsets it in time and [Dot.swing] sets how far. */
internal enum class Move {
    /** Barely drifts. */
    STILL,
    BOB,

    /** Floats up and fades, again and again. */
    RISE,

    /** Falls away and fades, again and again. */
    DRIP,
    TWINKLE,

    /** Lights up as a glint travels past; the phase is the place along the line. */
    FLOW,

    /** Flickers like a live wire. */
    CRACK,

    /** Circles the middle of the picture; the phase is the angle and the swing the radius. */
    ORBIT,

    /** Travels up through a window, as a feed does. */
    SCROLL,
    SWAY,
}

/** Whether a dot moves all the time, or only after or before its reveal. */
internal enum class When { ALWAYS, ONCE_LIT, UNTIL_LIT }

/**
 * A point of a picture in a unit square. A dot with [order] >= 0 changes to [lit] once the
 * scene's reveal reaches that position.
 */
internal data class Dot(
    val x: Float,
    val y: Float,
    val tone: Tone = Tone.INK,
    val order: Int = -1,
    val lit: Tone = Tone.ACCENT,
    /** Brightness from 0 to 1, and dot size relative to normal. */
    val shade: Float = 1f,
    val litShade: Float? = null,
    val size: Float = 1f,
    /** Height towards the viewer; higher dots shift more as the view sways. */
    val z: Float = 0f,
    val move: Move = Move.STILL,
    val moveWhen: When = When.ALWAYS,
    val phase: Float = 0f,
    val swing: Float = 0f,
)

private const val GOLDEN = 2.39996f
private const val PI_F = PI.toFloat()
private const val TAU = 2f * PI_F

/*
 * Pictures of one family must list their dots in the same order: dot n of one flies to dot n of
 * the next, and dots that keep their place do not move at all.
 */
private typealias Dots = MutableList<Dot>

/** Adds a copy of [like] at a point; the shapes below are drawn in the manner of a sample dot. */
private fun Dots.put(x: Float, y: Float, like: Dot) = add(like.copy(x = x, y = y))

private val Ink = Dot(0f, 0f)

private fun Dots.line(x1: Float, y1: Float, x2: Float, y2: Float, like: Dot = Ink, gap: Float = 0.0068f) {
    val n = (hypot(x2 - x1, y2 - y1) / gap).roundToInt().coerceAtLeast(1)
    for (i in 0..n) put(x1 + (x2 - x1) * i / n, y1 + (y2 - y1) * i / n, like)
}

private fun Dots.curve(curve: Curve, like: Dot = Ink, gap: Float = 0.0062f, laps: Float = 1f) =
    curve.walk(gap) { x, y, along -> add(like.copy(x = x, y = y, phase = if (like.move == Move.FLOW) along * laps else like.phase)) }

/** A rectangle with rounded corners; [bend] is the corner radius. */
private fun roundedBox(left: Float, top: Float, right: Float, bottom: Float, bend: Float): Curve {
    val points = ArrayList<Pair<Float, Float>>()
    fun corner(cx: Float, cy: Float, from: Float) {
        for (k in 0..6) {
            val a = (from + k / 24f) * TAU
            points += cx + bend * cos(a) to cy + bend * sin(a)
        }
    }
    corner(right - bend, top + bend, 0.75f)
    corner(right - bend, bottom - bend, 0f)
    corner(left + bend, bottom - bend, 0.25f)
    corner(left + bend, top + bend, 0.5f)
    points += points.first()
    return Curve(points)
}

/** Fills whatever [inside] accepts with an even honeycomb. */
private fun Dots.fill(
    left: Float, top: Float, right: Float, bottom: Float, gap: Float,
    like: Dot = Ink, shade: (Float, Float) -> Float = { _, _ -> like.shade }, inside: (Float, Float) -> Boolean,
) {
    val rows = ((bottom - top) / (gap * 0.866f)).toInt()
    val cols = ((right - left) / gap).toInt()
    for (j in 0..rows) for (i in 0..cols) {
        val x = left + i * gap + if (j % 2 == 0) 0f else gap / 2f
        val y = top + j * gap * 0.866f
        if (inside(x - left, y - top)) add(like.copy(x = x, y = y, shade = shade(x, y)))
    }
}

/** A ball lit from the upper right. */
private fun Dots.ball(cx: Float, cy: Float, r: Float, n: Int, like: Dot) {
    for (k in 0 until n) {
        val rr = r * 0.90f * sqrt((k + 0.5f) / n)
        val u = rr / r * cos(k * GOLDEN)
        val v = rr / r * sin(k * GOLDEN)
        val up = sqrt((1f - u * u - v * v).coerceAtLeast(0f))
        val light = (0.42f * u - 0.55f * v + 0.72f * up).coerceIn(0f, 1f)
        add(like.copy(x = cx + u * r, y = cy + v * r, shade = like.shade * (0.22f + 0.78f * light * light), size = like.size * 0.80f, z = like.z + up * r))
    }
    val rim = (TAU * r / 0.0066f).toInt()
    for (k in 0 until rim) put(cx + r * cos(k * TAU / rim), cy + r * sin(k * TAU / rim), like)
}

/** Head and shoulders; [base] is where the shoulders are cut off. */
private fun Dots.person(cx: Float, base: Float, like: Dot) {
    ball(cx, base - 0.132f, 0.041f, 92, like)
    val wide = 0.086f
    val tall = 0.082f
    fun shoulder(u: Float) = tall * (1f - abs(u / wide).let { it * it * it }).coerceAtLeast(0f).let { sqrt(it) }
    fill(
        cx - wide, base - tall, cx + wide, base, 0.0092f, like.copy(size = like.size * 0.80f),
        shade = { x, y ->
            val u = (x - cx) / wide
            val v = (base - y) / tall
            like.shade * (0.20f + 0.30f * (u + 1f) / 2f + 0.42f * v * v).coerceIn(0.15f, 0.95f)
        },
    ) { x, y -> tall - y < shoulder(x - wide) - 0.007f }
    val outline = ArrayList<Pair<Float, Float>>()
    for (k in 0..40) {
        val u = -wide * cos(PI_F * k / 40f)
        outline += cx + u to base - shoulder(u)
    }
    curve(Curve(outline), like)
    line(cx - wide, base, cx + wide, base, like)
}

private fun Dots.carve(from: Int, left: Float, top: Float, right: Float, bottom: Float) {
    for (i in lastIndex downTo from) if (this[i].x in left..right && this[i].y in top..bottom) removeAt(i)
}

/** A phone held upright, its feed scrolling without end. */
private fun Dots.phone(cx: Float, cy: Float, like: Dot) {
    curve(roundedBox(cx - 0.026f, cy - 0.046f, cx + 0.026f, cy + 0.046f, 0.008f), like.copy(tone = Tone.EMBER, size = 0.85f), 0.0056f)
    for (post in 0 until 3) for (row in 0 until 3) for (k in 0 until 5) {
        if (row == 2 && k > 2) continue
        add(
            like.copy(
                x = cx - 0.016f + k * 0.008f, y = cy + 0.036f + row * 0.0075f - 0.004f, tone = if (row == 0) Tone.EMBER else Tone.RED, size = 0.7f,
                move = Move.SCROLL, phase = post / 3f, swing = 0.074f,
            ),
        )
    }
}

// ---------------------------------------------------------------- students and grades

private val seats = listOf(0.14f, 0.38f, 0.62f, 0.86f)
private const val YOU = 2

private val letters = mapOf(
    'A' to listOf(".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"),
    'B' to listOf("####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."),
    'C' to listOf(".####", "#....", "#....", "#....", "#....", "#....", ".####"),
    '+' to listOf("...", "...", ".#.", "###", ".#.", "...", "..."),
)

/** Exactly [n] dots spelling a grade, so that one grade can turn into another. */
private fun Dots.grade(text: String, cx: Float, cy: Float, n: Int, like: Dot) {
    val cell = if (text.length > 1) 0.0104f else 0.0122f
    val spots = ArrayList<Pair<Float, Float>>()
    val wide = text.sumOf { letters.getValue(it)[0].length } + text.length - 1
    var left = -wide / 2f
    text.forEach { letter ->
        val rows = letters.getValue(letter)
        rows.forEachIndexed { j, row ->
            row.forEachIndexed { i, mark ->
                if (mark == '#') for (k in 0 until 4) spots += (left + i + 0.25f + k % 2 * 0.5f) * cell to (j - 3.25f + k / 2 * 0.5f) * cell
            }
        }
        left += rows[0].length + 1
    }
    for (i in 0 until n) {
        val (dx, dy) = spots[i * spots.size / n]
        put(cx + dx, cy + dy, like)
    }
}

/**
 * Four students, each under a grade card. The others are reading; the third is you, scrolling.
 * [later], the others have moved up and you have slipped.
 */
internal fun classmatesShape(later: Boolean): Picture = Picture(
    buildList {
        val before = listOf("B", "B", "B", "B")
        val after = listOf("A+", "A", "C", "A+")
        seats.forEachIndexed { i, x ->
            val you = i == YOU
            val rise = if (!later) 0f else if (you) 0.016f else -0.040f
            val base = 0.66f + rise
            val body = Dot(0f, 0f, if (you) Tone.ACCENT else Tone.INK, shade = if (you && later) 0.75f else 1f, z = 0.03f, move = Move.BOB, phase = i * 0.27f, swing = if (you) 0.0022f else 0.0040f)
            val start = size
            person(x, base, body)
            if (you) {
                carve(start, x - 0.032f, base - 0.090f, x + 0.032f, base + 0.01f)
                phone(x, base - 0.042f, body.copy(z = 0.06f))
            } else {
                // an open book
                carve(start, x - 0.058f, base - 0.038f, x + 0.058f, base + 0.01f)
                val page = body.copy(size = 0.8f, z = 0.05f)
                line(x, base - 0.026f, x, base + 0.004f, page)
                for (way in listOf(-1f, 1f)) {
                    line(x, base - 0.026f, x + way * 0.052f, base - 0.034f, page)
                    line(x + way * 0.052f, base - 0.034f, x + way * 0.052f, base - 0.004f, page)
                    line(x, base + 0.004f, x + way * 0.052f, base - 0.004f, page)
                    for (row in 0 until 3) for (k in 0 until 5) {
                        put(x + way * (0.009f + k * 0.0085f), base - 0.020f + row * 0.0075f - k * 0.0013f, page.copy(shade = 0.55f, size = 0.55f, move = Move.TWINKLE, phase = row * 0.2f + k * 0.1f, swing = 0.6f))
                    }
                }
            }
            // the desk
            line(x - 0.104f, base + 0.018f, x + 0.104f, base + 0.018f, Dot(0f, 0f, Tone.INK, shade = 0.9f, z = 0.05f))
            for (row in 1..3) line(x - 0.098f, base + 0.018f + row * 0.011f, x + 0.098f, base + 0.018f + row * 0.011f, Dot(0f, 0f, Tone.INK, shade = 0.34f - row * 0.08f, size = 0.7f, z = 0.05f), 0.0105f)

            // the grade card
            val mark = Dot(0f, 0f, if (you) Tone.RED else Tone.GREEN, z = 0.05f, move = Move.BOB, phase = i * 0.27f + 0.2f, swing = 0.0045f)
            val top = 0.315f + rise * 1.4f
            curve(roundedBox(x - 0.070f, top - 0.062f, x + 0.070f, top + 0.062f, 0.018f), mark.copy(move = Move.FLOW, swing = if (later) 1f else 0.7f))
            grade((if (later) after else before)[i], x, top, 100, mark.copy(size = 0.95f))
            // the climb: a trail under everyone who has moved up
            for (k in 0 until 12) {
                put(
                    x - 0.05f + (k % 4) * 0.033f, base - 0.19f + (k / 4) * 0.012f,
                    Dot(0f, 0f, if (later && !you) Tone.SHINE else Tone.NONE, shade = 0.8f, size = 0.55f, move = Move.RISE, phase = k * 0.29f, swing = 0.05f),
                )
            }
        }
    },
    "classmates",
)

// ---------------------------------------------------------------- falling behind

/** Where the four beats of the fall leave you. */
internal const val FALL_X = 0.56f

/**
 * Falling behind in four beats: seated with the others, the shelf giving way, a heap on the floor,
 * and the others closing the gap above.
 */
internal fun fallingShape(beat: Int): Picture = Picture(
    buildList {
        val shelf = if (beat == 3) 0.27f else 0.34f
        val others = if (beat == 3) listOf(0.24f, 0.50f, 0.76f) else listOf(0.14f, 0.38f, 0.86f)
        others.forEachIndexed { i, x ->
            person(x, shelf, Dot(0f, 0f, z = 0.03f, move = Move.BOB, phase = i * 0.3f, swing = 0.0035f))
            for (row in 0..2) line(x - 0.112f, shelf + 0.018f + row * 0.011f, x + 0.112f, shelf + 0.018f + row * 0.011f, Dot(0f, 0f, shade = if (row == 0) 1f else 0.34f - row * 0.1f, size = if (row == 0) 1f else 0.7f, z = 0.03f), 0.0075f)
        }

        // your piece of the shelf snaps in two
        for (half in listOf(-1f, 1f)) for (row in 0..2) for (k in 0..14) {
            val along = k / 14f
            val dot = Dot(0f, 0f, shade = if (row == 0) 1f else 0.34f - row * 0.1f, size = if (row == 0) 1f else 0.7f, z = 0.03f)
            when (beat) {
                0 -> put(0.62f + half * 0.112f * along, 0.358f + row * 0.011f, dot)
                1 -> put(0.62f + half * (0.150f - 0.070f * along), 0.46f + 0.075f * along * (if (half < 0) 1f else 0.6f) + row * 0.011f, dot)
                else -> put(if (half < 0) 0.250f + 0.100f * along else 0.800f + 0.095f * along, 0.930f - (if (half < 0) 0.045f else 0.028f) * along - row * 0.008f, dot.copy(shade = dot.shade * 0.7f))
            }
        }

        val body = Dot(0f, 0f, Tone.ACCENT, z = 0.04f, move = if (beat == 0) Move.BOB else Move.STILL, phase = 0.6f, swing = 0.002f)
        // seated, the part of you behind the phone is hidden
        val you = buildList { person(0.62f, 0.34f, body) }.map {
            if (beat == 0 && it.x in 0.588f..0.652f && it.y in 0.250f..0.350f) it.copy(tone = Tone.NONE) else it
        }
        val held = buildList { phone(0.62f, 0.298f, body.copy(z = 0.07f)) }
        fun turned(d: Dot, cx: Float, cy: Float, turns: Float, toX: Float, toY: Float): Dot {
            val c = cos(turns * TAU)
            val s = sin(turns * TAU)
            val dx = d.x - cx
            val dy = d.y - cy
            return d.copy(x = toX + dx * c - dy * s, y = toY + dx * s + dy * c)
        }
        you.forEach { d ->
            val head = d.y < 0.2515f
            add(
                when {
                    beat == 0 -> d
                    beat == 1 -> turned(d, 0.62f, 0.27f, 0.17f, 0.605f, 0.60f)
                    // lying on its back, the head rolled a little way off
                    head -> turned(d, 0.62f, 0.208f, 0.33f, FALL_X + 0.150f, 0.893f)
                    else -> turned(d, 0.62f, 0.30f, 0.44f, FALL_X, 0.893f)
                },
            )
        }
        held.forEach { d ->
            add(
                when (beat) {
                    0 -> d
                    1 -> turned(d, 0.62f, 0.298f, 0.08f, 0.70f, 0.50f)
                    else -> d.copy(x = FALL_X - 0.165f + (d.x - 0.62f), y = 0.884f + (d.y - 0.298f))
                },
            )
        }

        // splinters and dust, thrown up by the landing
        val random = Random(21)
        for (k in 0 until 170) {
            val spread = random.nextFloat() * 2f - 1f
            val far = spread * abs(spread) * 0.42f
            val dust = k % 3 != 0
            val hidden = beat < 2
            add(
                Dot(
                    if (hidden) 0.62f + spread * 0.08f else FALL_X + far, if (hidden) 0.37f else 0.934f - random.nextFloat() * 0.012f,
                    if (beat == 0) Tone.NONE else if (k % 4 == 0) Tone.EMBER else Tone.ACCENT, shade = if (dust) 0.45f else 0.8f, size = 0.5f + 0.4f * random.nextFloat(),
                    move = if (dust && !hidden) Move.RISE else Move.STILL, phase = random.nextFloat(), swing = 0.03f + 0.07f * random.nextFloat(),
                ),
            )
        }
        // the floor, fading into the distance
        for (row in 0..5) {
            val wide = 0.46f - row * 0.012f
            line(0.5f - wide, 0.945f + row * 0.0125f, 0.5f + wide, 0.945f + row * 0.0125f, Dot(0f, 0f, Tone.INK, shade = 0.55f / (1f + row * 0.9f), size = 0.8f - row * 0.06f), 0.0085f + row * 0.0018f)
        }
    },
    "fall",
)

// ---------------------------------------------------------------- the empty box

/** A parcel whose flaps open from [open] 0 to 1 while a question mark rises out of it. */
internal fun boxShape(open: Float): Picture = Picture(
    buildList {
        fun mix(a: Float, b: Float) = a + (b - a) * open
        val out = open > 0.5f
        val edge = Dot(0f, 0f, move = Move.FLOW, swing = 0.8f)

        /** A four-sided panel given by its corners in order, stippled inside. */
        fun panel(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float, wide: Int, tall: Int, z: Float, shade: (Float, Float) -> Float) {
            for (j in 0 until tall) for (i in 0 until wide) {
                val u = (i + 0.5f + if (j % 2 == 0) 0f else 0.35f) / wide
                val v = (j + 0.5f) / tall
                put(
                    (ax + (bx - ax) * u) * (1f - v) + (dx + (cx - dx) * u) * v,
                    (ay + (by - ay) * u) * (1f - v) + (dy + (cy - dy) * u) * v,
                    Dot(0f, 0f, shade = shade(u, v), size = 0.62f, z = z),
                )
            }
        }

        fun rim(x1: Float, y1: Float, x2: Float, y2: Float, z: Float) {
            for (i in 0 until 58) put(x1 + (x2 - x1) * i / 57f, y1 + (y2 - y1) * i / 57f, edge.copy(z = z, phase = i / 57f))
        }
        panel(0.24f, 0.60f, 0.66f, 0.60f, 0.66f, 0.92f, 0.24f, 0.92f, 30, 25, 0.05f) { u, v -> 0.36f - 0.20f * v + 0.10f * u }
        panel(0.66f, 0.60f, 0.80f, 0.49f, 0.80f, 0.81f, 0.66f, 0.92f, 11, 25, 0f) { u, v -> 0.20f - 0.10f * v - 0.04f * u }
        // the dark inside, seen once the flaps are away
        panel(0.24f, 0.60f, 0.66f, 0.60f, 0.80f, 0.49f, 0.38f, 0.49f, 28, 9, -0.04f) { _, v -> if (out) 0.07f + 0.10f * v else 0.24f }
        rim(0.24f, 0.60f, 0.66f, 0.60f, 0.05f)
        rim(0.66f, 0.60f, 0.66f, 0.92f, 0.05f)
        rim(0.66f, 0.92f, 0.24f, 0.92f, 0.05f)
        rim(0.24f, 0.92f, 0.24f, 0.60f, 0.05f)
        rim(0.66f, 0.92f, 0.80f, 0.81f, 0f)
        rim(0.80f, 0.81f, 0.80f, 0.49f, -0.04f)
        rim(0.80f, 0.49f, 0.66f, 0.60f, 0f)
        rim(0.24f, 0.60f, 0.38f, 0.49f, 0f)
        rim(0.38f, 0.49f, 0.80f, 0.49f, -0.04f)

        // the flaps meet in the middle, then swing out
        val l1x = mix(0.45f, 0.10f)
        val l1y = mix(0.60f, 0.515f)
        val l2x = mix(0.59f, 0.24f)
        val l2y = mix(0.49f, 0.405f)
        panel(0.24f, 0.60f, l1x, l1y, l2x, l2y, 0.38f, 0.49f, 14, 9, 0.02f) { u, _ -> 0.30f + 0.22f * u }
        rim(0.24f, 0.60f, l1x, l1y, 0.03f)
        rim(l1x, l1y, l2x, l2y, 0.03f)
        rim(l2x, l2y, 0.38f, 0.49f, 0.02f)
        val r1x = mix(0.45f, 0.815f)
        val r1y = mix(0.60f, 0.665f)
        val r2x = mix(0.59f, 0.955f)
        val r2y = mix(0.49f, 0.555f)
        panel(0.66f, 0.60f, r1x, r1y, r2x, r2y, 0.80f, 0.49f, 14, 9, 0.02f) { u, _ -> 0.44f - 0.22f * u }
        rim(0.66f, 0.60f, r1x, r1y, 0.03f)
        rim(r1x, r1y, r2x, r2y, 0.03f)
        rim(r2x, r2y, 0.80f, 0.49f, 0.02f)

        // tape down the front, and a "this way up" mark
        val print = Dot(0f, 0f, Tone.INK, shade = 0.75f, size = 0.75f, z = 0.055f)
        line(0.432f, 0.606f, 0.432f, 0.660f, print)
        line(0.468f, 0.606f, 0.468f, 0.660f, print)
        for (k in 0..5) line(0.436f, 0.612f + k * 0.0085f, 0.464f, 0.612f + k * 0.0085f, print.copy(shade = 0.4f), 0.0068f)
        for (x in listOf(0.300f, 0.345f)) {
            line(x, 0.815f, x, 0.875f, print)
            line(x - 0.014f, 0.832f, x, 0.813f, print)
            line(x + 0.014f, 0.832f, x, 0.813f, print)
        }
        line(0.280f, 0.888f, 0.365f, 0.888f, print)

        // a shaft of pale light standing in the opening, with dust in it
        val random = Random(17)
        repeat(230) {
            val v = random.nextFloat()
            val u = random.nextFloat() * 2f - 1f
            add(
                Dot(
                    if (out) 0.52f + u * (0.17f + 0.10f * v) else 0.52f + u * 0.12f, if (out) 0.555f - v * 0.42f else 0.62f,
                    if (out) Tone.ACCENT else Tone.NONE, shade = 0.42f * (1f - v) + 0.08f, size = 0.5f + 0.35f * random.nextFloat(), z = 0.05f * u,
                    move = if (it % 3 == 0) Move.RISE else Move.TWINKLE, phase = random.nextFloat(), swing = if (it % 3 == 0) 0.12f else 0.8f,
                ),
            )
        }

        // a thick question mark, brighter on its lit side
        val mark = buildList {
            val stroke = ArrayList<Pair<Float, Float>>()
            for (k in 0..26) {
                val a = PI_F * (0.96f + 1.42f * k / 26f)
                stroke += 0.52f + 0.082f * cos(a) to 0.150f + 0.080f * sin(a)
            }
            stroke += 0.535f to 0.250f
            stroke += 0.520f to 0.274f
            stroke += 0.520f to 0.315f
            val spine = Curve(stroke)
            fill(0.40f, 0.04f, 0.64f, 0.34f, 0.0080f, Dot(0f, 0f, Tone.ACCENT, size = 0.92f), { x, y -> (0.62f + (x - 0.52f) * 2.2f - (y - 0.17f) * 0.9f).coerceIn(0.40f, 1f) }) { x, y ->
                spine.distance(x + 0.40f, y + 0.04f) < 0.0185f
            }
            ball(0.52f, 0.368f, 0.023f, 30, Dot(0f, 0f, Tone.ACCENT))
        }
        mark.forEach {
            add(
                it.copy(
                    x = mix(0.52f + (it.x - 0.52f) * 0.5f, it.x), y = mix(0.72f + (it.y - 0.2f) * 0.3f, it.y), tone = if (out) it.tone else Tone.NONE,
                    z = 0.10f, move = Move.BOB, phase = 0.1f, swing = 0.011f,
                ),
            )
        }
    },
    "box",
)

// ---------------------------------------------------------------- the year

/** A wall calendar of twelve months. The first [marked] days change colour one after another. */
internal fun calendarShape(marked: Int, lit: Tone): Picture = Picture(
    buildList {
        val months = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        val drains = lit == Tone.RED
        val random = Random(3)
        var day = 0
        months.forEachIndexed { m, length ->
            val left = 0.075f + (m % 3) * 0.31f
            val top = 0.125f + (m / 3) * 0.215f
            val heading = if (day < marked) day else -1
            for (row in 0..1) for (i in 0 until 17 + (m * 5) % 7) {
                add(Dot(left + i * 0.0078f, top - 0.034f + row * 0.0078f, order = heading, lit = lit, shade = 0.85f, litShade = 1f, size = 0.8f))
            }
            // each month starts on its own weekday
            val shift = (day + 3) % 7
            repeat(length) { d ->
                val cell = d + shift
                val px = left + (cell % 7) * 0.0375f
                val py = top + (cell / 7) * 0.0262f
                val order = if (day < marked) day else -1
                for (k in 0 until 4) {
                    val size = if (order >= 0) 1.08f else 0.86f
                    add(
                        Dot(
                            px + (k % 2) * 0.0078f, py + (k / 2) * 0.0078f, order = order, lit = lit, shade = 0.62f, litShade = 1f, size = size, z = 0.02f,
                            move = Move.TWINKLE, moveWhen = When.ONCE_LIT, phase = px * 0.9f + py * 1.4f, swing = 0.45f,
                        ),
                    )
                }
                if (order >= 0 && d % 3 == 0) {
                    // a marked day sheds a spark: lost ones burn off, regained ones lift
                    add(
                        Dot(
                            px + 0.004f, py, Tone.NONE, order = order, lit = if (drains) Tone.EMBER else Tone.SHINE, litShade = 0.9f, size = 0.6f, z = 0.08f,
                            move = if (drains) Move.DRIP else Move.RISE, moveWhen = When.ONCE_LIT, phase = random.nextFloat(), swing = 0.05f + 0.09f * random.nextFloat(),
                        ),
                    )
                }
                day++
            }
        }
        val frame = Dot(0f, 0f, shade = 0.75f, size = 0.8f, move = Move.FLOW, swing = 1f, z = -0.03f)
        curve(roundedBox(0.022f, 0.030f, 0.978f, 0.975f, 0.035f), frame, 0.0095f)
        curve(roundedBox(0.034f, 0.042f, 0.966f, 0.963f, 0.028f), frame.copy(shade = 0.25f, size = 0.6f), 0.014f)
        // spiral binding
        for (k in 0 until 13) {
            val cx = 0.14f + k * 0.06f
            for (i in 0 until 15) {
                val a = i * TAU / 15f
                put(cx + 0.0085f * cos(a), 0.024f + 0.019f * sin(a), Dot(0f, 0f, shade = if (sin(a) < 0f) 0.95f else 0.35f, size = 0.7f, z = 0.05f))
            }
        }
    },
    "year",
)

// ---------------------------------------------------------------- the shield

private val shieldOutline = smooth(
    0.500f to 0.010f, 0.600f to 0.052f, 0.720f to 0.080f, 0.850f to 0.088f, 0.918f to 0.112f, 0.930f to 0.190f, 0.928f to 0.340f, 0.908f to 0.500f,
    0.856f to 0.660f, 0.760f to 0.805f, 0.640f to 0.915f, 0.500f to 0.988f, 0.360f to 0.915f, 0.240f to 0.805f, 0.144f to 0.660f, 0.092f to 0.500f,
    0.072f to 0.340f, 0.070f to 0.190f, 0.082f to 0.112f, 0.150f to 0.088f, 0.280f to 0.080f, 0.400f to 0.052f,
    steps = 5, closed = true,
)

private val shieldReaches: FloatArray by lazy {
    FloatArray(64) { k ->
        var d = 0.2f
        val ax = cos(k * TAU / 64f)
        val ay = 0.9f * sin(k * TAU / 64f)
        while (d < 0.8f && shieldOutline.contains(0.5f + ax * d, 0.5f + ay * d)) d += 0.01f
        d
    }
}

/** Distance from the middle to the shield, for a direction in turns. */
internal fun shieldReach(turn: Float): Float = shieldReaches[(turn * 64f).toInt() and 63]

/** The protected head: a rim of light and a honeycomb field in front of it. */
internal fun shieldedHeadShape(): Picture = Picture(
    buildList {
        addAll(smallHeadDots(0.66f))
        val rim = Dot(0f, 0f, Tone.GREEN, move = Move.FLOW, swing = 1f, z = 0.02f)
        val cx = 0.5f
        val cy = 0.47f
        for ((inset, look) in listOf(0f to rim.copy(size = 1.15f), 0.013f to rim.copy(tone = Tone.SHINE, size = 0.8f), 0.030f to rim.copy(size = 0.7f, shade = 0.45f, z = 0.05f))) {
            shieldOutline.walk(0.0060f + inset * 0.15f) { x, y, along ->
                add(look.copy(x = x + (cx - x) * inset * 2.2f, y = y + (cy - y) * inset * 2.2f, phase = along * 2f))
            }
        }
        // honeycomb, bulging towards the viewer and brightest near the rim
        val cell = 0.040f
        for (row in -1..18) for (col in -1..15) {
            val hx = (col + if (row % 2 == 0) 0f else 0.5f) * cell * 1.732f
            val hy = row * cell * 1.5f
            for (side in 0 until 3) {
                val a = (side / 6f + 1f / 12f) * TAU
                val b = a + TAU / 6f
                for (k in 0 until 5) {
                    val x = hx + cell * (cos(a) + (cos(b) - cos(a)) * k / 5f)
                    val y = hy + cell * (sin(a) + (sin(b) - sin(a)) * k / 5f)
                    if (!shieldOutline.contains(x, y)) continue
                    val near = shieldOutline.distance(x, y)
                    if (near < 0.034f || near > 0.17f) continue
                    val glow = 0.50f - near * 2.5f
                    add(Dot(x, y, Tone.GREEN, shade = glow.coerceAtLeast(0.10f), size = 0.62f, z = 0.05f + near * 0.35f, move = Move.TWINKLE, phase = row * 0.37f + col * 0.23f, swing = 0.75f))
                }
            }
        }
    },
    "shield",
    smallNerves(0.66f),
)

// ---------------------------------------------------------------- screen time

private const val BAR_FLOOR = 0.90f
private const val BAR_ROW = 0.0118f
private val barWobble = floatArrayOf(0.92f, 1.04f, 0.86f, 1.08f, 0.96f, 1.02f, 0.90f)

private fun barHeight(hours: Float, day: Int) = (hours / 12f).coerceIn(0.05f, 1f) * 0.70f * barWobble[day]

/** Height of the cap line for [hours] a day, for placing a label beside it. */
internal fun capLine(hours: Float): Float = BAR_FLOOR - (hours / 12f).coerceIn(0.05f, 1f) * 0.70f * 1.10f

/**
 * Seven days of phone time as dotted columns, a full column being 12 hours. With [capHours] the
 * columns come down to it, and the hours above it lift off as light.
 */
internal fun barsShape(hours: Float, capHours: Float?): Picture = Picture(
    buildList {
        val random = Random(8)
        repeat(7) { day ->
            val left = 0.0795f + day * 0.128f
            val rows = (barHeight(hours, day) / BAR_ROW).roundToInt().coerceAtLeast(3)
            val kept = if (capHours == null) rows else minOf(rows, (barHeight(capHours, day) / BAR_ROW).roundToInt().coerceAtLeast(2))
            for (row in 0 until rows) for (col in 0 until 6) {
                val fromTop = kept - 1 - row
                // the top row is narrower, for a rounded end
                val pinch = if (fromTop == 0) 0.72f else 1f
                val x = left + 0.0305f + (col - 2.5f) * 0.0122f * pinch
                val y = BAR_FLOOR - 0.014f - row * BAR_ROW
                val lift = random.nextFloat()
                val drift = random.nextFloat()
                if (row < kept) {
                    val side = 0.52f + 0.48f * col / 5f
                    add(
                        Dot(
                            x, y, if (capHours == null) Tone.INK else Tone.GREEN, shade = side * (0.60f + 0.40f * row / rows), size = 0.95f, z = 0.02f + col * 0.004f,
                            move = Move.FLOW, phase = row / 62f + day * 0.09f, swing = 0.6f,
                        ),
                    )
                } else {
                    add(
                        Dot(
                            x + (drift - 0.5f) * 0.16f, y - 0.10f * lift, Tone.SHINE, shade = 0.20f + 0.30f * lift, size = 0.45f + 0.3f * lift, z = 0.12f * drift,
                            move = if (lift > 0.45f) Move.RISE else Move.TWINKLE, phase = drift, swing = if (lift > 0.45f) 0.16f else 0.9f,
                        ),
                    )
                }
            }
            // reflection in the floor
            for (row in 0 until 4) for (col in 0 until 6) {
                put(left + 0.0305f + (col - 2.5f) * 0.0122f, BAR_FLOOR + 0.016f + row * 0.0125f, Dot(0f, 0f, if (capHours == null) Tone.INK else Tone.GREEN, shade = 0.26f - row * 0.06f, size = 0.8f))
            }
        }
        line(0.03f, BAR_FLOOR, 0.97f, BAR_FLOOR, Dot(0f, 0f, shade = 0.9f))
        for (k in 1..4) line(0.04f, BAR_FLOOR - k * 0.175f, 0.96f, BAR_FLOOR - k * 0.175f, Dot(0f, 0f, Tone.GHOST, size = 0.6f, z = -0.04f), 0.0185f)
        // the cap itself
        val y = capLine(capHours ?: hours)
        for (k in 0 until 96) put(0.03f + k * 0.94f / 95f, y, Dot(0f, 0f, if (capHours == null) Tone.NONE else Tone.SHINE, size = 0.8f, z = 0.05f, move = Move.FLOW, phase = k / 95f, swing = 1f))
    },
    "bars",
)

// ---------------------------------------------------------------- apps and locks

private const val APPS = 8
private const val APP_RING = 0.375f
private const val SMALL_LOCK = 150

/** Generic app glyphs as solid shapes in a square from -1 to 1. */
private fun glyph(index: Int, u: Float, v: Float): Boolean {
    fun box(l: Float, t: Float, r: Float, b: Float) = u in l..r && v in t..b
    val d = hypot(u, v)
    return when (index) {
        0 -> u > -0.55f && abs(v) < 0.78f - (u + 0.55f) * 0.58f // play
        1 -> (box(-0.9f, -0.5f, 0.9f, 0.7f) || box(-0.35f, -0.75f, 0.35f, -0.45f)) && (hypot(u, v - 0.08f) !in 0.28f..0.47f) // camera
        2 -> (box(-0.9f, -0.7f, 0.9f, 0.35f) || (v in 0.35f..0.85f && u > -0.6f && u < -0.6f + (0.85f - v))) && hypot(u, v + 0.17f) > 0.15f && hypot(abs(u) - 0.48f, v + 0.17f) > 0.15f // chat
        3 -> (hypot(u + 0.52f, v) < 0.48f || hypot(u - 0.52f, v) < 0.48f || box(-0.5f, -0.42f, 0.5f, 0.22f)) && !(abs(u + 0.5f) < 0.10f && abs(v) < 0.28f) && !(abs(v) < 0.10f && abs(u + 0.5f) < 0.28f) && hypot(u - 0.52f, v) > 0.16f // gamepad
        4 -> box(-0.85f, -0.2f, 0.85f, 0.8f) || (v in -0.72f..-0.32f && abs(u) < 0.88f && ((u + v * 0.6f + 4f) / 0.44f).toInt() % 2 == 0) // clapperboard
        5 -> (v in -0.3f..0.85f && abs(u) < 0.62f + (v + 0.3f) * 0.18f) || (v < -0.3f && hypot(u, v + 0.3f) in 0.26f..0.48f) // bag
        6 -> v < 0.8f && (hypot(u + 0.42f, v + 0.28f) < 0.47f || hypot(u - 0.42f, v + 0.28f) < 0.47f || (v > -0.2f && abs(u) < 0.86f - (v + 0.1f) * 0.98f)) // heart
        else -> d < 0.88f && d > 0.70f || d < 0.88f && (abs(v) < 0.09f || abs(u) < 0.09f || abs(hypot(u * 2.1f, v) - 0.8f) < 0.10f) // globe
    }
}

/** Exactly [n] dots shaped as a padlock, lit from the right; [ajar] lifts the shackle clear. */
private fun padlock(cx: Float, cy: Float, size: Float, n: Int, ajar: Boolean): List<Dot> = buildList {
    val shackle = n / 4
    for (i in 0 until shackle) {
        val t = (i / 3) / ((shackle - 1) / 3).toFloat()
        val r = size * (0.27f + 0.045f * (i % 3))
        // up one leg, over the top and down the other
        val leg = 0.22f
        val (ux, uy) = when {
            t < leg -> -r to size * 0.20f * (1f - t / leg)
            t > 1f - leg -> r to size * 0.20f * (1f - (1f - t) / leg)
            else -> PI_F.let { p -> val a = p + p * (t - leg) / (1f - 2f * leg); r * cos(a) to r * sin(a) }
        }
        val lift = if (ajar) size * 0.20f else 0f
        add(Dot(cx + ux, cy - size * 0.30f + uy - lift, Tone.GREEN, shade = 0.62f + 0.38f * (i % 3) / 2f, size = 0.95f, z = 0.05f))
    }
    // an evenly spread sequence of points, skipping the keyhole and the corners
    var k = 0
    while (this.size < n) {
        k++
        val u = (k * 0.7548777f) % 1f
        val v = (k * 0.5698403f) % 1f
        val x = (u - 0.5f) * 1.0f
        val y = (v - 0.5f) * 0.76f
        val keyhole = hypot(x, y + 0.06f) < 0.095f || (abs(x) < 0.042f + (y + 0.03f) * 0.12f && y in -0.05f..0.17f)
        val corner = hypot((abs(x) - 0.42f).coerceAtLeast(0f), (abs(y) - 0.30f).coerceAtLeast(0f)) > 0.08f
        if (keyhole || corner) continue
        val edge = abs(x) > 0.455f || abs(y) > 0.335f
        add(
            Dot(
                cx + x * size, cy + size * 0.18f + y * size, if (edge) Tone.SHINE else Tone.GREEN,
                shade = if (edge) 1f else (0.58f + 0.30f * x - 0.38f * y).coerceIn(0.34f, 1f), size = 0.95f, z = 0.05f,
            ),
        )
    }
}

/** Apps circling a padlock: first it hangs open, then it snaps shut, then every app gets its own. */
internal fun lockShape(beat: Int): Picture = Picture(
    buildList {
        val locked = beat == 2
        fun appX(i: Int) = 0.5f + APP_RING * cos(i * TAU / APPS - PI_F / 2f)
        fun appY(i: Int) = 0.5f + APP_RING * sin(i * TAU / APPS - PI_F / 2f)
        for (i in 0 until APPS) {
            val x = appX(i)
            val y = appY(i)
            // everything on an app circles with it
            val ride = Dot(0f, 0f, if (locked) Tone.GHOST else Tone.INK, move = Move.ORBIT, phase = (i / APPS.toFloat() + 0.75f) % 1f, swing = APP_RING, z = 0.02f)
            roundedBox(x - 0.082f, y - 0.082f, x + 0.082f, y + 0.082f, 0.030f).walk(0.0068f) { px, py, _ -> put(px, py, ride) }
            fill(x - 0.055f, y - 0.055f, x + 0.055f, y + 0.055f, 0.0069f, ride.copy(size = 0.74f), { px, _ -> 0.74f + (px - x) * 4.5f }) { px, py -> glyph(i, px / 0.055f - 1f, py / 0.055f - 1f) }
            // a chain from the lock to the app
            for (k in 0 until 15) {
                val t = 0.36f + 0.38f * k / 14f
                val link = Dot(0f, 0f, Tone.GREEN, shade = 0.9f, size = if (k % 2 == 0) 0.95f else 0.6f, move = Move.ORBIT, phase = ride.phase, swing = APP_RING * t)
                when (beat) {
                    1 -> put(0.5f + (x - 0.5f) * t, 0.5f + (y - 0.5f) * t, link)
                    else -> put(0.5f + (x - 0.5f) * if (locked) 0.8f else 0.12f, 0.5f + (y - 0.5f) * if (locked) 0.8f else 0.12f, link.copy(tone = Tone.NONE))
                }
            }
        }
        // The big lock breaks into eight pieces, each flying to the app it is nearest.
        val big = padlock(0.5f, 0.5f, 0.215f, SMALL_LOCK * APPS, ajar = beat == 0)
        val still = padlock(0.5f, 0.5f, 0.215f, SMALL_LOCK * APPS, ajar = false)
        val pieces = still.indices.sortedBy { (kotlin.math.atan2(still[it].y - 0.5f, still[it].x - 0.5f) / TAU + 1.25f + 0.5f / APPS) % 1f }
        val place = IntArray(pieces.size)
        pieces.forEachIndexed { rank, dot -> place[dot] = rank }
        val small = (0 until APPS).map { i -> padlock(appX(i) + 0.052f, appY(i) + 0.050f, 0.090f, SMALL_LOCK, ajar = false) }
        big.forEachIndexed { i, dot ->
            val app = place[i] / SMALL_LOCK
            add(
                if (locked) {
                    small[app][place[i] % SMALL_LOCK].copy(size = 0.60f, z = 0.09f, move = Move.ORBIT, phase = (app / APPS.toFloat() + 0.75f) % 1f, swing = APP_RING)
                } else {
                    dot.copy(size = 0.88f, move = Move.BOB, swing = 0.005f)
                },
            )
        }
        // what is left in the middle: a calm, breathing light
        for (k in 0 until 200) {
            val r = 0.155f * sqrt((k + 0.5f) / 200f)
            put(
                0.5f + r * cos(k * GOLDEN), 0.5f + r * sin(k * GOLDEN),
                Dot(0f, 0f, if (locked) Tone.SHINE else Tone.NONE, shade = 0.75f - r * 3.6f, size = 0.8f, move = Move.TWINKLE, phase = -r * 9f, swing = 0.8f),
            )
        }
    },
    "locks",
)
