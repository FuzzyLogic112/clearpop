package io.github.fuzzylogic112.clearpop.core.engine

import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.UiNodeSnapshot
import io.github.fuzzylogic112.clearpop.core.model.WindowSnapshot

object BuiltinRules {
    /**
     * Core system, launcher, IME, and sensitive banking packages skipped by default
     * so ClearPop never interferes with system navigation, typing, or financial confirmations.
     */
    val DEFAULT_SAFE_WHITELIST: Set<String> = setOf(
        "io.github.fuzzylogic112.clearpop",
        "io.github.fuzzylogic112.clearpop.debug",
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.dialer",
        "com.android.incallui",
        "com.android.phone",
        "com.android.mms",
        "com.miui.home",
        "com.huawei.android.launcher",
        "com.hihonor.android.launcher",
        "com.oppo.launcher",
        "com.bbk.launcher2",
        "com.sec.android.app.launcher",
        "com.google.android.apps.nexuslauncher",
        "com.sohu.inputmethod.sogou",
        "com.baidu.input",
        "com.iflytek.inputmethod",
        "com.google.android.inputmethod.latin",
        "com.icbc",
        "com.chinamworld.main",
        "com.cmb.pb",
        "com.android.bankabc",
        "com.chinamworld.bocmbci",
    )

    private val SPLASH_TEXT_PATTERNS = listOf(
        Regex("^跳过$"),
        Regex("^跳过广告$"),
        Regex("^点击跳过$"),
        Regex("^跳过\\s*[|｜·]?\\s*\\d{1,2}\\s*[sS秒]?$"),
        Regex("^\\d{1,2}\\s*[sS秒]?\\s*[|｜·]?\\s*跳过(广告)?$"),
        Regex("^跳过\\s*\\(\\s*\\d{1,2}\\s*[sS秒]?\\s*\\)$"),
        Regex("^\\(\\s*\\d{1,2}\\s*[sS秒]?\\s*\\)\\s*跳过$"),
        Regex("^(?i)skip(\\s*ad)?(\\s*\\d{1,2}s?)?$"),
        Regex("^(?i)\\d{1,2}s?\\s*skip$"),
    )

    private val SPLASH_ID_HINTS = listOf(
        "skip_btn",
        "btn_skip",
        "tv_skip",
        "splash_skip",
        "ad_skip",
        "skip_view",
        "tt_splash_skip_btn",
        "ksad_splash_skip",
        "gdt_splash_skip",
    )

    private val HIGH_CONFIDENCE_POPUP_CLOSE_IDS = listOf(
        "ad_close",
        "close_ad",
        "iv_ad_close",
        "btn_ad_close",
        "popup_close",
        "dialog_ad_close",
        "splash_close",
        "interstitial_close",
        "tt_titlebar_close",
        "ksad_ad_close",
        "banner_close",
    )

    private val HIGH_CONFIDENCE_POPUP_CLOSE_DESCS = setOf(
        "关闭广告",
        "关闭弹窗",
        "关闭推广",
        "关闭浮窗",
        "关闭悬浮窗",
        "close ad",
        "dismiss ad",
    )

    private val GENERIC_CLOSE_LABELS = setOf(
        "关闭",
        "close",
        "dismiss",
    )

    private val AD_POPUP_CONTEXT_SIGNALS = listOf(
        "广告",
        "推广",
        "立即领取",
        "立即开通",
        "限时优惠",
        "会员特惠",
        "领红包",
        "去看看",
        "立即参与",
        "免费领",
        "专属福利",
    )

    private val UPDATE_RATING_CONTEXT_SIGNALS = listOf(
        "发现新版本",
        "版本更新",
        "检测到新版本",
        "立即升级",
        "立即更新",
        "软件更新",
        "应用升级",
        "给个好评",
        "五星好评",
        "去评分",
        "为我们评分",
        "赏个好评",
        "喜欢我们吗",
    )

