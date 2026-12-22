package io.github.fuzzylogic112.clearpop.core.backup

import io.github.fuzzylogic112.clearpop.core.engine.LiTiaotiaoPatternMatcher
import io.github.fuzzylogic112.clearpop.core.model.CustomMatchMode
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

sealed interface LiTiaotiaoImportResult {
    data class Success(
        val rules: List<CustomRule>,
        val skippedCount: Int,
    ) : LiTiaotiaoImportResult

    data class Invalid(val reason: String) : LiTiaotiaoImportResult
}

/**
 * Clean-room importer for public community LiTiaotiao custom rule JSON formats:
 * 1. Community array with hashCode or plain package keys and stringified JSON values:
 *    `[{"-1835777899": "{\"popup_rules\":[{\"id\":\"青少年模式\",\"action\":\"我知道了\"}]}"}]`
 * 2. Plain nested JSON object or array:
 *    `[{"com.tmall.campus.and": {"popup_rules": [{"id": "iv_close_ad", "action": "iv_close_ad", "delay": 200}]}}]`
 * 3. Single-app shorthand object (using [defaultPackageName]):
 *    `{"popup_rules": [{"id": "发现新版本", "action": "以后再说"}]}`
 */
object LiTiaotiaoRuleImporter {
    private const val MAX_IMPORT_RULES = 500
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun importFromJson(
        rawText: String,
        defaultPackageName: String = "*",
        nowMs: Long = System.currentTimeMillis(),
    ): LiTiaotiaoImportResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return LiTiaotiaoImportResult.Invalid("请先粘贴李跳跳自定义规则 JSON 文本")
        }

        val root = try {
            json.parseToJsonElement(trimmed)
        } catch (_: Exception) {
            return LiTiaotiaoImportResult.Invalid("JSON 格式解析失败，请确认括号和引号完整")
        }

        val collected = ArrayList<CustomRule>()
        var skipped = 0

        fun ingestAppBlock(pkgKey: String, blockObj: JsonObject) {
            val cleanPkg = pkgKey.trim()
            if (cleanPkg.isEmpty() || cleanPkg.contains(" ")) {
                skipped++
                return
            }
            val clickWay = (blockObj["click_way_popup"] as? JsonPrimitive)?.intOrNull
                ?: (blockObj["click_way"] as? JsonPrimitive)?.intOrNull
                ?: 0
            val preferGesture = clickWay == 1
            val defaultDelay = (blockObj["delay_popup"] as? JsonPrimitive)?.longOrNull?.coerceIn(0L, 5_000L) ?: 0L
            val popupRules = blockObj["popup_rules"] as? JsonArray ?: return

            for (item in popupRules) {
                if (collected.size >= MAX_IMPORT_RULES) {
                    skipped++
                    continue
                }
                val ruleObj = item as? JsonObject
                if (ruleObj == null) {
                    skipped++
                    continue
                }
                val cond = (ruleObj["id"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                val act = (ruleObj["action"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                val times = (ruleObj["times"] as? JsonPrimitive)?.intOrNull
                // times == 0 in LiTiaotiao is a wait-only stub (no click) -> skip cleanly
                if (cond.isEmpty() || act.isEmpty() || times == 0) {
                    skipped++
                    continue
                }
                val delay = (ruleObj["delay"] as? JsonPrimitive)?.longOrNull?.coerceIn(0L, 5_000L) ?: defaultDelay
                val safeTimes = (times ?: 2).coerceIn(1, 5)
                val stableHash = "${cleanPkg}|${cond}|${act}".hashCode().toUInt().toString(16)
                val displayPkg = if (cleanPkg.toIntOrNull() != null) "Hash($cleanPkg)" else cleanPkg.substringAfterLast('.')
                val shortCond = cond.take(14)
                val shortAct = if (LiTiaotiaoPatternMatcher.isGlobalBackAction(act)) "返回键" else act.take(12)

                collected.add(
                    CustomRule(
                        id = "ltt-$stableHash",
                        name = "$displayPkg · $shortCond→$shortAct",
                        packageName = cleanPkg,
                        matchMode = CustomMatchMode.CONDITION_ACTION,
                        conditionExpr = cond,
                        actionExpr = act,
                        preferGesture = preferGesture,
                        maxTriggersPerSession = safeTimes,
                        delayMs = delay,
                        cooldownMs = 2_500L,
                        enabled = true,
                        createdAtMs = nowMs,
                    ),
                )
            }
        }

        fun ingestEntryObject(obj: JsonObject) {
            if ("popup_rules" in obj) {
                ingestAppBlock(defaultPackageName.ifBlank { "*" }, obj)
                return
            }
            for ((pkgKey, value) in obj) {
                val block = resolveBlockObject(value)
                if (block != null) {
                    ingestAppBlock(pkgKey, block)
                } else {
                    skipped++
                }
            }
        }

        when (root) {
            is JsonArray -> {
                for (elem in root) {
                    val obj = elem as? JsonObject
                    if (obj != null) ingestEntryObject(obj) else skipped++
                }
            }
            is JsonObject -> ingestEntryObject(root)
            else -> return LiTiaotiaoImportResult.Invalid("根节点必须是 JSON 对象或数组")
        }

        if (collected.isEmpty()) {
            return LiTiaotiaoImportResult.Invalid("未解析出有效的 popup_rules 规则（请检查是否包含 id 和 action 字段）")
        }

        val deduped = collected.distinctBy { it.id }
        return LiTiaotiaoImportResult.Success(rules = deduped, skippedCount = skipped)
    }

    private fun resolveBlockObject(element: JsonElement): JsonObject? {
        return when (element) {
            is JsonObject -> element
            is JsonPrimitive -> {
                val str = element.contentOrNull?.trim() ?: return null
                if (!str.startsWith("{")) return null
                runCatching { json.parseToJsonElement(str).jsonObject }.getOrNull()
            }
            else -> null
        }
    }
}
