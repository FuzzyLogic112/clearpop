package io.github.fuzzylogic112.clearpop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fuzzylogic112.clearpop.core.guide.RomActivationGuide
import io.github.fuzzylogic112.clearpop.ui.ClearPopUiState
import io.github.fuzzylogic112.clearpop.ui.components.FrostCard
import io.github.fuzzylogic112.clearpop.ui.components.FrostPill
import io.github.fuzzylogic112.clearpop.ui.components.ProtectionStatusRing
import io.github.fuzzylogic112.clearpop.ui.theme.LocalClearPopPalette

@Composable
fun OverviewScreen(
    state: ClearPopUiState,
    hasOverlayPermission: Boolean,
    canOneTapActivate: Boolean,
    romGuide: RomActivationGuide,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenRestrictedSettingsUnlock: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onToggleMaster: () -> Unit,
    onPauseTenMinutes: () -> Unit,
    onResumeNow: () -> Unit,
    onToggleFloatingPicker: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalClearPopPalette.current
    val now = System.currentTimeMillis()
    val isPaused = state.settings.isPausedAt(now)
    val isGuarding = state.serviceConnected && state.settings.masterEnabled && !isPaused

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Editorial Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "静屏 · ClearPop",
                        color = p.inkPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "免 Root · 零联网原生弹窗拦截",
                        color = p.inkMuted,
                        fontSize = 12.sp,
                    )
                }
                FrostPill(
                    text = "0 网络权限",
                    tintBg = p.okSoft,
                    tintText = p.ok,
                )
            }
        }

        // Hero Protection Status Card
        item {
            FrostCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ProtectionStatusRing(
                        serviceConnected = state.serviceConnected,
                        masterEnabled = state.settings.masterEnabled,
                        isPaused = isPaused,
                        onClick = {
                            if (!state.serviceConnected) {
                                onOpenAccessibilitySettings()
                            } else {
                                onToggleMaster()
                            }
                        },
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FrostPill(
                            text = when {
                                !state.serviceConnected -> "待开启无障碍权限"
                                isGuarding -> "实时拦截已就绪"
                                isPaused -> "已临时暂停"
                                else -> "总开关已关闭"
                            },
                            tintBg = when {
                                !state.serviceConnected -> p.warnSoft
                                isGuarding -> p.okSoft
                                else -> p.glassPill
                            },
                            tintText = when {
                                !state.serviceConnected -> p.warn
                                isGuarding -> p.ok
                                else -> p.inkSecondary
                            },
                        )

                        Text(
                            text = when {
                                !state.serviceConnected -> "开启「静屏弹窗拦截服务」后即可自动跳过开屏与广告弹窗"
                                isGuarding -> "已启用 ${state.settings.enabledBuiltins.size} 类内置策略与 ${state.customRules.count { it.enabled }} 条自定义规则"
                                else -> "点击左侧状态环或下方按钮可随时恢复拦截"
                            },
                            color = p.inkSecondary,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        if (!state.serviceConnected) {
                            Button(
                                onClick = onOpenAccessibilitySettings,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = p.accent,
                                    contentColor = p.onAccent,
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = if (canOneTapActivate) Icons.Rounded.Bolt else Icons.Rounded.TouchApp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (canOneTapActivate) "一键立即开启" else "一键前往开启",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        } else if (isGuarding) {
                            OutlinedButton(
                                onClick = onPauseTenMinutes,
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PauseCircleOutline,
                                    contentDescription = null,
                                    tint = p.inkSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("暂停 10 分钟", color = p.inkPrimary, fontSize = 12.5.sp)
                            }
                        } else {
                            Button(
                                onClick = onResumeNow,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = p.accent,
                                    contentColor = p.onAccent,
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("立即恢复守护", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                if (!state.serviceConnected && !canOneTapActivate) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(p.glassPill)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "快速开启步骤（已识别：${romGuide.romLabel}）",
                                color = p.inkPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        romGuide.steps.forEachIndexed { idx, step ->
                            Text(
                                text = "${idx + 1}. $step",
                                color = p.inkSecondary,
                                fontSize = 11.5.sp,
                                lineHeight = 16.5.sp,
                            )
                        }
                        if (romGuide.supportsRestrictedSettingsUnlock) {
                            Spacer(modifier = Modifier.height(2.dp))
                            OutlinedButton(
                                onClick = onOpenRestrictedSettingsUnlock,
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = null,
                                    tint = p.accent,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "开关变灰 / 提示受限？点此一键去解除受限设置",
                                    color = p.accent,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3-Column Metrics Trio
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricTile(
                    label = "今日拦截",
                    value = "${state.todayHits}",
                    unit = "次",
                    accentColor = p.accent,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "累计拦截",
                    value = "${state.totalHits}",
                    unit = "次",
                    accentColor = p.ok,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "约省时间",
                    value = formatSavedTime(state.totalHits * 3),
                    unit = "",
                    accentColor = p.warn,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Floating Picker ("指哪拦哪") Card
        item {
            FrostCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = p.accent,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                text = "悬浮「指哪拦哪」采集球",
                                color = p.inkPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (hasOverlayPermission) {
                                    "遇到未拦截弹窗时点采集球，轻点关闭钮即可自动生成规则"
                                } else {
                                    "可选功能：首次开启需授予「显示在其他应用上层」权限"
                                },
                                color = p.inkMuted,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                    Switch(
                        checked = state.settings.floatingPickerEnabled && hasOverlayPermission,
                        onCheckedChange = { checked ->
                            if (checked && !hasOverlayPermission) {
                                onOpenOverlaySettings()
                            } else {
                                onToggleFloatingPicker(checked)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = p.onAccent,
                            checkedTrackColor = p.accent,
                        ),
                    )
                }
            }
        }

        // Safety & Anti-Misclick Guardrails Summary + Keep-Alive Helper
        item {
            FrostCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "防误点护栏与后台体检",
                        color = p.inkPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    HealthRow(
                        icon = Icons.Rounded.WifiOff,
                        title = "离线隐私承诺：不申请 INTERNET 权限",
                        subtitle = "无广告、无遥测、不上传任何屏幕信息",
                        tint = p.ok,
                    )
                    HealthRow(
                        icon = Icons.Rounded.Security,
                        title = "五道防误点机制生效中",
                        subtitle = "输入法编辑暂停 · 上下文校验 · 桌面/银行默认白名单 · ${state.settings.cooldownMs}ms 冷却",
                        tint = p.accent,
                    )
                    HealthRow(
                        icon = Icons.Rounded.GppGood,
                        title = "不占 VPN 槽位，不与代理冲突",
                        subtitle = "纯本地无障碍识别，下拉通知栏可添加「静屏拦截」快捷磁贴",
                        tint = p.accent,
                    )
                    OutlinedButton(
                        onClick = onOpenBatterySettings,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = p.inkSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "打开系统电池/应用详情（设为无限制防杀后台）",
                            color = p.inkPrimary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    unit: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val p = LocalClearPopPalette.current
    FrostCard(modifier = modifier, cornerRadius = 18.dp) {
        Text(text = label, color = p.inkMuted, fontSize = 11.5.sp)
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                color = accentColor,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            if (unit.isNotEmpty()) {
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = unit,
                    color = p.inkMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun HealthRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: androidx.compose.ui.graphics.Color,
) {
    val p = LocalClearPopPalette.current
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Column {
            Text(
                text = title,
                color = p.inkPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                color = p.inkMuted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

private fun formatSavedTime(seconds: Int): String {
    return when {
        seconds < 60 -> "${seconds}秒"
        seconds < 3600 -> "${seconds / 60}分"
        else -> "${seconds / 3600}小时"
    }
}
