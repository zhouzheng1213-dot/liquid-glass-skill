// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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
import com.kyant.backdrop.isRenderEffectSupported
import liquidglass.pure.theme.PureColors
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Continuously composed host flight spring (stiffness 185, damping 21.7) for
 * in-place Search & Settings open/close ("从哪儿来到哪儿去").
 * Filters initial closed composition so [onLanded](false) fires only after a real dismissal.
 */
@Composable
fun rememberGlassPanelFlight(
    expanded: Boolean,
    motion: Boolean = true,
    onLanded: (Boolean) -> Unit = {}
): State<Float> {
    val latestOnLanded by rememberUpdatedState(onLanded)
    val progress = remember { Animatable(if (expanded) 1f else 0f) }
    var everOpened by remember { mutableStateOf(expanded) }

    LaunchedEffect(expanded, motion) {
        if (expanded) everOpened = true
        val target = if (expanded) 1f else 0f
        val k = 185f
        val c = 21.7f
        if (!motion) {
            progress.snapTo(target)
        } else {
            progress.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = c / (2f * sqrt(k)),
                    stiffness = k,
                    visibilityThreshold = 0.0001f
                )
            )
        }
        if (expanded || everOpened) {
            if (!expanded) everOpened = false
            latestOnLanded(expanded)
        }
    }
    return progress.asState()
}

/**
 * Draw-phase in-place panel flight container:
 * - Keep frame reads outside composition and layout (reads [progressProvider] strictly
 *   inside Draw / graphicsLayer phases!)
 * - Crisp opaque surface clipped to the nonlinearly morphing rounded aperture (no blurry ghost over
 *   the underlying button; seamless handoff with 0 px jump at rest)
 */
@Composable
fun GlassPanelFlightOverlay(
    button: GlassBox,
    target: GlassBox,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier,
    surfaceColor: Color = PureColors.WarmPorcelain,
    fadeSurfaceNearOrigin: Boolean = false,
    content: @Composable () -> Unit
) {
    val clipPathObj = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithContent {
                val rawP = progressProvider()
                if (rawP <= 0.002f) return@drawWithContent
                if (rawP >= 0.9965f) {
                    if (target.left <= 0.5f && target.top <= 0.5f && target.radius <= 0.5f &&
                        target.width >= size.width - 1f && target.height >= size.height - 1f
                    ) {
                        drawRect(surfaceColor)
                        drawContent()
                    } else {
                        val corner = CornerRadius(target.radius, target.radius)
                        clipPathObj.reset()
                        clipPathObj.addRoundRect(
                            RoundRect(
                                left = target.left,
                                top = target.top,
                                right = target.left + target.width,
                                bottom = target.top + target.height,
                                cornerRadius = corner
                            )
                        )
                        clipPath(clipPathObj) {
                            drawRect(
                                color = surfaceColor,
                                topLeft = Offset(target.left, target.top),
                                size = Size(target.width, target.height)
                            )
                            this@drawWithContent.drawContent()
                        }
                    }
                    return@drawWithContent
                }
                val p = rawP.coerceIn(0f, 1.025f)
                val box = computeToolFlightBounds(button, target, p, this.density)
                val corner = CornerRadius(box.radius, box.radius)
                val rr = RoundRect(
                    left = box.left,
                    top = box.top,
                    right = box.left + box.width,
                    bottom = box.top + box.height,
                    cornerRadius = corner
                )
                val bgAlpha = if (fadeSurfaceNearOrigin) computeTranslucentOriginAlpha(p) else 1f
                clipPathObj.reset()
                clipPathObj.addRoundRect(rr)
                clipPath(clipPathObj) {
                    if (fadeSurfaceNearOrigin && bgAlpha < 0.99f) {
                        // Frosted translucent glass bridge eliminating stark dark <-> white flash near icon
                        val glassAlpha = ((1f - bgAlpha) * (p / 0.16f).coerceIn(0f, 1f) * 0.24f).coerceIn(0f, 0.24f)
                        if (glassAlpha > 0.003f) {
                            drawRect(
                                color = Color.White.copy(alpha = glassAlpha),
                                topLeft = Offset(box.left, box.top),
                                size = Size(box.width, box.height)
                            )
                        }
                    }
                    if (bgAlpha > 0.003f) {
                        drawRect(
                            color = surfaceColor.copy(alpha = bgAlpha),
                            topLeft = Offset(box.left, box.top),
                            size = Size(box.width, box.height)
                        )
                    }
                    this@drawWithContent.drawContent()
                }
                // Soft hairline rim while morphing (zero black halo on light glass, subtle frosted rim on dark)
                val rimAlpha = if (fadeSurfaceNearOrigin) {
                    (1f - p).coerceIn(0f, 1f) * (p / 0.12f).coerceIn(0f, 1f) * 0.34f
                } else {
                    (1f - p).coerceIn(0f, 1f) * 0.28f
                }
                if (rimAlpha > 0.005f) {
                    drawRoundRect(
                        color = (if (fadeSurfaceNearOrigin) Color.White else Color(0xFFDAD4C8)).copy(alpha = rimAlpha),
                        topLeft = Offset(box.left, box.top),
                        size = Size(box.width, box.height),
                        cornerRadius = corner,
                        style = Stroke(width = 0.75.dp.toPx())
                    )
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val rawP = progressProvider()
                    if (rawP >= 0.9965f) {
                        scaleX = 1f
                        scaleY = 1f
                        translationX = 0f
                        translationY = 0f
                        alpha = 1f
                        return@graphicsLayer
                    }
                    val p = rawP.coerceIn(0f, 1.025f)
                    val box = computeToolFlightBounds(button, target, p, this.density)
                    val s = (0.86f + 0.14f * p).coerceIn(0.84f, 1.01f)
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    scaleX = s
                    scaleY = s
                    translationX = (box.cx - target.cx) * (1f - p) * 0.35f
                    translationY = (box.top - target.top) * 0.65f
                    val z = ((p - if (fadeSurfaceNearOrigin) 0.16f else 0.10f) / 0.48f).coerceIn(0f, 1f)
                    val smoothZ = z * z * (3f - 2f * z)
                    alpha = if (fadeSurfaceNearOrigin) smoothZ * computeTranslucentOriginAlpha(p) else smoothZ
                }
        ) {
            content()
        }
    }
}

