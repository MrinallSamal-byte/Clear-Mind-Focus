package com.regain.clone.ui.screens.onboarding

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sqrt

/** Pictures in the sprite sheet. [reach] is the sprite's half-width relative to the dot it shows. */
internal enum class Sprite(val reach: Float) {
    /** A crisp dot with a soft halo. */
    GLOWING(2.5f),

    /** A crisp dot alone, for light backgrounds. */
    PLAIN(1.3f),
    SOFT(1f),
    STAR(1f),
}

internal const val SPRITE_PX = 32

/** Opacity of a sprite at [u], [v], each running from -1 to 1 across it. */
internal fun spriteAlpha(sprite: Sprite, u: Float, v: Float): Float {
    val d = hypot(u, v)
    val fade = (1f - d).coerceAtLeast(0f)
    fun disc(radius: Float) = ((radius + 0.05f - d) / 0.1f).coerceIn(0f, 1f)
    return when (sprite) {
        Sprite.GLOWING -> maxOf(disc(1f / sprite.reach), 0.42f * fade * fade)
        Sprite.PLAIN -> disc(1f / sprite.reach)
        Sprite.SOFT -> fade * fade * (3f - 2f * fade)
        Sprite.STAR -> {
            fun arm(along: Float, across: Float) =
                (1f - abs(along)).coerceAtLeast(0f).let { it * it } * exp(-across * across * 90f)
            (arm(u, v) + arm(v, u) + exp(-d * d * 28f)).coerceAtMost(1f)
        }
    }
}

/**
 * A growing list of textured quads drawn in a single call. The arrays are allocated once and
 * refilled every frame; quads past [capacity] are dropped.
 */
internal class Quads(private val capacity: Int) {
    val xy = FloatArray(capacity * 8)
    val uv = FloatArray(capacity * 8)
    val argb = IntArray(capacity * 4)

    /** Dot radius of each quad, or 0 for glows; only the pre-Android 10 fallback needs it. */
    val radius = FloatArray(capacity)
    var count = 0
        private set

    fun clear() {
        count = 0
    }

    /** [radius] is that of the dot itself; the quad is larger by the sprite's reach. */
    fun dot(x: Float, y: Float, radius: Float, sprite: Sprite, color: Int) {
        if (count == capacity) return
        val r = radius * sprite.reach
        val p = count * 8
        xy[p] = x - r
        xy[p + 1] = y - r
        xy[p + 2] = x + r
        xy[p + 3] = y - r
        xy[p + 4] = x + r
        xy[p + 5] = y + r
        xy[p + 6] = x - r
        xy[p + 7] = y + r
        val left = sprite.ordinal * SPRITE_PX + 0.5f
        val right = left + SPRITE_PX - 1f
        uv[p] = left
        uv[p + 1] = 0.5f
        uv[p + 2] = right
        uv[p + 3] = 0.5f
        uv[p + 4] = right
        uv[p + 5] = SPRITE_PX - 0.5f
        uv[p + 6] = left
        uv[p + 7] = SPRITE_PX - 0.5f
        val c = count * 4
        argb[c] = color
        argb[c + 1] = color
        argb[c + 2] = color
        argb[c + 3] = color
        this.radius[count] = if (sprite.ordinal < Sprite.SOFT.ordinal) radius else 0f
        count++
    }

    /** A streak of light, bright at the head and fading to nothing at the tail. */
    fun streak(headX: Float, headY: Float, tailX: Float, tailY: Float, width: Float, color: Int) {
        if (count == capacity) return
        val dx = headX - tailX
        val dy = headY - tailY
        val length = sqrt(dx * dx + dy * dy)
        if (length < 0.5f) return
        val nx = -dy / length * width
        val ny = dx / length * width
        val p = count * 8
        xy[p] = headX + nx
        xy[p + 1] = headY + ny
        xy[p + 2] = tailX + nx
        xy[p + 3] = tailY + ny
        xy[p + 4] = tailX - nx
        xy[p + 5] = tailY - ny
        xy[p + 6] = headX - nx
        xy[p + 7] = headY - ny
        // from the middle of the soft sprite out to its edge
        val left = (Sprite.SOFT.ordinal + 0.5f) * SPRITE_PX
        val right = (Sprite.SOFT.ordinal + 1f) * SPRITE_PX - 0.5f
        uv[p] = left
        uv[p + 1] = 0.5f
        uv[p + 2] = right
        uv[p + 3] = 0.5f
        uv[p + 4] = right
        uv[p + 5] = SPRITE_PX - 0.5f
        uv[p + 6] = left
        uv[p + 7] = SPRITE_PX - 0.5f
        val c = count * 4
        argb[c] = color
        argb[c + 1] = color and 0xFFFFFF
        argb[c + 2] = color and 0xFFFFFF
        argb[c + 3] = color
        radius[count] = 0f
        count++
    }
}
