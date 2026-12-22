package io.github.fuzzylogic112.clearpop

import io.github.fuzzylogic112.clearpop.core.engine.CooldownTracker
import io.github.fuzzylogic112.clearpop.core.engine.PopupRuleEngine
import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.CustomMatchMode
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import io.github.fuzzylogic112.clearpop.core.model.EngineSettings
import io.github.fuzzylogic112.clearpop.core.model.MatchAction
import io.github.fuzzylogic112.clearpop.core.model.MatchSource
import io.github.fuzzylogic112.clearpop.core.model.NodeBounds
import io.github.fuzzylogic112.clearpop.core.model.UiNodeSnapshot
import io.github.fuzzylogic112.clearpop.core.model.WindowSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupRuleEngineTest {
    private val defaultSettings = EngineSettings(
        masterEnabled = true,
        pausedUntilMs = 0L,
        enabledBuiltins = BuiltinStrategy.entries.toSet(),
        whitelistedPackages = emptySet(),
        cooldownMs = 1200L,
        maxClicksPerWindow = 3,
    )

    private fun makeWindow(
        pkg: String = "com.demo.shopping",
        activity: String? = "com.demo.shopping.SplashActivity",
        nodes: List<UiNodeSnapshot>,
        capturedAtMs: Long = 10_000L,
    ) = WindowSnapshot(
        packageName = pkg,
        activityClassName = activity,
        screenWidth = 1080,
        screenHeight = 2400,
        nodes = nodes,
        capturedAtMs = capturedAtMs,
    )

    @Test
    fun `matches standard Chinese splash skip button with countdown`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 1,
                    text = "跳过 3s",
                    clickable = true,
                    bounds = NodeBounds(840, 120, 1020, 200),
                ),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings)
        assertNotNull(decision)
        assertEquals("builtin:SPLASH_SKIP", decision!!.ruleId)
        assertEquals(MatchSource.BUILTIN, decision.source)
        assertEquals("跳过 3s", decision.matchedLabel)
        assertEquals(MatchAction.ClickNode(1, 930f, 160f), decision.action)
    }

    @Test
    fun `matches English Skip Ad button and resolves clickable parent when text node is not clickable`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 10,
                    clickable = true,
                    bounds = NodeBounds(820, 100, 1030, 190),
                ),
                UiNodeSnapshot(
                    nodeId = 11,
                    parentId = 10,
                    text = "Skip Ad",
                    clickable = false,
                    bounds = NodeBounds(840, 115, 1010, 175),
                ),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings)
        assertNotNull(decision)
        assertEquals(10, (decision!!.action as MatchAction.ClickNode).nodeId)
    }

    @Test
    fun `matches known splash skip resource ID even without text`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 7,
                    viewIdResourceName = "com.demo.app:id/tt_splash_skip_btn",
                    clickable = true,
                    bounds = NodeBounds(860, 110, 1020, 185),
                ),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings)
        assertNotNull(decision)
        assertEquals("builtin:SPLASH_SKIP", decision!!.ruleId)
    }

    @Test
    fun `rejects long chat sentence containing word skip to prevent false positives`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            pkg = "com.demo.chat",
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 2,
                    text = "点击这里可以跳过广告教程分享给你",
                    clickable = true,
                    bounds = NodeBounds(100, 500, 880, 620),
                ),
            ),
        )
        assertNull(engine.evaluate(win, defaultSettings))
    }

    @Test
    fun `matches high-confidence popup ad close button by contentDescription`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 20,
                    contentDescription = "关闭广告",
                    clickable = true,
                    bounds = NodeBounds(920, 420, 1000, 500),
                ),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings)
        assertNotNull(decision)
        assertEquals("builtin:POPUP_CLOSE", decision!!.ruleId)
        assertEquals("关闭广告", decision.matchedLabel)
    }

    @Test
    fun `never clicks generic close button on shopping promo pages to prevent false closing of non-ad pages`() {
        val engine = PopupRuleEngine()
        val promoPage = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 1,
                    text = "会员特惠 限时优惠立即领取",
                    bounds = NodeBounds(140, 700, 940, 900),
                ),
                UiNodeSnapshot(
                    nodeId = 2,
                    contentDescription = "关闭",
                    clickable = true,
                    bounds = NodeBounds(490, 1720, 590, 1820),
                ),
            ),
        )
        assertNull(engine.evaluate(promoPage, defaultSettings))
    }

    @Test
    fun `rejects top-left navigation close icon even when promo text exists`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "限时优惠", bounds = NodeBounds(140, 700, 940, 900)),
                UiNodeSnapshot(
                    nodeId = 2,
                    contentDescription = "关闭",
                    clickable = true,
                    bounds = NodeBounds(24, 96, 120, 192),
                ),
            ),
        )
        assertNull(engine.evaluate(win, defaultSettings))
    }

    @Test
    fun `rejects generic close button when no ad context exists in window`() {
        val engine = PopupRuleEngine()
        val normalSheet = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "收货地址管理", bounds = NodeBounds(100, 300, 600, 380)),
                UiNodeSnapshot(
                    nodeId = 2,
                    contentDescription = "关闭",
                    clickable = true,
                    bounds = NodeBounds(920, 320, 1000, 400),
                ),
            ),
        )
        assertNull(engine.evaluate(normalSheet, defaultSettings))
    }

    @Test
    fun `matches update prompt dismiss button when update context is present`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "发现新版本 v9.8.0", bounds = NodeBounds(160, 800, 920, 880)),
                UiNodeSnapshot(nodeId = 2, text = "立即更新", clickable = true, bounds = NodeBounds(560, 1300, 900, 1400)),
                UiNodeSnapshot(nodeId = 3, text = "暂不更新", clickable = true, bounds = NodeBounds(180, 1300, 520, 1400)),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings)
        assertNotNull(decision)
        assertEquals("builtin:UPDATE_RATING", decision!!.ruleId)
        assertEquals("暂不更新", decision.matchedLabel)
    }

    @Test
    fun `does NOT click later button when update or rating context is absent`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "是否保存当前草稿？", bounds = NodeBounds(160, 800, 920, 880)),
                UiNodeSnapshot(nodeId = 2, text = "以后再说", clickable = true, bounds = NodeBounds(180, 1300, 520, 1400)),
            ),
        )
        assertNull(engine.evaluate(win, defaultSettings))
    }

    @Test
    fun `matches teen mode notice button when teen mode context is present`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "为呵护未成年人健康成长，已推出青少年模式", bounds = NodeBounds(140, 900, 940, 1100)),
                UiNodeSnapshot(nodeId = 2, text = "我知道了", clickable = true, bounds = NodeBounds(240, 1360, 840, 1460)),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings)
        assertNotNull(decision)
        assertEquals("builtin:TEEN_NOTICE", decision!!.ruleId)
        assertEquals("我知道了", decision.matchedLabel)
    }

    @Test
    fun `never clicks I Know button on ordinary financial or system warning dialog`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "转账风险提示：请核对收款人姓名", bounds = NodeBounds(140, 900, 940, 1100)),
                UiNodeSnapshot(nodeId = 2, text = "我知道了", clickable = true, bounds = NodeBounds(240, 1360, 840, 1460)),
            ),
        )
        assertNull(engine.evaluate(win, defaultSettings))
    }

    @Test
    fun `respects default safe whitelist including ClearPop itself, SystemUI, and banking apps`() {
        val engine = PopupRuleEngine()
        val skipNode = listOf(
            UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, bounds = NodeBounds(840, 120, 1020, 200)),
        )
        assertNull(engine.evaluate(makeWindow(pkg = "io.github.fuzzylogic112.clearpop", nodes = skipNode), defaultSettings))
        assertNull(engine.evaluate(makeWindow(pkg = "com.android.systemui", nodes = skipNode), defaultSettings))
        assertNull(engine.evaluate(makeWindow(pkg = "com.icbc", nodes = skipNode), defaultSettings))
    }

    @Test
    fun `respects user custom package whitelist`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            pkg = "com.favorite.reader",
            nodes = listOf(UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, bounds = NodeBounds(840, 120, 1020, 200))),
        )
        val settings = defaultSettings.copy(whitelistedPackages = setOf("com.favorite.reader"))
        assertNull(engine.evaluate(win, settings))
    }

    @Test
    fun `pauses all scanning while user is typing in a focused editable field`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, bounds = NodeBounds(840, 120, 1020, 200)),
                UiNodeSnapshot(nodeId = 2, editable = true, focused = true, visibleToUser = true, bounds = NodeBounds(40, 1900, 900, 2020)),
            ),
        )
        assertNull(engine.evaluate(win, defaultSettings))
    }

    @Test
    fun `returns null when master toggle is off or temporary pause has not expired`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, bounds = NodeBounds(840, 120, 1020, 200))),
            capturedAtMs = 5_000L,
        )
        assertNull(engine.evaluate(win, defaultSettings.copy(masterEnabled = false), nowMs = 5_000L))
        assertNull(engine.evaluate(win, defaultSettings.copy(pausedUntilMs = 60_000L), nowMs = 5_000L))
        assertNotNull(engine.evaluate(win, defaultSettings.copy(pausedUntilMs = 4_000L), nowMs = 5_000L))
    }

    @Test
    fun `prioritizes custom View ID rule over built-in rules`() {
        val engine = PopupRuleEngine()
        val customRule = CustomRule(
            id = "rule-vip-close",
            name = "关闭专属VIP弹窗",
            packageName = "com.demo.shopping",
            matchMode = CustomMatchMode.VIEW_ID,
            viewId = "com.demo.shopping:id/vip_close_x",
        )
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, viewIdResourceName = "com.demo.shopping:id/vip_close_x", clickable = true, bounds = NodeBounds(900, 400, 980, 480)),
                UiNodeSnapshot(nodeId = 2, text = "跳过", clickable = true, bounds = NodeBounds(840, 120, 1020, 200)),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings, customRules = listOf(customRule))
        assertNotNull(decision)
        assertEquals(MatchSource.CUSTOM, decision!!.source)
        assertEquals("custom:rule-vip-close", decision.ruleId)
        assertEquals(1, (decision.action as MatchAction.ClickNode).nodeId)
    }

    @Test
    fun `supports custom keyword rule with required context and activity filter`() {
        val engine = PopupRuleEngine()
        val rule = CustomRule(
            id = "rule-coupon",
            name = "关闭红包浮窗",
            packageName = "com.demo.shopping",
            activityKeyword = "HomeActivity",
            matchMode = CustomMatchMode.KEYWORD,
            keyword = "不再领取",
            requiredContextKeywords = listOf("现金红包"),
        )
        val wrongActivity = makeWindow(
            activity = "com.demo.shopping.SettingsActivity",
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "送你现金红包", bounds = NodeBounds(100, 500, 900, 700)),
                UiNodeSnapshot(nodeId = 2, text = "不再领取", clickable = true, bounds = NodeBounds(400, 1500, 680, 1600)),
            ),
        )
        assertNull(engine.evaluate(wrongActivity, defaultSettings, listOf(rule)))

        val rightActivity = wrongActivity.copy(activityClassName = "com.demo.shopping.HomeActivity")
        val decision = engine.evaluate(rightActivity, defaultSettings, listOf(rule))
        assertNotNull(decision)
        assertEquals("custom:rule-coupon", decision!!.ruleId)
    }

    @Test
    fun `supports custom relative point rule scaled to screen resolution`() {
        val engine = PopupRuleEngine()
        val rule = CustomRule(
            id = "rule-canvas-ad",
            name = "自绘开屏右上角",
            packageName = "com.demo.game",
            activityKeyword = "Splash",
            matchMode = CustomMatchMode.RELATIVE_POINT,
            xRatio = 0.9f,
            yRatio = 0.08f,
            delayMs = 250L,
        )
        val win = makeWindow(
            pkg = "com.demo.game",
            activity = "com.demo.game.SplashAdActivity",
            nodes = emptyList(),
        )
        val decision = engine.evaluate(win, defaultSettings, listOf(rule))
        assertNotNull(decision)
        val tap = decision!!.action as MatchAction.TapCoordinate
        assertEquals(972f, tap.x, 0.5f)
        assertEquals(192f, tap.y, 0.5f)
        assertEquals(250L, tap.delayMs)
    }

    @Test
    fun `escalates once to gesture if ACTION_CLICK lingers then circuit-breaks to stop repeated spam`() {
        val engine = PopupRuleEngine(CooldownTracker())
        val win = makeWindow(
            nodes = listOf(UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, bounds = NodeBounds(840, 120, 1020, 200))),
        )
        // Attempt 1: initial clean ACTION_CLICK
        val first = engine.evaluate(win, defaultSettings, nowMs = 10_000L)
        assertNotNull(first)
        assertEquals(false, first!!.isRetryEscalation)
        assertEquals(false, (first.action as MatchAction.ClickNode).preferGesture)
        engine.recordTriggered(first, win.activityClassName, nowMs = 10_000L, usedGesture = false)

        // Rapid content-changed frames within 450ms -> suppressed (no flickering spam)
        assertNull(engine.evaluate(win, defaultSettings, nowMs = 10_200L))
        assertNull(engine.evaluate(win, defaultSettings, nowMs = 10_400L))

        // At +500ms if exact same skip button is STILL on screen -> escalate ONCE to gesture tap
        val retry = engine.evaluate(win, defaultSettings, nowMs = 10_500L)
        assertNotNull(retry)
        assertTrue(retry!!.isRetryEscalation)
        assertTrue((retry.action as MatchAction.ClickNode).preferGesture)
        engine.recordTriggered(retry, win.activityClassName, nowMs = 10_500L, usedGesture = true)

        // Circuit-breaker engaged: NEVER spams that same target again during the session
        assertNull(engine.evaluate(win, defaultSettings, nowMs = 11_500L))
        assertNull(engine.evaluate(win, defaultSettings, nowMs = 15_000L))
        assertNull(engine.evaluate(win, defaultSettings, nowMs = 25_000L))

        // Leaving app and returning starts a clean session -> skips immediately again
        engine.onForegroundPackageChanged("com.miui.home", nowMs = 25_500L)
        engine.onForegroundPackageChanged(win.packageName, nowMs = 26_000L)
        assertNotNull(engine.evaluate(win, defaultSettings, nowMs = 26_000L))
    }

    @Test
    fun `transient systemui status bar ticks and ClearPop overlay NEVER wipe foreground app locks`() {
        val engine = PopupRuleEngine(CooldownTracker())
        val win = makeWindow(
            pkg = "com.tmall.campus.and",
            activity = "com.tmall.campus.and.main.MainActivity",
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 1,
                    viewIdResourceName = "com.tmall.campus.and:id/close_btn",
                    clickable = true,
                    bounds = NodeBounds(490, 1700, 590, 1800),
                ),
            ),
        )
        val first = engine.evaluate(win, defaultSettings, nowMs = 10_000L)
        assertNotNull(first)
        engine.recordTriggered(first!!, win.activityClassName, nowMs = 10_000L, usedGesture = true)

        // Simulate Xiaomi status bar speed ("0.07 KB/s") & ClearPop floating orb firing every second
        engine.onForegroundPackageChanged("com.android.systemui", nowMs = 11_000L)
        engine.onForegroundPackageChanged("io.github.fuzzylogic112.clearpop", nowMs = 11_200L)
        engine.onForegroundPackageChanged("com.sohu.inputmethod.sogou.xiaomi", nowMs = 11_500L)
        engine.onForegroundPackageChanged("com.tmall.campus.and", nowMs = 12_000L)

        // Lock MUST survive transient overlays — zero repeated clicking!
        assertNull(engine.evaluate(win, defaultSettings, nowMs = 12_000L))
        assertNull(engine.evaluate(win, defaultSettings, nowMs = 18_000L))
    }

    @Test
    fun `disables global splash skip after 8-second launch window to stop false hits on in-app skip buttons`() {
        val engine = PopupRuleEngine(CooldownTracker())
        engine.onForegroundPackageChanged("com.demo.reader", nowMs = 10_000L)
        val inAppSkip = makeWindow(
            pkg = "com.demo.reader",
            activity = "com.demo.reader.ProfileSetupActivity",
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, bounds = NodeBounds(860, 120, 1020, 190)),
            ),
        )
        // After 9 seconds inside the app, "跳过" is NOT a splash ad -> must NOT click!
        assertNull(engine.evaluate(inAppSkip, defaultSettings, nowMs = 19_000L))
    }

    @Test
    fun `never clicks skip on non-splash login, video, or shopping screens even within launch window`() {
        val engine = PopupRuleEngine(CooldownTracker())
        val loginScreen = makeWindow(
            pkg = "com.demo.auth",
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "我已阅读并同意用户协议", bounds = NodeBounds(80, 1500, 900, 1580)),
                UiNodeSnapshot(nodeId = 2, text = "跳过", clickable = true, bounds = NodeBounds(860, 120, 1020, 190)),
            ),
        )
        assertNull(engine.evaluate(loginScreen, defaultSettings, nowMs = 10_500L))

        val cartScreen = makeWindow(
            pkg = "com.demo.mall",
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "购物车", bounds = NodeBounds(400, 100, 680, 170)),
                UiNodeSnapshot(nodeId = 2, text = "跳过", clickable = true, bounds = NodeBounds(860, 120, 1020, 190)),
            ),
        )
        assertNull(engine.evaluate(cartScreen, defaultSettings, nowMs = 10_500L))
    }

    @Test
    fun `matches Tmall Campus fullscreen ad, card ad, splash toSkip, and notify prompt cleanly without looping`() {
        // 1. Fullscreen ad close_btn on MainActivity
        val engine1 = PopupRuleEngine(CooldownTracker())
        val mainPopup = makeWindow(
            pkg = "com.tmall.campus.and",
            activity = "com.tmall.campus.and.main.MainActivity",
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 10,
                    viewIdResourceName = "com.tmall.campus.and:id/close_btn",
                    clickable = true,
                    bounds = NodeBounds(490, 1720, 590, 1820),
                ),
            ),
        )
        val d1 = engine1.evaluate(mainPopup, defaultSettings, nowMs = 10_000L)
        assertNotNull(d1)
        assertEquals("app:tmall_campus:fullscreen_ad", d1!!.ruleId)

        // 2. Card ad iv_close_ad on ToolsCaptureActivity
        val engine2 = PopupRuleEngine(CooldownTracker())
        val cardAd = makeWindow(
            pkg = "com.tmall.campus.and",
            activity = "com.tmall.campus.scancode.activity.ToolsCaptureActivity",
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 11,
                    viewIdResourceName = "com.tmall.campus.and:id/iv_close_ad",
                    clickable = true,
                    bounds = NodeBounds(920, 420, 1000, 500),
                ),
            ),
        )
        val d2 = engine2.evaluate(cardAd, defaultSettings, nowMs = 10_000L)
        assertNotNull(d2)
        assertEquals("app:tmall_campus:card_ad", d2!!.ruleId)

        // 3. Notification permission nagging ("获取通知权限" + "再想想")
        val engine3 = PopupRuleEngine(CooldownTracker())
        val notifyDialog = makeWindow(
            pkg = "com.tmall.campus.and",
            activity = "com.tmall.campus.and.main.MainActivity",
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "获取通知权限", bounds = NodeBounds(200, 900, 880, 980)),
                UiNodeSnapshot(nodeId = 2, text = "再想想", clickable = true, bounds = NodeBounds(200, 1300, 500, 1400)),
            ),
        )
        val d3 = engine3.evaluate(notifyDialog, defaultSettings, nowMs = 10_000L)
        assertNotNull(d3)
        assertEquals("app:tmall_campus:notify_prompt", d3!!.ruleId)

        // 4. Splash toSkip button & spaced "跳 过"
        val engine4 = PopupRuleEngine(CooldownTracker())
        val splashWin = makeWindow(
            pkg = "com.tmall.campus.and",
            activity = "com.tmall.campus.launcher.SplashActivity",
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 12,
                    viewIdResourceName = "com.tmall.campus.and:id/toSkip",
                    text = "跳 过",
                    clickable = true,
                    bounds = NodeBounds(860, 110, 1020, 185),
                ),
            ),
        )
        val d4 = engine4.evaluate(splashWin, defaultSettings, nowMs = 10_000L)
        assertNotNull(d4)
        assertEquals("builtin:SPLASH_SKIP", d4!!.ruleId)

        // 5. Non-ad top-left close icon on CampusWebActivity MUST NOT be clicked
        val engine5 = PopupRuleEngine(CooldownTracker())
        val topLeftNav = makeWindow(
            pkg = "com.tmall.campus.and",
            activity = "com.tmall.campus.bizwebview.ui.CampusWebActivity",
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 13,
                    viewIdResourceName = "com.tmall.campus.and:id/iv_close",
                    clickable = true,
                    bounds = NodeBounds(20, 90, 110, 180),
                ),
            ),
        )
        assertNull(engine5.evaluate(topLeftNav, defaultSettings, nowMs = 10_000L))
    }

    @Test
    fun `never climbs into full-screen clickable ad container and uses surgical gesture on compact skip button`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 1,
                    clickable = true,
                    bounds = NodeBounds(0, 0, 1080, 2400), // Full-screen ad container!
                ),
                UiNodeSnapshot(
                    nodeId = 2,
                    parentId = 1,
                    text = "跳过 5s",
                    clickable = false,
                    bounds = NodeBounds(860, 110, 1030, 190),
                ),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings)
        assertNotNull(decision)
        val click = decision!!.action as MatchAction.ClickNode
        assertEquals(2, click.nodeId) // Must target the compact skip button, NOT node 1!
        assertTrue(click.preferGesture) // Uses direct gesture on (945, 150)
    }

    @Test
    fun `rejects inline feed close icon inside dense scrollable RecyclerView to prevent feedback menu spam`() {
        val engine = PopupRuleEngine()
        val feedNodes = buildList {
            add(UiNodeSnapshot(nodeId = 1, className = "androidx.recyclerview.widget.RecyclerView", bounds = NodeBounds(0, 200, 1080, 2200)))
            add(UiNodeSnapshot(nodeId = 2, text = "限时优惠", bounds = NodeBounds(40, 400, 300, 460)))
            add(UiNodeSnapshot(nodeId = 3, contentDescription = "关闭", clickable = true, bounds = NodeBounds(940, 400, 1020, 460)))
            for (i in 4..45) {
                add(UiNodeSnapshot(nodeId = i, text = "推荐内容条目 $i", bounds = NodeBounds(40, 500 + i * 20, 900, 520 + i * 20)))
            }
        }
        val denseFeed = makeWindow(
            activity = "com.demo.feed.MainFeedActivity",
            nodes = feedNodes,
        )
        assertNull(engine.evaluate(denseFeed, defaultSettings))
    }

    @Test
    fun `never re-clicks inside ad feedback reason menu`() {
        val engine = PopupRuleEngine()
        val feedbackDialog = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "为什么看到此广告", bounds = NodeBounds(100, 900, 800, 980)),
                UiNodeSnapshot(nodeId = 2, text = "限时优惠", bounds = NodeBounds(100, 1000, 500, 1060)),
                UiNodeSnapshot(nodeId = 3, contentDescription = "关闭广告", clickable = true, bounds = NodeBounds(900, 900, 980, 980)),
            ),
        )
        assertNull(engine.evaluate(feedbackDialog, defaultSettings))
    }

    @Test
    fun `protects Huawei, Honor, Xiaomi, OPPO, vivo, Samsung OEM system managers and IMEs by default`() {
        val engine = PopupRuleEngine()
        val skipNode = listOf(
            UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, bounds = NodeBounds(840, 120, 1020, 200)),
        )
        val oemPkgs = listOf(
            "com.huawei.systemmanager",
            "com.huawei.ohos.inputmethod",
            "com.hihonor.systemmanager",
            "com.hihonor.android.launcher",
            "com.miui.securitycenter",
            "com.oplus.safecenter",
            "com.iqoo.secure",
            "com.samsung.android.honeyboard",
            "com.tencent.wetype",
        )
        for (pkg in oemPkgs) {
            assertNull("Expected OEM package $pkg to be safely whitelisted", engine.evaluate(makeWindow(pkg = pkg, nodes = skipNode), defaultSettings))
        }
    }

    @Test
    fun `disabling a built-in strategy prevents it from firing`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, bounds = NodeBounds(840, 120, 1020, 200))),
        )
        val noSplash = defaultSettings.copy(enabledBuiltins = setOf(BuiltinStrategy.TEEN_NOTICE))
        assertNull(engine.evaluate(win, noSplash))
    }

    @Test
    fun `ignores invisible or disabled skip nodes`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, visibleToUser = false, bounds = NodeBounds(840, 120, 1020, 200)),
                UiNodeSnapshot(nodeId = 2, text = "跳过", clickable = true, enabled = false, bounds = NodeBounds(840, 120, 1020, 200)),
            ),
        )
        assertNull(engine.evaluate(win, defaultSettings))
    }

    @Test
    fun `matches resource entry short name when custom viewId omits package prefix`() {
        val engine = PopupRuleEngine()
        val rule = CustomRule(
            id = "short-id",
            name = "短 ID 规则",
            packageName = "*",
            matchMode = CustomMatchMode.VIEW_ID,
            viewId = "promo_dismiss_btn",
        )
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 9,
                    viewIdResourceName = "com.any.app:id/promo_dismiss_btn",
                    clickable = true,
                    bounds = NodeBounds(480, 1600, 600, 1700),
                ),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings, listOf(rule))
        assertNotNull(decision)
        assertTrue(decision!!.ruleId == "custom:short-id")
    }

    @Test
    fun `matches parenthesized and reverse-order countdown splash labels`() {
        val engine = PopupRuleEngine()
        val variants = listOf("3秒跳过", "跳过 | 5s", "跳过(4s)", "(2) 跳过", "5s Skip", "点击跳过")
        for ((idx, label) in variants.withIndex()) {
            val win = makeWindow(
                pkg = "com.demo.v$idx",
                nodes = listOf(
                    UiNodeSnapshot(nodeId = 1, text = label, clickable = true, bounds = NodeBounds(840, 120, 1020, 200)),
                ),
            )
            assertNotNull("Expected match for splash label: $label", engine.evaluate(win, defaultSettings))
        }
    }

    @Test
    fun `rejects oversized full-screen container even when text matches skip`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 1,
                    text = "跳过",
                    clickable = true,
                    bounds = NodeBounds(0, 0, 1080, 2000),
                ),
            ),
        )
        assertNull(engine.evaluate(win, defaultSettings))
    }

    @Test
    fun `resolves two-hop clickable ancestor for nested icon wrapper`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, clickable = true, bounds = NodeBounds(860, 320, 960, 420)),
                UiNodeSnapshot(nodeId = 2, parentId = 1, clickable = false, bounds = NodeBounds(870, 330, 950, 410)),
                UiNodeSnapshot(
                    nodeId = 3,
                    parentId = 2,
                    contentDescription = "关闭广告",
                    clickable = false,
                    bounds = NodeBounds(880, 340, 940, 400),
                ),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings)
        assertNotNull(decision)
        assertEquals(1, (decision!!.action as MatchAction.ClickNode).nodeId)
    }

    @Test
    fun `ignores disabled custom rule and falls back to built-in rules`() {
        val engine = PopupRuleEngine()
        val disabledRule = CustomRule(
            id = "disabled-1",
            name = "已禁用自定义规则",
            packageName = "com.demo.shopping",
            matchMode = CustomMatchMode.KEYWORD,
            keyword = "跳过",
            enabled = false,
        )
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, bounds = NodeBounds(840, 120, 1020, 200)),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings, listOf(disabledRule))
        assertNotNull(decision)
        assertEquals(MatchSource.BUILTIN, decision!!.source)
    }

    @Test
    fun `matches rating prompt with harsh refuse button only when rating signal present`() {
        val engine = PopupRuleEngine()
        val ratingWin = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "喜欢我们吗？去评分支持一下", bounds = NodeBounds(140, 800, 940, 940)),
                UiNodeSnapshot(nodeId = 2, text = "残忍拒绝", clickable = true, bounds = NodeBounds(200, 1300, 500, 1400)),
            ),
        )
        val decision = engine.evaluate(ratingWin, defaultSettings)
        assertNotNull(decision)
        assertEquals("builtin:UPDATE_RATING", decision!!.ruleId)
    }

    @Test
    fun `matches high-confidence popup close resource ID without extra text`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 44,
                    viewIdResourceName = "com.demo.news:id/iv_ad_close",
                    clickable = true,
                    bounds = NodeBounds(920, 480, 1000, 560),
                ),
            ),
        )
        val decision = engine.evaluate(win, defaultSettings)
        assertNotNull(decision)
        assertEquals("builtin:POPUP_CLOSE", decision!!.ruleId)
        assertEquals(44, (decision.action as MatchAction.ClickNode).nodeId)
    }

    @Test
    fun `rejects empty packageName safely`() {
        val engine = PopupRuleEngine()
        val win = makeWindow(
            pkg = "   ",
            nodes = listOf(UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, bounds = NodeBounds(840, 120, 1020, 200))),
        )
        assertNull(engine.evaluate(win, defaultSettings))
    }

    @Test
    fun `custom keyword rule enforces maxTextLength cap to avoid accidental sentence clicks`() {
        val engine = PopupRuleEngine()
        val rule = CustomRule(
            id = "kw-short",
            name = "短词匹配",
            packageName = "com.demo.shopping",
            matchMode = CustomMatchMode.KEYWORD,
            keyword = "关闭",
            maxTextLength = 4,
        )
        val longTextWin = makeWindow(
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "请先确认是否要关闭此订单提醒", clickable = true, bounds = NodeBounds(100, 800, 900, 900)),
            ),
        )
        assertNull(engine.evaluate(longTextWin, defaultSettings, listOf(rule)))
    }
}