    private val UPDATE_RATING_DISMISS_LABELS = setOf(
        "暂不更新",
        "以后再说",
        "下次再说",
        "忽略此版本",
        "暂不升级",
        "取消更新",
        "残忍拒绝",
        "残忍离开",
        "暂不评分",
        "以后再评",
        "不再提醒",
        "不了，谢谢",
        "不了,谢谢",
        "残忍跳过",
    )

    private val TEEN_CONTEXT_SIGNALS = listOf(
        "青少年模式",
        "未成年人模式",
        "儿童模式",
        "青少年守护",
        "护眼守护模式",
    )

    private val TEEN_DISMISS_LABELS = setOf(
        "我知道了",
        "知道了",
        "我已知晓",
        "暂不开启",
        "暂不设置",
    )

    fun matchStrategy(
        strategy: BuiltinStrategy,
        window: WindowSnapshot,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): Pair<UiNodeSnapshot, String>? {
        return when (strategy) {
            BuiltinStrategy.SPLASH_SKIP -> matchSplashSkip(window, nodeIndex)
            BuiltinStrategy.POPUP_CLOSE -> matchPopupClose(window, nodeIndex)
            BuiltinStrategy.UPDATE_RATING -> matchContextCoupled(
                window = window,
                nodeIndex = nodeIndex,
                contextSignals = UPDATE_RATING_CONTEXT_SIGNALS,
                dismissLabels = UPDATE_RATING_DISMISS_LABELS,
                maxLabelLen = 10,
            )
            BuiltinStrategy.TEEN_NOTICE -> matchContextCoupled(
                window = window,
                nodeIndex = nodeIndex,
                contextSignals = TEEN_CONTEXT_SIGNALS,
                dismissLabels = TEEN_DISMISS_LABELS,
                maxLabelLen = 8,
            )
        }
    }

    private fun matchSplashSkip(
        window: WindowSnapshot,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): Pair<UiNodeSnapshot, String>? {
        for (node in window.nodes) {
            if (!node.visibleToUser || !node.enabled || node.editable) continue
            if (!isCompactControl(node, window, maxWidthRatio = 0.55f, maxHeightRatio = 0.22f)) continue

            val candidates = listOfNotNull(
                node.text?.trim()?.takeIf { it.isNotEmpty() },
                node.contentDescription?.trim()?.takeIf { it.isNotEmpty() },
            )
            for (label in candidates) {
                if (label.length <= 12 && SPLASH_TEXT_PATTERNS.any { it.matches(label) }) {
                    val target = resolveClickableTarget(node, nodeIndex) ?: continue
                    return target to label
                }
            }

            val resName = extractResourceEntry(node.viewIdResourceName)
            if (resName != null && SPLASH_ID_HINTS.any { resName.contains(it, ignoreCase = true) }) {
                val target = resolveClickableTarget(node, nodeIndex) ?: continue
                return target to (node.text?.trim()?.takeIf { it.isNotEmpty() } ?: "#$resName")
            }
        }
        return null
    }

    private fun matchPopupClose(
        window: WindowSnapshot,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): Pair<UiNodeSnapshot, String>? {
        val hasAdContext = windowContainsAnySignal(window, AD_POPUP_CONTEXT_SIGNALS)

        for (node in window.nodes) {
            if (!node.visibleToUser || !node.enabled || node.editable) continue
            if (!isCompactControl(node, window, maxWidthRatio = 0.24f, maxHeightRatio = 0.14f)) continue
            if (isTopLeftNavZone(node, window)) continue

            val resName = extractResourceEntry(node.viewIdResourceName)
            if (resName != null && HIGH_CONFIDENCE_POPUP_CLOSE_IDS.any { resName.contains(it, ignoreCase = true) }) {
                val target = resolveClickableTarget(node, nodeIndex) ?: continue
                return target to "#$resName"
            }

            val desc = node.contentDescription?.trim().orEmpty()
            val text = node.text?.trim().orEmpty()
            val normalizedDesc = desc.lowercase()
            val normalizedText = text.lowercase()

            if (normalizedDesc in HIGH_CONFIDENCE_POPUP_CLOSE_DESCS ||
                normalizedText in HIGH_CONFIDENCE_POPUP_CLOSE_DESCS
            ) {
                val target = resolveClickableTarget(node, nodeIndex) ?: continue
                return target to desc.ifEmpty { text }
            }

            if (hasAdContext && (normalizedDesc in GENERIC_CLOSE_LABELS || normalizedText in GENERIC_CLOSE_LABELS)) {
                val target = resolveClickableTarget(node, nodeIndex) ?: continue
                val matched = desc.ifEmpty { text }
                return target to matched
            }
        }
        return null
    }

