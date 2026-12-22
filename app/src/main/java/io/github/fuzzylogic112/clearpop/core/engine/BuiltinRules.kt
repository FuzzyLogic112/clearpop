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
     * System overlays, status bars, IMEs, and ClearPop itself that emit frequent background
     * AccessibilityEvents (e.g., live status-bar network speed "0.07 KB/s" or floating orb)
     * and must NEVER be treated as a foreground app switch.
     */
    val TRANSIENT_OVERLAY_PACKAGES: Set<String> = setOf(
        "io.github.fuzzylogic112.clearpop",
        "io.github.fuzzylogic112.clearpop.debug",
        "android",
        "com.android.systemui",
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
    )

    fun isTransientOverlayPackage(packageName: String): Boolean {
        if (packageName in TRANSIENT_OVERLAY_PACKAGES) return true
        val lower = packageName.lowercase()
        return lower.contains("inputmethod") || lower.endsWith(".ime") || lower.contains("keyboard")
    }

    /**
     * Core system, launcher, OEM security/installer, IME, and sensitive banking packages
     * skipped by default across Xiaomi/HyperOS, Huawei/HarmonyOS, Honor/MagicOS, OPPO/ColorOS,
     * vivo/OriginOS, Samsung/OneUI, Meizu/Flyme, and AOSP.
     */
    val DEFAULT_SAFE_WHITELIST: Set<String> = TRANSIENT_OVERLAY_PACKAGES + setOf(
        // Core Android system & installers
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
        Regex("^跳\\s*过$"),
        Regex("^跳\\s*過$"),
        Regex("^跳过广告$"),
        Regex("^点击跳过$"),
        Regex("^跳过\\s*[|｜·]?\\s*\\d{1,2}\\s*[sS秒]?$"),
        Regex("^\\d{1,2}\\s*[sS秒]?\\s*[|｜·]?\\s*跳\\s*过(广告)?$"),
        Regex("^跳过\\s*\\(\\s*\\d{1,2}\\s*[sS秒]?\\s*\\)$"),
        Regex("^\\(\\s*\\d{1,2}\\s*[sS秒]?\\s*\\)\\s*跳过$"),
        Regex("^(?i)skip(\\s*ad)?(\\s*\\d{1,2}s?)?$"),
        Regex("^(?i)\\d{1,2}s?\\s*skip$"),
    )

    private val SPLASH_ID_HINTS = listOf(
        "skip_btn",
        "btn_skip",
        "tv_skip",
        "iv_skip",
        "toskip",
        "to_skip",
        "splash_skip",
        "ad_skip",
        "skip_view",
        "skip_layout",
        "tt_splash_skip_btn",
        "ksad_splash_skip",
        "gdt_splash_skip",
    )

    private val SPLASH_ID_FORBIDDEN_SUBSTRINGS = listOf(
        "video",
        "head",
        "tail",
        "intro",
        "guide",
        "login",
        "user_name",
        "nickname",
        "author",
        "comment",
        "search",
        "chat",
        "message",
        "input",
        "edit",
    )

    private val SPLASH_EXCLUDED_ACTIVITY_KEYWORDS = listOf(
        "SearchActivity",
        "NoteDetailActivity",
        "DetailFeedActivity",
        "CommentListActivity",
        "ShortContainerHostActivity",
        "ChatActivity",
        "MessageActivity",
        "SettingActivity",
        "SettingsActivity",
        "OrderActivity",
        "CheckoutActivity",
        "LoginActivity",
        "RegisterActivity",
    )

    /**
     * Screen-level non-splash exclusion signals (modeled on real-world anti-false-click rules):
     * if any of these appear visibly on screen, the page is an ordinary app screen (onboarding,
     * login, settings, checkout, video player), NOT a splash ad.
     */
    private val SPLASH_SCREEN_EXCLUDE_CONTAINS = listOf(
        "阅读并同意",
        "跳过片头",
        "跳过片尾",
        "跳过空白",
        "历史记录",
        "购物车",
        "确认订单",
        "选择偏好",
        "选择兴趣",
        "选择喜好",
        "获取验证码",
    )

    private val SPLASH_SCREEN_EXCLUDE_EXACT = setOf(
        "Submit",
        "NEXT",
        "书签",
        "覆盖",
        "选好了",
        "下一步",
        "设置",
    )

    private val SPLASH_NODE_FORBIDDEN_LABELS = setOf(
        "帮助",
        "取消",
        "退出",
        "返回",
    )

    /**
     * Strictly ad-specific resource IDs ONLY.
     * Deliberately excludes generic UI IDs ("popup_close", "banner_close", "iv_close") globally
     * so non-ad pages, WebViews, SKU drawers, and bottom sheets are NEVER closed by mistake.
     */
    private val HIGH_CONFIDENCE_POPUP_CLOSE_IDS = listOf(
        "ad_close",
        "close_ad",
        "iv_ad_close",
        "iv_close_ad",
        "btn_ad_close",
        "btn_close_ad",
        "dialog_ad_close",
        "splash_close",
        "interstitial_close",
        "tt_titlebar_close",
        "tt_insert_dislike_icon_img",
        "csj_btn_close",
        "topon_btn_close",
        "sig_ad_close",
        "ksad_ad_close",
        "ksad_interstitial_close",
        "gdt_ad_close",
        "bd_ad_close",
    )

    /**
     * Strictly ad-specific accessibility descriptions/labels ONLY.
     * Never guesses on generic "关闭" / "close" globally.
     */
    private val HIGH_CONFIDENCE_POPUP_CLOSE_DESCS = setOf(
        "关闭广告",
        "关闭推广",
        "关闭插屏广告",
        "关闭开屏广告",
        "close ad",
        "dismiss ad",
    )

    /**
     * If an ad-feedback menu is already open, do NOT click inside it.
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
        "给您发送通知",
        "开启消息通知",
        "打开消息通知",
        "可领奖励",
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
        "稍后更新",
        "不接收",
        "暂不开启",
        "坚持退出",
        "放弃奖励",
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
        if (isExcludedNonSplashScreen(window)) return null

        for (node in window.nodes) {
            if (!node.visibleToUser || !node.enabled || node.editable) continue
            if (!isCompactControl(node, window, maxWidthRatio = 0.48f, maxHeightRatio = 0.16f)) continue

            val textTrim = node.text?.trim().orEmpty()
            val descTrim = node.contentDescription?.trim().orEmpty()
            if (textTrim in SPLASH_NODE_FORBIDDEN_LABELS || descTrim in SPLASH_NODE_FORBIDDEN_LABELS) continue

            val resName = extractResourceEntry(node.viewIdResourceName)
            if (resName != null &&
                SPLASH_ID_FORBIDDEN_SUBSTRINGS.any { resName.contains(it, ignoreCase = true) }
            ) {
                continue
            }

            val candidates = listOfNotNull(
                textTrim.takeIf { it.isNotEmpty() },
                descTrim.takeIf { it.isNotEmpty() },
            )
            for (label in candidates) {
                if (label.length <= 12 &&
                    !label.contains("视频") &&
                    !label.contains("片头") &&
                    !label.contains("片尾") &&
                    SPLASH_TEXT_PATTERNS.any { it.matches(label) }
                ) {
                    return buildCompactClickTarget(
                        node = node,
                        label = label,
                        window = window,
                        nodeIndex = nodeIndex,
                        maxWidthRatio = 0.50f,
                        maxHeightRatio = 0.18f,
                    )
                }
            }

            if (resName != null &&
                SPLASH_ID_HINTS.any { resName.contains(it, ignoreCase = true) }
            ) {
                val label = textTrim.ifEmpty { "#$resName" }
                return buildCompactClickTarget(
                    node = node,
                    label = label,
                    window = window,
                    nodeIndex = nodeIndex,
                    maxWidthRatio = 0.50f,
                    maxHeightRatio = 0.18f,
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

    internal fun isExcludedNonSplashScreen(window: WindowSnapshot): Boolean {
        val act = window.activityClassName.orEmpty()
        if (act.isNotEmpty() && SPLASH_EXCLUDED_ACTIVITY_KEYWORDS.any { act.contains(it, ignoreCase = true) }) {
            return true
        }

        var hasHomeTab = false
        var hasSecondaryMainTab = false
        for (node in window.nodes) {
            if (!node.visibleToUser) continue
            val t = node.text?.trim().orEmpty()
            if (t.isNotEmpty()) {
                if (t in SPLASH_SCREEN_EXCLUDE_EXACT) return true
                if (SPLASH_SCREEN_EXCLUDE_CONTAINS.any { t.contains(it, ignoreCase = true) }) return true
                if (t == "首页") hasHomeTab = true
                if (t == "我的" || t == "消息" || t == "购物车" || t == "发现") hasSecondaryMainTab = true
            }
        }
        // Main bottom navigation bar is already visible -> splash ad is over, never click!
        if (hasHomeTab && hasSecondaryMainTab) return true
        return false
    }

    internal fun buildCompactClickTarget(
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

    internal fun isTopLeftNavZone(node: UiNodeSnapshot, window: WindowSnapshot): Boolean {
        val w = window.screenWidth.coerceAtLeast(1)
        val h = window.screenHeight.coerceAtLeast(1)
        return node.bounds.centerX < w * 0.16f && node.bounds.centerY < h * 0.12f
    }
}
