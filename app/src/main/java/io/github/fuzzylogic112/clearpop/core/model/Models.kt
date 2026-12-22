package io.github.fuzzylogic112.clearpop.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class BuiltinStrategy(
    val displayName: String,
    val subtitle: String,
) {
    SPLASH_SKIP(
        displayName = "开屏广告秒跳",
        subtitle = "自动识别并点击「跳过」「跳过 3s」「Skip」等开屏按钮",
    ),
    POPUP_CLOSE(
        displayName = "应用内弹窗广告关闭",
        subtitle = "精准点击广告/活动浮窗的关闭图标，避开顶部返回键",
    ),
    UPDATE_RATING(
        displayName = "更新与好评打扰",
        subtitle = "上下文校验后点击「暂不更新」「以后再说」「残忍拒绝」",
    ),
    TEEN_NOTICE(
        displayName = "青少年模式提示",
        subtitle = "仅在检测到青少年/守护模式提示窗时点击「我知道了」",
    ),
}

@Serializable
enum class CustomMatchMode(val label: String) {
    VIEW_ID("精确控件 ID"),
    KEYWORD("关键词 / 描述"),
    RELATIVE_POINT("屏幕比例坐标"),
    CONDITION_ACTION("条件→动作(李跳跳兼容)"),
}

@Serializable
enum class ThemePresetId(
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean,
) {
    APPLE_FROST("冰瓷冰雾", "冰川雾白与清透系统海蓝", false),
    KYOTO_MATCHA("侘寂青瓷", "宣纸山岚薄雾与矿物松绿", false),
    OBSIDIAN_MIST("曜石冰雾", "深海曜石磨砂与极光冰蓝", true),
    TITANIUM_AMBER("沙漠钛金", "暖青铜钛炭灰与香槟鎏金", true),
}

@Serializable
enum class MatchSource {
    BUILTIN,
    CUSTOM,
}

data class NodeBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val isValid: Boolean get() = width > 0 && height > 0
}

data class UiNodeSnapshot(
    val nodeId: Int,
    val parentId: Int? = null,
    val viewIdResourceName: String? = null,
    val className: String? = null,
    val text: String? = null,
    val contentDescription: String? = null,
    val clickable: Boolean = false,
    val enabled: Boolean = true,
    val visibleToUser: Boolean = true,
    val editable: Boolean = false,
    val focused: Boolean = false,
    val bounds: NodeBounds = NodeBounds(0, 0, 100, 50),
)

data class WindowSnapshot(
    val packageName: String,
    val activityClassName: String? = null,
    val screenWidth: Int = 1080,
    val screenHeight: Int = 2400,
    val nodes: List<UiNodeSnapshot>,
    val capturedAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class CustomRule(
    val id: String,
    val name: String,
    val packageName: String,
    val activityKeyword: String? = null,
    val matchMode: CustomMatchMode,
    val viewId: String? = null,
    val keyword: String? = null,
    val maxTextLength: Int = 12,
    val requiredContextKeywords: List<String> = emptyList(),
    val xRatio: Float? = null,
    val yRatio: Float? = null,
    val conditionExpr: String? = null,
    val actionExpr: String? = null,
    val preferGesture: Boolean = false,
    val maxTriggersPerSession: Int = 2,
    val delayMs: Long = 0L,
    val cooldownMs: Long = 1500L,
    val enabled: Boolean = true,
    val createdAtMs: Long = 0L,
)

data class EngineSettings(
    val masterEnabled: Boolean = true,
    val pausedUntilMs: Long = 0L,
    val enabledBuiltins: Set<BuiltinStrategy> = BuiltinStrategy.entries.toSet(),
    val whitelistedPackages: Set<String> = emptySet(),
    val cooldownMs: Long = 1200L,
    val maxClicksPerWindow: Int = 3,
    val floatingPickerEnabled: Boolean = false,
    val showSkipToast: Boolean = false,
    val themePreset: ThemePresetId = ThemePresetId.APPLE_FROST,
) {
    fun isPausedAt(nowMs: Long): Boolean = pausedUntilMs > nowMs
}

sealed interface MatchAction {
    data class ClickNode(
        val nodeId: Int,
        val fallbackX: Float,
        val fallbackY: Float,
        val preferGesture: Boolean = false,
    ) : MatchAction

    data class TapCoordinate(
        val x: Float,
        val y: Float,
        val delayMs: Long,
    ) : MatchAction

    data class GlobalBack(
        val delayMs: Long = 0L,
    ) : MatchAction
}

data class MatchDecision(
    val ruleId: String,
    val ruleName: String,
    val source: MatchSource,
    val packageName: String,
    val matchedLabel: String,
    val cooldownMs: Long,
    val action: MatchAction,
    val targetFingerprint: String = "",
    val isRetryEscalation: Boolean = false,
)

data class HitLogEntry(
    val id: Long = 0L,
    val timestampMs: Long,
    val packageName: String,
    val appLabel: String,
    val ruleId: String,
    val ruleName: String,
    val source: MatchSource,
    val matchedLabel: String,
    val actionType: String,
)
