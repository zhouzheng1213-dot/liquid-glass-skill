// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.motion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import liquidglass.pure.liquid.liquidJellyDrag
import liquidglass.pure.theme.PureColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A short press gets a small dip before the spring returns to rest.
 */
@Composable
internal fun rememberElasticPressDip(
    interactionSource: MutableInteractionSource
): Animatable<Float, AnimationVector1D> {
    val pressed by interactionSource.collectIsPressedAsState()
    val dipAnim = remember { Animatable(0f) }
    var wasPressed by remember { mutableStateOf(false) }

    LaunchedEffect(pressed) {
        if (pressed) {
            wasPressed = true
            dipAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = 780f
                )
            )
        } else if (wasPressed) {
            wasPressed = false
            if (dipAnim.value < 0.62f) {
                dipAnim.animateTo(
                    targetValue = 0.78f,
                    animationSpec = tween(durationMillis = 52, easing = FastOutSlowInEasing)
                )
            }
            dipAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.44f,
                    stiffness = 460f
                )
            )
        }
    }
    return dipAnim
}

/**
 * Tactile downward elastic press bounce + LiquidButton-style 2D elastic jelly drag micro-interaction.
 * Place BEFORE `.clip(...)` / `.background(...)` so the target depresses, pulls & stretches freely.
 */
fun Modifier.pressScaleClickable(
    scaleDown: Float = 0.945f,
    enabled: Boolean = true,
    maxPull: Dp = 14.dp,
    sensitivity: Float = 0.16f,
    highlightShape: Shape? = null,
    pressDip: Dp = 2.8.dp,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val dipAnim = rememberElasticPressDip(interactionSource)
    this
        .liquidJellyDrag(
            enabled = enabled,
            maxPull = maxPull,
            sensitivity = sensitivity,
            pressLift = 2.dp,
            dragStretch = 5.5.dp,
            highlightShape = highlightShape
        )
        .graphicsLayer {
            val dip = dipAnim.value
            val s = 1f - (1f - scaleDown) * dip
            translationY = dip * pressDip.toPx()
            scaleX = s
            scaleY = s
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Inspired by guanmo-ai/ui-moments "Like Burst":
 * Expanding halo ring + 8 radial particle dots + bouncy heart scale.
 */
@Composable
fun LikeBurstIcon(
    liked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    activeColor: Color = PureColors.AppleCrimson,
    inactiveColor: Color = PureColors.TextSecondary
) {
    val burstProgress = remember { Animatable(0f) }
    val heartScale = remember { Animatable(1f) }
    val prevLiked = remember { object { var value = liked } }

    LaunchedEffect(liked) {
        if (liked && !prevLiked.value) {
            burstProgress.snapTo(0f)
            heartScale.snapTo(0.62f)
            launch {
                burstProgress.animateTo(1f, tween(durationMillis = 420))
            }
            launch {
                heartScale.animateTo(
                    1f,
                    spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        } else if (!liked && prevLiked.value) {
            heartScale.animateTo(0.84f, tween(80))
            heartScale.animateTo(1f, spring(stiffness = Spring.StiffnessMedium))
        }
        prevLiked.value = liked
    }

    Box(
        modifier = modifier
            .size(size + 16.dp)
            .pressScaleClickable(scaleDown = 0.86f, onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        val p = burstProgress.value
        if (p > 0.01f && p < 0.99f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val maxR = this.size.minDimension * 0.52f
                val alpha = (1f - p).coerceIn(0f, 1f)
                drawCircle(
                    color = activeColor.copy(alpha = alpha * 0.55f),
                    radius = maxR * (0.35f + p * 0.65f),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx() * (1f - p * 0.6f))
                )
                for (i in 0 until 8) {
                    val angle = (i * (2.0 * PI / 8.0)).toFloat()
                    val dist = maxR * (0.4f + p * 0.72f)
                    val dotPos = Offset(cx + cos(angle) * dist, cy + sin(angle) * dist)
                    drawCircle(
                        color = activeColor.copy(alpha = alpha * 0.9f),
                        radius = 2.2.dp.toPx() * (1f - p * 0.7f),
                        center = dotPos
                    )
                }
            }
        }
        Icon(
            imageVector = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = if (liked) "取消喜欢" else "喜欢",
            tint = if (liked) activeColor else inactiveColor,
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = heartScale.value
                    scaleY = heartScale.value
                }
        )
    }
}

/**
 * Pure-white Leaf Segmented Control inspired by guanmo-ai/ui-moments "Leaf Tabs".
 * Uses ONE unified jelly drag on the outer segmented bar + synchronized elastic dip
 * locking the active pill thumb and active label together so they never split or stack!
 */
@Composable
fun <T> LeafSegmentedControl(
    items: List<T>,
    selectedItem: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    darkTheme: Boolean = false
) {
    val selectedIndex = items.indexOf(selectedItem).coerceAtLeast(0)
    val itemSources = remember(items.size) { List(items.size) { MutableInteractionSource() } }
    val itemDips = itemSources.map { src -> rememberElasticPressDip(src) }
    val activeThumbDip = itemDips.getOrNull(selectedIndex)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .liquidJellyDrag(
                maxPull = 8.dp,
                sensitivity = 0.14f,
                pressLift = 1.5.dp,
                dragStretch = 3.dp,
                highlightShape = RoundedCornerShape(14.dp),
                highlightAlpha = if (darkTheme) 0.14f else 0.22f
            )
            .height(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (darkTheme) Color.White.copy(alpha = 0.12f) else PureColors.SubtleSurface)
            .padding(3.dp)
    ) {
        val segWidth = maxWidth / items.size.coerceAtLeast(1)
        val thumbOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMedium
            ),
            label = "leafThumb"
        )

        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    val dip = activeThumbDip?.value ?: 0f
                    val s = 1f - 0.045f * dip
                    translationY = dip * 1.8.dp.toPx()
                    scaleX = s
                    scaleY = s
                }
                .shadow(
                    elevation = if (darkTheme) 0.dp else 2.dp,
                    shape = RoundedCornerShape(11.dp),
                    ambientColor = Color.Black.copy(0.08f)
                )
                .clip(RoundedCornerShape(11.dp))
                .background(if (darkTheme) Color.White.copy(alpha = 0.22f) else PureColors.CardWhite)
                .border(
                    0.5.dp,
                    if (darkTheme) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.04f),
                    RoundedCornerShape(11.dp)
                )
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            items.forEachIndexed { idx, item ->
                val isSelected = item == selectedItem
                val textColor by animateColorAsState(
                    targetValue = if (darkTheme) {
                        if (isSelected) Color.White else Color.White.copy(alpha = 0.68f)
                    } else {
                        if (isSelected) PureColors.TextPrimary else PureColors.TextSecondary
                    },
                    label = "segColor"
                )
                val segDip = itemDips[idx]
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val dip = segDip.value
                            val s = 1f - 0.045f * dip
                            translationY = dip * 1.8.dp.toPx()
                            scaleX = s
                            scaleY = s
                        }
                        .clip(RoundedCornerShape(11.dp))
                        .clickable(
                            interactionSource = itemSources[idx],
                            indication = null
                        ) { onSelect(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelOf(item),
                        color = textColor,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