    private fun matchContextCoupled(
        window: WindowSnapshot,
        nodeIndex: Map<Int, UiNodeSnapshot>,
        contextSignals: List<String>,
        dismissLabels: Set<String>,
        maxLabelLen: Int,
    ): Pair<UiNodeSnapshot, String>? {
        if (!windowContainsAnySignal(window, contextSignals)) return null

        for (node in window.nodes) {
            if (!node.visibleToUser || !node.enabled || node.editable) continue
            val label = node.text?.trim()?.takeIf { it.isNotEmpty() }
                ?: node.contentDescription?.trim()?.takeIf { it.isNotEmpty() }
                ?: continue
            if (label.length > maxLabelLen) continue
            if (label in dismissLabels) {
                val target = resolveClickableTarget(node, nodeIndex) ?: continue
                return target to label
            }
        }
        return null
    }

    internal fun windowContainsAnySignal(window: WindowSnapshot, signals: List<String>): Boolean {
        for (node in window.nodes) {
            if (!node.visibleToUser) continue
            val t = node.text
            if (!t.isNullOrBlank() && signals.any { t.contains(it, ignoreCase = true) }) {
                return true
            }
            val d = node.contentDescription
            if (!d.isNullOrBlank() && signals.any { d.contains(it, ignoreCase = true) }) {
                return true
            }
        }
        return false
    }

    internal fun resolveClickableTarget(
        node: UiNodeSnapshot,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): UiNodeSnapshot? {
        if (node.clickable && node.enabled) return node
        var currentParentId = node.parentId
        var hops = 0
        while (currentParentId != null && hops < 2) {
            val parent = nodeIndex[currentParentId] ?: break
            if (parent.clickable && parent.enabled && parent.visibleToUser && !parent.editable) {
                return parent
            }
            currentParentId = parent.parentId
            hops += 1
        }
        return null
    }

    internal fun extractResourceEntry(viewIdResourceName: String?): String? {
        if (viewIdResourceName.isNullOrBlank()) return null
        val slash = viewIdResourceName.indexOf('/')
        return if (slash >= 0 && slash + 1 < viewIdResourceName.length) {
            viewIdResourceName.substring(slash + 1)
        } else {
            viewIdResourceName
        }
    }

    private fun isCompactControl(
        node: UiNodeSnapshot,
        window: WindowSnapshot,
        maxWidthRatio: Float,
        maxHeightRatio: Float,
    ): Boolean {
        if (!node.bounds.isValid) return false
        val w = window.screenWidth.coerceAtLeast(1)
        val h = window.screenHeight.coerceAtLeast(1)
        return node.bounds.width <= w * maxWidthRatio && node.bounds.height <= h * maxHeightRatio
    }

    private fun isTopLeftNavZone(node: UiNodeSnapshot, window: WindowSnapshot): Boolean {
        val w = window.screenWidth.coerceAtLeast(1)
        val h = window.screenHeight.coerceAtLeast(1)
        return node.bounds.centerX < w * 0.16f && node.bounds.centerY < h * 0.12f
    }
}