/**
 * Shared-container card-to-fullscreen morph overlay ("从哪儿来回哪儿去").
 * - Draws the exact opaque [cardPreview] underneath scaled 1:1 to [computeCardExpandBounds] for
 *   the entire flight (`p < 0.9965f`), so neither open nor return ever flashes white or empties.
 * - Cross-dissolves [surfaceColor] + [content] smoothly on top (`reveal = glassRamp((p - 0.05f) / 0.45f)`)
 *   inside the identical clipped `RoundRect` aperture, guaranteeing pixel-identical resting handoffs.
 */
@Composable
fun CardExpandFlightOverlay(
    card: GlassBox,
    target: GlassBox,
    progressProvider: () -> Float,
    cardPreview: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    surfaceColor: Color = PureColors.WarmPorcelain,
    content: @Composable () -> Unit
) {
    val clipPathObj = remember { Path() }
    val density = LocalDensity.current
    val cardW = card.width.coerceAtLeast(1f)
    val cardH = card.height.coerceAtLeast(1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithContent {
                val rawP = progressProvider()
                if (rawP >= 0.9965f) {
                    if (target.left <= 0.5f && target.top <= 0.5f && target.radius <= 0.5f &&
                        target.width >= size.width - 1f && target.height >= size.height - 1f
                    ) {
                        drawContent()
                    } else {
                        val corner = CornerRadius(target.radius, target.radius)
                        clipPathObj.reset()
                        clipPathObj.addRoundRect(
                            RoundRect(
                                left = target.left,
                                top = target.top,
                                right = target.left + target.width,
                                bottom = target.top + target.height,
                                cornerRadius = corner
                            )
                        )
                        clipPath(clipPathObj) {
                            this@drawWithContent.drawContent()
                        }
                    }
                    return@drawWithContent
                }
                val p = rawP.coerceIn(0f, 1.015f)
                val box = computeCardExpandBounds(card, target, p)
                val corner = CornerRadius(box.radius, box.radius)
                val rr = RoundRect(
                    left = box.left,
                    top = box.top,
                    right = box.left + box.width,
                    bottom = box.top + box.height,
                    cornerRadius = corner
                )
                clipPathObj.reset()
                clipPathObj.addRoundRect(rr)
                clipPath(clipPathObj) {
                    this@drawWithContent.drawContent()
                }
                val rimAlpha = ((1f - p).coerceIn(0f, 1f) * (p / 0.14f).coerceIn(0f, 1f) * 0.24f)
                if (rimAlpha > 0.005f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = rimAlpha),
                        topLeft = Offset(box.left, box.top),
                        size = Size(box.width, box.height),
                        cornerRadius = corner,
                        style = Stroke(width = 0.75.dp.toPx())
                    )
                }
            }
    ) {
        // Layer 1: Exact resting hero card visual morphing 1:1 with the aperture (stays opaque underneath!)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .graphicsLayer {
                    val rawP = progressProvider()
                    if (rawP >= 0.9965f) {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val p = rawP.coerceIn(0f, 1.015f)
                    val box = computeCardExpandBounds(card, target, p)
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = box.left
                    translationY = box.top
                    scaleX = (box.width / cardW).coerceAtLeast(0.01f)
                    scaleY = (box.height / cardH).coerceAtLeast(0.01f)
                    alpha = 1f
                }
                .then(
                    with(density) {
                        Modifier.requiredSize(width = cardW.toDp(), height = cardH.toDp())
                    }
                )
        ) {
            cardPreview()
        }

        // Layer 2: Destination sheet + warm-porcelain canvas cross-dissolving smoothly over the morphing card
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val rawP = progressProvider()
                    if (rawP >= 0.9965f) {
                        scaleX = 1f
                        scaleY = 1f
                        translationX = 0f
                        translationY = 0f
                        alpha = 1f
                        return@graphicsLayer
                    }
                    val p = rawP.coerceIn(0f, 1.015f)
                    val box = computeCardExpandBounds(card, target, p)
                    val reveal = glassRamp((p - 0.05f) / 0.45f)
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    val s = (0.92f + 0.08f * p).coerceIn(0.90f, 1.01f)
                    scaleX = s
                    scaleY = s
                    translationX = (box.cx - target.cx) * (1f - p) * 0.25f
                    translationY = (box.top - target.top) * (1f - p) * 0.35f
                    alpha = reveal
                }
                .background(surfaceColor)
        ) {
            content()
        }
    }
}

