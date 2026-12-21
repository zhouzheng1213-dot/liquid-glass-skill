// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.liquid

import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

data class JellyTransform(
    val translationX: Float,
    val translationY: Float,
    val scaleX: Float,
    val scaleY: Float
)

/**
 * Pure-Kotlin 2D magnetic pull + directional droplet stretch math matching [LiquidButton].
 */
object LiquidJellyMath {
    fun compute(
        width: Float,
        height: Float,
        offsetX: Float,
        offsetY: Float,
        pressProgress: Float,
        maxPullPx: Float,
        pressLiftPx: Float,
        dragStretchPx: Float,
        sensitivity: Float = 0.14f
    ): JellyTransform {
        if (!width.isFinite() || !height.isFinite() || !maxPullPx.isFinite() ||
            width <= 1f || height <= 1f || maxPullPx <= 1f
        ) {
            return JellyTransform(0f, 0f, 1f, 1f)
        }

        val dx = if (offsetX.isFinite()) offsetX else 0f
        val dy = if (offsetY.isFinite()) offsetY else 0f
        val p = if (pressProgress.isFinite()) pressProgress.coerceIn(0f, 1f) else 0f
        val sens = sensitivity.coerceAtLeast(0.01f)

        val tx = maxPullPx * tanh(sens * dx / maxPullPx)
        val ty = maxPullPx * tanh(sens * dy / maxPullPx)

        val minDim = min(width, height)
        val maxDim = max(width, height)

        val liftRatio = (pressLiftPx / minDim).coerceIn(0.025f, 0.085f)
        val baseScale = 1f + liftRatio * p

        val maxDragScale = (dragStretchPx / minDim).coerceIn(0.02f, 0.08f)
        val angle = atan2(dy, dx)
        val stretchX = maxDragScale *
            abs(cos(angle) * dx / maxDim).coerceAtMost(1.4f) *
            (width / height).coerceAtMost(1f)
        val stretchY = maxDragScale *
            abs(sin(angle) * dy / maxDim).coerceAtMost(1.4f) *
            (height / width).coerceAtMost(1f)

        return JellyTransform(
            translationX = tx,
            translationY = ty,
            scaleX = baseScale + stretchX,
            scaleY = baseScale + stretchY
        )
    }
}

/**
 * Applies LiquidButton-style 2D elastic jelly drag physics + optional clipped touch highlight
 * without consuming scroll gestures from parent LazyColumn / LazyRow containers.
 *
 * Always place this modifier BEFORE `.clip(...)`, `.shadow(...)`, `.background(...)`, or `.drawBackdrop(...)`
 * so the dragged surface translates and stretches freely without being clipped.
 */
fun Modifier.liquidJellyDrag(
    enabled: Boolean = true,
    maxPull: Dp = 14.dp,
    sensitivity: Float = 0.15f,
    pressLift: Dp = 4.dp,
    dragStretch: Dp = 5.dp,
    highlightShape: Shape? = null,
    highlightColor: Color = Color.White,
    highlightAlpha: Float = 0.18f
): Modifier {
    if (!enabled) return this
    return composed {
        val animationScope = rememberCoroutineScope()
        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(animationScope = animationScope)
        }

        this
            // 按压/拖动期间把中心抬到兄弟节点之上：graphicsLayer 只改绘制位置、不改绘制顺序，
            // 不加 zIndex 时被拉出来的部分会被相邻卡片盖住。
            .zIndex(if (interactiveHighlight.isActive) 1f else 0f)
            .graphicsLayer {
                val t = LiquidJellyMath.compute(
                    width = size.width,
                    height = size.height,
                    offsetX = interactiveHighlight.offset.x,
                    offsetY = interactiveHighlight.offset.y,
                    pressProgress = interactiveHighlight.pressProgress,
                    maxPullPx = maxPull.toPx(),
                    pressLiftPx = pressLift.toPx(),
                    dragStretchPx = dragStretch.toPx(),
                    sensitivity = sensitivity
                )
                translationX = t.translationX
                translationY = t.translationY
                scaleX = t.scaleX
                scaleY = t.scaleY
            }
            .then(
                if (highlightShape != null) {
                    Modifier.drawWithContent {
                        drawContent()
                        val progress = interactiveHighlight.pressProgress
                        if (progress > 0.005f && size.width > 1f && size.height > 1f) {
                            val outline = highlightShape.createOutline(size, layoutDirection, this)
                            val clipP = Path().apply { addOutline(outline) }
                            val touch = interactiveHighlight.touchPosition
                            val center = Offset(
                                touch.x.coerceIn(0f, size.width),
                                touch.y.coerceIn(0f, size.height)
                            )
                            val radius = (size.minDimension * 1.35f).coerceAtLeast(16f)
                            clipPath(clipP) {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            highlightColor.copy(alpha = highlightAlpha * progress),
                                            highlightColor.copy(alpha = highlightAlpha * 0.45f * progress),
                                            Color.Transparent
                                        ),
                                        center = center,
                                        radius = radius
                                    ),
                                    blendMode = BlendMode.Plus
                                )
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
            .then(interactiveHighlight.gestureModifier)
    }
}
