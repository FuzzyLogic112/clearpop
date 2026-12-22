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
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import io.github.fuzzylogic112.clearpop.ClearPopApp
import io.github.fuzzylogic112.clearpop.MainActivity
import io.github.fuzzylogic112.clearpop.core.engine.BuiltinRules
import io.github.fuzzylogic112.clearpop.core.engine.FastQueryPlanner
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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ClearPopAccessibilityService : AccessibilityService() {
    private data class ScanRequest(
        val isWindowStateChanged: Boolean,
        val requestedAtMs: Long,
    )

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val scanChannel = Channel<ScanRequest>(capacity = Channel.CONFLATED)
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

    @Volatile
    private var lastContentScanMs: Long = 0L

    @Volatile
    private var quietUntilMs: Long = 0L

    private var pendingFollowUpScan: Runnable? = null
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
        // Single conflated background worker: never blocks Android's Main/Binder thread
        // and naturally coalesces rapid bursts of TYPE_WINDOW_CONTENT_CHANGED events.
        serviceScope.launch {
            for (req in scanChannel) {
                runCatching {
                    evaluateCurrentWindow(
                        isWindowStateChanged = req.isWindowStateChanged,
                        nowMs = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventPkg = event.packageName?.toString().orEmpty()

        // Ignore transient systemui / status-bar speed ticks / IMEs / ClearPop's own overlay
        // so they NEVER wipe the real foreground app's session locks or trigger spam loops.
        if (eventPkg.isNotBlank() && BuiltinRules.isTransientOverlayPackage(eventPkg)) {
            return
        }

        val nowMs = System.currentTimeMillis()
        val isStateChanged = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        if (isStateChanged) {
            if (eventPkg.isNotBlank() && eventPkg != currentPackage) {
                currentPackage = eventPkg
                currentActivity = null
                cancelFollowUpScan()
                engine.onForegroundPackageChanged(eventPkg, nowMs)
            }
            val cls = event.className?.toString()
            if (eventPkg == currentPackage &&
                !cls.isNullOrBlank() &&
                !cls.startsWith("android.widget.") &&
                !cls.startsWith("android.view.")
            ) {
                currentActivity = cls
            }
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            if (nowMs - lastContentScanMs < CONTENT_SCAN_THROTTLE_MS) return
            lastContentScanMs = nowMs
        } else {
            return
        }

        if (nowMs < quietUntilMs) return
        scanChannel.trySend(ScanRequest(isWindowStateChanged = isStateChanged, requestedAtMs = nowMs))
    }

    private fun evaluateCurrentWindow(isWindowStateChanged: Boolean, nowMs: Long) {
        if (nowMs < quietUntilMs) return
        val settings = currentSettings
        if (!settings.masterEnabled || settings.isPausedAt(nowMs)) return

        val root = resolveBestRoot() ?: return
        val pkg = root.packageName?.toString()?.takeIf { it.isNotBlank() } ?: currentPackage
        if (pkg.isBlank() || BuiltinRules.isTransientOverlayPackage(pkg)) return
        if (pkg in BuiltinRules.DEFAULT_SAFE_WHITELIST || pkg in settings.whitelistedPackages) return

        if (pkg != currentPackage) {
            currentPackage = pkg
            currentActivity = null
            engine.onForegroundPackageChanged(pkg, nowMs)
        }

        val elapsedMs = engine.elapsedInCurrentSessionMs(pkg, nowMs)
        val plan = FastQueryPlanner.buildPlan(
            packageName = pkg,
            elapsedInSessionMs = elapsedMs,
            enabledBuiltins = settings.enabledBuiltins,
            customRules = currentCustomRules,
            isWindowStateChanged = isWindowStateChanged,
        )
        if (plan.viewIds.isEmpty() && plan.textQueries.isEmpty() && !plan.shouldRunBfsFallback) {
            return
        }

        val metrics = resources.displayMetrics
        val mapped = NodeSnapshotMapper.mapHybrid(
            root = root,
            packageName = pkg,
            activityClassName = currentActivity,
            screenWidth = metrics.widthPixels,
            screenHeight = metrics.heightPixels,
            plan = plan,
            nowMs = nowMs,
        )

        val decision = engine.evaluate(
            window = mapped.snapshot,
            settings = settings,
            customRules = currentCustomRules,
            nowMs = nowMs,
        ) ?: return

        var usedGesture = false
        val executedType = when (val action = decision.action) {
            is MatchAction.ClickNode -> {
                if (action.preferGesture) {
                    usedGesture = true
                    mainHandler.post { performTapGesture(action.fallbackX, action.fallbackY) }
                    if (decision.isRetryEscalation) "坐标补点" else "精准手势"
                } else {
                    val target = mapped.liveNodes[action.nodeId]
                    val clicked = runCatching {
                        target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                    }.getOrDefault(false)
                    if (clicked) {
                        "节点点击"
                    } else {
                        usedGesture = true
                        mainHandler.post { performTapGesture(action.fallbackX, action.fallbackY) }
                        "坐标补点"
                    }
                }
            }

            is MatchAction.TapCoordinate -> {
                usedGesture = true
                if (action.delayMs > 0L) {
                    mainHandler.postDelayed(
                        { performTapGesture(action.x, action.y) },
                        action.delayMs,
                    )
                } else {
                    mainHandler.post { performTapGesture(action.x, action.y) }
                }
                "坐标点击"
            }

            is MatchAction.GlobalBack -> {
                usedGesture = true
                if (action.delayMs > 0L) {
                    mainHandler.postDelayed(
                        { runCatching { performGlobalAction(GLOBAL_ACTION_BACK) } },
                        action.delayMs,
                    )
                } else {
                    mainHandler.post { runCatching { performGlobalAction(GLOBAL_ACTION_BACK) } }
                }
                "返回键关闭"
            }
        }

        quietUntilMs = nowMs + POST_ACTION_QUIET_MS
        engine.recordTriggered(
            decision = decision,
            activityClassName = currentActivity,
            nowMs = nowMs,
            usedGesture = usedGesture,
        )

        // If we tried ACTION_CLICK first and the ad SDK silently swallowed it without emitting
        // further events, schedule ONE clean follow-up verification scan after 520ms.
        cancelFollowUpScan()
        if (!usedGesture && !decision.isRetryEscalation) {
            val followUp = Runnable {
                scanChannel.trySend(
                    ScanRequest(isWindowStateChanged = true, requestedAtMs = System.currentTimeMillis()),
                )
            }
            pendingFollowUpScan = followUp
            mainHandler.postDelayed(followUp, ACTION_CLICK_FOLLOW_UP_DELAY_MS)
        }

        // Never duplicate logs when performing a clean 2nd-stage gesture escalation
        if (decision.isRetryEscalation) return

        if (settings.showSkipToast) {
            mainHandler.post {
                Toast.makeText(
                    applicationContext,
                    "静屏 · 已拦截 ${decision.ruleName}",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }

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

    /**
     * Resilient root lookup across Android OEMs (especially Huawei HarmonyOS & Honor MagicOS,
     * where rootInActiveWindow can momentarily return null or lag behind an overlay Dialog window):
     * 1. Prefer the highest-layer active TYPE_APPLICATION window from getWindows()
     * 2. Fall back to rootInActiveWindow
     */
    private fun resolveBestRoot(): AccessibilityNodeInfo? {
        val interactiveWindows = runCatching { windows }.getOrNull().orEmpty()
        val topAppWindowRoot = interactiveWindows
            .asSequence()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isActive }
            .sortedByDescending { it.layer }
            .mapNotNull { runCatching { it.root }.getOrNull() }
            .firstOrNull {
                val rPkg = it.packageName?.toString().orEmpty()
                rPkg.isNotBlank() && !BuiltinRules.isTransientOverlayPackage(rPkg)
            }

        if (topAppWindowRoot != null) return topAppWindowRoot
        return runCatching { rootInActiveWindow }.getOrNull()
    }

    private fun cancelFollowUpScan() {
        pendingFollowUpScan?.let { mainHandler.removeCallbacks(it) }
        pendingFollowUpScan = null
    }

    override fun onInterrupt() {
        cancelFollowUpScan()
    }

    override fun onDestroy() {
        _isServiceConnected.value = false
        cancelFollowUpScan()
        scanChannel.close()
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
                                val scopeHint = rule.activityKeyword?.let { " @ $it" }.orEmpty()
                                Toast.makeText(
                                    applicationContext,
                                    "静屏：已保存精准规则「${rule.name}$scopeHint」",
                                    Toast.LENGTH_LONG,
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
        val root = resolveBestRoot() ?: return null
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
        val stroke = GestureDescription.StrokeDescription(path, 0L, 48L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        runCatching { dispatchGesture(gesture, null, null) }
    }

    companion object {
        private const val CONTENT_SCAN_THROTTLE_MS = 180L
        private const val POST_ACTION_QUIET_MS = 280L
        private const val ACTION_CLICK_FOLLOW_UP_DELAY_MS = 520L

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
