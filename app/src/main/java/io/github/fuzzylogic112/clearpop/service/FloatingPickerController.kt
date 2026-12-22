package io.github.fuzzylogic112.clearpop.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import io.github.fuzzylogic112.clearpop.core.model.CustomMatchMode
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import io.github.fuzzylogic112.clearpop.core.model.UiNodeSnapshot
import io.github.fuzzylogic112.clearpop.core.model.WindowSnapshot
import java.util.UUID
import kotlin.math.abs

/**
 * Optional floating capture orb ("指哪拦哪").
 * Shown only when user explicitly grants overlay permission and turns on the floating picker.
 */
class FloatingPickerController(
    private val context: Context,
    private val onRequestSnapshot: () -> WindowSnapshot?,
    private val onRuleCaptured: (CustomRule) -> Unit,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var orbView: View? = null
    private var overlayView: View? = null

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (orbView != null) return
        val density = context.resources.displayMetrics.density
        val sizePx = (48 * density).toInt()

        val orb = TextView(context).apply {
            text = "捕"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC0071E3"))
                setStroke((1.5f * density).toInt(), Color.parseColor("#CCFFFFFF"))
            }
            elevation = 8 * density
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (context.resources.displayMetrics.widthPixels - sizePx - (14 * density).toInt()).coerceAtLeast(0)
            y = (context.resources.displayMetrics.heightPixels * 0.42f).toInt()
        }

        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        orb.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        moved = true
                        params.x = startX + dx
                        params.y = startY + dy
                        runCatching { windowManager.updateViewLayout(orb, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        openCaptureOverlay()
                    }
                    true
                }

                else -> false
            }
        }

        runCatching {
            windowManager.addView(orb, params)
            orbView = orb
        }
    }

    fun hide() {
        dismissOverlay()
        orbView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        orbView = null
    }

    private fun openCaptureOverlay() {
        if (overlayView != null) return
        val snapshot = onRequestSnapshot()
        if (snapshot == null || snapshot.packageName == context.packageName) {
            Toast.makeText(context, "请先切到有弹窗的目标 App 再点采集球", Toast.LENGTH_SHORT).show()
            return
        }

        val maxBoxW = (snapshot.screenWidth.coerceAtLeast(1) * 0.85f).toInt()
        val maxBoxH = (snapshot.screenHeight.coerceAtLeast(1) * 0.72f).toInt()
        val clickableNodes = snapshot.nodes.filter {
            it.visibleToUser &&
                it.enabled &&
                it.bounds.isValid &&
                it.bounds.width <= maxBoxW &&
                it.bounds.height <= maxBoxH &&
                (it.clickable || !it.viewIdResourceName.isNullOrBlank())
        }

        val pickerCanvas = PickerOverlayView(
            context = context,
            snapshot = snapshot,
            candidates = clickableNodes,
            onPicked = { rule ->
                dismissOverlay()
                onRuleCaptured(rule)
            },
            onCancel = { dismissOverlay() },
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )

        runCatching {
            windowManager.addView(pickerCanvas, params)
            overlayView = pickerCanvas
        }
    }

    private fun dismissOverlay() {
        overlayView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        overlayView = null
    }

    private class PickerOverlayView(
        context: Context,
        private val snapshot: WindowSnapshot,
        private val candidates: List<UiNodeSnapshot>,
        private val onPicked: (CustomRule) -> Unit,
        private val onCancel: () -> Unit,
    ) : View(context) {
        private val density = context.resources.displayMetrics.density
        private val scrimPaint = Paint().apply { color = Color.parseColor("#5508121E") }
        private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
            color = Color.parseColor("#DD38BDF8")
        }
        private val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6141923")
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f * density
            textAlign = Paint.Align.CENTER
        }
        private val bannerRect = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
            for (node in candidates) {
                val b = node.bounds
                canvas.drawRoundRect(
                    b.left.toFloat(),
                    b.top.toFloat(),
                    b.right.toFloat(),
                    b.bottom.toFloat(),
                    8f * density,
                    8f * density,
                    boxPaint,
                )
            }
            val topY = 48f * density
            bannerRect.set(20f * density, topY, width - 20f * density, topY + 52f * density)
            canvas.drawRoundRect(bannerRect, 26f * density, 26f * density, bannerPaint)
            canvas.drawText(
                "轻点想关闭的广告按钮自动生成规则 · 点此横幅取消",
                width / 2f,
                bannerRect.centerY() + 5f * density,
                textPaint,
            )
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action != MotionEvent.ACTION_UP) return true
            val tx = event.rawX
            val ty = event.rawY
            if (bannerRect.contains(tx, ty)) {
                onCancel()
                return true
            }

            // Pick smallest bounding candidate node containing tap point
            val hit = candidates
                .filter { b ->
                    tx >= b.bounds.left && tx <= b.bounds.right &&
                        ty >= b.bounds.top && ty <= b.bounds.bottom
                }
                .minByOrNull { it.bounds.width.toLong() * it.bounds.height.toLong() }

            val rule = buildRuleFromPick(snapshot, hit, tx, ty)
            onPicked(rule)
            return true
        }

        private fun buildRuleFromPick(
            win: WindowSnapshot,
            node: UiNodeSnapshot?,
            tapX: Float,
            tapY: Float,
        ): CustomRule {
            val shortApp = win.packageName.substringAfterLast('.')
            val activityTag = win.activityClassName?.substringAfterLast('.')?.takeIf { it.isNotBlank() }
            val id = "cap-${UUID.randomUUID().toString().take(8)}"
            val now = System.currentTimeMillis()

            if (node != null && !node.viewIdResourceName.isNullOrBlank()) {
                val entry = node.viewIdResourceName.substringAfterLast('/')
                return CustomRule(
                    id = id,
                    name = "$shortApp · #$entry",
                    packageName = win.packageName,
                    activityKeyword = activityTag,
                    matchMode = CustomMatchMode.VIEW_ID,
                    viewId = node.viewIdResourceName,
                    createdAtMs = now,
                )
            }

            val label = node?.text?.trim()?.takeIf { it.isNotEmpty() && it.length <= 12 }
                ?: node?.contentDescription?.trim()?.takeIf { it.isNotEmpty() && it.length <= 12 }
            if (label != null) {
                return CustomRule(
                    id = id,
                    name = "$shortApp · $label",
                    packageName = win.packageName,
                    activityKeyword = activityTag,
                    matchMode = CustomMatchMode.KEYWORD,
                    keyword = label,
                    maxTextLength = (label.length + 4).coerceAtMost(24),
                    createdAtMs = now,
                )
            }

            val xr = (tapX / win.screenWidth.coerceAtLeast(1)).coerceIn(0.01f, 0.99f)
            val yr = (tapY / win.screenHeight.coerceAtLeast(1)).coerceIn(0.01f, 0.99f)
            return CustomRule(
                id = id,
                name = "$shortApp · 坐标(${(xr * 100).toInt()}%,${(yr * 100).toInt()}%)",
                packageName = win.packageName,
                activityKeyword = activityTag,
                matchMode = CustomMatchMode.RELATIVE_POINT,
                xRatio = xr,
                yRatio = yr,
                createdAtMs = now,
            )
        }
    }
}
