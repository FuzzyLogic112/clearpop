package io.github.fuzzylogic112.clearpop.core.backup

import io.github.fuzzylogic112.clearpop.core.model.CustomMatchMode
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class RulesBackupPayload(
    val app: String = "clearpop",
    val version: Int = 1,
    val exportedAtMs: Long,
    val customRules: List<CustomRule> = emptyList(),
    val whitelistedPackages: List<String> = emptyList(),
)

sealed interface BackupParseResult {
    data class Valid(val payload: RulesBackupPayload) : BackupParseResult
    data class Invalid(val reason: String) : BackupParseResult
}

object RuleJsonCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportToJson(
        customRules: List<CustomRule>,
        whitelistedPackages: Set<String>,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        val payload = RulesBackupPayload(
            app = "clearpop",
            version = 1,
            exportedAtMs = nowMs,
            customRules = customRules,
            whitelistedPackages = whitelistedPackages.sorted(),
        )
        return json.encodeToString(payload)
    }

    fun parseAndValidate(rawText: String): BackupParseResult {
        val parsed = try {
            json.decodeFromString<RulesBackupPayload>(rawText)
        } catch (_: Exception) {
            return BackupParseResult.Invalid("备份文件不是合法的 JSON 格式，未改动现有规则。")
        }

        if (parsed.app != "clearpop" || parsed.version != 1) {
            return BackupParseResult.Invalid("不是静屏 ClearPop 的规则备份文件，已拒绝导入。")
        }

        val cleanedRules = mutableListOf<CustomRule>()
        for ((index, rule) in parsed.customRules.withIndex()) {
            val validationError = validateRule(rule)
            if (validationError != null) {
                return BackupParseResult.Invalid("第 ${index + 1} 条规则非法：$validationError")
            }
            cleanedRules.add(
                rule.copy(
                    id = rule.id.trim(),
                    name = rule.name.trim(),
                    packageName = rule.packageName.trim(),
                    activityKeyword = rule.activityKeyword?.trim()?.takeIf { it.isNotEmpty() },
                    viewId = rule.viewId?.trim()?.takeIf { it.isNotEmpty() },
                    keyword = rule.keyword?.trim()?.takeIf { it.isNotEmpty() },
                    requiredContextKeywords = rule.requiredContextKeywords
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct(),
                ),
            )
        }

        val cleanedWhitelist = parsed.whitelistedPackages
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.contains(" ") }
            .distinct()

        return BackupParseResult.Valid(
            parsed.copy(
                customRules = cleanedRules,
                whitelistedPackages = cleanedWhitelist,
            ),
        )
    }

    fun validateRule(rule: CustomRule): String? {
        if (rule.id.isBlank()) return "规则 ID 不能为空"
        if (rule.name.isBlank()) return "规则名称不能为空"
        if (rule.packageName.isBlank() || rule.packageName.contains(" ")) return "应用包名格式非法"
        if (rule.cooldownMs < 0L || rule.delayMs < 0L) return "冷却或延迟时间不能为负数"
        if (rule.maxTextLength < 1 || rule.maxTextLength > 64) return "最大文本长度需在 1–64 之间"

        when (rule.matchMode) {
            CustomMatchMode.VIEW_ID -> {
                if (rule.viewId.isNullOrBlank()) return "控件 ID 模式必须填写 viewId"
            }
            CustomMatchMode.KEYWORD -> {
                if (rule.keyword.isNullOrBlank()) return "关键词模式必须填写 keyword"
            }
            CustomMatchMode.RELATIVE_POINT -> {
                val xr = rule.xRatio
                val yr = rule.yRatio
                if (xr == null || yr == null || xr !in 0f..1f || yr !in 0f..1f) {
                    return "相对坐标比例必须在 0.0 至 1.0 之间"
                }
            }
            CustomMatchMode.CONDITION_ACTION -> {
                if (rule.conditionExpr.isNullOrBlank() || rule.actionExpr.isNullOrBlank()) {
                    return "条件→动作模式必须同时填写触发条件与执行动作"
                }
            }
        }
        return null
    }

    fun mergeRules(existing: List<CustomRule>, incoming: List<CustomRule>): List<CustomRule> {
        val map = LinkedHashMap<String, CustomRule>()
        for (r in existing) map[r.id] = r
        for (r in incoming) map[r.id] = r
        return map.values.toList()
    }
}
