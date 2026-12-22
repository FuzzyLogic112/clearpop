package io.github.fuzzylogic112.clearpop.ui.screens

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fuzzylogic112.clearpop.core.engine.BuiltinRules
import io.github.fuzzylogic112.clearpop.core.guide.RomActivationGuide
import io.github.fuzzylogic112.clearpop.core.model.ThemePresetId
import io.github.fuzzylogic112.clearpop.ui.ClearPopUiState
import io.github.fuzzylogic112.clearpop.ui.components.FrostCard
import io.github.fuzzylogic112.clearpop.ui.components.FrostPill
import io.github.fuzzylogic112.clearpop.ui.theme.LocalClearPopPalette
import io.github.fuzzylogic112.clearpop.ui.theme.paletteFor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: ClearPopUiState,
    canOneTapActivate: Boolean,
    isIgnoringBatteryOptimizations: Boolean,
    romGuide: RomActivationGuide,
    adbGrantCommand: String,
    onCopyAdbCommand: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onToggleShowSkipToast: (Boolean) -> Unit,
    onSelectTheme: (ThemePresetId) -> Unit,
    onAddWhitelist: (String) -> Unit,
    onRemoveWhitelist: (String) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalClearPopPalette.current
    val context = LocalContext.current
    var pkgInput by remember { mutableStateOf("") }

    val requestedPermissions = remember(context.packageName) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_PERMISSIONS,
                )
            }
            info.requestedPermissions?.toList().orEmpty()
        }.getOrDefault(emptyList())
    }
    val hasInternetPermission = requestedPermissions.any { it.endsWith(".INTERNET") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "画风、白名单与隐私",
                    color = p.inkPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "全本地运行 · 支持离线 JSON 规则备份与恢复",
                    color = p.inkMuted,
                    fontSize = 12.sp,
                )
            }
        }

        // 4 Ice-Mist Themes Swatch Gallery
        item {
            FrostCard {
                Text(
                    text = "冰雾画风主题（4 套浅/深材质）",
                    color = p.inkPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                val presets = ThemePresetId.entries
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (rowIndex in 0 until presets.size step 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            for (col in 0..1) {
                                val idx = rowIndex + col
                                if (idx < presets.size) {
                                    val preset = presets[idx]
                                    ThemeSwatchTile(
                                        preset = preset,
                                        selected = state.settings.themePreset == preset,
                                        onClick = { onSelectTheme(preset) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // LiTiaotiao-style Skip Feedback Toast Toggle
        item {
            FrostCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "跳过广告底部轻提示（李跳跳同款）",
                            color = p.inkPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "开启后，每次成功跳过开屏或关闭广告弹窗会在屏幕底部短暂提示命中的规则名，方便感知与核查。",
                            color = p.inkMuted,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    Switch(
                        checked = state.settings.showSkipToast,
                        onCheckedChange = onToggleShowSkipToast,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = p.onAccent,
                            checkedTrackColor = p.accent,
                        ),
                    )
                }
            }
        }

        // Whitelist Management
        item {
            FrostCard {
                Text(
                    text = "应用白名单（不执行任何扫描与点击）",
                    color = p.inkPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "系统桌面、设置、输入法及常见银行等 ${BuiltinRules.DEFAULT_SAFE_WHITELIST.size} 个核心包名已默认内置保护。",
                    color = p.inkMuted,
                    fontSize = 11.5.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = pkgInput,
                        onValueChange = { pkgInput = it },
                        placeholder = { Text("输入包名，如 com.example.app", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (pkgInput.isNotBlank()) {
                                onAddWhitelist(pkgInput.trim())
                                pkgInput = ""
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.accent,
                            contentColor = p.onAccent,
                        ),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加白名单", modifier = Modifier.size(16.dp))
                    }
                }

                if (state.settings.whitelistedPackages.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        state.settings.whitelistedPackages.sorted().forEach { pkg ->
                            InputChip(
                                selected = false,
                                onClick = { onRemoveWhitelist(pkg) },
                                label = { Text(pkg, fontSize = 11.5.sp) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "移除 $pkg",
                                        modifier = Modifier.size(14.dp),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        // Offline JSON Rule Backup / Restore
        item {
            FrostCard {
                Text(
                    text = "离线规则备份与迁移（SAF 零存储权限）",
                    color = p.inkPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "导出自定义规则与白名单为标准 JSON 文件，换机时可直接合并导入。",
                    color = p.inkMuted,
                    fontSize = 11.5.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onExportJson,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.accent,
                            contentColor = p.onAccent,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("导出 JSON", fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = onImportJson,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("导入 JSON", color = p.inkPrimary, fontSize = 13.sp)
                    }
                }
            }
        }

        // Multi-Brand Compatibility & Keep-Alive Diagnostics Card
        item {
            FrostCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = p.accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "本机品牌适配与后台保活体检",
                        color = p.inkPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FrostPill(
                        text = romGuide.romLabel,
                        tintBg = p.accentSoft,
                        tintText = p.accent,
                    )
                    FrostPill(
                        text = if (isIgnoringBatteryOptimizations) "电池优化已放行" else "建议放行电池优化",
                        tintBg = if (isIgnoringBatteryOptimizations) p.okSoft else p.warnSoft,
                        tintText = if (isIgnoringBatteryOptimizations) p.ok else p.warn,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "当前设备：${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    color = p.inkPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = romGuide.compatibilityNote,
                    color = p.inkMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.glassPill)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "防杀后台推荐配置（${romGuide.romLabel}）",
                        color = p.inkPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    romGuide.keepAliveSteps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            color = p.inkSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        tint = p.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("前往设置应用电池 / 自启动", color = p.accent, fontSize = 12.5.sp)
                }
            }
        }

        // Power-user True 1-Tap Activation (WRITE_SECURE_SETTINGS via ADB / Shizuku)
        item {
            FrostCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = if (canOneTapActivate) p.ok else p.accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "高级免跳转「真·一键开启」",
                        color = p.inkPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                FrostPill(
                    text = if (canOneTapActivate) {
                        "已解锁 · 总览页支持 App 内一键直接开关"
                    } else {
                        "未解锁 · 可选极客模式（无需 Root）"
                    },
                    tintBg = if (canOneTapActivate) p.okSoft else p.glassPill,
                    tintText = if (canOneTapActivate) p.ok else p.inkSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "安卓系统禁止普通 App 绕过系统设置静默开启无障碍。若通过电脑 ADB 或 Shizuku 执行下方命令授权一次，之后点击总览页按钮即可免跳转直接开启（全程仍保持 0 网络权限）。",
                    color = p.inkMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.5.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.glassPill)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = adbGrantCommand,
                        color = p.inkPrimary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 15.sp,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onCopyAdbCommand,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = p.accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("复制一次性授权命令", color = p.accent, fontSize = 12.5.sp)
                }
            }
        }

        // Live Runtime Zero-Network Privacy Audit Card
        item {
            FrostCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = if (!hasInternetPermission) p.ok else p.danger,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "本机实时零联网权限自检",
                        color = p.inkPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                FrostPill(
                    text = if (!hasInternetPermission) {
                        "INTERNET 权限：未声明（100% 物理断网）"
                    } else {
                        "检测到异常网络权限"
                    },
                    tintBg = if (!hasInternetPermission) p.okSoft else p.dangerSoft,
                    tintText = if (!hasInternetPermission) p.ok else p.danger,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "当前安装包声明权限：${if (requestedPermissions.isEmpty()) "无敏感权限" else requestedPermissions.joinToString(", ") { it.substringAfterLast('.') }}",
                    color = p.inkMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

@Composable
private fun ThemeSwatchTile(
    preset: ThemePresetId,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = LocalClearPopPalette.current
    val preview = paletteFor(preset)
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(preview.canvasMid)
            .border(
                BorderStroke(
                    width = if (selected) 2.dp else 0.8.dp,
                    color = if (selected) preview.accent else current.glassBorderBottom,
                ),
                shape,
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(preview.accent),
            )
            Text(
                text = if (preset.isDark) "深色" else "浅色",
                color = preview.inkMuted,
                fontSize = 10.sp,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = preset.displayName,
            color = preview.inkPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = preset.subtitle,
            color = preview.inkMuted,
            fontSize = 10.5.sp,
            maxLines = 1,
        )
    }
}
