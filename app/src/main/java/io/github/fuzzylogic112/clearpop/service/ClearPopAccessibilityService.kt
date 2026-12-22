package io.github.fuzzylogic112.clearpop.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import io.github.fuzzylogic112.clearpop.ClearPopApp
import io.github.fuzzylogic112.clearpop.MainActivity
import io.github.fuzzylogic112.clearpop.core.engine.PopupRuleEngine
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import io.github.fuzzylogic112.clearpop.core.model.EngineSettings
import io.github.fuzzylogic112.clearpop.core.model.HitLogEntry
import io.github.fuzzylogic112.clearpop.core.model.MatchAction
import io.github.fuzzylogic112.clearpop.core.model.WindowSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ClearPopAccessibilityService : AccessibilityService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val engine = PopupRuleEngine()

    @Volatile
    private var currentSettings: EngineSettings = EngineSettings()

    @Volatile
    private var currentCustomRules: List<CustomRule> = emptyList()

    @Volatile
    private var currentPackage: String = ""

    @Volatile
    private var currentActivity: String? = null

    private var lastContentScanMs: Long = 0L
    private var floatingPicker: FloatingPickerController? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isServiceConnected.value = true
        ActivationGuideOverlay.dismiss()

        mainHandler.post {
            Toast.makeText(
                applicationContext,
                "静屏已开启守护 ✓",
                Toast.LENGTH_SHORT,
            ).show()
            if (AccessibilityActivator.consumePendingAutoReturn()) {
                runCatching {
                    startActivity(
                        Intent(this, MainActivity::class.java).apply {
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
                            )
                        },
                    )
                }
            }
        }

        val repo = (application as ClearPopApp).repository
        serviceScope.launch {
            repo.settingsFlow.collect { settings ->
                currentSettings = settings
                mainHandler.post { syncFloatingPicker(settings) }
            }
        }
        serviceScope.launch {
            repo.customRulesFlow.collect { rules ->
                currentCustomRules = rules
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventPkg = event.packageName?.toString().orEmpty()
        if (eventPkg.isNotBlank()) {
            currentPackage = eventPkg
        }

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val cls = event.className?.toString()
            if (!cls.isNullOrBlank() && !cls.startsWith("android.widget.") && !cls.startsWith("android.view.")) {
                currentActivity = cls
            }
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            val now = System.currentTimeMillis()
            if (now - lastContentScanMs < CONTENT_SCAN_THROTTLE_MS) return
            lastContentScanMs = now
        }

        val settings = currentSettings
        val nowMs = System.currentTimeMillis()
        if (!settings.masterEnabled || settings.isPausedAt(nowMs)) return

        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString()?.takeIf { it.isNotBlank() } ?: currentPackage
        if (pkg.isBlank()) return

        val metrics = resources.displayMetrics
        val mapped = NodeSnapshotMapper.map(
            root = root,
            packageName = pkg,
            activityClassName = currentActivity,
            screenWidth = metrics.widthPixels,
            screenHeight = metrics.heightPixels,
            nowMs = nowMs,
        )

        val decision = engine.evaluate(
            window = mapped.snapshot,
            settings = settings,
            customRules = currentCustomRules,
            nowMs = nowMs,
        ) ?: return

        val executedType = when (val action = decision.action) {
            is MatchAction.ClickNode -> {
                val target = mapped.liveNodes[action.nodeId]
                val clicked = target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                if (clicked) {
                    "节点点击"
                } else {
                    performTapGesture(action.fallbackX, action.fallbackY)
                    "坐标补点"
                }
            }

            is MatchAction.TapCoordinate -> {
                if (action.delayMs > 0L) {
                    mainHandler.postDelayed(
                        { performTapGesture(action.x, action.y) },
                        action.delayMs,
                    )
                } else {
                    performTapGesture(action.x, action.y)
                }
                "坐标点击"
            }
        }

        engine.recordTriggered(decision, currentActivity, nowMs)

        val appLabel = resolveAppLabel(this, decision.packageName)
        val repo = (application as ClearPopApp).repository
        serviceScope.launch {
            repo.recordHit(
                HitLogEntry(
                    timestampMs = nowMs,
                    packageName = decision.packageName,
                    appLabel = appLabel,
                    ruleId = decision.ruleId,
                    ruleName = decision.ruleName,
                    source = decision.source,
                    matchedLabel = decision.matchedLabel,
                    actionType = executedType,
                ),
            )
        }
    }

    override fun onInterrupt() {
        // No-op; Android calls this if accessibility feedback is interrupted
    }

    override fun onDestroy() {
        _isServiceConnected.value = false
        mainHandler.post {
            floatingPicker?.hide()
            floatingPicker = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun syncFloatingPicker(settings: EngineSettings) {
        val shouldShow = settings.floatingPickerEnabled && Settings.canDrawOverlays(this)
        if (shouldShow) {
            if (floatingPicker == null) {
                floatingPicker = FloatingPickerController(
                    context = this,
                    onRequestSnapshot = { captureCurrentSnapshot() },
                    onRuleCaptured = { rule ->
                        val repo = (application as ClearPopApp).repository
                        serviceScope.launch {
                            repo.saveCustomRule(rule)
                            mainHandler.post {
                                Toast.makeText(
                                    applicationContext,
                                    "静屏：已保存规则「${rule.name}」",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                )
            }
            floatingPicker?.show()
        } else {
            floatingPicker?.hide()
            floatingPicker = null
        }
    }

    private fun captureCurrentSnapshot(): WindowSnapshot? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString()?.takeIf { it.isNotBlank() } ?: currentPackage
        if (pkg.isBlank()) return null
        val metrics = resources.displayMetrics
        return NodeSnapshotMapper.map(
            root = root,
            packageName = pkg,
            activityClassName = currentActivity,
            screenWidth = metrics.widthPixels,
            screenHeight = metrics.heightPixels,
        ).snapshot
    }

    private fun performTapGesture(x: Float, y: Float) {
        val safeX = x.coerceIn(1f, (resources.displayMetrics.widthPixels - 1).coerceAtLeast(1).toFloat())
        val safeY = y.coerceIn(1f, (resources.displayMetrics.heightPixels - 1).coerceAtLeast(1).toFloat())
        val path = Path().apply { moveTo(safeX, safeY) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    companion object {
        private const val CONTENT_SCAN_THROTTLE_MS = 120L

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        fun resolveAppLabel(context: Context, packageName: String): String {
            return runCatching {
                val pm = context.packageManager
                val appInfo = pm.getApplicationInfo(packageName, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(packageName)
        }
    }
}
