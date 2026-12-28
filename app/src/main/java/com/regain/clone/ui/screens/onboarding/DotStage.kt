package com.regain.clone.ui.screens.onboarding

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Most particles alive at once. */
internal const val MAX_DOTS = 7800

/** How particles travel from their old place to the new one. */
internal enum class Flight { STREAM, SETTLE, DROP, BOUNCE, SPRING }

/** The order in which particles set off. */
internal enum class Sweep { DOWN, UP, RIGHT, INWARD, TOGETHER }

/** A shock wave through the dots from a point, throwing off [sparks]. */
internal class Ripple(
    val atMs: Long,
    val x: Float,
    val y: Float,
    val strength: Float = 1f,
    val sparks: Int = 0,
    val tone: Tone = Tone.SHINE,
    val shake: Float = 0f,
)

/** Which parts of a picture's [Picture.nerves] carry sparks. */
internal enum class SparkZone { EVERYWHERE, UNHARMED, HARMED, UNREACHED, REACHED }

internal class Sparks(val count: Int, val tone: Tone, val zone: SparkZone = SparkZone.EVERYWHERE, val speed: Float = 1f)

/** Beads of light drifting along a gentle curve between two points. */
internal class Stream(val fromX: Float, val fromY: Float, val toX: Float, val toY: Float, val tone: Tone, val atMs: Long = 0L)

/** One picture, with its words and camera, held from [atMs] after the scene opens. */
internal class Beat(
    val atMs: Long,
    val picture: Picture,
    val labels: List<Label> = emptyList(),
    val zoom: Float = 1f,
    val lookX: Float = 0.5f,
    val lookY: Float = 0.5f,
    val flight: Flight = Flight.STREAM,
    val sweep: Sweep = Sweep.DOWN,
    val flightMs: Int = 1500,
    val ripples: List<Ripple> = emptyList(),
    val sparks: List<Sparks> = emptyList(),
    val streams: List<Stream> = emptyList(),
    /** Distractions bounce off the shield. */
    val underSiege: Boolean = false,
)

/** A picture flattened into plain arrays, which is all the per-frame loop touches. */
internal class Picture(
    dots: List<Dot>,
    /** Pictures of one family list the same dots in the same order, so dot n flies to dot n. */
    val family: String,
    /** Paths that sparks run along. */
    val nerves: List<Nerve> = emptyList(),
) {
    val size = minOf(dots.size, MAX_DOTS)
    val x = FloatArray(size) { dots[it].x }
    val y = FloatArray(size) { dots[it].y }
    val z = FloatArray(size) { dots[it].z }
    val shade = FloatArray(size) { dots[it].shade }
    val litShade = FloatArray(size) { dots[it].litShade ?: dots[it].shade }
    val width = FloatArray(size) { dots[it].size }
    val tone = IntArray(size) { dots[it].tone.ordinal }
    val lit = IntArray(size) { dots[it].lit.ordinal }
    val order = IntArray(size) { dots[it].order }
    val move = Array(size) { dots[it].move }
    val moveWhen = Array(size) { dots[it].moveWhen }
    val phase = FloatArray(size) { dots[it].phase }
    val swing = FloatArray(size) { dots[it].swing }

    /** Dots from one end of a space-filling curve to the other: neighbours stay neighbours. */
    val ranked: IntArray = LongArray(size) { rankKey(x[it], y[it], it) }.let { keys ->
        keys.sort()
        IntArray(size) { (keys[it] and 0xFFFFFFFFL).toInt() }
    }
}

/** A path for sparks, with the reveal step at which damage reaches each point (or -1). */
internal class Nerve(val x: FloatArray, val y: FloatArray, val z: FloatArray, val order: IntArray)

private fun rankKey(x: Float, y: Float, index: Int): Long {
    // position along a Hilbert curve on a 128 x 128 grid that also covers a margin
    var gx = ((x + 0.25f) * 85f).toInt().coerceIn(0, 127)
    var gy = ((y + 0.25f) * 85f).toInt().coerceIn(0, 127)
    var place = 0L
    var side = 64
    while (side > 0) {
        val right = gx and side != 0
        val low = gy and side != 0
        place += side.toLong() * side * (if (right) (if (low) 2 else 3) else if (low) 1 else 0)
        if (!low) {
            if (right) {
                gx = 127 - gx
                gy = 127 - gy
            }
            val swap = gx
            gx = gy
            gy = swap
        }
        side /= 2
    }
    return place shl 32 or index.toLong()
}

private const val WAVES = 4096
private val SINE = FloatArray(WAVES) { sin(2.0 * PI * it / WAVES).toFloat() }

