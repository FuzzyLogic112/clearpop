package io.github.fuzzylogic112.clearpop

import io.github.fuzzylogic112.clearpop.core.backup.LiTiaotiaoImportResult
import io.github.fuzzylogic112.clearpop.core.backup.LiTiaotiaoRuleImporter
import io.github.fuzzylogic112.clearpop.core.engine.CooldownTracker
import io.github.fuzzylogic112.clearpop.core.engine.FastQueryPlanner
import io.github.fuzzylogic112.clearpop.core.engine.PopupRuleEngine
import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.CustomMatchMode
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import io.github.fuzzylogic112.clearpop.core.model.EngineSettings
import io.github.fuzzylogic112.clearpop.core.model.MatchAction
import io.github.fuzzylogic112.clearpop.core.model.NodeBounds
import io.github.fuzzylogic112.clearpop.core.model.UiNodeSnapshot
import io.github.fuzzylogic112.clearpop.core.model.WindowSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiTiaotiaoCompatibilityTest {
    private val settings = EngineSettings(
        masterEnabled = true,
        enabledBuiltins = BuiltinStrategy.entries.toSet(),
    )

    private fun win(pkg: String, nodes: List<UiNodeSnapshot>, nowMs: Long = 10_000L) = WindowSnapshot(
        packageName = pkg,
        activityClassName = "$pkg.MainActivity",
        screenWidth = 1080,
        screenHeight = 2400,
        nodes = nodes,
        capturedAtMs = nowMs,
    )

    @Test
    fun `imports official community stringified hashCode JSON format with click_way_popup`() {
        val raw = """
            [
              {
                "-330301876": "{\"popup_rules\":[{\"id\":\"native_ad_container\",\"action\":\"topon_btn_close\"},{\"id\":\"再看&可领奖励\",\"action\":\"坚持退出\",\"delay\":150,\"times\":1},{\"id\":\"倒计时\",\"action\":\"倒计时\",\"times\":0}],\"click_way_popup\":1}"
              }
            ]
        """.trimIndent()

        val result = LiTiaotiaoRuleImporter.importFromJson(raw)
        assertTrue(result is LiTiaotiaoImportResult.Success)
        val ok = result as LiTiaotiaoImportResult.Success
        assertEquals(2, ok.rules.size)
        assertEquals(1, ok.skippedCount) // times=0 wait stub skipped cleanly
        assertEquals("-330301876", ok.rules[0].packageName)
        assertEquals(CustomMatchMode.CONDITION_ACTION, ok.rules[0].matchMode)
        assertTrue(ok.rules[0].preferGesture)
        assertEquals(150L, ok.rules[1].delayMs)
        assertEquals(1, ok.rules[1].maxTriggersPerSession)
    }

    @Test
    fun `imports plain nested package JSON and shorthand popup_rules object`() {
        val nested = """
            {
              "com.tmall.campus.and": {
                "popup_rules": [
                  {"id": "=获取通知权限", "action": "=再想想", "times": 1}
                ]
              }
            }
        """.trimIndent()
        val res1 = LiTiaotiaoRuleImporter.importFromJson(nested) as LiTiaotiaoImportResult.Success
        assertEquals(1, res1.rules.size)
        assertEquals("com.tmall.campus.and", res1.rules[0].packageName)

        val shorthand = """{"popup_rules":[{"id":"+发现新版本","action":"以后再说"}]}"""
        val res2 = LiTiaotiaoRuleImporter.importFromJson(shorthand, defaultPackageName = "com.demo.app") as LiTiaotiaoImportResult.Success
        assertEquals("com.demo.app", res2.rules[0].packageName)
    }

    @Test
    fun `matches hashCode-keyed LiTiaotiao rules against actual packageName without QUERY_ALL_PACKAGES`() {
        val targetPkg = "com.demo.campus.reader"
        val hashKey = targetPkg.hashCode().toString()
        val imported = (LiTiaotiaoRuleImporter.importFromJson(
            """[{"$hashKey":"{\"popup_rules\":[{\"id\":\"及时获取&消息\",\"action\":\"=取消\"}]}"}]""",
        ) as LiTiaotiaoImportResult.Success).rules

        val engine = PopupRuleEngine(CooldownTracker())
        val matchedWin = win(
            pkg = targetPkg,
            nodes = listOf(
                UiNodeSnapshot(1, text = "开启通知以便及时获取重要消息", bounds = NodeBounds(100, 800, 980, 920)),
                UiNodeSnapshot(2, text = "取消", clickable = true, bounds = NodeBounds(180, 1280, 500, 1380)),
            ),
        )
        val decision = engine.evaluate(matchedWin, settings, customRules = imported)
        assertNotNull(decision)
        assertEquals(2, (decision!!.action as MatchAction.ClickNode).nodeId)

        // FastQueryPlanner also recognizes the hashCode rule and emits text queries
        val plan = FastQueryPlanner.buildPlan(targetPkg, 20_000L, BuiltinStrategy.entries.toSet(), imported, false)
        assertTrue("及时获取" in plan.textQueries)
        assertTrue("取消" in plan.textQueries)
    }

    @Test
    fun `evaluates exact =, prefix +, suffix -, AND & modifiers accurately`() {
        val rule = CustomRule(
            id = "mod-test",
            name = "修饰符测试",
            packageName = "com.demo.mod",
            matchMode = CustomMatchMode.CONDITION_ACTION,
            conditionExpr = "+检测到&-新版本",
            actionExpr = "=暂不升级",
        )
        val engine = PopupRuleEngine(CooldownTracker())

        val mismatchWin = win(
            pkg = "com.demo.mod",
            nodes = listOf(
                UiNodeSnapshot(1, text = "系统检测到旧版本提示", bounds = NodeBounds(100, 800, 900, 900)),
                UiNodeSnapshot(2, text = "暂不升级", clickable = true, bounds = NodeBounds(200, 1300, 500, 1400)),
            ),
        )
        assertNull(engine.evaluate(mismatchWin, settings, listOf(rule)))

        val matchWin = win(
            pkg = "com.demo.mod",
            nodes = listOf(
                UiNodeSnapshot(1, text = "检测到 v5.0 新版本", bounds = NodeBounds(100, 800, 900, 900)),
                UiNodeSnapshot(2, text = "暂不升级", clickable = true, bounds = NodeBounds(200, 1300, 500, 1400)),
            ),
        )
        val decision = engine.evaluate(matchWin, settings, listOf(rule))
        assertNotNull(decision)
        assertEquals(2, (decision!!.action as MatchAction.ClickNode).nodeId)
    }

    @Test
    fun `supports GLOBAL_ACTION_BACK and bounds coordinate actions cleanly`() {
        val backRule = CustomRule(
            id = "back-1",
            name = "返回键关窗",
            packageName = "com.demo.back",
            matchMode = CustomMatchMode.CONDITION_ACTION,
            conditionExpr = "专属弹窗福利",
            actionExpr = "GLOBAL_ACTION_BACK",
            delayMs = 120L,
        )
        val dBack = PopupRuleEngine(CooldownTracker()).evaluate(
            win("com.demo.back", listOf(UiNodeSnapshot(1, text = "专属弹窗福利", bounds = NodeBounds(200, 700, 880, 900)))),
            settings,
            listOf(backRule),
        )
        assertEquals(MatchAction.GlobalBack(120L), dBack?.action)

        val boundsRule = CustomRule(
            id = "bounds-1",
            name = "坐标区间点击",
            packageName = "com.demo.bounds",
            matchMode = CustomMatchMode.CONDITION_ACTION,
            conditionExpr = "无字广告弹窗",
            actionExpr = "900,200,1000,300",
            delayMs = 80L,
        )
        val dBounds = PopupRuleEngine(CooldownTracker()).evaluate(
            win("com.demo.bounds", listOf(UiNodeSnapshot(1, text = "无字广告弹窗", bounds = NodeBounds(100, 400, 900, 1600)))),
            settings,
            listOf(boundsRule),
        )
        assertEquals(MatchAction.TapCoordinate(950f, 250f, 80L), dBounds?.action)
    }

    @Test
    fun `matches TopOn, CSJ, Sigmob SDK close IDs and rewarded exit prompts built-in`() {
        val topon = PopupRuleEngine(CooldownTracker()).evaluate(
            win("com.demo.sdk", listOf(UiNodeSnapshot(1, viewIdResourceName = "com.demo.sdk:id/topon_btn_close", clickable = true, bounds = NodeBounds(920, 420, 1000, 500)))),
            settings,
        )
        assertEquals("builtin:POPUP_CLOSE", topon?.ruleId)

        val rewardExit = PopupRuleEngine(CooldownTracker()).evaluate(
            win(
                "com.demo.sdk",
                listOf(
                    UiNodeSnapshot(1, text = "再看 10 秒可领奖励", bounds = NodeBounds(200, 900, 880, 980)),
                    UiNodeSnapshot(2, text = "坚持退出", clickable = true, bounds = NodeBounds(200, 1300, 500, 1400)),
                ),
            ),
            settings,
        )
        assertEquals("builtin:UPDATE_RATING", rewardExit?.ruleId)
        assertEquals("坚持退出", rewardExit?.matchedLabel)
    }

    @Test
    fun `rejects malformed LiTiaotiao JSON gracefully`() {
        assertTrue(LiTiaotiaoRuleImporter.importFromJson("not json") is LiTiaotiaoImportResult.Invalid)
        assertTrue(LiTiaotiaoRuleImporter.importFromJson("[]") is LiTiaotiaoImportResult.Invalid)
    }
}
