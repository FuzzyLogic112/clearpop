package io.github.fuzzylogic112.clearpop.core.engine

import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.UiNodeSnapshot
import io.github.fuzzylogic112.clearpop.core.model.WindowSnapshot

data class ResolvedClickTarget(
    val node: UiNodeSnapshot,
    val label: String,
    val preferGesture: Boolean,
)

object BuiltinRules {
    /**
     * Core system, launcher, OEM security/installer, IME, and sensitive banking packages
     * skipped by default across Xiaomi/HyperOS, Huawei/HarmonyOS, Honor/MagicOS, OPPO/ColorOS,
     * vivo/OriginOS, Samsung/OneUI, Meizu/Flyme, and AOSP.
     */
    val DEFAULT_SAFE_WHITELIST: Set<String> = setOf(
        // ClearPop itself
        "io.github.fuzzylogic112.clearpop",
        "io.github.fuzzylogic112.clearpop.debug",
        // Core Android system & installers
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
        "com.android.camera",
        // OEM Launchers
        "com.miui.home",
        "com.huawei.android.launcher",
        "com.hihonor.android.launcher",
        "com.oppo.launcher",
        "com.android.launcher",
        "com.bbk.launcher2",
        "com.sec.android.app.launcher",
        "com.meizu.flyme.launcher",
        "com.google.android.apps.nexuslauncher",
        // OEM Security Centers, Package Installers & App Stores
        "com.miui.securitycenter",
        "com.miui.packageinstaller",
        "com.xiaomi.market",
        "com.huawei.systemmanager",
        "com.huawei.appmarket",
        "com.huawei.android.internal.app",
        "com.huawei.camera",
        "com.hihonor.systemmanager",
        "com.hihonor.appmarket",
        "com.hihonor.camera",
        "com.coloros.safecenter",
        "com.oplus.safecenter",
        "com.heytap.market",
        "com.iqoo.secure",
        "com.vivo.permissionmanager",
        "com.bbk.appstore",
        "com.vivo.appstore",
        "com.samsung.android.lool",
        "com.samsung.android.packageinstaller",
        "com.meizu.safe",
        // Input Methods (IMEs across all OEMs)
        "com.sohu.inputmethod.sogou",
        "com.sohu.inputmethod.sogou.xiaomi",
        "com.sohu.inputmethod.sogou.oppo",
        "com.sohu.inputmethod.sogou.vivo",
        "com.baidu.input",
        "com.baidu.input_mi",
        "com.baidu.input_huawei",
        "com.baidu.input_oppo",
        "com.baidu.input_vivo",
        "com.iflytek.inputmethod",
        "com.iflytek.inputmethod.miui",
        "com.huawei.ohos.inputmethod",
        "com.hihonor.inputmethod",
        "com.samsung.android.honeyboard",
        "com.meizu.flyme.input",
        "com.tencent.wetype",
        "com.tencent.qqpinyin",
        "com.google.android.inputmethod.latin",
        // Major Banking & Payment Apps
        "com.icbc",
        "com.chinamworld.main",
        "com.cmb.pb",
        "com.android.bankabc",
        "com.chinamworld.bocmbci",
        "com.bankcomm.Bankcomm",
        "com.yitong.mbank.psbc",
        "com.cib.cibmb",
        "com.ecitic.bank.mobile",
        "com.unionpay",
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

    /**
     * Focused modal/promo popup signals. Deliberately omits generic feed words like "广告"/"推广"/"去看看"
     * alone so normal scrollable feeds don't trigger repeated clicks on inline feedback 'x' buttons.
     */
    private val MODAL_PROMO_CONTEXT_SIGNALS = listOf(
        "限时优惠",
        "会员特惠",
        "领红包",
        "立即领取",
        "立即开通",
        "专属福利",
        "新人专享",
        "恭喜获得",
        "签到领",
        "免费试用",
        "关闭广告",
        "关闭弹窗",
    )

    /**
     * If an ad-feedback menu is already open (from clicking an inline feed ad 'x'), do NOT
     * keep clicking generic close icons inside it.
     */
    private val AD_FEEDBACK_MENU_SIGNALS = listOf(
        "为什么看到此广告",
        "举报广告",
        "屏蔽此广告",
        "减少此类推荐",
        "选择关闭原因",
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
    ): ResolvedClickTarget? {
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
    ): ResolvedClickTarget? {
        for (node in window.nodes) {
            if (!node.visibleToUser || !node.enabled || node.editable) continue
            if (!isCompactControl(node, window, maxWidthRatio = 0.50f, maxHeightRatio = 0.18f)) continue

            val candidates = listOfNotNull(
                node.text?.trim()?.takeIf { it.isNotEmpty() },
                node.contentDescription?.trim()?.takeIf { it.isNotEmpty() },
            )
            for (label in candidates) {
                if (label.length <= 12 && SPLASH_TEXT_PATTERNS.any { it.matches(label) }) {
                    return buildCompactClickTarget(
                        node = node,
                        label = label,
                        window = window,
                        nodeIndex = nodeIndex,
                        maxWidthRatio = 0.52f,
                        maxHeightRatio = 0.20f,
                    )
                }
            }

            val resName = extractResourceEntry(node.viewIdResourceName)
            if (resName != null && SPLASH_ID_HINTS.any { resName.contains(it, ignoreCase = true) }) {
                val label = node.text?.trim()?.takeIf { it.isNotEmpty() } ?: "#$resName"
                return buildCompactClickTarget(
                    node = node,
                    label = label,
                    window = window,
                    nodeIndex = nodeIndex,
                    maxWidthRatio = 0.52f,
                    maxHeightRatio = 0.20f,
                )
            }
        }
        return null
    }

    private fun matchPopupClose(
        window: WindowSnapshot,
        nodeIndex: Map<Int, UiNodeSnapshot>,
    ): ResolvedClickTarget? {
        if (windowContainsAnySignal(window, AD_FEEDBACK_MENU_SIGNALS)) return null

        val isLikelyModal = looksLikeModalPopup(window)
        val hasModalPromoContext = isLikelyModal && windowContainsAnySignal(window, MODAL_PROMO_CONTEXT_SIGNALS)

        for (node in window.nodes) {
            if (!node.visibleToUser || !node.enabled || node.editable) continue
            if (!isCompactControl(node, window, maxWidthRatio = 0.24f, maxHeightRatio = 0.14f)) continue
            if (isTopLeftNavZone(node, window)) continue

            val resName = extractResourceEntry(node.viewIdResourceName)
            if (resName != null && HIGH_CONFIDENCE_POPUP_CLOSE_IDS.any { resName.contains(it, ignoreCase = true) }) {
                return buildCompactClickTarget(
                    node = node,
                    label = "#$resName",
                    window = window,
                    nodeIndex = nodeIndex,
                    maxWidthRatio = 0.28f,
                    maxHeightRatio = 0.16f,
                )
            }

            val desc = node.contentDescription?.trim().orEmpty()
            val text = node.text?.trim().orEmpty()
            val normalizedDesc = desc.lowercase()
            val normalizedText = text.lowercase()

            if (normalizedDesc in HIGH_CONFIDENCE_POPUP_CLOSE_DESCS ||
                normalizedText in HIGH_CONFIDENCE_POPUP_CLOSE_DESCS
            ) {
                return buildCompactClickTarget(
                    node = node,
                    label = desc.ifEmpty { text },
                    window = window,
                    nodeIndex = nodeIndex,
                    maxWidthRatio = 0.28f,
                    maxHeightRatio = 0.16f,
                )
            }

            if (hasModalPromoContext && (normalizedDesc in GENERIC_CLOSE_LABELS || normalizedText in GENERIC_CLOSE_LABELS)) {
                return buildCompactClickTarget(
                    node = node,
                    label = desc.ifEmpty { text },
                    window = window,
                    nodeIndex = nodeIndex,
                    maxWidthRatio = 0.28f,
                    maxHeightRatio = 0.16f,
                )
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
    ): ResolvedClickTarget? {
        if (!windowContainsAnySignal(window, contextSignals)) return null

        for (node in window.nodes) {
            if (!node.visibleToUser || !node.enabled || node.editable) continue
            val label = node.text?.trim()?.takeIf { it.isNotEmpty() }
                ?: node.contentDescription?.trim()?.takeIf { it.isNotEmpty() }
                ?: continue
            if (label.length > maxLabelLen) continue
            if (label in dismissLabels) {
                val target = resolveCompactClickableTarget(
                    node = node,
                    nodeIndex = nodeIndex,
                    window = window,
                    maxWidthRatio = 0.85f,
                    maxHeightRatio = 0.18f,
                ) ?: continue
                return ResolvedClickTarget(node = target, label = label, preferGesture = false)
            }
        }
        return null
    }

    /**
     * Builds a safe click target:
     * - If the node itself or a COMPACT ancestor (within maxWidthRatio x maxHeightRatio) is clickable,
     *   returns that compact clickable node (never climbing into a full-screen ad container!).
     * - If only an oversized ancestor or no ancestor is clickable, falls back to dispatching a clean
     *   gesture tap directly on the matched button's own bounds (preferGesture = true).
     */
    private fun buildCompactClickTarget(
        node: UiNodeSnapshot,
        label: String,
        window: WindowSnapshot,
        nodeIndex: Map<Int, UiNodeSnapshot>,
        maxWidthRatio: Float,
        maxHeightRatio: Float,
    ): ResolvedClickTarget {
        val compactClickable = resolveCompactClickableTarget(
            node = node,
            nodeIndex = nodeIndex,
            window = window,
            maxWidthRatio = maxWidthRatio,
            maxHeightRatio = maxHeightRatio,
        )
        return if (compactClickable != null) {
            ResolvedClickTarget(node = compactClickable, label = label, preferGesture = false)
        } else {
            ResolvedClickTarget(node = node, label = label, preferGesture = true)
        }
    }

    /**
     * Distinguishes true modal/dialog popups from dense scrollable home feeds so generic
     * "关闭" buttons on feed banners don't repeatedly open feedback menus.
     */
    internal fun looksLikeModalPopup(window: WindowSnapshot): Boolean {
        val act = window.activityClassName.orEmpty().lowercase()
        if (act.contains("dialog") || act.contains("popup") || act.contains("modal") || act.contains("adactivity")) {
            return true
        }
        val hasScrollFeed = window.nodes.any { node ->
            val cls = node.className.orEmpty()
            cls.contains("RecyclerView", ignoreCase = true) ||
                cls.contains("ListView", ignoreCase = true) ||
                cls.contains("ViewPager", ignoreCase = true)
        }
        if (hasScrollFeed && window.nodes.size > 35) {
            return false
        }
        return window.nodes.size <= 55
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

    internal fun resolveCompactClickableTarget(
        node: UiNodeSnapshot,
        nodeIndex: Map<Int, UiNodeSnapshot>,
        window: WindowSnapshot,
        maxWidthRatio: Float = 0.55f,
        maxHeightRatio: Float = 0.22f,
    ): UiNodeSnapshot? {
        if (node.clickable && node.enabled) return node
        var currentParentId = node.parentId
        var hops = 0
        while (currentParentId != null && hops < 2) {
            val parent = nodeIndex[currentParentId] ?: break
            if (parent.clickable &&
                parent.enabled &&
                parent.visibleToUser &&
                !parent.editable &&
                isCompactControl(parent, window, maxWidthRatio = maxWidthRatio, maxHeightRatio = maxHeightRatio)
            ) {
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

    internal fun isCompactControl(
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