/** Sine of a number of turns, from a table: called tens of thousands of times a frame. */
private fun wave(turns: Float): Float = SINE[(turns * WAVES).toInt() and (WAVES - 1)]

private fun fraction(v: Float): Float = v - floor(v)

/** A passing glint: a quick rise, then a long tail. */
private fun glint(t: Float): Float = if (t < 0.18f) t / 0.18f else (1f - t) / 0.82f

/** Repeatable noise from 0 to 1. */
private fun noise(n: Int): Float {
    var h = n * 374761393 + 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0xFFFF) / 65536f
}

private const val EASE_STEPS = 256

private fun easeTable(curve: (Float) -> Float) = FloatArray(EASE_STEPS + 2) { curve(minOf(1f, it / EASE_STEPS.toFloat())) }

/** One curve per [Flight]. */
private val EASES = arrayOf(
    easeTable { t -> if (t < 0.5f) 4f * t * t * t else 1f - (2f - 2f * t) * (2f - 2f * t) * (2f - 2f * t) / 2f },
    easeTable { t -> t * t * (3f - 2f * t) },
    easeTable { t -> t * t },
    easeTable { t ->
        when {
            t < 0.45f -> (t / 0.45f) * (t / 0.45f)
            t < 0.78f -> 1f - 0.16f * (1f - ((t - 0.615f) / 0.165f).let { it * it })
            else -> 1f - 0.04f * (1f - ((t - 0.89f) / 0.11f).let { it * it })
        }
    },
    easeTable { t -> (1f - exp(-6.5f * t) * kotlin.math.cos(9.5f * t)) + t * t * t * t * t * exp(-6.5f) * kotlin.math.cos(9.5f) },
)

private fun ease(table: FloatArray, t: Float): Float {
    if (t <= 0f) return 0f
    if (t >= 1f) return 1f
    val at = t * EASE_STEPS
    val i = at.toInt()
    return table[i] + (table[i + 1] - table[i]) * (at - i)
}

/**
 * Runs a scene: flies the particles between pictures, keeps them alive once they arrive, moves the
 * camera and adds the light effects. [advance] is called once a frame, then [compose] fills
 * [glow], [dots] and [sparkle], to be drawn in that order. Nothing is allocated after start-up.
 */
internal class DotStage {
    val glow = Quads(6200)
    val dots = Quads(MAX_DOTS)
    val sparkle = Quads(1600)

    private var scene: Scene? = null
    private var picture: Picture? = null
    private var started = 0L
    private var time = 0f
    private var sceneStart = 0f
    private var beatStart = 0f

    /** Index of the beat on show, and whether Continue may appear. */
    var beat = -1
        private set
    var settled = false
        private set

    // particle state: where each one was, is, and the bend of its path
    private var live = 0
    private var goal = IntArray(MAX_DOTS)
    private val fromX = FloatArray(MAX_DOTS)
    private val fromY = FloatArray(MAX_DOTS)
    private val fromAlpha = FloatArray(MAX_DOTS)
    private val fromWidth = FloatArray(MAX_DOTS)
    private val fromInk = IntArray(MAX_DOTS)
    private val bendX = FloatArray(MAX_DOTS)
    private val bendY = FloatArray(MAX_DOTS)
    private val wait = FloatArray(MAX_DOTS)
    private val nowX = FloatArray(MAX_DOTS)
    private val nowY = FloatArray(MAX_DOTS)
    private val nowAlpha = FloatArray(MAX_DOTS)
    private val nowWidth = FloatArray(MAX_DOTS)
    private val nowInk = IntArray(MAX_DOTS)
    private val sorted = LongArray(MAX_DOTS)

    // the same before a dot's own movement is added, and whether that movement carries on unbroken
    private val restX = FloatArray(MAX_DOTS)
    private val restY = FloatArray(MAX_DOTS)
    private val restAlpha = FloatArray(MAX_DOTS)
    private val steady = BooleanArray(MAX_DOTS)

    // tone colours, 0..255 per channel and 0..1 alpha
    private val red = FloatArray(Tone.entries.size)
    private val green = FloatArray(Tone.entries.size)
    private val blue = FloatArray(Tone.entries.size)
    private val opacity = FloatArray(Tone.entries.size)

    private var zoom = 1f
    private var zoomSpeed = 0f
    private var lookX = 0.5f
    private var lookXSpeed = 0f
    private var lookY = 0.5f
    private var lookYSpeed = 0f

    private var touching = false
    private var touchX = 0f
    private var touchY = 0f
    private var push = 0f
    private var pushSpeed = 0f

