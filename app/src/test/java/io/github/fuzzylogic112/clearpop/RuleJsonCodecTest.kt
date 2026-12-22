package io.github.fuzzylogic112.clearpop

import io.github.fuzzylogic112.clearpop.core.backup.BackupParseResult
import io.github.fuzzylogic112.clearpop.core.backup.RuleJsonCodec
import io.github.fuzzylogic112.clearpop.core.model.CustomMatchMode
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleJsonCodecTest {
    private val sampleIdRule = CustomRule(
        id = "r-1",
        name = "视频首页弹窗",
        packageName = "com.demo.video",
        matchMode = CustomMatchMode.VIEW_ID,
        viewId = "com.demo.video:id/close_dialog",
        cooldownMs = 1500L,
        enabled = true,
        createdAtMs = 1700000000000L,
    )

    private val samplePointRule = CustomRule(
        id = "r-2",
        name = "自绘开屏坐标",
        packageName = "com.demo.game",
        matchMode = CustomMatchMode.RELATIVE_POINT,
        xRatio = 0.88f,
        yRatio = 0.07f,
        delayMs = 200L,
        cooldownMs = 2000L,
        enabled = true,
        createdAtMs = 1700000001000L,
    )

    @Test
    fun `round-trips valid rules and whitelist cleanly`() {
        val raw = RuleJsonCodec.exportToJson(
            customRules = listOf(sampleIdRule, samplePointRule),
            whitelistedPackages = setOf("com.bank.safe", "com.work.im"),
            nowMs = 1700000005000L,
        )
        val parsed = RuleJsonCodec.parseAndValidate(raw)
        assertTrue(parsed is BackupParseResult.Valid)
        val payload = (parsed as BackupParseResult.Valid).payload
        assertEquals(2, payload.customRules.size)
        assertEquals(listOf("com.bank.safe", "com.work.im"), payload.whitelistedPackages)
    }

    @Test
    fun `rejects malformed JSON and wrong app header`() {
        assertTrue(RuleJsonCodec.parseAndValidate("{broken-json") is BackupParseResult.Invalid)
        assertTrue(
            RuleJsonCodec.parseAndValidate("""{"app":"other","version":1,"exportedAtMs":1}""")
                is BackupParseResult.Invalid,
        )
    }

    @Test
    fun `rejects unsupported schema version`() {
        val raw = """{"app":"clearpop","version":99,"exportedAtMs":1,"customRules":[]}"""
        assertTrue(RuleJsonCodec.parseAndValidate(raw) is BackupParseResult.Invalid)
    }

    @Test
    fun `rejects relative point rule with out-of-range ratios`() {
        val bad = samplePointRule.copy(xRatio = 1.4f)
        val raw = RuleJsonCodec.exportToJson(listOf(bad), emptySet(), 1L)
        assertTrue(RuleJsonCodec.parseAndValidate(raw) is BackupParseResult.Invalid)
    }

    @Test
    fun `rejects viewId mode missing viewId and keyword mode missing keyword`() {
        val badId = sampleIdRule.copy(viewId = "   ")
        assertTrue(RuleJsonCodec.validateRule(badId) != null)

        val badKw = CustomRule(
            id = "r-kw",
            name = "缺关键词",
            packageName = "com.demo",
            matchMode = CustomMatchMode.KEYWORD,
            keyword = "",
        )
        assertTrue(RuleJsonCodec.validateRule(badKw) != null)
    }

    @Test
    fun `rejects negative cooldown or delay values`() {
        assertTrue(RuleJsonCodec.validateRule(sampleIdRule.copy(cooldownMs = -10L)) != null)
        assertTrue(RuleJsonCodec.validateRule(samplePointRule.copy(delayMs = -1L)) != null)
    }

    @Test
    fun `merges rules by id replacing existing entries and preserving insertion order`() {
        val updated = sampleIdRule.copy(name = "更新后的名称")
        val merged = RuleJsonCodec.mergeRules(
            existing = listOf(sampleIdRule),
            incoming = listOf(updated, samplePointRule),
        )
        assertEquals(2, merged.size)
        assertEquals("更新后的名称", merged[0].name)
        assertEquals("r-2", merged[1].id)
    }
}
