package io.github.fuzzylogic112.clearpop.core.engine

import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.UiNodeSnapshot
import io.github.fuzzylogic112.clearpop.core.model.WindowSnapshot

data class AppSpecificMatch(
    val ruleId: String,
    val ruleName: String,
    val strategy: BuiltinStrategy,
    val target: ResolvedClickTarget,
    val cooldownMs: Long,
    val maxTriggersPerSession: Int,
)

/**
 * Curated, high-precision per-app popup & ad rules scoped strictly to verified packageName +
 * activity + resource IDs / exact modal texts so non-ad pages are never falsely triggered.
 */
object AppSpecificRules {

    fun match(
        window: WindowSnapshot,
        enabledBuiltins: Set<BuiltinStrategy>,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): AppSpecificMatch? {
        return when (window.packageName) {
            "com.tmall.campus.and" -> matchTmallCampus(window, enabledBuiltins, nodeIndex)
            else -> null
        }
    }

    /**
     * 天猫校园 (com.tmall.campus.and):
     * - Full-screen promo/ad popups on MainActivity & CampusWebActivity: clickable close_btn / iv_close
     * - Card overlay ads on ToolsCaptureActivity & CampusWebActivity: iv_close_ad
     * - Notification nagging dialog on MainActivity / SplashActivity: "获取通知权限" + "再想想"
     * Strictly avoids top-left navigation close icons and limits triggers per session.
     */
    private fun matchTmallCampus(
        window: WindowSnapshot,
        enabledBuiltins: Set<BuiltinStrategy>,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): AppSpecificMatch? {
        val act = window.activityClassName.orEmpty()

        // 1. Card overlay ad close (iv_close_ad)
        if (BuiltinStrategy.POPUP_CLOSE in enabledBuiltins) {
            val cardClose = findCompactByExactResId(
                window = window,
                entryNames = setOf("iv_close_ad"),
                requireClickable = false,
            )
            if (cardClose != null) {
                val target = BuiltinRules.buildCompactClickTarget(
                    node = cardClose,
                    label = "#iv_close_ad",
                    window = window,
                    nodeIndex = nodeIndex,
                    maxWidthRatio = 0.25f,
                    maxHeightRatio = 0.14f,
                )
                return AppSpecificMatch(
                    ruleId = "app:tmall_campus:card_ad",
                    ruleName = "天猫校园·卡片广告",
                    strategy = BuiltinStrategy.POPUP_CLOSE,
                    target = target,
                    cooldownMs = 3_000L,
                    maxTriggersPerSession = 2,
                )
            }

            // 2. Full-screen ad popup (close_btn / iv_close) strictly on verified MainActivity / CampusWebActivity
            val inPopupHostActivity = act.endsWith(".main.MainActivity") ||
                act.contains("CampusWebActivity", ignoreCase = true) ||
                act.contains("SplashActivity", ignoreCase = true) ||
                act.contains("Dialog", ignoreCase = true)

            if (inPopupHostActivity) {
                val popupClose = findCompactByExactResId(
                    window = window,
                    entryNames = setOf("close_btn", "iv_close"),
                    requireClickable = true,
                    excludeTopAppBar = act.contains("CampusWebActivity", ignoreCase = true),
                )
                if (popupClose != null) {
                    val resName = BuiltinRules.extractResourceEntry(popupClose.viewIdResourceName) ?: "close"
                    val target = BuiltinRules.buildCompactClickTarget(
                        node = popupClose,
                        label = "#$resName",
                        window = window,
                        nodeIndex = nodeIndex,
                        maxWidthRatio = 0.25f,
                        maxHeightRatio = 0.14f,
                    )
                    return AppSpecificMatch(
                        ruleId = "app:tmall_campus:fullscreen_ad",
                        ruleName = "天猫校园·全屏弹窗广告",
                        strategy = BuiltinStrategy.POPUP_CLOSE,
                        target = target,
                        cooldownMs = 3_000L,
                        maxTriggersPerSession = 2,
                    )
                }
            }
        }

        // 3. Notification permission nagging dialog ("获取通知权限" -> "再想想")
        if (BuiltinStrategy.UPDATE_RATING in enabledBuiltins &&
            BuiltinRules.windowContainsAnySignal(window, listOf("获取通知权限"))
        ) {
            val laterNode = window.nodes.firstOrNull { node ->
                node.visibleToUser &&
                    node.enabled &&
                    !node.editable &&
                    node.text?.trim() == "再想想"
            }
            if (laterNode != null) {
                val target = BuiltinRules.buildCompactClickTarget(
                    node = laterNode,
                    label = "再想想",
                    window = window,
                    nodeIndex = nodeIndex,
                    maxWidthRatio = 0.80f,
                    maxHeightRatio = 0.18f,
                )
                return AppSpecificMatch(
                    ruleId = "app:tmall_campus:notify_prompt",
                    ruleName = "天猫校园·通知权限提示",
                    strategy = BuiltinStrategy.UPDATE_RATING,
                    target = target,
                    cooldownMs = 4_000L,
                    maxTriggersPerSession = 1,
                )
            }
        }

        return null
    }

    private fun findCompactByExactResId(
        window: WindowSnapshot,
        entryNames: Set<String>,
        requireClickable: Boolean,
        excludeTopAppBar: Boolean = false,
    ): UiNodeSnapshot? {
        return window.nodes.firstOrNull { node ->
            if (!node.visibleToUser || !node.enabled || node.editable) return@firstOrNull false
            if (requireClickable && !node.clickable) return@firstOrNull false
            if (!BuiltinRules.isCompactControl(node, window, maxWidthRatio = 0.24f, maxHeightRatio = 0.14f)) {
                return@firstOrNull false
            }
            if (BuiltinRules.isTopLeftNavZone(node, window)) return@firstOrNull false
            if (excludeTopAppBar && node.bounds.centerY < window.screenHeight.coerceAtLeast(1) * 0.11f) {
                return@firstOrNull false
            }
            val entry = BuiltinRules.extractResourceEntry(node.viewIdResourceName) ?: return@firstOrNull false
            entry in entryNames
        }
    }
}
