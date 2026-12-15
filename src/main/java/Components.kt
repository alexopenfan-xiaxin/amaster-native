package org.dpdns.openfan.amaster.nativepilot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    radius: Dp = 26.dp,
    padding: PaddingValues = PaddingValues(0.dp),
    color: Color = LocalNativeColors.current.glass,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = LocalNativeColors.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val shape = RoundedCornerShape(radius)
    Surface(
        modifier = modifier.liquidGlassFlat(
            backdrop = backdrop,
            shape = shape,
            tint = color,
            rimShine = c.rimShine,
            shadow = if (c.dark) null else LiquidGlassTokens.PanelShadow,
        ),
        shape = shape,
        color = Color.Transparent,
        contentColor = c.ink,
        tonalElevation = 0.dp,
    ) {
        Box(Modifier.padding(padding), content = content)
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    radius: Dp = 26.dp,
    padding: PaddingValues = PaddingValues(0.dp),
    color: Color = LocalNativeColors.current.glass,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalNativeColors.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val shape = RoundedCornerShape(radius)
    Surface(
        modifier = modifier.liquidGlassFlat(
            backdrop = backdrop,
            shape = shape,
            tint = color,
            rimShine = c.rimShine,
            shadow = if (c.dark) null else LiquidGlassTokens.PanelShadow,
        ),
        shape = shape,
        color = Color.Transparent,
        contentColor = c.ink,
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

@Composable
fun BrandPill(modifier: Modifier = Modifier) {
    val c = LocalNativeColors.current
    val backdrop = LocalLiquidGlassBackdrop.current
    Surface(
        modifier = modifier.height(40.dp).liquidGlass(
            backdrop = backdrop,
            shape = CircleShape,
            tint = c.glass,
            rimShine = c.rimShine,
            shadow = if (c.dark) null else LiquidGlassTokens.ControlShadow,
            refraction = true,
            refractionHeight = LiquidGlassTokens.BrandRefractionHeight,
            refractionAmount = LiquidGlassTokens.BrandRefractionAmount,
        ),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = c.ink,
    ) {
        Box(Modifier.padding(horizontal = 15.dp), contentAlignment = Alignment.Center) {
            Text("a 大师", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun TopBar() {
    Box(Modifier.fillMaxWidth().padding(top = 4.dp, start = 20.dp, end = 20.dp).height(44.dp), contentAlignment = Alignment.CenterStart) {
        BrandPill()
    }
}

@Composable
fun PageTitle(text: String, tight: Boolean = false, modifier: Modifier = Modifier) {
    val c = LocalNativeColors.current
    Text(
        text,
        modifier = modifier.padding(
            start = 20.dp, end = 20.dp,
            top = if (tight) 8.dp else 12.dp,
            bottom = if (tight) 4.dp else 18.dp,
        ),
        color = c.ink,
        fontSize = if (tight) 28.sp else 34.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = if (tight) 34.sp else 39.sp,
    )
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier, color: Color = LocalNativeColors.current.ink2) {
    Text(text, modifier = modifier.padding(top = 3.dp), color = color, fontSize = 15.sp, lineHeight = 22.sp)
}

@Composable
fun Lede(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        color = LocalNativeColors.current.ink2,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )
}

@Composable
fun PrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val c = LocalNativeColors.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val pressState = rememberLiquidPressState()
    val fill = if (enabled) c.glow else c.well
    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().height(50.dp).liquidGlass(
            backdrop = backdrop,
            shape = CircleShape,
            tint = fill,
            rimShine = c.fieldRimShine,
            shadow = if (c.dark || !enabled) null else LiquidGlassTokens.ControlShadow,
            refraction = false,
            blurRadius = 0.dp,
            pressState = if (enabled && !loading) pressState else null,
        ),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = if (enabled) c.onGlow else c.ink3,
    ) {
        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(18.dp), color = c.onGlow, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    height: Dp = 40.dp,
    fontSize: TextUnit = 15.sp,
) {
    val c = LocalNativeColors.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val pressState = rememberLiquidPressState()
    val bg = when {
        !enabled -> c.well
        primary -> c.glow
        else -> c.fieldGlass
    }
    val fg = if (!enabled) c.ink3 else if (primary) c.onGlow else c.ink
    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.height(height).liquidGlass(
            backdrop = backdrop,
            shape = CircleShape,
            tint = bg,
            rimShine = c.fieldRimShine,
            shadow = if (c.dark) null else LiquidGlassTokens.ControlShadow,
            refraction = !primary && enabled,
            blurRadius = if (primary || !enabled) 0.dp else LiquidGlassTokens.Blur,
            saturation = c.fieldSaturation,
            pressState = if (enabled && !loading) pressState else null,
        ),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = fg,
    ) {
        Row(
            Modifier.padding(horizontal = if (height < 44.dp) 13.dp else 17.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(15.dp), color = fg, strokeWidth = 2.dp)
                Spacer(Modifier.width(6.dp))
            } else if (icon != null) {
                androidx.compose.material3.Icon(icon, null, Modifier.size(16.dp), tint = fg)
                Spacer(Modifier.width(6.dp))
            }
            Text(text, fontSize = fontSize, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
fun TextBtn(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalNativeColors.current.ink,
    fontSize: TextUnit = 15.sp,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val c = LocalNativeColors.current
    Row(
        modifier = modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            androidx.compose.material3.Icon(icon, null, Modifier.size(16.dp), tint = c.ink2)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = if (enabled) color else c.ink3, fontSize = fontSize, maxLines = 1)
    }
}

@Composable
fun IconCircleButton(icon: ImageVector, onClick: () -> Unit, contentDescription: String, modifier: Modifier = Modifier) {
    val c = LocalNativeColors.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val pressState = rememberLiquidPressState()
    Surface(
        onClick = onClick,
        modifier = modifier.size(44.dp).liquidGlass(
            backdrop = backdrop,
            shape = CircleShape,
            tint = c.fieldGlass,
            rimShine = c.fieldRimShine,
            shadow = if (c.dark) null else LiquidGlassTokens.ControlShadow,
            refraction = true,
            saturation = c.fieldSaturation,
            pressState = pressState,
        ),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = c.ink,
    ) {
        Box(contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(icon, contentDescription, Modifier.size(20.dp), tint = c.ink)
        }
    }
}

@Composable
fun SegmentedControl(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (options.isEmpty()) return
    val c = LocalNativeColors.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val safeSelected = selected.coerceIn(0, options.lastIndex)
    val state = rememberLiquidDragSelectState(options.size, safeSelected, onSelect)
    val labelsBackdrop = rememberLayerBackdrop()
    val surfaceBackdrop = rememberLayerBackdrop()
    val lensBackdrop = rememberLiquidLensBackdrop(backdrop, labelsBackdrop)
    val shape = CircleShape
    Box(modifier.height(32.dp)) {
        Box(
            Modifier.matchParentSize().layerBackdrop(surfaceBackdrop).liquidGlassFlat(
                backdrop = backdrop,
                shape = shape,
                tint = c.fieldGlass,
                rimShine = c.fieldRimShine,
                shadow = if (c.dark) null else LiquidGlassTokens.ControlShadow,
                saturation = c.fieldSaturation,
            )
        )
        BoxWithConstraints(
            Modifier.matchParentSize().padding(2.dp).liquidDragSelect(state),
        ) {
            val slotWidth = maxWidth / options.size
            val visual = state.visualIndex
            Row(
                Modifier.fillMaxSize().layerBackdrop(labelsBackdrop),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEachIndexed { index, label ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            color = if (index == visual) Color.Transparent else c.ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
            LiquidSelectionLens(
                backdrop = lensBackdrop,
                restBackdrop = surfaceBackdrop,
                state = state,
                slotWidth = slotWidth,
                restTint = if (c.dark) Color(0x4DEBEBF5) else Color.White,
                liftTint = c.tabLiftTint,
                saturation = c.fieldSaturation,
                rimShine = c.fieldRimShine,
                refractionHeight = 2.5.dp,
                refractionAmount = 9.dp,
                blurRadius = 0.dp,
                growX = LiquidInteractionTokens.SegmentLensGrowXDp.dp,
                growY = LiquidInteractionTokens.SegmentLensGrowYDp.dp,
                shadowColor = Color.Black.copy(alpha = 0.10f),
            )
            Row(
                Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEachIndexed { index, label ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        if (index == visual) {
                            Text(
                                label,
                                color = c.ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NativeDivider(insetStart: Dp = 0.dp) {
    Box(Modifier.fillMaxWidth().padding(start = insetStart).height(0.5.dp).background(LocalNativeColors.current.hairline))
}

@Composable
fun Figure(num: String, unit: String, numSize: TextUnit, unitSize: TextUnit, modifier: Modifier = Modifier) {
    val c = LocalNativeColors.current
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            num,
            color = c.ink,
            fontSize = numSize,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.025f * numSize.value).sp,
            lineHeight = (numSize.value * 1.05f).sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.alignByBaseline(),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            unit,
            color = c.ink2,
            fontSize = unitSize,
            fontWeight = FontWeight.Medium,
            lineHeight = unitSize * 1.1f,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    enabled: Boolean = true,
    invalid: Boolean = false,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = LocalNativeColors.current
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = if (invalid) c.danger else c.ink, fontSize = 17.sp)
        Spacer(Modifier.width(16.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(color = c.ink, fontSize = 17.sp, textAlign = TextAlign.End),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(c.amber),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterEnd) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, color = if (invalid) c.danger else c.ink3, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    inner()
                }
            },
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun FormFieldBlock(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    minLines: Int = 3,
) {
    val c = LocalNativeColors.current
    Column(modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
        Text(label, color = c.ink2, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(color = c.ink, fontSize = 15.sp, lineHeight = 22.sp),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(c.amber),
            modifier = Modifier.fillMaxWidth().heightIn(min = (minLines * 22).dp),
        )
    }
}

@Composable
fun DialogInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
) {
    val c = LocalNativeColors.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = c.ink, fontSize = 15.sp, letterSpacing = 0.4.sp),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(c.amber),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier.fillMaxWidth().background(c.well, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 11.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, color = c.ink3, fontSize = 15.sp)
                inner()
            }
        },
    )
}

@Composable
fun DialogCard(
    title: String,
    onDismiss: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalNativeColors.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val shape = RoundedCornerShape(28.dp)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.matchParentSize().background(Color.Black.copy(alpha = if (c.dark) 0.45f else 0.18f))
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onDismiss() }
            )
            Surface(
                modifier = Modifier.padding(24.dp).widthIn(max = 340.dp).fillMaxWidth().liquidGlassFlat(
                    backdrop = backdrop,
                    shape = shape,
                    tint = c.glass,
                    rimShine = c.rimShine,
                    shadow = if (c.dark) null else LiquidGlassTokens.PanelShadow,
                ),
                shape = shape,
                color = Color.Transparent,
                contentColor = c.ink,
            ) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp)) {
                    Text(title, color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp)
                    Spacer(Modifier.height(8.dp))
                    content()
                    if (actions != null) {
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
                    }
                }
            }
        }
    }
}

