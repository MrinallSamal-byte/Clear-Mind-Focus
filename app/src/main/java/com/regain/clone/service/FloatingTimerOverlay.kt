package com.regain.clone.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.toColorInt
import com.regain.clone.MainActivity
import java.lang.ref.WeakReference
import kotlin.math.abs

/**
 * Real Android SYSTEM_ALERT_WINDOW floating timer pill + optional desaturated grayscale dim overlay.
 * Always uses applicationContext + WeakReferences to avoid Activity/Service context leaks.
 */
object FloatingTimerOverlay {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var bubbleRef: WeakReference<View>? = null
    private var bubbleTextRef: WeakReference<TextView>? = null
    private var bubbleSubRef: WeakReference<TextView>? = null
    private var grayscaleRef: WeakReference<View>? = null

    @SuppressLint("ClickableViewAccessibility")
    fun showOrUpdateBubble(context: Context, timeText: String, label: String, accentHex: Int = 0xFF4FD69C.toInt()) {
        val appCtx = context.applicationContext
        if (!Settings.canDrawOverlays(appCtx)) return
        mainHandler.post {
            val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
            val existing = bubbleRef?.get()
            if (existing != null && existing.isAttachedToWindow) {
                bubbleTextRef?.get()?.text = timeText
                bubbleSubRef?.get()?.text = label
                return@post
            }

            val container = LinearLayout(appCtx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(36, 18, 36, 18)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 56f
                    setColor("#F217181B".toColorInt())
                    setStroke(2, "#FF27292E".toColorInt())
                }
            }
            val tvTime = TextView(appCtx).apply {
                text = timeText
                setTextColor(accentHex)
                textSize = 15f
                paint.isFakeBoldText = true
            }
            val tvSub = TextView(appCtx).apply {
                text = label
                setTextColor("#B0B4BB".toColorInt())
                textSize = 11f
                maxLines = 1
            }
            container.addView(tvTime)
            container.addView(tvSub)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = 24
                y = 220
            }

            var initialX = 0
            var initialY = 0
            var downX = 0f
            var downY = 0f
            var moved = false

            container.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        downX = event.rawX
                        downY = event.rawY
                        moved = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (downX - event.rawX).toInt()
                        val dy = (event.rawY - downY).toInt()
                        if (abs(dx) > 8 || abs(dy) > 8) moved = true
                        params.x = (initialX + dx).coerceAtLeast(0)
                        params.y = (initialY + dy).coerceAtLeast(0)
                        runCatching { wm.updateViewLayout(container, params) }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            val open = Intent(appCtx, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                            runCatching { appCtx.startActivity(open) }
                        }
                        true
                    }
                    else -> false
                }
            }

            if (runCatching { wm.addView(container, params) }.isSuccess) {
                bubbleRef = WeakReference(container)
                bubbleTextRef = WeakReference(tvTime)
                bubbleSubRef = WeakReference(tvSub)
            }
        }
    }

    fun hideBubble(context: Context) {
        val appCtx = context.applicationContext
        mainHandler.post {
            val view = bubbleRef?.get()
            if (view != null) {
                val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                runCatching { wm?.removeView(view) }
            }
            bubbleRef = null
            bubbleTextRef = null
            bubbleSubRef = null
        }
    }

    fun setGrayscaleDimOverlay(context: Context, enabled: Boolean, strength: Float = 0.65f) {
        val appCtx = context.applicationContext
        mainHandler.post {
            val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
            val existing = grayscaleRef?.get()
            if (!enabled || !Settings.canDrawOverlays(appCtx)) {
                if (existing != null) {
                    runCatching { wm.removeView(existing) }
                }
                grayscaleRef = null
                return@post
            }
            val alpha = (strength.coerceIn(0.15f, 0.85f) * 145).toInt()
            val color = Color.argb(alpha, 28, 30, 34)
            if (existing != null && existing.isAttachedToWindow) {
                existing.setBackgroundColor(color)
                return@post
            }
            val tint = View(appCtx).apply { setBackgroundColor(color) }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            )
            if (runCatching { wm.addView(tint, params) }.isSuccess) {
                grayscaleRef = WeakReference(tint)
            }
        }
    }
}
