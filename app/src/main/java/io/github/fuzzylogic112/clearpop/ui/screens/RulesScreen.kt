package io.github.fuzzylogic112.clearpop.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fuzzylogic112.clearpop.core.backup.RuleJsonCodec
import io.github.fuzzylogic112.clearpop.core.engine.AppSpecificRules
import io.github.fuzzylogic112.clearpop.core.model.BuiltinStrategy
import io.github.fuzzylogic112.clearpop.core.model.CustomMatchMode
import io.github.fuzzylogic112.clearpop.core.model.CustomRule
import io.github.fuzzylogic112.clearpop.ui.ClearPopUiState
import io.github.fuzzylogic112.clearpop.ui.components.FrostCard
import io.github.fuzzylogic112.clearpop.ui.components.FrostPill
import io.github.fuzzylogic112.clearpop.ui.theme.LocalClearPopPalette
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(
    state: ClearPopUiState,
    onToggleBuiltin: (BuiltinStrategy, Boolean) -> Unit,
    onSaveCustomRule: (CustomRule) -> Unit,
    onImportLiTiaotiaoJson: (String, String) -> Unit,
    onToggleCustomRule: (String, Boolean) -> Unit,
    onDeleteCustomRule: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalClearPopPalette.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showImportLttDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "拦截规则中心",
                        color = p.inkPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "内置 4 类开箱即用 + 自定义三层精准规则",
                        color = p.inkMuted,
                        fontSize = 12.sp,
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = p.accent,
                        contentColor = p.onAccent,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("新增规则", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            FrostCard(cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "FastQuery 毫秒级精准适配",
                        color = p.inkPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FrostPill(
                        text = "已内置 ${AppSpecificRules.SUPPORTED_APPS.size} 款 + 4 大 SDK",
                        tintBg = p.okSoft,
                        tintText = p.ok,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "已内置精确规则：${AppSpecificRules.SUPPORTED_APPS.joinToString(" · ")}，以及穿山甲 / 优量汇 / 快手 / TopOn / Sigmob 广告 SDK。兼容李跳跳自定义 JSON 规则（支持 = / + / - / & 表达式、GLOBAL_ACTION_BACK 与包名 hashCode）。",
                    color = p.inkMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.5.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showImportLttDialog = true },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = p.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("粘贴导入李跳跳格式规则 JSON", color = p.accent, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        item {
            Text(
                text = "内置通用策略（均含防误点校验）",
                color = p.inkSecondary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        items(BuiltinStrategy.entries) { strategy ->
            val enabled = strategy in state.settings.enabledBuiltins
            FrostCard(cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = strategy.displayName,
                            color = p.inkPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = strategy.subtitle,
                            color = p.inkMuted,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { onToggleBuiltin(strategy, it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = p.onAccent,
                            checkedTrackColor = p.accent,
                        ),
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "我的自定义规则（${state.customRules.size}）",
                    color = p.inkSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "优先于内置规则执行",
                    color = p.inkMuted,
                    fontSize = 11.sp,
                )
            }
        }

        if (state.customRules.isEmpty()) {
            item {
                FrostCard(cornerRadius = 18.dp) {
                    Text(
                        text = "暂无自定义规则",
                        color = p.inkPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "遇到漏网弹窗时，可以点右上角「新增规则」手动录入控件 ID / 关键词 / 比例坐标，或在总览页打开「悬浮采集球」直接点选按钮自动生成。",
                        color = p.inkMuted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        } else {
            items(state.customRules, key = { it.id }) { rule ->
                FrostCard(cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = rule.name,
                                    color = p.inkPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                FrostPill(
                                    text = rule.matchMode.label,
                                    tintBg = p.accentSoft,
                                    tintText = p.accent,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "目标包名：${rule.packageName}",
                                color = p.inkSecondary,
                                fontSize = 11.5.sp,
                            )
                            val detail = when (rule.matchMode) {
                                CustomMatchMode.VIEW_ID -> "ID: ${rule.viewId.orEmpty()}"
                                CustomMatchMode.KEYWORD -> "关键词: ${rule.keyword.orEmpty()} (≤${rule.maxTextLength}字)"
                                CustomMatchMode.RELATIVE_POINT ->
                                    "坐标: (${((rule.xRatio ?: 0f) * 100).toInt()}%, ${((rule.yRatio ?: 0f) * 100).toInt()}%)"
                                CustomMatchMode.CONDITION_ACTION ->
                                    "条件: ${rule.conditionExpr.orEmpty()} → 动作: ${rule.actionExpr.orEmpty()}"
                            }
                            Text(text = detail, color = p.inkMuted, fontSize = 11.5.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { onToggleCustomRule(rule.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = p.onAccent,
                                    checkedTrackColor = p.accent,
                                ),
                            )
                            IconButton(onClick = { onDeleteCustomRule(rule.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "删除规则",
                                    tint = p.danger,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateRuleDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { newRule ->
                onSaveCustomRule(newRule)
                showCreateDialog = false
            },
        )
    }

    if (showImportLttDialog) {
        ImportLiTiaotiaoDialog(
            onDismiss = { showImportLttDialog = false },
            onConfirm = { rawJson, defaultPkg ->
                onImportLiTiaotiaoJson(rawJson, defaultPkg)
                showImportLttDialog = false
            },
        )
    }
}

@Composable
private fun ImportLiTiaotiaoDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    val p = LocalClearPopPalette.current
    var rawJson by remember { mutableStateOf("") }
    var defaultPkg by remember { mutableStateOf("*") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导入李跳跳格式规则 JSON", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "支持直接粘贴社区常见的李跳跳规则 JSON 数组（含 hashCode 包名、popup_rules、= / + / - / & 表达式、坐标与 GLOBAL_ACTION_BACK），纯本地解析零联网。",
                    color = p.inkMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )
                OutlinedTextField(
                    value = rawJson,
                    onValueChange = { rawJson = it },
                    label = { Text("粘贴李跳跳 JSON 规则") },
                    placeholder = { Text("例如：[{\"com.tmall.campus.and\":{\"popup_rules\":[{\"id\":\"获取通知权限\",\"action\":\"再想想\"}]}}]", fontSize = 11.sp) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = defaultPkg,
                    onValueChange = { defaultPkg = it },
                    label = { Text("可选：单条简写规则默认包名（* 表示全局）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(rawJson, defaultPkg.trim().ifEmpty { "*" }) },
                enabled = rawJson.isNotBlank(),
            ) {
                Text("解析并导入")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateRuleDialog(
    onDismiss: () -> Unit,
    onConfirm: (CustomRule) -> Unit,
) {
    val p = LocalClearPopPalette.current
    var name by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("*") }
    var matchMode by remember { mutableStateOf(CustomMatchMode.KEYWORD) }
    var viewId by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var conditionExpr by remember { mutableStateOf("") }
    var actionExpr by remember { mutableStateOf("") }
    var contextKw by remember { mutableStateOf("") }
    var xPctStr by remember { mutableStateOf("90") }
    var yPctStr by remember { mutableStateOf("8") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增自定义拦截规则", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("规则名称") },
                    placeholder = { Text("如：关闭某App首页红包弹窗") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it; errorMsg = null },
                    label = { Text("应用包名（* 表示全部非白名单应用）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CustomMatchMode.entries.forEach { mode ->
                        FilterChip(
                            selected = matchMode == mode,
                            onClick = { matchMode = mode; errorMsg = null },
                            label = { Text(mode.label, fontSize = 11.sp) },
                        )
                    }
                }

                when (matchMode) {
                    CustomMatchMode.VIEW_ID -> {
                        OutlinedTextField(
                            value = viewId,
                            onValueChange = { viewId = it; errorMsg = null },
                            label = { Text("控件资源 ID") },
                            placeholder = { Text("如：com.demo:id/ad_close 或 ad_close") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    CustomMatchMode.KEYWORD -> {
                        OutlinedTextField(
                            value = keyword,
                            onValueChange = { keyword = it; errorMsg = null },
                            label = { Text("按钮关键词或无障碍描述") },
                            placeholder = { Text("如：跳过 / 暂不领取") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    CustomMatchMode.RELATIVE_POINT -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = xPctStr,
                                onValueChange = { xPctStr = it; errorMsg = null },
                                label = { Text("X 百分比(0-100)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = yPctStr,
                                onValueChange = { yPctStr = it; errorMsg = null },
                                label = { Text("Y 百分比(0-100)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    CustomMatchMode.CONDITION_ACTION -> {
                        OutlinedTextField(
                            value = conditionExpr,
                            onValueChange = { conditionExpr = it; errorMsg = null },
                            label = { Text("触发条件 id（支持 =精确 +前缀 -后缀 &与）") },
                            placeholder = { Text("如：发现新版本 或 及时获取&消息") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = actionExpr,
                            onValueChange = { actionExpr = it; errorMsg = null },
                            label = { Text("执行动作 action（文字/ID/GLOBAL_ACTION_BACK）") },
                            placeholder = { Text("如：以后再说 或 GLOBAL_ACTION_BACK") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                OutlinedTextField(
                    value = contextKw,
                    onValueChange = { contextKw = it },
                    label = { Text("可选：同窗口必含上下文词（逗号分隔，防误点）") },
                    placeholder = { Text("如：活动福利,限时优惠") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (errorMsg != null) {
                    Text(text = errorMsg!!, color = p.danger, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val xr = xPctStr.toFloatOrNull()?.div(100f)
                    val yr = yPctStr.toFloatOrNull()?.div(100f)
                    val candidate = CustomRule(
                        id = "user-${UUID.randomUUID().toString().take(8)}",
                        name = name.trim(),
                        packageName = packageName.trim(),
                        matchMode = matchMode,
                        viewId = if (matchMode == CustomMatchMode.VIEW_ID) viewId.trim() else null,
                        keyword = if (matchMode == CustomMatchMode.KEYWORD) keyword.trim() else null,
                        conditionExpr = if (matchMode == CustomMatchMode.CONDITION_ACTION) conditionExpr.trim() else null,
                        actionExpr = if (matchMode == CustomMatchMode.CONDITION_ACTION) actionExpr.trim() else null,
                        requiredContextKeywords = contextKw
                            .split(',', '，')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() },
                        xRatio = if (matchMode == CustomMatchMode.RELATIVE_POINT) xr else null,
                        yRatio = if (matchMode == CustomMatchMode.RELATIVE_POINT) yr else null,
                        createdAtMs = System.currentTimeMillis(),
                    )
                    val validation = RuleJsonCodec.validateRule(candidate)
                    if (validation != null) {
                        errorMsg = validation
                    } else {
                        onConfirm(candidate)
                    }
                },
            ) {
                Text("保存规则")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}