    /** Falls when frames keep arriving late; below 1, trails and bloom are left out. */
    private var headroom = 1f
    private var frameGap = 1f / 60f

    fun setTone(tone: Tone, argb: Int) {
        val i = tone.ordinal
        opacity[i] = (argb ushr 24) / 255f
        red[i] = (argb shr 16 and 255).toFloat()
        green[i] = (argb shr 8 and 255).toFloat()
        blue[i] = (argb and 255).toFloat()
    }

    fun touch(x: Float, y: Float) {
        touching = true
        touchX = x
        touchY = y
    }

    fun release() {
        touching = false
    }

    fun play(next: Scene) {
        if (scene === next) return
        scene = next
        sceneStart = time
        beat = -1
        settled = false
    }

    fun advance(nanos: Long) {
        // Counted from the first frame: seconds since boot would be too coarse for a Float.
        if (started == 0L) started = nanos
        val next = (nanos - started) / 1_000_000_000f
        val gap = next - time
        val dt = gap.coerceIn(0f, 0.034f)
        time = next
        if (gap < 0.1f) frameGap += (gap - frameGap) * 0.05f
        if (frameGap > 0.0215f) headroom = maxOf(0f, headroom - 0.02f) else if (frameGap < 0.0185f) headroom = minOf(1f, headroom + 0.004f)

        val now = scene ?: return
        val elapsed = sinceScene()
        while (beat < now.beats.lastIndex && elapsed >= now.beats[beat + 1].atMs / 1000f) aimAt(now.beats[++beat])
        settled = elapsed * 1000f >= now.settledMs

        val shot = now.beats[maxOf(beat, 0)]
        val stiffness = 15f
        val drag = 2f * sqrt(stiffness)
        // Two half steps keep the springs steady when a frame is late.
        repeat(2) {
            val h = dt / 2f
            zoomSpeed += ((shot.zoom - zoom) * stiffness - zoomSpeed * drag) * h
            zoom += zoomSpeed * h
            lookXSpeed += ((shot.lookX - lookX) * stiffness - lookXSpeed * drag) * h
            lookX += lookXSpeed * h
            lookYSpeed += ((shot.lookY - lookY) * stiffness - lookYSpeed * drag) * h
            lookY += lookYSpeed * h
            pushSpeed += (((if (touching) 1f else 0f) - push) * 190f - pushSpeed * 13f) * h
            push += pushSpeed * h
        }
    }

    private fun sinceScene() = time - sceneStart

    /** How far the scene's reveal has got, in order steps. */
    private fun revealed(): Float {
        val now = scene ?: return 0f
        if (now.reveal <= 0) return 0f
        val p = ((sinceScene() * 1000f - now.revealAtMs) / now.revealMs).coerceIn(0f, 1f)
        return p * (now.reveal + frontOf(now))
    }

    private fun frontOf(now: Scene) = maxOf(3f, now.reveal * 0.07f)

    private fun aimAt(next: Beat) {
        val to = next.picture
        val from = picture
        beatStart = time
        if (from != null && from.family == to.family && from.size == to.size) {
            // Same dots, new places: anything that has not moved stays exactly where it is.
            for (i in 0 until to.size) {
                val same = from.move[i] == to.move[i] && from.phase[i] == to.phase[i] && from.swing[i] == to.swing[i] && from.moveWhen[i] == to.moveWhen[i]
                steady[i] = same
                fromX[i] = if (same) restX[i] else nowX[i]
                fromY[i] = if (same) restY[i] else nowY[i]
                fromAlpha[i] = if (same) restAlpha[i] else nowAlpha[i]
                fromWidth[i] = nowWidth[i]
                fromInk[i] = nowInk[i]
                goal[i] = i
            }
            live = to.size
        } else {
            regroup(to)
        }
        picture = to

        val streaming = next.flight == Flight.STREAM
        for (i in 0 until live) {
            val g = goal[i]
            val dx = to.x[g] - fromX[i]
            val dy = to.y[g] - fromY[i]
            val far = sqrt(dx * dx + dy * dy)
            val dice = noise(i)
            val lead = when (next.sweep) {
                Sweep.DOWN -> 0.45f * fromY[i] + 0.55f * to.y[g]
                Sweep.UP -> 1f - 0.45f * fromY[i] - 0.55f * to.y[g]
                Sweep.RIGHT -> 0.4f * fromX[i] + 0.6f * to.x[g]
                Sweep.INWARD -> 1f - hypot(to.x[g] - 0.5f, to.y[g] - 0.5f) * 1.5f
                Sweep.TOGETHER -> 0f
            }.coerceIn(0f, 1f)
            wait[i] = when {
                // what falls, falls in one piece
                next.flight == Flight.DROP || next.flight == Flight.BOUNCE -> dice * 0.012f
                next.sweep == Sweep.TOGETHER -> dice * 0.10f
                else -> lead * 0.38f + dice * 0.14f
            }
            if (streaming) {
                // The bend varies smoothly over the picture, so neighbours travel as one ribbon.
                val turn = wave(fromX[i] * 0.9f + to.y[g] * 0.5f + 0.1f) * 0.34f + wave(fromY[i] * 1.3f - 0.2f) * 0.18f + (dice - 0.5f) * 0.16f
                bendX[i] = -dy * turn * 2f + (noise(i + 9000) - 0.5f) * 0.16f * far
                bendY[i] = dx * turn * 2f + (noise(i + 18000) - 0.5f) * 0.16f * far
            } else if (next.flight == Flight.SETTLE) {
                // Things that open or lift swing over the top.
                bendX[i] = 0f
                bendY[i] = -abs(dx) * 0.55f
            } else {
                bendX[i] = 0f
                bendY[i] = 0f
            }
        }
    }

