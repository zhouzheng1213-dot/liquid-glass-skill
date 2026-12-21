// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.liquid

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs

@Composable
fun LiquidSlider(
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    visibilityThreshold: Float,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFFFA233B),
    trackColor: Color = Color(0xFFFFFFFF).copy(alpha = 0.24f),
    onValueChangeFinished: ((Float) -> Unit)? = null
) {
    val trackBackdrop = rememberLayerBackdrop()
    val latestValue by rememberUpdatedState(value)
    val latestRange by rememberUpdatedState(valueRange)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

    fun toFraction(v: Float): Float {
        val span = (latestRange.endInclusive - latestRange.start).coerceAtLeast(1e-4f)
        return ((v - latestRange.start) / span).coerceIn(0f, 1f)
    }

    fun fromFraction(f: Float): Float {
        val span = (latestRange.endInclusive - latestRange.start).coerceAtLeast(0f)
        return (latestRange.start + span * f.coerceIn(0f, 1f)).coerceIn(latestRange)
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(34f.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidth = constraints.maxWidth.coerceAtLeast(1)
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var isDragging by remember { mutableStateOf(false) }

        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = toFraction(latestValue()),
                valueRange = 0f..1f,
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.48f,
                onDragStarted = {},
                onDragStopped = {},
                onDrag = { _, _ -> }
            )
        }

        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { toFraction(latestValue()) }
                .collectLatest { frac ->
                    if (!isDragging && abs(dampedDragAnimation.targetValue - frac) > 0.002f) {
                        dampedDragAnimation.updateValue(frac)
                    }
                }
        }

        val interactiveTrackModifier = Modifier
            .fillMaxWidth()
            .height(34f.dp)
            .pointerInput(trackWidth, isLtr) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        isDragging = true
                        dampedDragAnimation.press()
                        val raw = (startOffset.x / trackWidth).coerceIn(0f, 1f)
                        val frac = if (isLtr) raw else 1f - raw
                        dampedDragAnimation.updateValue(frac)
                        latestOnValueChange(fromFraction(frac))
                    },
                    onDragEnd = {
                        isDragging = false
                        dampedDragAnimation.release()
                        val finalVal = fromFraction(dampedDragAnimation.targetValue)
                        latestOnFinished?.invoke(finalVal) ?: latestOnValueChange(finalVal)
                    },
                    onDragCancel = {
                        isDragging = false
                        dampedDragAnimation.release()
                        dampedDragAnimation.updateValue(toFraction(latestValue()))
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val deltaFrac = dragAmount / trackWidth.toFloat()
                        val frac = (
                            if (isLtr) dampedDragAnimation.targetValue + deltaFrac
                            else dampedDragAnimation.targetValue - deltaFrac
                        ).coerceIn(0f, 1f)
                        dampedDragAnimation.updateValue(frac)
                        latestOnValueChange(fromFraction(frac))
                    }
                )
            }
            .pointerInput(trackWidth, isLtr) {
                detectTapGestures { offset ->
                    val raw = (offset.x / trackWidth).coerceIn(0f, 1f)
                    val frac = if (isLtr) raw else 1f - raw
                    dampedDragAnimation.animateToValue(frac)
                    val targetVal = fromFraction(frac)
                    latestOnValueChange(targetVal)
                    latestOnFinished?.invoke(targetVal)
                }
            }

        Box(modifier = interactiveTrackModifier, contentAlignment = Alignment.CenterStart) {
            Box(Modifier.layerBackdrop(trackBackdrop)) {
                Box(
                    Modifier
                        .clip(Capsule())
                        .background(trackColor)
                        .height(6f.dp)
                        .fillMaxWidth()
                )

                Box(
                    Modifier
                        .clip(Capsule())
                        .background(accentColor)
                        .height(6f.dp)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val p = dampedDragAnimation.progress.coerceIn(0f, 1f)
                            val thumbW = 34f.dp.toPx()
                            val maxW = constraints.maxWidth.toFloat()
                            val width = when {
                                p <= 0.001f -> 0
                                p >= 0.999f -> constraints.maxWidth
                                else -> (thumbW * 0.5f + (maxW - thumbW).coerceAtLeast(0f) * p)
                                    .fastRoundToInt()
                                    .coerceIn(0, constraints.maxWidth)
                            }
                            layout(width, placeable.height) {
                                placeable.place(0, 0)
                            }
                        }
                )
            }

            Box(
                Modifier
                    .graphicsLayer {
                        val maxTravel = (trackWidth - size.width).coerceAtLeast(0f)
                        val x = (maxTravel * dampedDragAnimation.progress.coerceIn(0f, 1f))
                            .fastCoerceIn(0f, maxTravel)
                        translationX = if (isLtr) x else -x
                    }
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(
                            backdrop,
                            rememberBackdrop(trackBackdrop) { drawBackdrop ->
                                val progress = dampedDragAnimation.pressProgress
                                val scaleX = lerp(2f / 3f, 1f, progress)
                                val scaleY = lerp(0f, 1f, progress)
                                scale(scaleX, scaleY) {
                                    drawBackdrop()
                                }
                            }
                        ),
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            blur(8f.dp.toPx() * (1f - progress))
                            lens(
                                10f.dp.toPx() * progress,
                                14f.dp.toPx() * progress,
                                chromaticAberration = true
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.5f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                                alpha = progress
                            )
                        },
                        shadow = {
                            Shadow(radius = 4f.dp, color = Color.Black.copy(alpha = 0.14f))
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            InnerShadow(radius = 4f.dp * progress, alpha = progress)
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            drawRect(Color.White.copy(alpha = 0.94f - 0.55f * progress))
                        }
                    )
                    .size(34f.dp, 22f.dp)
            )
        }
    }
}
