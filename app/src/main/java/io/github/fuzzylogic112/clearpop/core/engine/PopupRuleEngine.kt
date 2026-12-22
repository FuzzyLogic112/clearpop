package io.github.fuzzylogic112.clearpop.core.engine

import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.CustomMatchMode
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import io.github.fuzzylogic112.clearpop.core.model.EngineSettings
import io.github.fuzzylogic112.clearpop.core.model.MatchAction
import io.github.fuzzylogic112.clearpop.core.model.MatchDecision
import io.github.fuzzylogic112.clearpop.core.model.MatchSource
import io.github.fuzzylogic112.clearpop.core.model.UiNodeSnapshot
import io.github.fuzzylogic112.clearpop.core.model.WindowSnapshot

/**
 * Pure Kotlin popup-matching engine with zero Android framework dependencies.
 * Deterministic and fully unit-testable on JVM.
 */
class PopupRuleEngine(
    private val cooldownTracker: CooldownTracker = CooldownTracker(),
) {
    fun onForegroundPackageChanged(packageName: String) {
        cooldownTracker.onForegroundPackageChanged(packageName)
    }

    fun evaluate(
        window: WindowSnapshot,
        settings: EngineSettings,
        customRules: List<CustomRule> = emptyList(),
        nowMs: Long = window.capturedAtMs,
    ): MatchDecision? {
        if (!settings.masterEnabled || settings.isPausedAt(nowMs)) return null
        if (window.packageName.isBlank()) return null

        // Guard 1: Built-in safety whitelist + user whitelist
        if (window.packageName in BuiltinRules.DEFAULT_SAFE_WHITELIST) return null
        if (window.packageName in settings.whitelistedPackages) return null

        // Guard 2: Never interrupt while the user is actively editing a focused text field
        if (window.nodes.any { it.editable && it.focused && it.visibleToUser }) return null

        val nodeIndex = window.nodes.associateBy { it.nodeId }

        // Priority 1: User Custom Rules (exact package or wildcard '*')
        for (rule in customRules) {
            if (!rule.enabled) continue
            if (!matchesScope(rule, window)) continue
            if (rule.requiredContextKeywords.isNotEmpty() &&
                !BuiltinRules.windowContainsAnySignal(window, rule.requiredContextKeywords)
            ) {
                continue
            }

            val candidate = evaluateCustomRule(rule, window, nodeIndex) ?: continue
            val gated = applyTargetGate(candidate, window, settings, nowMs)
            if (gated != null) return gated
        }

        // Priority 2: Built-in general popup/splash strategies
        val orderedBuiltins = listOf(
            BuiltinStrategy.SPLASH_SKIP,
            BuiltinStrategy.POPUP_CLOSE,
            BuiltinStrategy.UPDATE_RATING,
            BuiltinStrategy.TEEN_NOTICE,
        )

        for (strategy in orderedBuiltins) {
            if (strategy !in settings.enabledBuiltins) continue
            val matched = BuiltinRules.matchStrategy(strategy, window, nodeIndex) ?: continue
            val ruleId = "builtin:${strategy.name}"
            val effectiveCooldown = when (strategy) {
                BuiltinStrategy.SPLASH_SKIP -> settings.cooldownMs.coerceAtLeast(3_500L)
                BuiltinStrategy.POPUP_CLOSE -> settings.cooldownMs.coerceAtLeast(2_000L)
                BuiltinStrategy.UPDATE_RATING, BuiltinStrategy.TEEN_NOTICE -> settings.cooldownMs.coerceAtLeast(2_500L)
            }
            val fingerprint = buildFingerprint(matched.node)
            val candidate = MatchDecision(
                ruleId = ruleId,
                ruleName = strategy.displayName,
                source = MatchSource.BUILTIN,
                packageName = window.packageName,
                matchedLabel = matched.label,
                cooldownMs = effectiveCooldown,
                action = MatchAction.ClickNode(
                    nodeId = matched.node.nodeId,
                    fallbackX = matched.node.bounds.centerX,
                    fallbackY = matched.node.bounds.centerY,
                    preferGesture = matched.preferGesture,
                ),
                targetFingerprint = fingerprint,
            )

            val gated = applyTargetGate(candidate, window, settings, nowMs)
            if (gated != null) return gated
        }

        return null
    }

    fun recordTriggered(
        decision: MatchDecision,
        activityClassName: String?,
        nowMs: Long,
        usedGesture: Boolean = when (val a = decision.action) {
            is MatchAction.ClickNode -> a.preferGesture
            is MatchAction.TapCoordinate -> true
        },
    ) {
        cooldownTracker.recordTriggered(
            packageName = decision.packageName,
            activityClassName = activityClassName,
            ruleId = decision.ruleId,
            nowMs = nowMs,
            targetFingerprint = decision.targetFingerprint,
            usedGesture = usedGesture,
        )
    }

    fun resetCooldowns() {
        cooldownTracker.clear()
    }

    private fun applyTargetGate(
        candidate: MatchDecision,
        window: WindowSnapshot,
        settings: EngineSettings,
        nowMs: Long,
    ): MatchDecision? {
        val gate = cooldownTracker.evaluateTargetGate(
            packageName = window.packageName,
            activityClassName = window.activityClassName,
            ruleId = candidate.ruleId,
            targetFingerprint = candidate.targetFingerprint,
            cooldownMs = candidate.cooldownMs,
            maxClicksPerWindow = settings.maxClicksPerWindow,
            nowMs = nowMs,
        )
        return when (gate) {
            CooldownTracker.TargetGate.ALLOW_INITIAL -> candidate
            CooldownTracker.TargetGate.ALLOW_RETRY_GESTURE -> {
                val upgradedAction = when (val a = candidate.action) {
                    is MatchAction.ClickNode -> a.copy(preferGesture = true)
                    is MatchAction.TapCoordinate -> a
                }
                candidate.copy(action = upgradedAction, isRetryEscalation = true)
            }
            CooldownTracker.TargetGate.BLOCKED -> null
        }
    }

    private fun buildFingerprint(node: UiNodeSnapshot): String {
        val qx = (node.bounds.centerX / 36f).toInt()
        val qy = (node.bounds.centerY / 36f).toInt()
        val idPart = BuiltinRules.extractResourceEntry(node.viewIdResourceName).orEmpty()
        return "$idPart@${qx}x${qy}"
    }

    private fun matchesScope(rule: CustomRule, window: WindowSnapshot): Boolean {
        val pkgMatch = rule.packageName == "*" || rule.packageName.equals(window.packageName, ignoreCase = false)
        if (!pkgMatch) return false
        val actKw = rule.activityKeyword?.trim().orEmpty()
        if (actKw.isNotEmpty()) {
            val currentAct = window.activityClassName.orEmpty()
            if (!currentAct.contains(actKw, ignoreCase = true)) return false
        }
        return true
    }

    private fun evaluateCustomRule(
        rule: CustomRule,
        window: WindowSnapshot,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): MatchDecision? {
        return when (rule.matchMode) {
            CustomMatchMode.VIEW_ID -> {
                val targetId = rule.viewId?.trim().orEmpty()
                if (targetId.isEmpty()) return null
                val matchedNode = window.nodes.firstOrNull { node ->
                    node.visibleToUser &&
                        node.enabled &&
                        !node.editable &&
                        matchesViewId(node.viewIdResourceName, targetId)
                } ?: return null
                val compactClickable = BuiltinRules.resolveCompactClickableTarget(matchedNode, nodeIndex, window)
                val target = compactClickable ?: matchedNode
                MatchDecision(
                    ruleId = "custom:${rule.id}",
                    ruleName = rule.name,
                    source = MatchSource.CUSTOM,
                    packageName = window.packageName,
                    matchedLabel = matchedNode.text?.trim()?.takeIf { it.isNotEmpty() } ?: targetId,
                    cooldownMs = rule.cooldownMs.coerceAtLeast(1_500L),
                    action = MatchAction.ClickNode(
                        nodeId = target.nodeId,
                        fallbackX = target.bounds.centerX,
                        fallbackY = target.bounds.centerY,
                        preferGesture = compactClickable == null,
                    ),
                    targetFingerprint = buildFingerprint(target),
                )
            }

            CustomMatchMode.KEYWORD -> {
                val kw = rule.keyword?.trim().orEmpty()
                if (kw.isEmpty()) return null
                val maxLen = rule.maxTextLength.coerceIn(1, 64)
                val matchedNode = window.nodes.firstOrNull { node ->
                    if (!node.visibleToUser || !node.enabled || node.editable) return@firstOrNull false
                    val t = node.text?.trim().orEmpty()
                    val d = node.contentDescription?.trim().orEmpty()
                    val textOk = t.isNotEmpty() && t.length <= maxLen && t.contains(kw, ignoreCase = true)
                    val descOk = d.isNotEmpty() && d.length <= maxLen && d.contains(kw, ignoreCase = true)
                    textOk || descOk
                } ?: return null
                val compactClickable = BuiltinRules.resolveCompactClickableTarget(matchedNode, nodeIndex, window)
                val target = compactClickable ?: matchedNode
                val label = matchedNode.text?.trim()?.takeIf { it.isNotEmpty() }
                    ?: matchedNode.contentDescription?.trim()?.takeIf { it.isNotEmpty() }
                    ?: kw
                MatchDecision(
                    ruleId = "custom:${rule.id}",
                    ruleName = rule.name,
                    source = MatchSource.CUSTOM,
                    packageName = window.packageName,
                    matchedLabel = label,
                    cooldownMs = rule.cooldownMs.coerceAtLeast(1_500L),
                    action = MatchAction.ClickNode(
                        nodeId = target.nodeId,
                        fallbackX = target.bounds.centerX,
                        fallbackY = target.bounds.centerY,
                        preferGesture = compactClickable == null,
                    ),
                    targetFingerprint = buildFingerprint(target),
                )
            }

            CustomMatchMode.RELATIVE_POINT -> {
                val xr = rule.xRatio ?: return null
                val yr = rule.yRatio ?: return null
                if (xr !in 0f..1f || yr !in 0f..1f) return null
                if (window.screenWidth <= 0 || window.screenHeight <= 0) return null
                val absX = (xr * window.screenWidth).coerceIn(1f, (window.screenWidth - 1).toFloat())
                val absY = (yr * window.screenHeight).coerceIn(1f, (window.screenHeight - 1).toFloat())
                val qx = (absX / 36f).toInt()
                val qy = (absY / 36f).toInt()
                MatchDecision(
                    ruleId = "custom:${rule.id}",
                    ruleName = rule.name,
                    source = MatchSource.CUSTOM,
                    packageName = window.packageName,
                    matchedLabel = "坐标(${(xr * 100).toInt()}%, ${(yr * 100).toInt()}%)",
                    cooldownMs = rule.cooldownMs.coerceAtLeast(2_000L),
                    action = MatchAction.TapCoordinate(
                        x = absX,
                        y = absY,
                        delayMs = rule.delayMs.coerceIn(0L, 5_000L),
                    ),
                    targetFingerprint = "pt@${qx}x${qy}",
                )
            }
        }
    }

    private fun matchesViewId(actual: String?, expected: String): Boolean {
        if (actual.isNullOrBlank()) return false
        if (actual == expected) return true
        val actualEntry = BuiltinRules.extractResourceEntry(actual)
        val expectedEntry = BuiltinRules.extractResourceEntry(expected)
        return actualEntry != null && actualEntry == expectedEntry
    }
}