    /** Shares the visible particles out over a different picture, near ones going together. */
    private fun regroup(to: Picture) {
        steady.fill(false)
        var seen = 0
        for (i in 0 until live) if (nowAlpha[i] > 0.03f) sorted[seen++] = rankKey(nowX[i], nowY[i], i)
        java.util.Arrays.sort(sorted, 0, seen)
        val total = minOf(maxOf(to.size, seen), MAX_DOTS)
        var spare = to.size
        var last = -1
        for (rank in 0 until total) {
            val g = to.ranked[(rank.toLong() * to.size / total).toInt()]
            val slot = if (g != last) g else spare++
            last = g
            goal[slot] = g
            if (seen == 0) {
                // The very first picture gathers from loose dust.
                fromX[slot] = to.x[g] + (noise(slot) - 0.5f) * 1.1f
                fromY[slot] = to.y[g] + (noise(slot + 5000) - 0.5f) * 1.1f
                fromAlpha[slot] = 0f
                fromWidth[slot] = 0.5f
                fromInk[slot] = 0
            } else {
                val s = (sorted[(rank.toLong() * seen / total).toInt()] and 0xFFFFFFFFL).toInt()
                fromX[slot] = nowX[s]
                fromY[slot] = nowY[s]
                fromAlpha[slot] = nowAlpha[s]
                fromWidth[slot] = nowWidth[s]
                fromInk[slot] = nowInk[s]
            }
        }
        live = spare
    }

    // values shared by the steps of one frame
    private var side = 0f
    private var yaw = 0f
    private var pitch = 0f
    private var shakeX = 0f
    private var shakeY = 0f

    private fun screenX(x: Float, z: Float) = ((x + z * yaw - lookX) * zoom + 0.5f + shakeX) * side
    private fun screenY(y: Float, z: Float) = ((y + z * pitch - lookY) * zoom + 0.5f + shakeY) * side

    private fun ink(tone: Tone, alpha: Float): Int = ink(tone.ordinal, alpha)
    private fun ink(tone: Int, alpha: Float): Int =
        ((alpha * opacity[tone]).coerceIn(0f, 1f) * 255f).toInt() shl 24 or
            (red[tone].toInt() shl 16) or (green[tone].toInt() shl 8) or blue[tone].toInt()

    /** Lays out this frame for a picture [side] pixels across. */
    fun compose(side: Float, light: Boolean) {
        glow.clear()
        dots.clear()
        sparkle.clear()
        val now = scene ?: return
        val pic = picture ?: return
        if (beat < 0 || side <= 0f) return
        val shot = now.beats[beat]
        this.side = side
        yaw = 0.17f * wave(time * 0.075f)
        pitch = 0.08f * wave(time * 0.058f + 0.2f)
        val beatMs = (time - beatStart) * 1000f
        shakeX = 0f
        shakeY = 0f
        for (n in shot.ripples.indices) {
            val r = shot.ripples[n]
            val age = (beatMs - r.atMs) / 1000f
            if (r.shake > 0f && age in 0f..0.7f) {
                val jolt = r.shake * exp(-7f * age)
                shakeX += jolt * wave(age * 7f)
                shakeY += jolt * wave(age * 8.5f + 0.25f)
            }
        }

        val revealed = revealed()
        drawDots(pic, shot, beatMs, revealed, frontOf(now), light)
        for (i in shot.ripples.indices) drawBurst(shot.ripples[i], (beatMs - shot.ripples[i].atMs) / 1000f)
        for (i in shot.sparks.indices) drawSparks(shot.sparks[i], pic, revealed, i * 97, beatMs)
        for (i in shot.streams.indices) drawStream(shot.streams[i], beatMs, i)
        if (shot.underSiege) drawSiege(beatMs)
        drawMotes(now.hopeful)
    }

