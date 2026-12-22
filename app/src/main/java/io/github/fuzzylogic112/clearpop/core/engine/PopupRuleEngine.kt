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
    fun onForegroundPackageChanged(packageName: String, nowMs: Long = 0L) {
        cooldownTracker.onForegroundPackageChanged(packageName, nowMs)
    }

    fun elapsedInCurrentSessionMs(packageName: String, nowMs: Long): Long =
        cooldownTracker.elapsedInCurrentSessionMs(packageName, nowMs)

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

        val elapsedInSessionMs = cooldownTracker.elapsedInCurrentSessionMs(window.packageName, nowMs)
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
            val gated = applyTargetGate(
                candidate = candidate,
                window = window,
                settings = settings,
                nowMs = nowMs,
                maxTriggersPerSession = rule.maxTriggersPerSession.coerceIn(1, 5),
            )
            if (gated != null) return gated
        }

        // Priority 2: Curated app-specific precision rules (e.g., 天猫校园, 小红书, 京东, 知乎, 微博, 美团, 网易云, 百度)
        val appMatch = AppSpecificRules.match(
            window = window,
            enabledBuiltins = settings.enabledBuiltins,
            nodeIndex = nodeIndex,
            elapsedInSessionMs = elapsedInSessionMs,
        )
        if (appMatch != null) {
            val candidate = MatchDecision(
                ruleId = appMatch.ruleId,
                ruleName = appMatch.ruleName,
                source = MatchSource.BUILTIN,
                packageName = window.packageName,
                matchedLabel = appMatch.target.label,
                cooldownMs = appMatch.cooldownMs,
                action = MatchAction.ClickNode(
                    nodeId = appMatch.target.node.nodeId,
                    fallbackX = appMatch.target.node.bounds.centerX,
                    fallbackY = appMatch.target.node.bounds.centerY,
                    preferGesture = appMatch.target.preferGesture,
                ),
                targetFingerprint = buildFingerprint(appMatch.target.node),
            )
            val gated = applyTargetGate(
                candidate = candidate,
                window = window,
                settings = settings,
                nowMs = nowMs,
                maxTriggersPerSession = appMatch.maxTriggersPerSession,
            )
            if (gated != null) return gated
        }

        // Priority 3: Built-in high-precision global rules
        val orderedBuiltins = listOf(
            BuiltinStrategy.SPLASH_SKIP,
            BuiltinStrategy.POPUP_CLOSE,
            BuiltinStrategy.UPDATE_RATING,
            BuiltinStrategy.TEEN_NOTICE,
        )

        for (strategy in orderedBuiltins) {
            if (strategy !in settings.enabledBuiltins) continue

            // Splash skip ONLY runs during the first 8 seconds after launching/switching into an app.
            // Eliminates false hits on normal in-app "跳过" buttons while browsing!
            if (strategy == BuiltinStrategy.SPLASH_SKIP && elapsedInSessionMs > SPLASH_MATCH_WINDOW_MS) {
                continue
            }

            val matched = BuiltinRules.matchStrategy(strategy, window, nodeIndex) ?: continue
            val ruleId = "builtin:${strategy.name}"
            val (effectiveCooldown, maxPerSession) = when (strategy) {
                BuiltinStrategy.SPLASH_SKIP -> settings.cooldownMs.coerceAtLeast(4_000L) to 1
                BuiltinStrategy.POPUP_CLOSE -> settings.cooldownMs.coerceAtLeast(3_000L) to 2
                BuiltinStrategy.UPDATE_RATING -> settings.cooldownMs.coerceAtLeast(4_000L) to 1
                BuiltinStrategy.TEEN_NOTICE -> settings.cooldownMs.coerceAtLeast(4_000L) to 1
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

            val gated = applyTargetGate(
                candidate = candidate,
                window = window,
                settings = settings,
                nowMs = nowMs,
                maxTriggersPerSession = maxPerSession,
            )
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
            is MatchAction.GlobalBack -> true
        },
    ) {
        cooldownTracker.recordTriggered(
            packageName = decision.packageName,
            activityClassName = activityClassName,
            ruleId = decision.ruleId,
            nowMs = nowMs,
            targetFingerprint = decision.targetFingerprint,
            usedGesture = usedGesture,
            isRetryEscalation = decision.isRetryEscalation,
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
        maxTriggersPerSession: Int,
    ): MatchDecision? {
        val gate = cooldownTracker.evaluateTargetGate(
            packageName = window.packageName,
            activityClassName = window.activityClassName,
            ruleId = candidate.ruleId,
            targetFingerprint = candidate.targetFingerprint,
            cooldownMs = candidate.cooldownMs,
            maxClicksPerWindow = settings.maxClicksPerWindow,
            nowMs = nowMs,
            maxTriggersPerSession = maxTriggersPerSession,
        )
        return when (gate) {
            CooldownTracker.TargetGate.ALLOW_INITIAL -> candidate
            CooldownTracker.TargetGate.ALLOW_RETRY_GESTURE -> {
                val upgradedAction = when (val a = candidate.action) {
                    is MatchAction.ClickNode -> a.copy(preferGesture = true)
                    is MatchAction.TapCoordinate -> a
                    is MatchAction.GlobalBack -> a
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
        val pkgHash = window.packageName.hashCode().toString()
        val pkgMatch = rule.packageName == "*" ||
            rule.packageName.equals(window.packageName, ignoreCase = false) ||
            rule.packageName == pkgHash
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
                    cooldownMs = rule.cooldownMs.coerceAtLeast(2_000L),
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
                    cooldownMs = rule.cooldownMs.coerceAtLeast(2_000L),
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
                    cooldownMs = rule.cooldownMs.coerceAtLeast(2_500L),
                    action = MatchAction.TapCoordinate(
                        x = absX,
                        y = absY,
                        delayMs = rule.delayMs.coerceIn(0L, 5_000L),
                    ),
                    targetFingerprint = "pt@${qx}x${qy}",
                )
            }

            CustomMatchMode.CONDITION_ACTION -> {
                val cond = rule.conditionExpr?.trim().orEmpty()
                val act = rule.actionExpr?.trim().orEmpty()
                if (cond.isEmpty() || act.isEmpty()) return null
                if (!LiTiaotiaoPatternMatcher.matchesConditionInWindow(cond, window)) return null

                if (LiTiaotiaoPatternMatcher.isGlobalBackAction(act)) {
                    return MatchDecision(
                        ruleId = "custom:${rule.id}",
                        ruleName = rule.name,
                        source = MatchSource.CUSTOM,
                        packageName = window.packageName,
                        matchedLabel = "$cond → 返回键",
                        cooldownMs = rule.cooldownMs.coerceAtLeast(2_500L),
                        action = MatchAction.GlobalBack(delayMs = rule.delayMs.coerceIn(0L, 5_000L)),
                        targetFingerprint = "back@${cond.take(16)}",
                    )
                }

                val bounds = LiTiaotiaoPatternMatcher.parseBounds(act)
                if (bounds != null) {
                    val qx = (bounds.centerX / 36f).toInt()
                    val qy = (bounds.centerY / 36f).toInt()
                    return MatchDecision(
                        ruleId = "custom:${rule.id}",
                        ruleName = rule.name,
                        source = MatchSource.CUSTOM,
                        packageName = window.packageName,
                        matchedLabel = "$cond → 坐标",
                        cooldownMs = rule.cooldownMs.coerceAtLeast(2_500L),
                        action = MatchAction.TapCoordinate(
                            x = bounds.centerX,
                            y = bounds.centerY,
                            delayMs = rule.delayMs.coerceIn(0L, 5_000L),
                        ),
                        targetFingerprint = "b@${qx}x${qy}",
                    )
                }

                val targetNode = LiTiaotiaoPatternMatcher.findActionNode(act, window) ?: return null
                val compactClickable = BuiltinRules.resolveCompactClickableTarget(targetNode, nodeIndex, window)
                val target = compactClickable ?: targetNode
                val label = targetNode.text?.trim()?.takeIf { it.isNotEmpty() }
                    ?: targetNode.contentDescription?.trim()?.takeIf { it.isNotEmpty() }
                    ?: act
                MatchDecision(
                    ruleId = "custom:${rule.id}",
                    ruleName = rule.name,
                    source = MatchSource.CUSTOM,
                    packageName = window.packageName,
                    matchedLabel = label,
                    cooldownMs = rule.cooldownMs.coerceAtLeast(2_500L),
                    action = MatchAction.ClickNode(
                        nodeId = target.nodeId,
                        fallbackX = target.bounds.centerX,
                        fallbackY = target.bounds.centerY,
                        preferGesture = rule.preferGesture || compactClickable == null,
                    ),
                    targetFingerprint = buildFingerprint(target),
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

    companion object {
        const val SPLASH_MATCH_WINDOW_MS = 8_000L
    }
}
