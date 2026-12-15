package org.dpdns.openfan.amaster.nativepilot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AtmosphereKind { QUIET, SCENIC }

@Immutable
data class NativeColors(
    val dark: Boolean,
    val canvas: Color,
    val well: Color,
    val hairline: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val amber: Color,
    val amberText: Color,
    val glow: Color,
    val onGlow: Color,
    val danger: Color,
    val glass: Color,
    val glassClear: Color,
    val rim: Color,
    val mist: Color,
    val sheet: Color,
    val selected: Color,
    val rimShine: Float,
    val fieldGlass: Color,
    val fieldRimShine: Float,
    val fieldSaturation: Float,
    val tabRestTint: Color,
    val tabLiftTint: Color,
)

val LightColors = NativeColors(
    dark = false,
    canvas = Color(0xFFF6F6F4),
    well = Color(0xFFECECE9),
    hairline = Color(0xFFDCDCD8),
    ink = Color(0xFF111113),
    ink2 = Color(0xFF6E6E73),
    ink3 = Color(0xFFB4B4B9),
    amber = Color(0xFFB4791F),
    amberText = Color(0xFF8A5A12),
    glow = Color(0xFFF2C97A),
    onGlow = Color(0xFF111113),
    danger = Color(0xFFC2452D),
    glass = Color(0xB8FFFFFF),
    glassClear = Color(0x80FFFFFF),
    rim = Color(0xCCFFFFFF),
    mist = Color(0xFFDCE5EB),
    sheet = Color(0xFFFAFAF8),
    selected = Color(0xFFFFFFFF),
    rimShine = 0.5f,
    fieldGlass = LiquidGlassTokens.FieldGlassLight,
    fieldRimShine = LiquidGlassTokens.FieldRimShineLight,
    fieldSaturation = LiquidGlassTokens.FieldSaturationLight,
    tabRestTint = Color(0x1A000000),
    tabLiftTint = Color(0x08000000),
)

val DarkColors = NativeColors(
    dark = true,
    canvas = Color(0xFF0B0B0D),
    well = Color(0xFF2A2A2E),
    hairline = Color(0xFF303034),
    ink = Color(0xFFF5F5F7),
    ink2 = Color(0xFF98989F),
    ink3 = Color(0xFF4A4A50),
    amber = Color(0xFFE9B45C),
    amberText = Color(0xFFE9B45C),
    glow = Color(0xFFF3CB84),
    onGlow = Color(0xFF111113),
    danger = Color(0xFFE2705A),
    glass = Color(0x992C2C30),
    glassClear = Color(0x662C2C30),
    rim = Color(0x2EFFFFFF),
    mist = Color(0xFF141A20),
    sheet = Color(0xFF1C1C1F),
    selected = Color(0xFF2A2A2E),
    rimShine = 0.14f,
    fieldGlass = LiquidGlassTokens.FieldGlassDark,
    fieldRimShine = LiquidGlassTokens.FieldRimShineDark,
    fieldSaturation = LiquidGlassTokens.FieldSaturationDark,
    tabRestTint = Color(0x40000000),
    tabLiftTint = Color(0x0EFFFFFF),
)

val LocalNativeColors = staticCompositionLocalOf { LightColors }

@Composable
fun resolveDark(mode: ThemeMode, systemDark: Boolean = isSystemInDarkTheme()): Boolean = when (mode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun Atmosphere(kind: AtmosphereKind, modifier: Modifier = Modifier, colors: NativeColors = LocalNativeColors.current) {
    val backdrop = LocalLiquidGlassBackdrop.current
    val canvasModifier = if (backdrop != null) {
        modifier.fillMaxSize().layerBackdrop(backdrop)
    } else {
        modifier.fillMaxSize()
    }
    Canvas(canvasModifier) {
        drawRect(colors.canvas)
        val w = size.width
        val h = size.height
        val dp = density
        if (kind == AtmosphereKind.SCENIC) {
            val top = if (colors.dark) Color(0xFF141A20) else Color(0xFFDCE5EB)
            val mid = if (colors.dark) Color(0xFF101318) else Color(0xFFF3EFE8)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to top,
                    330f * dp to mid,
                    486f * dp to colors.canvas,
                    startY = 0f,
                    endY = maxOf(486f * dp, h),
                ),
                topLeft = Offset(0f, 0f),
                size = size,
            )
            val cx = w * 0.88f
            val cy = 104f * dp
            val radius = minOf(190f * dp, w * 0.55f)
            val glow = colors.glow
            val a0 = if (colors.dark) 0.30f else 0.55f
            val a1 = if (colors.dark) 0.09f else 0.16f
            drawCircle(
                brush = Brush.radialGradient(
                    0f to glow.copy(alpha = a0),
                    0.34f to glow.copy(alpha = a1),
                    1f to glow.copy(alpha = 0f),
                    center = Offset(cx, cy), radius = radius,
                ),
                radius = radius, center = Offset(cx, cy),
            )
            val cream = if (colors.dark) Color(0xFFFBEFC9).copy(alpha = 0.18f) else Color(0xFFFFFBF0).copy(alpha = 0.90f)
            drawCircle(
                brush = Brush.radialGradient(
                    0f to cream, 0.55f to cream.copy(alpha = cream.alpha * 0.55f), 1f to cream.copy(alpha = 0f),
                    center = Offset(cx, 89f * dp), radius = 34f * dp,
                ),
                radius = 34f * dp, center = Offset(cx, 89f * dp),
            )
        } else {
            val mist = colors.mist
            val topAlpha = if (colors.dark) 0.95f else 0.92f
            val midAlpha = if (colors.dark) 0.45f else 0.50f
            drawRect(
                brush = Brush.verticalGradient(
                    0f to mist.copy(alpha = topAlpha),
                    (150f * dp) to mist.copy(alpha = midAlpha),
                    (340f * dp) to mist.copy(alpha = 0f),
                    startY = 0f, endY = 340f * dp,
                ),
                topLeft = Offset(0f, 0f),
                size = size,
            )
            val cx = w * 0.92f
            val cy = 84f * dp
            val radius = minOf(240f * dp, w * 0.60f)
            val glow = colors.glow
            val alpha = if (colors.dark) 0.22f else 0.34f
            drawCircle(
                brush = Brush.radialGradient(
                    0f to glow.copy(alpha = alpha),
                    1f to glow.copy(alpha = 0f),
                    center = Offset(cx, cy), radius = radius,
                ),
                radius = radius, center = Offset(cx, cy),
            )
        }
    }
}

@Composable
fun NativeTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) DarkColors else LightColors
    androidx.compose.runtime.CompositionLocalProvider(LocalNativeColors provides colors, content = content)
}