    private fun drawDots(pic: Picture, shot: Beat, beatMs: Float, revealed: Float, front: Float, light: Boolean) {
        val progress = beatMs / shot.flightMs
        val table = EASES[shot.flight.ordinal]
        val span = if (shot.sweep == Sweep.TOGETHER) 0.90f else 0.48f
        val rich = headroom > 0.5f
        val sprite = if (light) Sprite.PLAIN else Sprite.GLOWING
        val unit = side * 0.0037f * sqrt(zoom)
        val none = Tone.NONE.ordinal
        val inkTone = Tone.INK.ordinal
        val flash = Tone.EMBER.ordinal
        val shine = Tone.SHINE.ordinal
        val redTone = Tone.RED.ordinal
        val bloomAlpha = if (light) 0.05f else 0.13f
        val reach = side * 0.17f
        val t60 = time

        for (i in 0 until live) {
            val g = goal[i]
            val order = pic.order[g]
            val change = if (order < 0) 0f else ((revealed - order) / front).coerceIn(0f, 1f)

            // colour, brightness and size once in place
            var tone = pic.tone[g]
            val lit = pic.lit[g]
            var alpha = if (tone == none) 0f else pic.shade[g]
            var width = pic.width[g]
            var r: Float
            var gr: Float
            var b: Float
            if (change > 0f) {
                val litAlpha = if (lit == none) 0f else pic.litShade[g]
                alpha += (litAlpha - alpha) * change
                // the front of a spreading change flashes
                val heat = change * (1f - change) * 4f
                val hot = if (lit == redTone) flash else shine
                val a = if (tone == none) lit else tone
                val z = if (lit == none) tone else lit
                r = red[a] + (red[z] - red[a]) * change
                gr = green[a] + (green[z] - green[a]) * change
                b = blue[a] + (blue[z] - blue[a]) * change
                r += (red[hot] - r) * heat
                gr += (green[hot] - gr) * heat
                b += (blue[hot] - b) * heat
                alpha += (1f - alpha) * heat * 0.8f
                width *= 1f + 0.55f * heat
                alpha *= opacity[a] + (opacity[z] - opacity[a]) * change
                tone = z
            } else {
                r = red[tone]
                gr = green[tone]
                b = blue[tone]
                alpha *= opacity[tone]
            }

            // where it is on its flight
            var x = pic.x[g]
            var y = pic.y[g]
            var arrived = 1f
            val local = (progress - wait[i]) / span
            if (local < 1f) {
                val t = ease(table, local)
                arrived = local.coerceAtLeast(0f)
                val u = 1f - t
                val hump = 2f * u * t
                x = fromX[i] * u + x * t + bendX[i] * hump
                y = fromY[i] * u + y * t + bendY[i] * hump
                val ghost = i >= pic.size
                val end = if (ghost) 0f else alpha
                alpha = fromAlpha[i] + (end - fromAlpha[i]) * arrived
                width = fromWidth[i] + (width - fromWidth[i]) * arrived
                if (fromAlpha[i] > 0.03f) {
                    val old = fromInk[i]
                    val o = 1f - arrived
                    r = r * arrived + (old shr 16 and 255) * o
                    gr = gr * arrived + (old shr 8 and 255) * o
                    b = b * arrived + (old and 255) * o
                }
                if (local > 0f && rich && i and 1 == 0) {
                    val back = ease(table, local - 0.13f)
                    val v = 1f - back
                    val hill = 2f * v * back
                    val tailX = fromX[i] * v + pic.x[g] * back + bendX[i] * hill
                    val tailY = fromY[i] * v + pic.y[g] * back + bendY[i] * hill
                    if (abs(tailX - x) + abs(tailY - y) > 0.012f && alpha > 0.05f) {
                        glow.streak(
                            screenX(x, 0f), screenY(y, 0f), screenX(tailX, 0f), screenY(tailY, 0f), unit * 1.5f,
                            pack(alpha * 0.5f, r, gr, b),
                        )
                    }
                }
            } else if (i >= pic.size) {
                nowAlpha[i] = 0f
                continue
            }

            restX[i] = x
            restY[i] = y
            restAlpha[i] = minOf(alpha, 1f)

            // life after arrival
            val awake = if (steady[i]) 1f else arrived
            val held = when (pic.moveWhen[g]) {
                When.ALWAYS -> awake
                When.ONCE_LIT -> awake * change
                When.UNTIL_LIT -> awake * (1f - change)
            }
            val phase = pic.phase[g]
            val swing = pic.swing[g]
            if (held > 0f) when (pic.move[g]) {
                Move.STILL -> {
                    x += 0.0009f * held * wave(t60 * 0.31f + i * 0.137f)
                    y += 0.0009f * held * wave(t60 * 0.27f + i * 0.211f)
                }
                Move.BOB -> y += swing * held * wave(t60 * 0.33f + phase)
                Move.RISE -> {
                    val f = fraction(t60 * 0.26f + phase)
                    y -= swing * f * held
                    x += 0.014f * held * wave(f * 1.4f + phase * 3f)
                    alpha *= 1f - held + held * 4f * f * (1f - f)
                }
                Move.DRIP -> {
                    val f = fraction(t60 * 0.36f + phase)
                    y += swing * f * f * held
                    alpha *= 1f - held * f
                }
                Move.TWINKLE -> alpha *= 1f - held * swing * (0.5f + 0.5f * wave(t60 * 0.45f + phase))
                Move.FLOW -> {
                    val near = glint(fraction(t60 * 0.24f - phase) * 6f)
                    if (near > 0f && alpha > 0.02f) {
                        val lift = near * near * held * swing
                        alpha += lift * 0.9f
                        width *= 1f + 0.45f * lift
                        r += (red[shine] - r) * lift * 0.8f
                        gr += (green[shine] - gr) * lift * 0.8f
                        b += (blue[shine] - b) * lift * 0.8f
                    }
                }
                Move.CRACK -> {
                    val near = glint(fraction(t60 * 0.55f - phase) * 4f)
                    alpha *= 0.72f + 0.28f * wave(t60 * 0.9f + phase * 1.7f)
                    if (near > 0f && alpha > 0.02f) {
                        val lift = near * held
                        alpha += lift
                        width *= 1f + 0.5f * lift
                        r += (red[flash] - r) * lift
                        gr += (green[flash] - gr) * lift
                        b += (blue[flash] - b) * lift
                    }
                    x += 0.0022f * held * wave(t60 * 2.9f + phase * 5f)
                }
                Move.ORBIT -> {
                    val turned = phase + t60 * 0.012f
                    x += swing * held * (wave(turned + 0.25f) - wave(phase + 0.25f))
                    y += swing * held * (wave(turned) - wave(phase))
                }
                Move.SCROLL -> {
                    val f = fraction(t60 * 0.42f + phase)
                    y -= swing * f * held
                    alpha *= 1f - held + held * minOf(1f, f * 8f, (1f - f) * 8f)
                }
                Move.SWAY -> x += swing * held * wave(t60 * 0.42f + phase)
            }

            // shock waves
            for (n in shot.ripples.indices) {
                val rip = shot.ripples[n]
                val age = (beatMs - rip.atMs) / 1000f
                if (age <= 0f || age > 1.4f) continue
                val dx = x - rip.x
                val dy = y - rip.y
                val away = sqrt(dx * dx + dy * dy)
                val off = (away - age * 0.95f) / 0.13f
                if (off > -1f && off < 1f) {
                    val crest = (1f - off * off) * exp(-1.7f * age) * rip.strength
                    if (away > 0.001f) {
                        x += dx / away * crest * 0.035f
                        y += dy / away * crest * 0.035f
                    }
                    if (alpha > 0.03f) alpha += crest * 0.6f
                    width *= 1f + crest * 0.5f
                }
            }

            nowX[i] = x
            nowY[i] = y
            nowAlpha[i] = minOf(alpha, 1f)
            nowWidth[i] = width
            nowInk[i] = pack(0f, r, gr, b)
            if (alpha < 0.03f) continue

            // depth, camera and the edges of the stage
            val z = pic.z[g] * arrived
            if (tone != inkTone && z != 0f) alpha *= 1f + z * 0.5f
            var sx = screenX(x, z)
            var sy = screenY(y, z)
            if (sy > side * 1.02f) alpha *= (1f - (sy / side - 1.02f) / 0.09f).coerceAtLeast(0f)
            if (alpha < 0.03f) continue
            if (push > 0.001f || push < -0.001f) {
                val dx = sx - touchX
                val dy = sy - touchY
                val gap = dx * dx + dy * dy
                if (gap < reach * reach && gap > 0.25f) {
                    val distance = sqrt(gap)
                    val shove = (reach - distance) * push * 0.55f / distance
                    sx += dx * shove
                    sy += dy * shove
                }
            }
            val radius = unit * width * (1f + z)
            dots.dot(sx, sy, radius, sprite, pack(alpha, r, gr, b))
            if (rich && i % 9 == 0 && alpha > 0.45f) glow.dot(sx, sy, radius * 7f, Sprite.SOFT, pack(alpha * bloomAlpha, r, gr, b))
        }
    }

