package com.regain.clone.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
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

        canvas.drawColor(0xFF0E0F11.toInt())

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF17181B.toInt() }
        val mainCard = RectF(72f, 140f, w - 72f, h - 140f)
        canvas.drawRoundRect(mainCard, 48f, 48f, cardPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF4FD69C.toInt()
            textSize = 40f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        canvas.drawText("REGAIN · WEEKLY FOCUS WRAP", 132f, 250f, titlePaint)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF1F2F4.toInt()
            textSize = 68f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        canvas.drawText(userName.take(22), 132f, 345f, namePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF80858E.toInt()
            textSize = 36f
        }
        canvas.drawText("$leagueName League · Top Subject: ${topSubject.take(18)}", 132f, 405f, subPaint)

        // Hero score box
        val scoreRect = RectF(132f, 470f, w - 132f, 690f)
        canvas.drawRoundRect(scoreRect, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF212327.toInt() })
        val bigScore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF4FD69C.toInt()
            textSize = 112f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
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
            color = 0xFFF1F2F4.toInt()
            textSize = 54f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        stats.forEach { (lbl, valStr) ->
            canvas.drawText(lbl, 140f, y, subPaint)
            canvas.drawText(valStr, 140f, y + 62f, statValPaint)
            y += 140f
        }

        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF80858E.toInt()
            textSize = 30f
        }
        canvas.drawText("100% On-Device · Zero Accessibility · Regain Studio", 140f, h - 190f, footPaint)
        return bmp
    }
}
