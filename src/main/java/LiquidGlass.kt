package org.dpdns.openfan.amaster.nativepilot

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.min

/**
 * 与 Web 端 glisse / proto.css 同步的液态玻璃参数。
 *
 * Web 端当前有效值（web/app/styles/proto.css 与 node_modules/glisse/dist/styles.css）：
 * blur(24px) saturate(1.5)、浅色着色 0.72 / 深色 0.60、rim shine 0.5 / 0.14；
 * .panel、.lg-dialog-card、.lg-tab-bar-glass 在现网覆盖中关闭折射，只保留模糊与色调；
 * 其他小面积玻璃按 glisse 默认的 strength=2、depth=0.3*minSide、maxDepth=36 做折射。
 */
object LiquidGlassTokens {
    val Blur = 24.dp
    const val Saturation = 1.5f
    val RimWidth = 0.5.dp
    const val RimAngle = 45f

    /** glisse refraction: depth = min(0.3 * min(width, height), 36px), strength = 2. */
    const val RefractionDepth = 0.3f
    const val RefractionStrength = 2f
    val RefractionMaxDepth = 36.dp

    /** Web --shadow: 0 10px 30px rgb(17 17 19 / 0.07)；暗色主题为无阴影。 */
    val PanelShadow = Shadow(
        radius = 30.dp,
        offset = DpOffset(0.dp, 10.dp),
        color = Color(0xFF111113).copy(alpha = 0.07f),
    )

    /** Web .lg-glass 默认 drop: 0 1px 3px rgb(0 0 0 / 0.06)。 */
    val ControlShadow = Shadow(
        radius = 3.dp,
        offset = DpOffset(0.dp, 1.dp),
        color = Color.Black.copy(alpha = 0.06f),
    )

    /** glisse 字段类控件（按钮、输入框、Tab bar）的玻璃与高光参数。 */
    val FieldGlassLight = Color(0x80FCFCFC) // rgb(252 252 252 / 0.50)
    val FieldGlassDark = Color(0x596E6E6E) // rgb(110 110 110 / 0.35)
    const val FieldSaturationLight = 1.95f
    const val FieldSaturationDark = 1.7f
    const val FieldRimShineLight = 0.5f
    const val FieldRimShineDark = 0.27f

    /** Web 端品牌药丸 40px 高：0.3 * 40 = 12，strength 2 => 24。 */
    val BrandRefractionHeight = 12.dp
    val BrandRefractionAmount = 24.dp
}

/** 页面气氛层录制成 Backdrop，供面板、按钮、弹窗等玻璃表面实时采样。 */
val LocalLiquidGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
fun rememberLiquidGlassBackdrop(): LayerBackdrop = rememberLayerBackdrop()

/**
 * AndroidLiquidGlass (io.github.kyant0:backdrop) 的统一接入点。
 *
 * 使用库的 drawBackdrop / blur / colorControls / lens / Shadow / Highlight，
 * 不在业务组件里自行模拟模糊、折射或高光。API < 31 时库自动退化为纯着色玻璃；
 * API < 33 时自动省略折射，但模糊与色调仍生效。
 */
fun Modifier.liquidGlass(
    backdrop: Backdrop?,
    shape: Shape,
    tint: Color,
    rimShine: Float,
    shadow: Shadow?,
    refraction: Boolean = false,
    blurRadius: Dp = LiquidGlassTokens.Blur,
    saturation: Float = LiquidGlassTokens.Saturation,
    refractionHeight: Dp? = null,
    refractionAmount: Dp? = null,
    pressState: LiquidPressState? = null,
): Modifier {
    if (backdrop == null) {
        return this
            .clip(shape)
            .background(tint, shape)
            .border(LiquidGlassTokens.RimWidth, Color.White.copy(alpha = rimShine), shape)
    }

    return this
        .then(if (pressState != null) Modifier.liquidPressInput(pressState) else Modifier)
        .drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            blur(blurRadius.toPx())
            colorControls(saturation = saturation)
            if (refraction) {
                val autoDepth = min(
                    size.minDimension * LiquidGlassTokens.RefractionDepth,
                    LiquidGlassTokens.RefractionMaxDepth.toPx(),
                )
                val depth = refractionHeight?.toPx() ?: autoDepth
                val amount = refractionAmount?.toPx() ?: (depth * LiquidGlassTokens.RefractionStrength)
                lens(
                    refractionHeight = depth,
                    refractionAmount = amount,
                    chromaticAberration = true,
                )
            }
        },
        layerBlock = pressState?.let { state ->
            {
                    val progress = state.progress
                    if (progress > 0f) {
                        val grow = LiquidInteractionTokens.PressGrowDp.dp.toPx() /
                            maxOf(size.width.toFloat(), size.height.toFloat(), 1f)
                        scaleX = 1f + grow * progress
                        scaleY = 1f + grow * progress
                }
            }
        },
        highlight = {
            Highlight(
                width = LiquidGlassTokens.RimWidth,
                blurRadius = 0.dp,
                alpha = rimShine,
                style = HighlightStyle.Default(
                    color = Color.White,
                    angle = LiquidGlassTokens.RimAngle,
                    falloff = 1f,
                ),
            )
        },
        shadow = { shadow },
        onDrawSurface = { drawRect(tint) },
        onDrawFront = {
            if (pressState != null) {
                val progress = pressState.progress
                if (progress > 0f) {
                    val radius = LiquidInteractionTokens.PressHighlightRadiusDp.dp.toPx()
                    val center = pressState.position
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(
                                    alpha = LiquidInteractionTokens.PressHighlightStrong * progress,
                                ),
                                Color.White.copy(
                                    alpha = LiquidInteractionTokens.PressHighlightSoft * progress,
                                ),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = radius,
                        ),
                        radius = radius,
                        center = center,
                    )
                }
            }
        },
    )
}

/** Web 端 .panel/.lg-dialog-card/.lg-tab-bar-glass 的“只模糊不折射”模式。 */
fun Modifier.liquidGlassFlat(
    backdrop: Backdrop?,
    shape: Shape,
    tint: Color,
    rimShine: Float,
    shadow: Shadow?,
    blurRadius: Dp = LiquidGlassTokens.Blur,
    saturation: Float = LiquidGlassTokens.Saturation,
): Modifier = liquidGlass(
    backdrop = backdrop,
    shape = shape,
    tint = tint,
    rimShine = rimShine,
    shadow = shadow,
    refraction = false,
    blurRadius = blurRadius,
    saturation = saturation,
)