@Composable
fun AppSheet(
    title: String?,
    onDismiss: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalNativeColors.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Box(
                Modifier.matchParentSize().background(Color.Black.copy(alpha = if (c.dark) 0.5f else 0.22f))
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onDismiss() }
            )
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp).heightIn(max = 620.dp).liquidGlassFlat(
                    backdrop = backdrop,
                    shape = shape,
                    tint = c.glass,
                    rimShine = c.rimShine,
                    shadow = if (c.dark) null else LiquidGlassTokens.PanelShadow,
                ),
                shape = shape,
                color = Color.Transparent,
                contentColor = c.ink,
            ) {
                Column(Modifier.navigationBarsPadding().padding(top = 8.dp)) {
                    Box(Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(36.dp).height(5.dp).background(c.ink3, CircleShape))
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(title.orEmpty(), modifier = Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        TextBtn("关闭", onDismiss, fontSize = 15.sp, color = c.ink2)
                    }
                    Column(
                        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
                        content = content,
                    )
                    if (footer != null) {
                        Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp)) { footer() }
                    }
                }
            }
        }
    }
}

@Composable
fun ToastHost(toast: String?, backdrop: Backdrop? = LocalLiquidGlassBackdrop.current) {
    val c = LocalNativeColors.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible = toast != null, enter = fadeIn(), exit = fadeOut()) {
            Surface(
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 96.dp).liquidGlass(
                    backdrop = backdrop,
                    shape = CircleShape,
                    tint = c.glass,
                    rimShine = c.rimShine,
                    shadow = if (c.dark) null else LiquidGlassTokens.ControlShadow,
                    refraction = true,
                ),
                shape = CircleShape,
                color = Color.Transparent,
                contentColor = c.ink,
            ) {
                Text(toast.orEmpty(), Modifier.padding(horizontal = 18.dp, vertical = 10.dp), fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    val c = LocalNativeColors.current
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(28.dp), color = c.amber, strokeWidth = 2.dp)
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier, actionText: String? = null, onAction: (() -> Unit)? = null) {
    val c = LocalNativeColors.current
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = c.ink2, fontSize = 15.sp)
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(10.dp))
            PillButton(actionText, onAction, height = 36.dp)
        }
    }
}

