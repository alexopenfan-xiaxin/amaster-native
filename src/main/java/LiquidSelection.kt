package org.dpdns.openfan.amaster.nativepilot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.shadow.Shadow

/** 组合“页面内容层 + 标签层”，让移动透镜同时折射背后页面与控件文字。 */
@Composable
fun rememberLiquidLensBackdrop(primary: Backdrop?, overlay: Backdrop): Backdrop =
    remember(primary, overlay) { LiquidCompoundBackdrop(primary, overlay) }

private class LiquidCompoundBackdrop(
    private val primary: Backdrop?,
    private val overlay: Backdrop,
) : Backdrop {
    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        if (primary != null) {
            with(primary) { drawBackdrop(density, coordinates, layerBlock) }
        }
        with(overlay) { drawBackdrop(density, coordinates, layerBlock) }
    }
}

/**
 * Tab bar / SegmentedControl 的选中透镜：
 * 静止时是选中态色块；按住/拖动时抬升、放大并启用 AndroidLiquidGlass 折射与高光。
 */
@Composable
fun LiquidSelectionLens(
    backdrop: Backdrop?,
    restBackdrop: Backdrop? = null,
    state: LiquidDragSelectState,
    slotWidth: Dp,
    restTint: Color,
    liftTint: Color,
    saturation: Float,
    rimShine: Float,
    refractionHeight: Dp,
    refractionAmount: Dp,
    blurRadius: Dp,
    growX: Dp,
    growY: Dp,
    shadowColor: Color = Color.Black.copy(alpha = 0.11f),
) {
    val lift = state.lift.coerceIn(0f, 1f)
    val resting = lift <= 0.01f
    val lensTint = lerp(restTint, liftTint, lift)
    val activeSaturation = if (resting) 1f else saturation
    val lensShadow = if (lift > 0.01f && shadowColor.alpha > 0f) {
        Shadow(
            radius = 11.dp,
            offset = DpOffset(0.dp, 7.dp),
            color = shadowColor.copy(alpha = shadowColor.alpha * lift),
        )
    } else {
        null
    }
    val lensModifier = Modifier
        .fillMaxHeight()
        .width(slotWidth)
        .graphicsLayer {
            val w = size.width.toFloat().coerceAtLeast(1f)
            val h = size.height.toFloat().coerceAtLeast(1f)
            translationX = state.position * w
            scaleX = 1f + growX.toPx() / w * lift
            scaleY = 1f + growY.toPx() / h * lift
        }
    Box(
        lensModifier.liquidGlass(
            // 静止态直接叠在已经模糊好的底栏玻璃上，只加 Web 的选中色；
            // 抬起后才换回页面+标签背景，进入折射透镜状态。
            backdrop = if (resting && restBackdrop != null) restBackdrop else backdrop,
            shape = CircleShape,
            tint = if (resting) restTint else lensTint,
            rimShine = rimShine * lift,
            shadow = lensShadow,
            refraction = !resting,
            blurRadius = if (resting) 0.dp else blurRadius * (0.35f + 0.65f * lift),
            saturation = activeSaturation,
            refractionHeight = refractionHeight * lift,
            refractionAmount = refractionAmount * lift,
        ),
    )
}
