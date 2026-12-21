// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.kyant.backdrop.isRenderEffectSupported
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** PureMusic adaptation of Kyant0/AndroidLiquidGlass 2.0.2. Slots are drawn twice. */
@Composable
fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFFFA233B),
    lightTheme: Boolean = true,
    elastic: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val index = selectedTabIndex()
    require(tabsCount >= 2 && index in 0 until tabsCount)
    val committed by rememberUpdatedState(index)
    val commit by rememberUpdatedState(onTabSelected)
    val base = if (lightTheme) Color.White else Color(0xFF17171C)
    val containerColor = base.copy(alpha = when {
        !isRenderEffectSupported() -> 0.96f
        lightTheme -> 0.22f
        else -> 0.54f
    })
    val tabsBackdrop = rememberLayerBackdrop()
    val tiltAngle = LocalTiltLightAngle.current
    val shineAcc = remember { MonotonicShineAccumulator(0f) }
    val sweepAngle = remember { Animatable(0f) }
    val sweepGlow = remember { Animatable(0f) }
    val animationScope = rememberCoroutineScope()

    val outerHighlight = remember(animationScope) {
        InteractiveHighlight(animationScope = animationScope)
    }

    BoxWithConstraints(
        if (!elastic) modifier else modifier
            .graphicsLayer {
                val t = LiquidJellyMath.compute(
                    width = size.width,
                    height = size.height,
                    offsetX = outerHighlight.offset.x,
                    offsetY = outerHighlight.offset.y,
                    pressProgress = outerHighlight.pressProgress,
                    maxPullPx = 14f.dp.toPx(),
                    pressLiftPx = 4f.dp.toPx(),
                    dragStretchPx = 5f.dp.toPx(),
                    sensitivity = 0.15f
                )
                translationX = t.translationX
                translationY = t.translationY
                scaleX = t.scaleX
                scaleY = t.scaleY
            }
            .then(outerHighlight.gestureModifier),
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        require(constraints.hasBoundedWidth && maxWidth > 8.dp)
        val tabWidth = with(density) {
            (constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabsCount
        }

        val offsetAnimation = remember(tabWidth, tabsCount, LocalLayoutDirection.current) { Animatable(0f) }
        val panelOffset by remember(density, offsetAnimation) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / constraints.maxWidth).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val drag = remember(tabsCount, tabWidth, isLtr) { DockDrag(tabsCount, tabWidth, isLtr) }
        val dampedDragAnimation = remember(animationScope, drag) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = index.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = { drag.start(committed) },
                onDragStopped = {
                    val result = drag.finish(committed)
                    animateToValue(result.toFloat())
                    animationScope.launch { offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f)) }
                    if (result != committed) commit(result)
                },
                onDragCancelled = {
                    animateToValue(drag.finish(committed, cancelled = true).toFloat())
                    animationScope.launch { offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f)) }
                },
                onDrag = { _, dragAmount ->
                    updateValue(drag.move(dragAmount.x))
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            )
        }
        LaunchedEffect(index, dampedDragAnimation) {
            if (dampedDragAnimation.targetValue != index.toFloat()) {
                dampedDragAnimation.animateToValue(index.toFloat())
            }
        }
        var previous by remember { mutableIntStateOf(index) }
        LaunchedEffect(index) {
            if (previous == index) return@LaunchedEffect
            previous = index
            val target = shineAcc.triggerSweep(165f)
            sweepGlow.snapTo(1f)
            launch { sweepAngle.animateTo(target, tween(680, easing = FastOutSlowInEasing)) }
            launch { sweepGlow.animateTo(0f, tween(760, easing = FastOutSlowInEasing)) }
        }

        val interactiveHighlight = remember(animationScope, dampedDragAnimation) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        if (isLtr) (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset,
                        size.height / 2f
                    )
                }
            )
        }

        Row(
            Modifier
                .graphicsLayer {
                    translationX = panelOffset
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(5.5f.dp.toPx())
                        lens(26f.dp.toPx(), 26f.dp.toPx(), chromaticAberration = true)
                    },
                    highlight = {
                        Highlight(
                            width = 0.75.dp,
                            alpha = 0.92f,
                            style = HighlightStyle.Default(angle = tiltAngle, falloff = 1.15f)
                        )
                    },
                    layerBlock = {
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerp(1f, 1f + 16f.dp.toPx() / size.width, progress)
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = { drawRect(containerColor) }
                )
                .liquidGlassRim(
                    cornerRadius = 32.dp,
                    lightAngleDeg = tiltAngle,
                    sweepAngleProvider = { sweepAngle.value },
                    sweepIntensityProvider = { sweepGlow.value },
                    lightTheme = lightTheme
                )
                .then(interactiveHighlight.modifier)
                .height(64f.dp)
                .fillMaxWidth()
                .padding(4f.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )

        CompositionLocalProvider(
            LocalGlassMirror provides true,
            LocalLiquidBottomTabScale provides {
                lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
            }
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            blur(5.5f.dp.toPx())
                            lens(26f.dp.toPx() * progress, 26f.dp.toPx() * progress)
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Default.copy(alpha = progress)
                        },
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .then(interactiveHighlight.modifier)
                    .height(56f.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4f.dp)
                    .drawWithContent {
                        drawIntoCanvas { canvas ->
                            val tintPaint = Paint().apply {
                                colorFilter = ColorFilter.tint(accentColor)
                            }
                            canvas.saveLayer(size.toRect(), tintPaint)
                            drawContent()
                            canvas.restore()
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }

        Box(
            Modifier
                .padding(horizontal = 4f.dp)
                .graphicsLayer {
                    translationX =
                        if (isLtr) dampedDragAnimation.value * tabWidth + panelOffset
                        else -dampedDragAnimation.value * tabWidth + panelOffset
                }
                .then(interactiveHighlight.gestureModifier)
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        lens(
                            10f.dp.toPx() * progress,
                            14f.dp.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight(
                            width = 0.75.dp,
                            alpha = progress,
                            style = HighlightStyle.Default(angle = tiltAngle, falloff = 1.2f)
                        )
                    },
                    shadow = {
                        val progress = dampedDragAnimation.pressProgress
                        Shadow(alpha = progress)
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(
                            radius = 8f.dp * progress,
                            alpha = progress
                        )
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
                        drawRect(if (lightTheme) Color.Black.copy(0.045f) else Color.White.copy(0.10f), alpha = 1f - progress)
                        drawRect(Color.Black.copy(alpha = 0.02f * progress))
                    }
                )
                .height(56f.dp)
                .fillMaxWidth(1f / tabsCount)
        )
    }
}

// Logical pointer position is synchronous, even when the spring trails by several frames.
internal class DockDrag(private val count: Int, private val width: Float, private val ltr: Boolean) {
    private var origin = -1
    private var position = 0f
    fun start(index: Int) {
        origin = index
        position = index.toFloat()
    }
    fun move(dx: Float): Float {
        position = (position + (if (ltr) dx else -dx) / width).coerceIn(0f, count - 1f)
        return position
    }
    fun finish(current: Int, cancelled: Boolean = false): Int {
        val result = if (cancelled || current != origin) current else position.fastRoundToInt()
        origin = -1
        return result
    }
}
