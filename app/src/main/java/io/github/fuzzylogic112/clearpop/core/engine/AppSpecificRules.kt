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
    val SUPPORTED_APPS: List<String> = listOf(
        "天猫校园",
        "小红书",
        "京东",
        "知乎",
        "微博",
        "美团",
        "网易云音乐",
        "百度",
    )

    /**
     * Returns (fullViewIds, textQueries) for FastQueryPlanner native IPC lookup.
     */
    fun fastQueriesFor(
        packageName: String,
        enabledBuiltins: Set<BuiltinStrategy>,
    ): Pair<List<String>, List<String>> {
        val ids = ArrayList<String>()
        val texts = ArrayList<String>()
        when (packageName) {
            "com.tmall.campus.and" -> {
                if (BuiltinStrategy.POPUP_CLOSE in enabledBuiltins) {
                    ids.add("com.tmall.campus.and:id/iv_close_ad")
                    ids.add("com.tmall.campus.and:id/close_btn")
                    ids.add("com.tmall.campus.and:id/iv_close")
                }
                if (BuiltinStrategy.SPLASH_SKIP in enabledBuiltins) {
                    ids.add("com.tmall.campus.and:id/toSkip")
                }
                if (BuiltinStrategy.UPDATE_RATING in enabledBuiltins) {
                    texts.add("再想想")
                }
            }

            "com.xingin.xhs" -> {
                if (BuiltinStrategy.SPLASH_SKIP in enabledBuiltins) {
                    ids.add("com.xingin.xhs:id/splash_count_down_view")
                }
            }

            "com.jingdong.app.mall" -> {
                if (BuiltinStrategy.POPUP_CLOSE in enabledBuiltins) {
                    ids.add("com.jd.lib.cart.feature:id/iv_egg_close")
                }
            }

            "com.zhihu.android" -> {
                if (BuiltinStrategy.SPLASH_SKIP in enabledBuiltins) {
                    ids.add("com.zhihu.android:id/btn_skip")
                }
            }

            "com.sina.weibo" -> {
                if (BuiltinStrategy.UPDATE_RATING in enabledBuiltins) {
                    ids.add("com.sina.weibo:id/bt_cancel")
                    texts.add("暂不开启")
                }
            }

            "com.sankuai.meituan" -> {
                if (BuiltinStrategy.UPDATE_RATING in enabledBuiltins) {
                    ids.add("com.sankuai.meituan:id/btn_close")
                    texts.add("暂不升级")
                }
            }

            "com.netease.cloudmusic" -> {
                if (BuiltinStrategy.POPUP_CLOSE in enabledBuiltins) {
                    ids.add("com.netease.cloudmusic:id/tag_ad_banner")
                    ids.add("com.netease.cloudmusic:id/adTagView")
                    ids.add("com.netease.cloudmusic:id/closeAction")
                }
            }

            "com.baidu.searchbox" -> {
                if (BuiltinStrategy.UPDATE_RATING in enabledBuiltins) {
                    texts.add("关闭")
                }
            }
        }
        return ids to texts
    }

    fun match(
        window: WindowSnapshot,
        enabledBuiltins: Set<BuiltinStrategy>,
        nodeIndex: Map<Int, UiNodeSnapshot>,
        elapsedInSessionMs: Long = 0L,
    ): AppSpecificMatch? {
        return when (window.packageName) {
            "com.tmall.campus.and" -> matchTmallCampus(window, enabledBuiltins, nodeIndex)
            "com.xingin.xhs" -> matchXiaohongshu(window, enabledBuiltins, nodeIndex, elapsedInSessionMs)
            "com.jingdong.app.mall" -> matchJingdong(window, enabledBuiltins, nodeIndex)
            "com.zhihu.android" -> matchZhihu(window, enabledBuiltins, nodeIndex, elapsedInSessionMs)
            "com.sina.weibo" -> matchWeibo(window, enabledBuiltins, nodeIndex)
            "com.sankuai.meituan" -> matchMeituan(window, enabledBuiltins, nodeIndex)
            "com.netease.cloudmusic" -> matchNeteaseCloudMusic(window, enabledBuiltins, nodeIndex)
            "com.baidu.searchbox" -> matchBaidu(window, enabledBuiltins, nodeIndex)
            else -> null
        }
    }

    private fun matchTmallCampus(
        window: WindowSnapshot,
        enabledBuiltins: Set<BuiltinStrategy>,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): AppSpecificMatch? {
        val act = window.activityClassName.orEmpty()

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

    private fun matchXiaohongshu(
        window: WindowSnapshot,
        enabledBuiltins: Set<BuiltinStrategy>,
        nodeIndex: Map<Int, UiNodeSnapshot>,
        elapsedInSessionMs: Long,
    ): AppSpecificMatch? {
        if (BuiltinStrategy.SPLASH_SKIP !in enabledBuiltins) return null
        if (elapsedInSessionMs > PopupRuleEngine.SPLASH_MATCH_WINDOW_MS) return null
        if (BuiltinRules.isExcludedNonSplashScreen(window)) return null

        val splashNode = findCompactByExactResId(
            window = window,
            entryNames = setOf("splash_count_down_view"),
            requireClickable = false,
            maxWidthRatio = 0.45f,
            maxHeightRatio = 0.16f,
        ) ?: return null

        return AppSpecificMatch(
            ruleId = "app:xhs:splash",
            ruleName = "小红书·开屏倒计时",
            strategy = BuiltinStrategy.SPLASH_SKIP,
            target = BuiltinRules.buildCompactClickTarget(
                node = splashNode,
                label = splashNode.text?.trim()?.takeIf { it.isNotEmpty() } ?: "#splash_count_down_view",
                window = window,
                nodeIndex = nodeIndex,
                maxWidthRatio = 0.48f,
                maxHeightRatio = 0.18f,
            ),
            cooldownMs = 4_000L,
            maxTriggersPerSession = 1,
        )
    }

    private fun matchJingdong(
        window: WindowSnapshot,
        enabledBuiltins: Set<BuiltinStrategy>,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): AppSpecificMatch? {
        if (BuiltinStrategy.POPUP_CLOSE !in enabledBuiltins) return null
        val act = window.activityClassName.orEmpty()
        if (!act.contains("MainFrameActivity", ignoreCase = true)) return null

        val eggClose = findCompactByExactResId(
            window = window,
            entryNames = setOf("iv_egg_close"),
            requireClickable = false,
        ) ?: return null

        return AppSpecificMatch(
            ruleId = "app:jd:cart_egg_ad",
            ruleName = "京东·购物车浮窗广告",
            strategy = BuiltinStrategy.POPUP_CLOSE,
            target = BuiltinRules.buildCompactClickTarget(
                node = eggClose,
                label = "#iv_egg_close",
                window = window,
                nodeIndex = nodeIndex,
                maxWidthRatio = 0.25f,
                maxHeightRatio = 0.14f,
            ),
            cooldownMs = 4_000L,
            maxTriggersPerSession = 1,
        )
    }

    private fun matchZhihu(
        window: WindowSnapshot,
        enabledBuiltins: Set<BuiltinStrategy>,
        nodeIndex: Map<Int, UiNodeSnapshot>,
        elapsedInSessionMs: Long,
    ): AppSpecificMatch? {
        if (BuiltinStrategy.SPLASH_SKIP !in enabledBuiltins) return null
        if (elapsedInSessionMs > PopupRuleEngine.SPLASH_MATCH_WINDOW_MS) return null
        if (BuiltinRules.isExcludedNonSplashScreen(window)) return null

        val skipBtn = findCompactByExactResId(
            window = window,
            entryNames = setOf("btn_skip"),
            requireClickable = false,
            maxWidthRatio = 0.45f,
            maxHeightRatio = 0.16f,
        ) ?: return null

        return AppSpecificMatch(
            ruleId = "app:zhihu:splash",
            ruleName = "知乎·开屏广告",
            strategy = BuiltinStrategy.SPLASH_SKIP,
            target = BuiltinRules.buildCompactClickTarget(
                node = skipBtn,
                label = skipBtn.text?.trim()?.takeIf { it.isNotEmpty() } ?: "#btn_skip",
                window = window,
                nodeIndex = nodeIndex,
                maxWidthRatio = 0.48f,
                maxHeightRatio = 0.18f,
            ),
            cooldownMs = 4_000L,
            maxTriggersPerSession = 1,
        )
    }

    private fun matchWeibo(
        window: WindowSnapshot,
        enabledBuiltins: Set<BuiltinStrategy>,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): AppSpecificMatch? {
        if (BuiltinStrategy.UPDATE_RATING !in enabledBuiltins) return null
        val act = window.activityClassName.orEmpty()
        if (!act.contains("NotifyGuideV2Activity", ignoreCase = true)) return null

        val cancelNode = window.nodes.firstOrNull { node ->
            if (!node.visibleToUser || !node.enabled || node.editable || !node.clickable) return@firstOrNull false
            val entry = BuiltinRules.extractResourceEntry(node.viewIdResourceName)
            entry == "bt_cancel" || node.text?.trim() == "暂不开启"
        } ?: return null

        return AppSpecificMatch(
            ruleId = "app:weibo:notify_guide",
            ruleName = "微博·通知权限引导",
            strategy = BuiltinStrategy.UPDATE_RATING,
            target = BuiltinRules.buildCompactClickTarget(
                node = cancelNode,
                label = cancelNode.text?.trim()?.takeIf { it.isNotEmpty() } ?: "#bt_cancel",
                window = window,
                nodeIndex = nodeIndex,
                maxWidthRatio = 0.80f,
                maxHeightRatio = 0.18f,
            ),
            cooldownMs = 4_000L,
            maxTriggersPerSession = 1,
        )
    }

    private fun matchMeituan(
        window: WindowSnapshot,
        enabledBuiltins: Set<BuiltinStrategy>,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): AppSpecificMatch? {
        if (BuiltinStrategy.UPDATE_RATING !in enabledBuiltins) return null
        val act = window.activityClassName.orEmpty()
        val inUpgrade = act.contains("UpgradeDialogActivity", ignoreCase = true) ||
            (act.contains("MainActivity", ignoreCase = true) &&
                (window.nodes.any { BuiltinRules.extractResourceEntry(it.viewIdResourceName) == "update_logo" } ||
                    BuiltinRules.windowContainsAnySignal(window, listOf("立即升级", "发现新版本"))))
        if (!inUpgrade) return null

        val closeNode = window.nodes.firstOrNull { node ->
            if (!node.visibleToUser || !node.enabled || node.editable) return@firstOrNull false
            val entry = BuiltinRules.extractResourceEntry(node.viewIdResourceName)
            entry == "btn_close" || node.text?.trim() == "暂不升级"
        } ?: return null

        return AppSpecificMatch(
            ruleId = "app:meituan:upgrade",
            ruleName = "美团·更新弹窗",
            strategy = BuiltinStrategy.UPDATE_RATING,
            target = BuiltinRules.buildCompactClickTarget(
                node = closeNode,
                label = closeNode.text?.trim()?.takeIf { it.isNotEmpty() } ?: "#btn_close",
                window = window,
                nodeIndex = nodeIndex,
                maxWidthRatio = 0.60f,
                maxHeightRatio = 0.18f,
            ),
            cooldownMs = 4_000L,
            maxTriggersPerSession = 1,
        )
    }

    private fun matchNeteaseCloudMusic(
        window: WindowSnapshot,
        enabledBuiltins: Set<BuiltinStrategy>,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): AppSpecificMatch? {
        if (BuiltinStrategy.POPUP_CLOSE !in enabledBuiltins) return null
        val act = window.activityClassName.orEmpty()
        val allowedAct = act.contains("MainActivity", ignoreCase = true) ||
            act.contains("CommentActivity", ignoreCase = true) ||
            act.contains("ProgramPlayerActivity", ignoreCase = true)
        if (!allowedAct) return null

        val adClose = findCompactByExactResId(
            window = window,
            entryNames = setOf("tag_ad_banner", "adTagView", "closeAction"),
            requireClickable = true,
        ) ?: return null

        val entry = BuiltinRules.extractResourceEntry(adClose.viewIdResourceName) ?: "ad_close"
        return AppSpecificMatch(
            ruleId = "app:cloudmusic:card_ad",
            ruleName = "网易云音乐·卡片广告",
            strategy = BuiltinStrategy.POPUP_CLOSE,
            target = BuiltinRules.buildCompactClickTarget(
                node = adClose,
                label = "#$entry",
                window = window,
                nodeIndex = nodeIndex,
                maxWidthRatio = 0.26f,
                maxHeightRatio = 0.14f,
            ),
            cooldownMs = 4_000L,
            maxTriggersPerSession = 1,
        )
    }

    private fun matchBaidu(
        window: WindowSnapshot,
        enabledBuiltins: Set<BuiltinStrategy>,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): AppSpecificMatch? {
        if (BuiltinStrategy.UPDATE_RATING !in enabledBuiltins) return null
        val act = window.activityClassName.orEmpty()
        if (!act.contains("UpdateDialogActivity", ignoreCase = true)) return null

        val closeNode = window.nodes.firstOrNull { node ->
            if (!node.visibleToUser || !node.enabled || node.editable) return@firstOrNull false
            if (!BuiltinRules.isCompactControl(node, window, 0.25f, 0.14f)) return@firstOrNull false
            if (BuiltinRules.isTopLeftNavZone(node, window)) return@firstOrNull false
            node.contentDescription?.trim() == "关闭" || node.text?.trim() == "暂不更新"
        } ?: return null

        return AppSpecificMatch(
            ruleId = "app:baidu:update",
            ruleName = "百度·更新弹窗",
            strategy = BuiltinStrategy.UPDATE_RATING,
            target = BuiltinRules.buildCompactClickTarget(
                node = closeNode,
                label = closeNode.contentDescription?.trim()?.takeIf { it.isNotEmpty() } ?: "关闭",
                window = window,
                nodeIndex = nodeIndex,
                maxWidthRatio = 0.28f,
                maxHeightRatio = 0.16f,
            ),
            cooldownMs = 4_000L,
            maxTriggersPerSession = 1,
        )
    }

    private fun findCompactByExactResId(
        window: WindowSnapshot,
        entryNames: Set<String>,
        requireClickable: Boolean,
        excludeTopAppBar: Boolean = false,
        maxWidthRatio: Float = 0.24f,
        maxHeightRatio: Float = 0.14f,
    ): UiNodeSnapshot? {
        return window.nodes.firstOrNull { node ->
            if (!node.visibleToUser || !node.enabled || node.editable) return@firstOrNull false
            if (requireClickable && !node.clickable) return@firstOrNull false
            if (!BuiltinRules.isCompactControl(node, window, maxWidthRatio = maxWidthRatio, maxHeightRatio = maxHeightRatio)) {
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