/**
 * Apple Liquid Glass interactive Switch (ported from liquid-glass skill GlassControls.kt):
 * - Track 52x32dp, thumb 24dp lifting to 40dp on press/drag and stretching across midpoint
 * - Refracts the colored track right through the lifted glass droplet thumb
 */
@Composable
fun GlassLiquidSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    backdrop: Backdrop,
    accent: Color = PureColors.AppleCrimson,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    motion: Boolean = true
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val trackBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(backdrop, trackBackdrop)
    var drag by remember(checked, enabled, rtl) { mutableStateOf<Float?>(null) }
    val latestChange by rememberUpdatedState(onCheckedChange)
    val value = if (checked) 1f else 0f

    val position by animateFloatAsState(
        targetValue = drag ?: value,
        animationSpec = if (!motion || drag != null) snap() else spring(0.63f, 540f),
        label = "glassSwitchPos"
    )
    val lift by animateFloatAsState(
        targetValue = if (motion && (pressed || drag != null)) 1f else 0f,
        animationSpec = if (motion) spring(0.84f, 775f) else snap(),
        label = "glassSwitchLift"
    )

    val t = position.coerceIn(0f, 1f)
    val stretch = if (motion) sin(PI.toFloat() * t) else 0f
    val thumbW = 24f + 16f * lift + 10f * stretch
    val thumbH = 24f + 16f * lift - 2f * stretch
    val supported = isRenderEffectSupported()

    Box(
        modifier = modifier
            .size(64.dp, 44.dp)
            .semantics { contentDescription = label }
            .toggleable(
                value = checked,
                interactionSource = interactions,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .pointerInput(checked, enabled, rtl) {
                if (enabled) {
                    detectHorizontalDragGestures(
                        onDragStart = { drag = value },
                        onDragCancel = { drag = null },
                        onDragEnd = {
                            val end = drag
                            drag = null
                            if (end != null && (end >= 0.5f) != checked) {
                                latestChange(end >= 0.5f)
                            }
                        }
                    ) { _, dx ->
                        val delta = (if (rtl) -dx else dx) / 20.dp.toPx()
                        drag = ((drag ?: value) + delta).coerceIn(0f, 1f)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(52.dp, 32.dp)
                .layerBackdrop(trackBackdrop)
                .background(
                    color = lerp(Color(0x55787880), accent, t),
                    shape = RoundedCornerShape(50)
                )
        )
        Box(
            modifier = Modifier
                .offset(x = ((position - 0.5f) * 20f).dp)
                .size(thumbW.dp, thumbH.dp)
                .shadow(
                    elevation = (3f + 5f * lift).dp,
                    shape = RoundedCornerShape(50),
                    ambientColor = Color.Black.copy(alpha = 0.16f),
                    spotColor = Color.Black.copy(alpha = 0.22f)
                )
                .drawBackdrop(
                    backdrop = combinedBackdrop,
                    shape = { RoundedCornerShape(50) },
                    effects = {
                        if (supported) {
                            vibrancy()
                            blur(1.dp.toPx())
                            lens(8.dp.toPx(), 10.dp.toPx(), depthEffect = true)
                        }
                    },
                    highlight = {
                        Highlight(
                            width = 0.75.dp,
                            alpha = 0.85f
                        )
                    },
                    onDrawSurface = {
                        drawRect(Color.White.copy(alpha = 1f - 0.78f * lift.coerceIn(0f, 1f)))
                    }
                )
        )
    }
}
