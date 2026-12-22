package io.github.fuzzylogic112.clearpop.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.fuzzylogic112.clearpop.core.model.ThemePresetId

@Immutable
data class ClearPopPalette(
    val preset: ThemePresetId,
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasMid: Color,
    val canvasBottom: Color,
    val mistPrimary: Color,
    val mistSecondary: Color,
    val mistTertiary: Color,
    val glassCard: Color,
    val glassBar: Color,
    val glassPill: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val ok: Color,
    val okSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
)

fun paletteFor(preset: ThemePresetId): ClearPopPalette = when (preset) {
    ThemePresetId.APPLE_FROST -> ClearPopPalette(
        preset = preset,
        isDark = false,
        canvasTop = Color(0xFFF3F8FE),
        canvasMid = Color(0xFFE9F1F9),
        canvasBottom = Color(0xFFEDF5F7),
        mistPrimary = Color(0x577CC2FF),
        mistSecondary = Color(0x4F9CE8F6),
        mistTertiary = Color(0x3DC6D0FF),
        glassCard = Color(0xADFFFFFF),
        glassBar = Color(0xCCEEF4FB),
        glassPill = Color(0x94FFFFFF),
        glassBorderTop = Color(0xF5FFFFFF),
        glassBorderBottom = Color(0x1F0F2648),
        inkPrimary = Color(0xFF161B24),
        inkSecondary = Color(0xFF485364),
        inkMuted = Color(0xFF788496),
        accent = Color(0xFF0071E3),
        onAccent = Color(0xFFFFFFFF),
        accentSoft = Color(0x1C0071E3),
        ok = Color(0xFF1B8136),
        okSoft = Color(0x1F34C759),
        warn = Color(0xFFB25000),
        warnSoft = Color(0x1FFF9500),
        danger = Color(0xFFCF081B),
        dangerSoft = Color(0x1AFF3B30),
    )

    ThemePresetId.KYOTO_MATCHA -> ClearPopPalette(
        preset = preset,
        isDark = false,
        canvasTop = Color(0xFFF4F3EA),
        canvasMid = Color(0xFFEAE9DE),
        canvasBottom = Color(0xFFECF0EA),
        mistPrimary = Color(0x4F7AC0AE),
        mistSecondary = Color(0x45E2CA94),
        mistTertiary = Color(0x40B0D6D2),
        glassCard = Color(0xB3FCFBF7),
        glassBar = Color(0xCCF0EFE6),
        glassPill = Color(0x94FFFEF9),
        glassBorderTop = Color(0xF0FFFFFF),
        glassBorderBottom = Color(0x1F2C3028),
        inkPrimary = Color(0xFF201E19),
        inkSecondary = Color(0xFF544F45),
        inkMuted = Color(0xFF837D71),
        accent = Color(0xFF2B6E5C),
        onAccent = Color(0xFFFFFFFF),
        accentSoft = Color(0x1E2B6E5C),
        ok = Color(0xFF1E6E46),
        okSoft = Color(0x1F2B6E5C),
        warn = Color(0xFFAD5800),
        warnSoft = Color(0x1FF59E0B),
        danger = Color(0xFFC4202C),
        dangerSoft = Color(0x1AEF4444),
    )

    ThemePresetId.OBSIDIAN_MIST -> ClearPopPalette(
        preset = preset,
        isDark = true,
        canvasTop = Color(0xFF090E18),
        canvasMid = Color(0xFF060910),
        canvasBottom = Color(0xFF0A101B),
        mistPrimary = Color(0x3D3A98FF),
        mistSecondary = Color(0x2E7CA6FF),
        mistTertiary = Color(0x2492E0FF),
        glassCard = Color(0x9C151A26),
        glassBar = Color(0xCC0E121B),
        glassPill = Color(0x8A222A3C),
        glassBorderTop = Color(0x38E8F5FF),
        glassBorderBottom = Color(0x1FD0E6FF),
        inkPrimary = Color(0xFFF4F7FC),
        inkSecondary = Color(0xFFB4BFD1),
        inkMuted = Color(0xFF8491A6),
        accent = Color(0xFF0A84FF),
        onAccent = Color(0xFFFFFFFF),
        accentSoft = Color(0x2E0A84FF),
        ok = Color(0xFF52DE6B),
        okSoft = Color(0x2930D158),
        warn = Color(0xFFFFB84D),
        warnSoft = Color(0x29FF9F0A),
        danger = Color(0xFFFF7068),
        dangerSoft = Color(0x29FF453A),
    )

    ThemePresetId.TITANIUM_AMBER -> ClearPopPalette(
        preset = preset,
        isDark = true,
        canvasTop = Color(0xFF16130F),
        canvasMid = Color(0xFF0F0D0B),
        canvasBottom = Color(0xFF15110D),
        mistPrimary = Color(0x38DCA858),
        mistSecondary = Color(0x2BB07E56),
        mistTertiary = Color(0x1FF0DAB8),
        glassCard = Color(0xA31F1B16),
        glassBar = Color(0xCC161310),
        glassPill = Color(0x8C302920),
        glassBorderTop = Color(0x33FFEED0),
        glassBorderBottom = Color(0x24F2DAB2),
        inkPrimary = Color(0xFFF6F0E7),
        inkSecondary = Color(0xFFC3B8A8),
        inkMuted = Color(0xFF928676),
        accent = Color(0xFFD4A155),
        onAccent = Color(0xFF16130E),
        accentSoft = Color(0x2ED4A155),
        ok = Color(0xFF5AD47A),
        okSoft = Color(0x2930D158),
        warn = Color(0xFFECC382),
        warnSoft = Color(0x29D4A155),
        danger = Color(0xFFFF7A70),
        dangerSoft = Color(0x29FF453A),
    )
}

val LocalClearPopPalette = staticCompositionLocalOf { paletteFor(ThemePresetId.APPLE_FROST) }

@Composable
fun ClearPopTheme(
    preset: ThemePresetId,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(preset)
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.canvasMid,
            surface = palette.glassCard,
            onBackground = palette.inkPrimary,
            onSurface = palette.inkPrimary,
            error = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.canvasMid,
            surface = palette.glassCard,
            onBackground = palette.inkPrimary,
            onSurface = palette.inkPrimary,
            error = palette.danger,
        )
    }

    CompositionLocalProvider(LocalClearPopPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
