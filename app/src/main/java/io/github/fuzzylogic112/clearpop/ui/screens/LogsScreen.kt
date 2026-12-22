package io.github.fuzzylogic112.clearpop.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fuzzylogic112.clearpop.core.model.MatchSource
import io.github.fuzzylogic112.clearpop.ui.ClearPopUiState
import io.github.fuzzylogic112.clearpop.ui.components.FrostCard
import io.github.fuzzylogic112.clearpop.ui.components.FrostPill
import io.github.fuzzylogic112.clearpop.ui.theme.LocalClearPopPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogsScreen(
    state: ClearPopUiState,
    onAddWhitelist: (String) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalClearPopPalette.current
    val timeFormatter = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "拦截日志与防误点",
                        color = p.inkPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "仅存本机 · 如遇误点可一键将该应用加入白名单",
                        color = p.inkMuted,
                        fontSize = 12.sp,
                    )
                }
                if (state.recentLogs.isNotEmpty()) {
                    TextButton(onClick = onClearLogs) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = p.inkSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("清空", color = p.inkSecondary, fontSize = 12.5.sp)
                    }
                }
            }
        }

        if (state.recentLogs.isEmpty()) {
            item {
                FrostCard(cornerRadius = 20.dp) {
                    Text(
                        text = "尚无拦截记录",
                        color = p.inkPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "开启无障碍服务后，每次成功跳过开屏或关闭应用内弹窗，都会在此留下透明可追溯的本地记录。",
                        color = p.inkMuted,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        } else {
            items(state.recentLogs, key = { it.id }) { log ->
                val alreadyWhitelisted = log.packageName in state.settings.whitelistedPackages
                FrostCard(cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = log.appLabel,
                                    color = p.inkPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                FrostPill(
                                    text = if (log.source == MatchSource.CUSTOM) "自定义" else "内置",
                                    tintBg = if (log.source == MatchSource.CUSTOM) p.accentSoft else p.okSoft,
                                    tintText = if (log.source == MatchSource.CUSTOM) p.accent else p.ok,
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${log.ruleName} · 命中「${log.matchedLabel}」(${log.actionType})",
                                color = p.inkSecondary,
                                fontSize = 12.sp,
                            )
                            Text(
                                text = "${timeFormatter.format(Date(log.timestampMs))} · ${log.packageName}",
                                color = p.inkMuted,
                                fontSize = 11.sp,
                            )
                        }

                        if (!alreadyWhitelisted) {
                            OutlinedButton(
                                onClick = { onAddWhitelist(log.packageName) },
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = p.warn,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("加白", color = p.inkPrimary, fontSize = 11.5.sp)
                            }
                        } else {
                            FrostPill(text = "已白名单", tintBg = p.glassPill, tintText = p.inkMuted)
                        }
                    }
                }
            }
        }
    }
}