    private fun pack(alpha: Float, r: Float, g: Float, b: Float): Int =
        (minOf(alpha, 1f) * 255f).toInt() shl 24 or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()

    /** Sparks thrown out where something lands, snaps shut or breaks. */
    private fun drawBurst(ripple: Ripple, age: Float) {
        if (age <= 0f || age > 1.1f) return
        val fade = 1f - age / 1.1f
        if (ripple.strength > 0f && age < 0.35f) {
            val bang = 1f - age / 0.35f
            glow.dot(screenX(ripple.x, 0f), screenY(ripple.y, 0f), side * (0.10f + 0.5f * age), Sprite.SOFT, ink(ripple.tone, 0.5f * bang * ripple.strength))
        }
        for (k in 0 until ripple.sparks) {
            val seed = k * 31 + (ripple.x * 977f).toInt()
            val turn = noise(seed)
            val speed = 0.16f + 0.34f * noise(seed + 1)
            val slow = (1f - exp(-2.6f * age)) / 2.6f
            val vx = wave(turn + 0.25f) * speed
            val vy = wave(turn) * speed - 0.10f
            val x = ripple.x + vx * slow * 1.6f
            val y = ripple.y + vy * slow * 1.6f + 0.22f * age * age
            val sx = screenX(x, 0f)
            val sy = screenY(y, 0f)
            val spread = 0.035f * (0.3f + fade)
            sparkle.streak(sx, sy, sx - vx * spread * side, sy - (vy + 0.44f * age) * spread * side, side * 0.004f, ink(ripple.tone, fade * 0.8f))
            sparkle.dot(sx, sy, side * 0.010f * (0.4f + fade), if (k % 3 == 0) Sprite.STAR else Sprite.SOFT, ink(ripple.tone, fade))
        }
    }

