package io.github.fuzzylogic112.clearpop.core.engine

import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.CustomMatchMode
import io.github.fuzzylogic112.clearpop.core.model.CustomRule

data class FastQueryPlan(
    val viewIds: List<String>,
    val textQueries: List<String>,
    val shouldRunBfsFallback: Boolean,
)

/**
 * Pure Kotlin planner inspired by GKD's fastQuery architecture.
 * Computes exact Android Accessibility native IPC queries (findAccessibilityNodeInfosByViewId /
 * findAccessibilityNodeInfosByText) so matching nodes are located in <2ms across 1,000+ node
 * hierarchies without ever being truncated by BFS node limits.
 */
object FastQueryPlanner {
    private val UNIVERSAL_AD_VIEW_ID_ENTRIES = listOf(
        "tt_splash_skip_btn",
        "tt_titlebar_close",
        "tt_insert_dislike_icon_img",
        "csj_btn_close",
        "topon_btn_close",
        "sig_ad_close",
        "ksad_splash_skip",
        "ksad_ad_close",
        "ksad_interstitial_close",
        "gdt_splash_skip",
        "gdt_ad_close",
        "iv_close_ad",
        "iv_ad_close",
        "ad_close",
        "close_ad",
        "btn_ad_close",
        "skip_btn",
        "btn_skip",
        "tv_skip",
        "toSkip",
    )

    private val SPLASH_TEXT_QUERIES = listOf("跳过", "跳 过", "Skip")
    private val UPDATE_TEXT_QUERIES = listOf("暂不更新", "暂不升级", "以后再说", "残忍拒绝")
    private val TEEN_TEXT_QUERIES = listOf("我知道了", "暂不开启")

    fun buildPlan(
        packageName: String,
        elapsedInSessionMs: Long,
        enabledBuiltins: Set<BuiltinStrategy>,
        customRules: List<CustomRule>,
        isWindowStateChanged: Boolean,
    ): FastQueryPlan {
        if (packageName.isBlank() || packageName in BuiltinRules.DEFAULT_SAFE_WHITELIST) {
            return FastQueryPlan(emptyList(), emptyList(), shouldRunBfsFallback = false)
        }

        val viewIds = LinkedHashSet<String>()
        val textQueries = LinkedHashSet<String>()
        val inSplashWindow = elapsedInSessionMs <= PopupRuleEngine.SPLASH_MATCH_WINDOW_MS

        // 1. User custom rules scoped to this package (plain name, hashCode, or wildcard '*')
        val pkgHash = packageName.hashCode().toString()
        var hasCustomForPackage = false
        for (rule in customRules) {
            if (!rule.enabled) continue
            if (rule.packageName != "*" && rule.packageName != packageName && rule.packageName != pkgHash) continue
            hasCustomForPackage = true
            when (rule.matchMode) {
                CustomMatchMode.VIEW_ID -> {
                    val raw = rule.viewId?.trim().orEmpty()
                    if (raw.isNotEmpty()) {
                        viewIds.add(if (raw.contains(":id/")) raw else "$packageName:id/$raw")
                    }
                }
                CustomMatchMode.KEYWORD -> {
                    val kw = rule.keyword?.trim().orEmpty()
                    if (kw.isNotEmpty()) textQueries.add(kw)
                }
                CustomMatchMode.RELATIVE_POINT -> Unit
                CustomMatchMode.CONDITION_ACTION -> {
                    val (cIds, cTexts) = LiTiaotiaoPatternMatcher.extractFastQueryHints(rule.conditionExpr, packageName)
                    val (aIds, aTexts) = LiTiaotiaoPatternMatcher.extractFastQueryHints(rule.actionExpr, packageName)
                    viewIds.addAll(cIds)
                    viewIds.addAll(aIds)
                    textQueries.addAll(cTexts)
                    textQueries.addAll(aTexts)
                }
            }
        }

        // 2. Curated app-specific precision view IDs & texts
        val appSpec = AppSpecificRules.fastQueriesFor(packageName, enabledBuiltins)
        viewIds.addAll(appSpec.first)
        textQueries.addAll(appSpec.second)

        // 3. Built-in global high-precision queries
        if (BuiltinStrategy.SPLASH_SKIP in enabledBuiltins && inSplashWindow) {
            textQueries.addAll(SPLASH_TEXT_QUERIES)
            for (entry in UNIVERSAL_AD_VIEW_ID_ENTRIES) {
                viewIds.add("$packageName:id/$entry")
            }
        } else if (BuiltinStrategy.POPUP_CLOSE in enabledBuiltins) {
            for (entry in listOf(
                "tt_titlebar_close",
                "tt_insert_dislike_icon_img",
                "ksad_ad_close",
                "ksad_interstitial_close",
                "gdt_ad_close",
                "iv_close_ad",
                "iv_ad_close",
                "ad_close",
                "close_ad",
            )) {
                viewIds.add("$packageName:id/$entry")
            }
        }

        if (isWindowStateChanged) {
            if (BuiltinStrategy.UPDATE_RATING in enabledBuiltins) {
                textQueries.addAll(UPDATE_TEXT_QUERIES)
            }
            if (BuiltinStrategy.TEEN_NOTICE in enabledBuiltins) {
                textQueries.addAll(TEEN_TEXT_QUERIES)
            }
        }

        // Only run BFS fallback during launch window, window state changes, or when the user
        // has active custom/app-specific rules — keeps idle feed scrolling near-zero overhead!
        val shouldRunBfs = inSplashWindow || isWindowStateChanged || hasCustomForPackage || appSpec.first.isNotEmpty()

        return FastQueryPlan(
            viewIds = viewIds.toList(),
            textQueries = textQueries.toList(),
            shouldRunBfsFallback = shouldRunBfs,
        )
    }
}
