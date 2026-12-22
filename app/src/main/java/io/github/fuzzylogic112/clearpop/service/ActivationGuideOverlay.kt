package io.github.fuzzylogic112.clearpop.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Non-blocking top guide pill shown briefly over System Settings (only when overlay permission
 * is already granted) so users immediately know where to tap to enable ClearPop.
 * Auto-dismisses on tap, after timeout, or the moment ClearPopAccessibilityService connects.
 */
object ActivationGuideOverlay {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentView: View? = null
    private var currentWm: WindowManager? = null
    private var autoHideRunnable: Runnable? = null

    fun showIfPermitted(context: Context, title: String, subtitle: String, durationMs: Long = 14_000L): Boolean {
        val appCtx = context.applicationContext
        if (!Settings.canDrawOverlays(appCtx)) return false

        mainHandler.post {
            dismissInternal()
            val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
            val density = appCtx.resources.displayMetrics.density
            fun dp(v: Int): Int = (v * density).toInt()

            val container = LinearLayout(appCtx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(12), dp(16), dp(12))
                background = GradientDrawable().apply {
                    setColor(Color.argb(242, 14, 24, 42))
                    cornerRadius = dp(18).toFloat()
                    setStroke(dp(1), Color.argb(120, 96, 175, 255))
                }
                elevation = dp(10).toFloat()
            }

            val titleView = TextView(appCtx).apply {
                text = title
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                paint.isFakeBoldText = true
            }
            val subView = TextView(appCtx).apply {
                text = "$subtitle（轻点此横幅隐藏）"
                setTextColor(Color.argb(220, 214, 232, 255))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(0, dp(3), 0, 0)
            }
            container.addView(titleView)
            container.addView(subView)
            container.setOnClickListener { dismiss() }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(44)
            }

            // Wrap in outer padded frame so banner has horizontal breathing room
            val frame = LinearLayout(appCtx).apply {
                setPadding(dp(14), 0, dp(14), 0)
                addView(
                    container,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ),
                )
            }

            runCatching {
                wm.addView(frame, params)
                currentWm = wm
                currentView = frame
                val hideTask = Runnable { dismissInternal() }
                autoHideRunnable = hideTask
                mainHandler.postDelayed(hideTask, durationMs)
            }
        }
        return true
    }

    fun dismiss() {
        mainHandler.post { dismissInternal() }
    }

    private fun dismissInternal() {
        autoHideRunnable?.let { mainHandler.removeCallbacks(it) }
        autoHideRunnable = null
        val view = currentView
        val wm = currentWm
        currentView = null
        currentWm = null
        if (view != null && wm != null) {
            runCatching { wm.removeViewImmediate(view) }
        }
    }
}
