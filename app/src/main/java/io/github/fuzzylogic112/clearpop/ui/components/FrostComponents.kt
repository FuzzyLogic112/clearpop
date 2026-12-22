package io.github.fuzzylogic112.clearpop.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fuzzylogic112.clearpop.ui.theme.LocalClearPopPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Multi-zone sculpted atmospheric Ice-Mist backdrop.
 */
@Composable
fun IceMistBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalClearPopPalette.current
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(p.canvasTop, p.canvasMid, p.canvasBottom),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(p.mistPrimary, Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.08f),
                    radius = size.width * 0.92f,
                ),
                center = Offset(size.width * 0.85f, size.height * 0.08f),
                radius = size.width * 0.92f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(p.mistSecondary, Color.Transparent),
                    center = Offset(size.width * 0.10f, size.height * 0.86f),
                    radius = size.width * 0.86f,
                ),
                center = Offset(size.width * 0.10f, size.height * 0.86f),
                radius = size.width * 0.86f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(p.mistTertiary, Color.Transparent),
                    center = Offset(size.width * 0.48f, size.height * 0.40f),
                    radius = size.width * 0.72f,
                ),
                center = Offset(size.width * 0.48f, size.height * 0.40f),
                radius = size.width * 0.72f,
            )
        }
        content()
    }
}

/**
 * Frosted glass card with crystalline diagonal sheen and bevel rim light.
 */
@Composable
fun FrostCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalClearPopPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val sheenBrush = Brush.linearGradient(
        colors = if (p.isDark) {
            listOf(Color(0x1CFFFFFF), Color(0x04FFFFFF), Color(0x0EFFFFFF))
        } else {
            listOf(Color(0x88FFFFFF), Color(0x1EFFFFFF), Color(0x45E2F0FF))
        },
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(p.glassBorderTop, p.glassBorderBottom),
    )

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.glassCard)
            .background(sheenBrush)
            .border(BorderStroke(0.9.dp, borderBrush), shape)
            .then(clickableModifier)
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun FrostPill(
    text: String,
    tintBg: Color,
    tintText: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = tintBg,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = text,
            color = tintText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/**
 * Precision double-layer circular status ring (Apple Watch / Health style).
 */
@Composable
fun ProtectionStatusRing(
    serviceConnected: Boolean,
    masterEnabled: Boolean,
    isPaused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalClearPopPalette.current
    val active = serviceConnected && masterEnabled && !isPaused
    val ringColor = when {
        !serviceConnected -> p.warn
        active -> p.accent
        else -> p.inkMuted
    }
    val targetSweep = when {
        active -> 300f
        serviceConnected -> 110f
        else -> 60f
    }
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = tween(durationMillis = 480),
        label = "ringSweep",
    )

    Box(
        modifier = modifier
            .size(136.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val tickRadius = size.minDimension * 0.465f
            val ringRadius = size.minDimension * 0.375f

            // 12 precision radial micro dial ticks
            for (i in 0 until 12) {
                val rad = (i * 30.0) * PI / 180.0
                val x = center.x + (cos(rad) * tickRadius).toFloat()
                val y = center.y + (sin(rad) * tickRadius).toFloat()
                drawCircle(
                    color = p.inkMuted.copy(alpha = if (i % 3 == 0) 0.42f else 0.2f),
                    radius = if (i % 3 == 0) 2.6f else 1.8f,
                    center = Offset(x, y),
                )
            }

            // Inner frosted tinted lens disc
            drawCircle(
                color = ringColor.copy(alpha = if (p.isDark) 0.16f else 0.10f),
                radius = ringRadius - 8f,
                center = center,
            )

            // Track ring
            drawCircle(
                color = p.inkMuted.copy(alpha = 0.15f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = 11f),
            )

            val arcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
            val arcSize = androidx.compose.ui.geometry.Size(ringRadius * 2f, ringRadius * 2f)

            // Outer translucent halo arc
            drawArc(
                color = ringColor.copy(alpha = 0.22f),
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 21f, cap = StrokeCap.Round),
            )

            // Crisp foreground progress arc
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 11f, cap = StrokeCap.Round),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = when {
                    !serviceConnected -> "未开启"
                    active -> "守护中"
                    isPaused -> "已暂停"
                    else -> "已关闭"
                },
                color = ringColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = when {
                    !serviceConnected -> "点此授权"
                    active -> "轻点暂停"
                    else -> "轻点恢复"
                },
                color = p.inkMuted,
                fontSize = 11.sp,
            )
        }
    }
}
