package io.github.fuzzylogic112.clearpop.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.fuzzylogic112.clearpop.core.backup.BackupParseResult
import io.github.fuzzylogic112.clearpop.core.backup.LiTiaotiaoImportResult
import io.github.fuzzylogic112.clearpop.service.AccessibilityActivator
import io.github.fuzzylogic112.clearpop.ui.components.IceMistBackdrop
import io.github.fuzzylogic112.clearpop.ui.screens.LogsScreen
import io.github.fuzzylogic112.clearpop.ui.screens.OverviewScreen
import io.github.fuzzylogic112.clearpop.ui.screens.RulesScreen
import io.github.fuzzylogic112.clearpop.ui.screens.SettingsScreen
import io.github.fuzzylogic112.clearpop.ui.theme.ClearPopTheme
import io.github.fuzzylogic112.clearpop.ui.theme.LocalClearPopPalette
import kotlinx.coroutines.launch

private enum class MainTab(val label: String, val icon: ImageVector) {
    OVERVIEW("总览", Icons.Rounded.Shield),
    RULES("规则", Icons.Rounded.Widgets),
    LOGS("日志", Icons.Rounded.History),
    SETTINGS("设置", Icons.Rounded.Tune),
}

@Composable
fun ClearPopRoot(
    vm: ClearPopViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(MainTab.OVERVIEW) }
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var canOneTapActivate by remember { mutableStateOf(AccessibilityActivator.hasWriteSecureSettings(context)) }
    var isIgnoringBatteryOptimizations by remember {
        mutableStateOf(
            runCatching {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                pm?.isIgnoringBatteryOptimizations(context.packageName) == true
            }.getOrDefault(false),
        )
    }
    val romGuide = remember { AccessibilityActivator.currentRomGuide() }
    val adbGrantCommand = remember(context.packageName) {
        AccessibilityActivator.adbGrantOneTapCommand(context.packageName)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                canOneTapActivate = AccessibilityActivator.hasWriteSecureSettings(context)
                isIgnoringBatteryOptimizations = runCatching {
                    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    pm?.isIgnoringBatteryOptimizations(context.packageName) == true
                }.getOrDefault(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = vm.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                snackbarHostState.showSnackbar("已成功导出规则备份 JSON")
            }.onFailure {
                snackbarHostState.showSnackbar("导出失败：${it.localizedMessage ?: "无法写入文件"}")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("无法读取所选文件")
                vm.importBackupJson(raw, replaceExisting = false)
            }.onSuccess { res ->
                when (res) {
                    is BackupParseResult.Valid -> snackbarHostState.showSnackbar(
                        "已安全合并 ${res.payload.customRules.size} 条规则与 ${res.payload.whitelistedPackages.size} 个白名单",
                    )

                    is BackupParseResult.Invalid -> snackbarHostState.showSnackbar(res.reason)
                }
            }.onFailure {
                snackbarHostState.showSnackbar("导入失败：${it.localizedMessage ?: "读取异常"}")
            }
        }
    }

    ClearPopTheme(preset = state.settings.themePreset) {
        val p = LocalClearPopPalette.current
        IceMistBackdrop {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(
                        containerColor = p.glassBar,
                        modifier = Modifier.background(p.glassBar),
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, fontSize = 11.sp) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = p.accent,
                                    selectedTextColor = p.accent,
                                    indicatorColor = p.accentSoft,
                                    unselectedIconColor = p.inkMuted,
                                    unselectedTextColor = p.inkMuted,
                                ),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    when (activeTab) {
                        MainTab.OVERVIEW -> OverviewScreen(
                            state = state,
                            hasOverlayPermission = hasOverlayPermission,
                            canOneTapActivate = canOneTapActivate,
                            romGuide = romGuide,
                            onOpenAccessibilitySettings = {
                                if (canOneTapActivate && AccessibilityActivator.tryEnableDirectly(context)) {
                                    scope.launch { snackbarHostState.showSnackbar("已通过快捷授权一键开启静屏守护！") }
                                } else {
                                    AccessibilityActivator.openAccessibilitySettingsSmart(context)
                                }
                            },
                            onOpenRestrictedSettingsUnlock = {
                                AccessibilityActivator.openAppDetailsForRestrictedSettings(context)
                            },
                            onOpenOverlaySettings = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}"),
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            },
                            onOpenBatterySettings = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:${context.packageName}"),
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            },
                            onToggleMaster = vm::toggleMasterEnabled,
                            onPauseTenMinutes = {
                                vm.pauseForMinutes(10)
                                scope.launch { snackbarHostState.showSnackbar("已暂停拦截 10 分钟") }
                            },
                            onResumeNow = vm::resumeImmediately,
                            onToggleFloatingPicker = vm::setFloatingPickerEnabled,
                        )

                        MainTab.RULES -> RulesScreen(
                            state = state,
                            onToggleBuiltin = vm::setBuiltinEnabled,
                            onSaveCustomRule = { rule ->
                                vm.saveCustomRule(rule)
                                scope.launch { snackbarHostState.showSnackbar("已保存规则「${rule.name}」") }
                            },
                            onImportLiTiaotiaoJson = { rawJson, defaultPkg ->
                                scope.launch {
                                    when (val res = vm.importLiTiaotiaoJson(rawJson, defaultPkg)) {
                                        is LiTiaotiaoImportResult.Success -> snackbarHostState.showSnackbar(
                                            "成功导入 ${res.rules.size} 条李跳跳兼容规则" +
                                                if (res.skippedCount > 0) "（跳过 ${res.skippedCount} 条空/占位项）" else "",
                                        )
                                        is LiTiaotiaoImportResult.Invalid -> snackbarHostState.showSnackbar(res.reason)
                                    }
                                }
                            },
                            onToggleCustomRule = vm::setCustomRuleEnabled,
                            onDeleteCustomRule = { id ->
                                vm.deleteCustomRule(id)
                                scope.launch { snackbarHostState.showSnackbar("已删除自定义规则") }
                            },
                        )

                        MainTab.LOGS -> LogsScreen(
                            state = state,
                            onAddWhitelist = { pkg ->
                                vm.addWhitelistedPackage(pkg)
                                scope.launch { snackbarHostState.showSnackbar("已将 $pkg 加入白名单") }
                            },
                            onClearLogs = {
                                vm.clearLogs()
                                scope.launch { snackbarHostState.showSnackbar("已清空本地拦截日志") }
                            },
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            state = state,
                            canOneTapActivate = canOneTapActivate,
                            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                            romGuide = romGuide,
                            adbGrantCommand = adbGrantCommand,
                            onCopyAdbCommand = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("ClearPop ADB Command", adbGrantCommand))
                                scope.launch { snackbarHostState.showSnackbar("已复制一次性授权命令，可在电脑 ADB 或 Shizuku 执行") }
                            },
                            onOpenBatterySettings = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:${context.packageName}"),
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            },
                            onToggleShowSkipToast = vm::setShowSkipToast,
                            onSelectTheme = vm::setThemePreset,
                            onAddWhitelist = { pkg ->
                                vm.addWhitelistedPackage(pkg)
                                scope.launch { snackbarHostState.showSnackbar("已添加白名单：$pkg") }
                            },
                            onRemoveWhitelist = vm::removeWhitelistedPackage,
                            onExportJson = { exportLauncher.launch("clearpop-rules-backup.json") },
                            onImportJson = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                        )
                    }
                }
            }
        }
    }
}