@Composable
fun RowItem(
    title: String,
    icon: ImageVector? = null,
    sub: String? = null,
    value: String? = null,
    current: Boolean = false,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = LocalNativeColors.current
    var modifier = Modifier.fillMaxWidth().heightIn(min = if (sub == null) 54.dp else 66.dp)
    if (onClick != null) modifier = modifier.clickable(onClick = onClick)
    Row(
        modifier = modifier.padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Icon(icon, null, Modifier.size(20.dp), tint = if (current) c.amber else c.ink2)
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 17.sp, fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal, lineHeight = 22.sp)
            if (sub != null) {
                Text(sub, color = if (current) c.amberText else c.ink2, fontSize = 15.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (value != null) {
            Spacer(Modifier.width(10.dp))
            Text(value, color = if (current) c.ink else c.ink2, fontSize = 17.sp, fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        } else if (showChevron) {
            Spacer(Modifier.width(6.dp))
            androidx.compose.material3.Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = c.ink3)
        }
    }
}

@Composable
fun ResultLine(text: String, ok: Boolean = true) {
    val c = LocalNativeColors.current
    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
        androidx.compose.material3.Icon(
            if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel,
            null, Modifier.padding(top = 2.dp).size(15.dp), tint = if (ok) c.ink3 else c.danger,
        )
        Spacer(Modifier.width(8.dp))
        Text(text, color = c.ink2, fontSize = 13.sp, lineHeight = 20.sp)
    }
}
