package com.regain.clone.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface

/**
 * Generates an offline dark studio Focus Wrap PNG card ready to share with friends or study groups.
 */
object ShareCardGenerator {

    fun generateWeeklyWrapCard(
        userName: String,
        focusScore: Int,
        weekFocusMinutes: Int,
        streakDays: Int,
        blocksSaved: Int,
        leagueName: String,
        topSubject: String,
    ): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xFF0A0E14.toInt(), 0xFF102029.toInt(), 0xFF091614.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle emerald glow orb
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                w * 0.8f, h * 0.2f, 440f,
                0x3522E58B, Color.TRANSPARENT, Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(w * 0.8f, h * 0.2f, 440f, glow)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC121A24.toInt() }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x5522E58B
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val mainCard = RectF(72f, 140f, w - 72f, h - 140f)
        canvas.drawRoundRect(mainCard, 56f, 56f, cardPaint)
        canvas.drawRoundRect(mainCard, 56f, 56f, strokePaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF22E58B.toInt()
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("REGAIN · WEEKLY FOCUS WRAP", 132f, 250f, titlePaint)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF3F7FB.toInt()
            textSize = 68f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(userName.take(22), 132f, 345f, namePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF8A9BB0.toInt()
            textSize = 36f
        }
        canvas.drawText("$leagueName League · Top Subject: ${topSubject.take(18)}", 132f, 405f, subPaint)

        // Hero score box
        val scoreRect = RectF(132f, 470f, w - 132f, 690f)
        canvas.drawRoundRect(scoreRect, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2222E58B })
        val bigScore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF22E58B.toInt()
            textSize = 112f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("$focusScore", 180f, 610f, bigScore)
        canvas.drawText("DAILY FOCUS", 420f, 565f, titlePaint)
        canvas.drawText("SCORE / 100", 420f, 620f, subPaint)

        val stats = listOf(
            "Focus Time (7d)" to TimeFormatters.formatDurationShort(weekFocusMinutes),
            "Current Streak" to "${streakDays} days",
            "Distractions Blocked" to "$blocksSaved times",
        )
        var y = 800f
        val statValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF3F7FB.toInt()
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        stats.forEach { (lbl, valStr) ->
            canvas.drawText(lbl, 140f, y, subPaint)
            canvas.drawText(valStr, 140f, y + 62f, statValPaint)
            y += 140f
        }

        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF6B7C93.toInt()
            textSize = 30f
        }
        canvas.drawText("100% On-Device · Zero Accessibility · Regain Studio", 140f, h - 190f, footPaint)
        return bmp
    }
}