    /** Signals running along the folds; each ends in a small flash. */
    private fun drawSparks(sparks: Sparks, pic: Picture, revealed: Float, seed: Int, beatMs: Float) {
        if (pic.nerves.isEmpty()) return
        val entrance = if (beat > 0) 1f else ((beatMs - 700f) / 600f).coerceIn(0f, 1f)
        if (entrance == 0f) return
        val settledReveal = scene?.reveal == 0
        for (k in 0 until sparks.count) {
            val lane = seed + k
            val beatAt = time * sparks.speed * (0.45f + 0.35f * noise(lane)) + noise(lane + 500)
            val lap = floor(beatAt)
            val nerve = pic.nerves[(noise(lane * 53 + lap.toInt() * 7) * pic.nerves.size).toInt()]
            val steps = nerve.x.size - 1
            val along = (beatAt - lap) * 1.25f
            val head = minOf(along, 1f) * steps
            val ending = ((along - 1f) / 0.25f).coerceIn(0f, 1f)
            val at = head.toInt().coerceIn(0, steps)
            val order = nerve.order[at]
            val open = when (sparks.zone) {
                SparkZone.EVERYWHERE -> true
                SparkZone.UNHARMED -> order < 0
                SparkZone.UNREACHED -> order < 0 || revealed < order
                SparkZone.REACHED -> order < 0 || revealed >= order
                SparkZone.HARMED -> order >= 0 && (settledReveal || revealed >= order)
            }
            if (!open) continue
            val power = entrance * minOf(1f, along * 6f) * (1f - ending)
            val z = nerve.z[at]
            var hx = 0f
            var hy = 0f
            for (j in 0..5) {
                val s = (head - j * 1.6f).coerceAtLeast(0f)
                val low = s.toInt().coerceAtMost(steps)
                val high = minOf(low + 1, steps)
                val part = s - low
                val sx = screenX(nerve.x[low] + (nerve.x[high] - nerve.x[low]) * part, z)
                val sy = screenY(nerve.y[low] + (nerve.y[high] - nerve.y[low]) * part, z)
                if (j == 0) {
                    glow.dot(sx, sy, side * 0.034f * zoom, Sprite.SOFT, ink(sparks.tone, 0.42f * power))
                    sparkle.dot(sx, sy, side * (0.016f + 0.030f * ending) * zoom, Sprite.STAR, ink(Tone.SHINE, entrance * minOf(1f, along * 6f) * (1f - ending * ending)))
                } else {
                    sparkle.streak(hx, hy, sx, sy, side * 0.0052f * zoom, ink(sparks.tone, power * (1f - j / 6.5f)))
                }
                hx = sx
                hy = sy
            }
        }
    }

