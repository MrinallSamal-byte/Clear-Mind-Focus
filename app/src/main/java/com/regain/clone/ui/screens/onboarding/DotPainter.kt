package com.regain.clone.ui.screens.onboarding

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.os.Build

private fun spriteSheet(): Bitmap {
    val sprites = Sprite.entries
    val wide = SPRITE_PX * sprites.size
    val pixels = IntArray(wide * SPRITE_PX)
    for (sprite in sprites) for (y in 0 until SPRITE_PX) for (x in 0 until SPRITE_PX) {
        val alpha = spriteAlpha(sprite, (x + 0.5f) / SPRITE_PX * 2f - 1f, (y + 0.5f) / SPRITE_PX * 2f - 1f)
        pixels[y * wide + sprite.ordinal * SPRITE_PX + x] = (alpha * 255f).toInt() shl 24 or 0xFFFFFF
    }
    return Bitmap.createBitmap(pixels, wide, SPRITE_PX, Bitmap.Config.ARGB_8888)
}

/**
 * Draws [Quads]. From Android 10 the whole list is one textured mesh, which costs the GPU a single
 * draw call however many dots there are; before that meshes are not hardware accelerated, so dots
 * are grouped by colour and size and drawn as points, without glows.
 */
internal class DotPainter {
    private val mesh = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    private val sheet = Paint(Paint.FILTER_BITMAP_FLAG).apply { shader = BitmapShader(spriteSheet(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    private val corners = ShortArray(MAX_DOTS * 6) { i -> (i / 6 * 4 + CORNER[i % 6]).toShort() }

    /** [additive] light brightens what is under it, which only works on a dark background. */
    fun draw(canvas: Canvas, quads: Quads, additive: Boolean) {
        val n = quads.count
        if (n == 0) return
        if (mesh) {
            sheet.xfermode = if (additive) add else null
            canvas.drawVertices(
                Canvas.VertexMode.TRIANGLES, n * 8, quads.xy, 0, quads.uv, 0, quads.argb, 0, corners, 0, n * 6, sheet,
            )
        } else {
            drawPoints(canvas, quads)
        }
    }

    private val point by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    }
    private val heads by lazy { IntArray(1 shl 14) { -1 } }
    private val used by lazy { IntArray(MAX_DOTS) }
    private val next by lazy { IntArray(MAX_DOTS) }
    private val points by lazy { FloatArray(MAX_DOTS * 2) }

    private fun drawPoints(canvas: Canvas, quads: Quads) {
        var widest = 0f
        for (i in 0 until quads.count) widest = maxOf(widest, quads.radius[i])
        if (widest == 0f) return
        var groups = 0
        for (i in 0 until quads.count) {
            val radius = quads.radius[i]
            if (radius == 0f) continue
            val c = quads.argb[i * 4]
            val key = (c ushr 29 shl 11) or (c shr 21 and 7 shl 8) or (c shr 13 and 7 shl 5) or (c shr 5 and 7 shl 2) or (radius / widest * 3.99f).toInt()
            if (heads[key] < 0) used[groups++] = key
            next[i] = heads[key]
            heads[key] = i
        }
        for (g in 0 until groups) {
            var i = heads[used[g]]
            heads[used[g]] = -1
            point.color = quads.argb[i * 4]
            point.strokeWidth = quads.radius[i] * 2f
            var n = 0
            while (i >= 0) {
                points[n++] = (quads.xy[i * 8] + quads.xy[i * 8 + 4]) / 2f
                points[n++] = (quads.xy[i * 8 + 1] + quads.xy[i * 8 + 5]) / 2f
                i = next[i]
            }
            canvas.drawPoints(points, 0, n, point)
        }
    }

    private companion object {
        val CORNER = intArrayOf(0, 1, 2, 0, 2, 3)
    }
}
