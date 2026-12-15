package org.dpdns.openfan.amaster.nativepilot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Web 端 glisse 的交互参数：
 * - 按钮按下放大 grow=15px（`--lg-press-stretch: none`，不做拉伸位移）；
 * - 高光为 180px 径向渐变，0.20 -> 0.07；
 * - Tab bar / SegmentedControl 按住即抬起，拖动跟手，松手按最近项吸附。
 */
object LiquidInteractionTokens {
    const val PressGrowDp = 15f
    const val PressHighlightRadiusDp = 180f
    const val PressHighlightStrong = 0.20f
    const val PressHighlightSoft = 0.07f
    const val TabLensGrowXDp = 24f
    const val TabLensGrowYDp = 16f
    const val SegmentLensGrowXDp = 24f
    const val SegmentLensGrowYDp = 16f
}

@Stable
class LiquidPressState internal constructor(
    private val scope: CoroutineScope,
) {
    private val progressAnimation = Animatable(0f)
    var position by mutableStateOf(Offset.Zero)
        private set

    val progress: Float get() = progressAnimation.value

    fun press(at: Offset) {
        position = at
        scope.launch {
            progressAnimation.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 515f),
            )
        }
    }

    fun move(at: Offset) {
        position = at
    }

    fun release() {
        scope.launch {
            progressAnimation.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.42f, stiffness = 250f),
            )
        }
    }
}

@Composable
fun rememberLiquidPressState(): LiquidPressState {
    val scope = rememberCoroutineScope()
    return remember(scope) { LiquidPressState(scope) }
}

/** 只监听、不消费指针事件，保留 Surface / clickable 的点击与无障碍语义。 */
internal fun Modifier.liquidPressInput(state: LiquidPressState): Modifier =
    pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial,
            )
            state.press(down.position)
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    state.release()
                    break
                }
                if (change.pressed) {
                    state.move(change.position)
                } else {
                    state.release()
                    break
                }
            }
        }
    }

@Stable
class LiquidDragSelectState internal constructor(
    private val scope: CoroutineScope,
    val count: Int,
    initialIndex: Int,
) {
    private var positionJob: Job? = null
    private var liftJob: Job? = null
    private var slotWidth = 1f
    private var anchor = initialIndex.toFloat()
    private var dragging = false

    var selectedIndex by mutableIntStateOf(initialIndex.coerceIn(0, (count - 1).coerceAtLeast(0)))
        private set
    var position by mutableFloatStateOf(initialIndex.coerceIn(0, (count - 1).coerceAtLeast(0)).toFloat())
        private set
    var lift by mutableFloatStateOf(0f)
        private set
    var onSelect: (Int) -> Unit = {}

    val visualIndex: Int
        get() = position.roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0))

    fun syncSelected(index: Int) {
        val safe = index.coerceIn(0, (count - 1).coerceAtLeast(0))
        if (safe == selectedIndex) return
        selectedIndex = safe
        if (!dragging) {
            animatePositionTo(safe.toFloat())
        }
    }

    internal fun down(x: Float, width: Float) {
        if (count <= 0 || width <= 0f) return
        slotWidth = width / count
        anchor = floor(x / slotWidth).coerceIn(0f, (count - 1).toFloat())
        positionJob?.cancel()
        position = anchor
        dragging = true
        animateLiftTo(1f)
    }

    internal fun dragBy(dx: Float) {
        if (!dragging) return
        position = (position + dx / slotWidth).coerceIn(0f, (count - 1).toFloat())
    }

    internal fun up() {
        if (!dragging) return
        dragging = false
        val target = visualIndex
        animatePositionTo(target.toFloat())
        animateLiftTo(0f)
        commit(target)
    }

    internal fun tap(x: Float) {
        if (count <= 0) return
        val index = floor(x / slotWidth).toInt().coerceIn(0, count - 1)
        animatePositionTo(index.toFloat())
        animateLiftTo(0f)
        commit(index)
    }

    internal fun cancel() {
        if (!dragging) return
        dragging = false
        animatePositionTo(selectedIndex.toFloat())
        animateLiftTo(0f)
    }

    private fun animatePositionTo(target: Float) {
        positionJob?.cancel()
        val start = position
        positionJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = target,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 900f),
            ) { value, _ ->
                position = value
            }
        }
    }

    private fun animateLiftTo(target: Float) {
        liftJob?.cancel()
        val start = lift
        liftJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = target,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 850f),
            ) { value, _ ->
                lift = value
            }
        }
    }

    private fun commit(index: Int) {
        if (index != selectedIndex) {
            selectedIndex = index
            onSelect(index)
        }
    }
}

@Composable
fun rememberLiquidDragSelectState(
    count: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
): LiquidDragSelectState {
    val scope = rememberCoroutineScope()
    val state = remember(count) {
        LiquidDragSelectState(scope, count, selectedIndex)
    }
    val latestOnSelect by rememberUpdatedState(onSelect)
    state.onSelect = { latestOnSelect(it) }
    LaunchedEffect(selectedIndex) {
        state.syncSelected(selectedIndex)
    }
    return state
}

/**
 * 横向拖动选择器：按下即抬起并与当前手指所在项对齐，超过 touch slop 后跟手，
 * 竖向手势让给页面滚动；松手按最近项吸附并触发 onSelect。
 */
fun Modifier.liquidDragSelect(state: LiquidDragSelectState): Modifier =
    pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val width = size.width.toFloat()
            if (width <= 0f || state.count <= 0) return@awaitEachGesture
            state.down(down.position.x, width)
            var horizontalDrag = false
            var finished = false
            while (!finished) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    state.cancel()
                    finished = true
                    break
                }
                if (!change.pressed) {
                    if (horizontalDrag) {
                        state.up()
                    } else {
                        state.tap(change.position.x)
                    }
                    finished = true
                    break
                }
                if (!horizontalDrag) {
                    if (change.isConsumed && change.position.x != down.position.x) {
                        state.cancel()
                        finished = true
                        break
                    }
                    val total = change.position - down.position
                    if (abs(total.x) > viewConfiguration.touchSlop && abs(total.x) > abs(total.y)) {
                        horizontalDrag = true
                        state.dragBy(total.x)
                        change.consume()
                    } else if (abs(total.y) > viewConfiguration.touchSlop && abs(total.y) >= abs(total.x)) {
                        state.cancel()
                        finished = true
                        break
                    }
                } else {
                    state.dragBy(change.position.x - change.previousPosition.x)
                    change.consume()
                }
            }
        }
    }