    private fun drawStream(stream: Stream, beatMs: Float, index: Int) {
        val entrance = ((beatMs - stream.atMs) / 500f).coerceIn(0f, 1f)
        if (entrance == 0f) return
        val dx = stream.toX - stream.fromX
        val dy = stream.toY - stream.fromY
        val bend = if (index % 2 == 0) 0.22f else -0.22f
        for (k in 0 until 9) {
            val f = fraction(time * 0.30f + k / 9f + index * 0.17f)
            val hump = 2f * f * (1f - f) * bend
            val wobble = 0.010f * wave(f * 1.5f + k * 0.37f)
            val x = stream.fromX + dx * f - dy * hump + wobble
            val y = stream.fromY + dy * f + dx * hump + wobble
            val power = entrance * 4f * f * (1f - f)
            val sx = screenX(x, 0.05f)
            val sy = screenY(y, 0.05f)
            sparkle.streak(sx, sy, sx - dx * side * 0.05f, sy - dy * side * 0.05f, side * 0.0045f, ink(stream.tone, power * 0.6f))
            sparkle.dot(sx, sy, side * 0.0036f, Sprite.GLOWING, ink(stream.tone, power))
        }
    }

    /** Red sparks fly at the shield from all sides and glance off it. */
    private fun drawSiege(beatMs: Float) {
        val entrance = ((beatMs - 1500f) / 500f).coerceIn(0f, 1f)
        if (entrance == 0f) return
        for (k in 0 until 7) {
            val clock = time * 0.42f + k / 7f
            val lap = floor(clock).toInt()
            val f = clock - lap
            val turn = noise(k * 41 + lap * 17)
            val ax = wave(turn + 0.25f)
            val ay = wave(turn) * 0.9f
            // distance from the middle to the shield in this direction
            val wall = shieldReach(turn)
            val hit = 0.62f
            val sx: Float
            val sy: Float
            val power: Float
            if (f < hit) {
                val d = wall + (hit - f) * 0.62f
                sx = screenX(0.5f + ax * d, 0.1f)
                sy = screenY(0.5f + ay * d, 0.1f)
                power = minOf(1f, f * 6f) * entrance
                sparkle.streak(sx, sy, sx + ax * side * 0.075f, sy + ay * side * 0.075f, side * 0.0065f, ink(Tone.RED, power * 0.8f))
                sparkle.dot(sx, sy, side * 0.0052f, Sprite.GLOWING, ink(Tone.RED, power))
            } else {
                val since = (f - hit) / (1f - hit)
                val fade = (1f - since) * entrance
                val px = 0.5f + ax * wall
                val py = 0.5f + ay * wall
                glow.dot(screenX(px, 0.1f), screenY(py, 0.1f), side * (0.05f + 0.13f * since), Sprite.SOFT, ink(Tone.GREEN, fade * fade * 0.7f))
                for (n in 0 until 6) {
                    val out = turn + (n - 2.5f) * 0.075f
                    val d = since * (0.05f + 0.05f * noise(n + k * 11))
                    sparkle.dot(
                        screenX(px + wave(out + 0.25f) * d, 0.1f), screenY(py + wave(out) * d, 0.1f),
                        side * 0.0085f, Sprite.STAR, ink(if (n % 2 == 0) Tone.SHINE else Tone.RED, fade),
                    )
                }
            }
        }
    }

    /** Dust in the air: drifting up in hopeful scenes and sinking in the others. */
    private fun drawMotes(hopeful: Boolean) {
        val way = if (hopeful) -1f else 1f
        for (k in 0 until 34) {
            val near = noise(k + 300)
            val f = fraction(noise(k + 100) + way * time * (0.010f + 0.022f * near))
            val x = noise(k + 200) * 1.24f - 0.12f + 0.02f * wave(time * 0.05f + near)
            val y = f * 1.3f - 0.15f
            val alpha = (0.10f + 0.22f * near) * minOf(1f, f * 6f, (1f - f) * 6f) * (0.7f + 0.3f * wave(time * 0.2f + near * 7f))
            glow.dot(screenX(x, near * 0.3f), y * side, side * (0.004f + 0.009f * near), Sprite.SOFT, ink(Tone.ACCENT, alpha))
        }
    }
}
