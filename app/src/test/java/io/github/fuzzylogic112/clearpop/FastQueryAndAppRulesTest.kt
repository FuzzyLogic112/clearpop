package io.github.fuzzylogic112.clearpop

import io.github.fuzzylogic112.clearpop.core.engine.CooldownTracker
import io.github.fuzzylogic112.clearpop.core.engine.FastQueryPlanner
import io.github.fuzzylogic112.clearpop.core.engine.PopupRuleEngine
import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.CustomMatchMode
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import io.github.fuzzylogic112.clearpop.core.model.EngineSettings
import io.github.fuzzylogic112.clearpop.core.model.NodeBounds
import io.github.fuzzylogic112.clearpop.core.model.UiNodeSnapshot
import io.github.fuzzylogic112.clearpop.core.model.WindowSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FastQueryAndAppRulesTest {
    private val settings = EngineSettings(
        masterEnabled = true,
        enabledBuiltins = BuiltinStrategy.entries.toSet(),
    )

    private fun win(
        pkg: String,
        act: String?,
        nodes: List<UiNodeSnapshot>,
        nowMs: Long = 10_000L,
    ) = WindowSnapshot(
        packageName = pkg,
        activityClassName = act,
        screenWidth = 1080,
        screenHeight = 2400,
        nodes = nodes,
        capturedAtMs = nowMs,
    )

    @Test
    fun `FastQueryPlanner generates Tmall Campus exact IDs and drops splash text queries after 8s`() {
        val launchPlan = FastQueryPlanner.buildPlan(
            packageName = "com.tmall.campus.and",
            elapsedInSessionMs = 1_500L,
            enabledBuiltins = BuiltinStrategy.entries.toSet(),
            customRules = emptyList(),
            isWindowStateChanged = true,
        )
        assertTrue("com.tmall.campus.and:id/close_btn" in launchPlan.viewIds)
        assertTrue("com.tmall.campus.and:id/iv_close_ad" in launchPlan.viewIds)
        assertTrue("com.tmall.campus.and:id/toSkip" in launchPlan.viewIds)
        assertTrue("跳过" in launchPlan.textQueries)

        val idleScrollPlan = FastQueryPlanner.buildPlan(
            packageName = "com.example.ordinary",
            elapsedInSessionMs = 15_000L,
            enabledBuiltins = BuiltinStrategy.entries.toSet(),
            customRules = emptyList(),
            isWindowStateChanged = false,
        )
        assertFalse("跳过" in idleScrollPlan.textQueries)
        assertFalse(idleScrollPlan.shouldRunBfsFallback)
    }

    @Test
    fun `FastQueryPlanner includes user custom viewId and keyword queries and skips whitelisted packages`() {
        val custom = listOf(
            CustomRule(
                id = "c1",
                name = "自定义弹窗",
                packageName = "com.custom.app",
                matchMode = CustomMatchMode.VIEW_ID,
                viewId = "my_ad_x",
            ),
            CustomRule(
                id = "c2",
                name = "自定义词",
                packageName = "*",
                matchMode = CustomMatchMode.KEYWORD,
                keyword = "稍后再看",
            ),
        )
        val plan = FastQueryPlanner.buildPlan(
            packageName = "com.custom.app",
            elapsedInSessionMs = 20_000L,
            enabledBuiltins = BuiltinStrategy.entries.toSet(),
            customRules = custom,
            isWindowStateChanged = false,
        )
        assertTrue("com.custom.app:id/my_ad_x" in plan.viewIds)
        assertTrue("稍后再看" in plan.textQueries)
        assertTrue(plan.shouldRunBfsFallback)

        val safePlan = FastQueryPlanner.buildPlan(
            packageName = "com.android.systemui",
            elapsedInSessionMs = 500L,
            enabledBuiltins = BuiltinStrategy.entries.toSet(),
            customRules = custom,
            isWindowStateChanged = true,
        )
        assertTrue(safePlan.viewIds.isEmpty())
        assertTrue(safePlan.textQueries.isEmpty())
        assertFalse(safePlan.shouldRunBfsFallback)
    }

    @Test
    fun `never false-clicks username containing skip or search or home-tab screens`() {
        val engine = PopupRuleEngine(CooldownTracker())

        // Real-world Xiaohongshu false-click case: username viewId contains user_name
        val usernameWin = win(
            pkg = "com.xingin.xhs",
            act = "com.xingin.xhs.index.v2.IndexActivityV2",
            nodes = listOf(
                UiNodeSnapshot(
                    nodeId = 1,
                    viewIdResourceName = "com.xingin.xhs:id/tv_user_name",
                    text = "跳过",
                    clickable = true,
                    bounds = NodeBounds(100, 500, 260, 560),
                ),
            ),
        )
        assertNull(engine.evaluate(usernameWin, settings, nowMs = 10_200L))

        // SearchActivity is strictly excluded from splash skip
        val searchWin = win(
            pkg = "com.jingdong.app.mall",
            act = "com.jd.lib.search.view.Activity.SearchActivity",
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "跳过", clickable = true, bounds = NodeBounds(860, 120, 1020, 190)),
            ),
        )
        assertNull(engine.evaluate(searchWin, settings, nowMs = 10_200L))

        // Home-tab bar already visible ("首页" + "我的") -> splash is already over!
        val homeTabWin = win(
            pkg = "com.demo.app",
            act = "com.demo.app.MainActivity",
            nodes = listOf(
                UiNodeSnapshot(nodeId = 1, text = "首页", bounds = NodeBounds(40, 2240, 200, 2360)),
                UiNodeSnapshot(nodeId = 2, text = "我的", bounds = NodeBounds(860, 2240, 1020, 2360)),
                UiNodeSnapshot(nodeId = 3, text = "跳过", clickable = true, bounds = NodeBounds(860, 120, 1020, 190)),
            ),
        )
        assertNull(engine.evaluate(homeTabWin, settings, nowMs = 10_200L))
    }

    @Test
    fun `matches curated app rules for Xiaohongshu, JD, Zhihu, Weibo, Meituan, CloudMusic, and Baidu`() {
        // Xiaohongshu splash countdown
        val xhs = PopupRuleEngine(CooldownTracker()).evaluate(
            win(
                "com.xingin.xhs",
                "com.xingin.xhs.index.v2.IndexActivityV2",
                listOf(UiNodeSnapshot(1, viewIdResourceName = "com.xingin.xhs:id/splash_count_down_view", clickable = true, bounds = NodeBounds(880, 110, 1030, 180))),
            ),
            settings,
        )
        assertEquals("app:xhs:splash", xhs?.ruleId)

        // JD cart floating egg ad
        val jd = PopupRuleEngine(CooldownTracker()).evaluate(
            win(
                "com.jingdong.app.mall",
                "com.jingdong.app.mall.MainFrameActivity",
                listOf(UiNodeSnapshot(1, viewIdResourceName = "com.jd.lib.cart.feature:id/iv_egg_close", clickable = true, bounds = NodeBounds(940, 1500, 1020, 1580))),
            ),
            settings,
        )
        assertEquals("app:jd:cart_egg_ad", jd?.ruleId)

        // Zhihu splash skip
        val zhihu = PopupRuleEngine(CooldownTracker()).evaluate(
            win(
                "com.zhihu.android",
                "com.zhihu.android.app.ui.activity.LauncherActivity",
                listOf(UiNodeSnapshot(1, viewIdResourceName = "com.zhihu.android:id/btn_skip", clickable = true, bounds = NodeBounds(860, 120, 1020, 190))),
            ),
            settings,
        )
        assertEquals("app:zhihu:splash", zhihu?.ruleId)

        // Weibo notify guide
        val weibo = PopupRuleEngine(CooldownTracker()).evaluate(
            win(
                "com.sina.weibo",
                "com.sina.weibo.notifyguidev2.NotifyGuideV2Activity",
                listOf(UiNodeSnapshot(1, viewIdResourceName = "com.sina.weibo:id/bt_cancel", text = "暂不开启", clickable = true, bounds = NodeBounds(240, 1600, 840, 1700))),
            ),
            settings,
        )
        assertEquals("app:weibo:notify_guide", weibo?.ruleId)

        // Meituan upgrade dialog
        val meituan = PopupRuleEngine(CooldownTracker()).evaluate(
            win(
                "com.sankuai.meituan",
                "com.meituan.android.upgrade.UpgradeDialogActivity",
                listOf(
                    UiNodeSnapshot(1, viewIdResourceName = "com.sankuai.meituan:id/update_logo", bounds = NodeBounds(200, 600, 880, 900)),
                    UiNodeSnapshot(2, viewIdResourceName = "com.sankuai.meituan:id/btn_close", clickable = true, bounds = NodeBounds(490, 1650, 590, 1750)),
                ),
            ),
            settings,
        )
        assertEquals("app:meituan:upgrade", meituan?.ruleId)

        // NetEase CloudMusic card ad
        val music = PopupRuleEngine(CooldownTracker()).evaluate(
            win(
                "com.netease.cloudmusic",
                "com.netease.cloudmusic.activity.MainActivity",
                listOf(UiNodeSnapshot(1, viewIdResourceName = "com.netease.cloudmusic:id/adTagView", clickable = true, bounds = NodeBounds(920, 700, 1010, 760))),
            ),
            settings,
        )
        assertEquals("app:cloudmusic:card_ad", music?.ruleId)

        // Baidu update dialog
        val baidu = PopupRuleEngine(CooldownTracker()).evaluate(
            win(
                "com.baidu.searchbox",
                "com.baidu.searchbox.update.UpdateDialogActivity",
                listOf(UiNodeSnapshot(1, contentDescription = "关闭", clickable = true, bounds = NodeBounds(490, 1680, 590, 1780))),
            ),
            settings,
        )
        assertEquals("app:baidu:update", baidu?.ruleId)
        assertNotNull(baidu)
    }
}
