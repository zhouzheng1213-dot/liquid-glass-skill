// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.liquid

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.backdrop.isRuntimeShaderSupported

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min

private enum class DropPhase { CLOSED, OPENING, OPEN, CLOSING }

enum class DropAnchorEdge {
    TOP_END,
    BOTTOM_END,
    BOTTOM_CENTER
}

/**
 * GPU AGSL Smooth-Union Water-Droplet Glass Shader (Android 13+ API 33+):
 * Evaluates the exact metaball smooth-union SDF of the expanding menu plate and the
 * trailing ••• button droplet on the GPU  with:
 * - True curved liquid-bridge neck between ••• button and menu card
 * - Edge-concentrated optical lens refraction + subtle chromatic dispersion
 * - Directional specular glass rim highlight + soft outer metaball shadow
 * - Premultiplied alpha output for zero rectangular seam
 */

private const val WATER_DROP_SDF_AGSL = """
uniform shader content;
uniform float4 plateRect;   // (cx, cy, halfW, halfH) in local envelope px
uniform float4 dropRect;    // (cx, cy, halfW, halfH) in local envelope px
uniform float4 params;      // (plateR, dropR, blendPx, openProgress)
uniform float4 optics;      // (edgePx, strengthPx, surfaceAlpha, lightAngleRad)
uniform float4 rimArc;      // (ccwSweep 1->0, ringHoldAlpha, featherNorm, isClosing)
uniform float2 envSize;

float sdRoundBox(float2 p, float2 halfSize, float r) {
    float rr = min(r, min(halfSize.x, halfSize.y));
    float2 q = abs(p) - halfSize + float2(rr);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - rr;
}

float sdUnion(float2 p) {
    float d1 = sdRoundBox(p - plateRect.xy, plateRect.zw, params.x);
    float d2 = sdRoundBox(p - dropRect.xy, dropRect.zw, params.y);
    float k = params.z;
    if (k <= 0.01) {
        return min(d1, d2);
    }
    float h = max(0.0, k - abs(d1 - d2));
    return min(d1, d2) - (h * h) / (4.0 * k);
}

half4 main(float2 coord) {
    float surfaceAlpha = optics.z;
    float ringHold = rimArc.y;
    if (surfaceAlpha <= 0.002 && ringHold <= 0.002) {
        return half4(0.0);
    }

    float sd = sdUnion(coord);
    if (sd > 26.0) {
        return half4(0.0);
    }

    // Soft GPU drop shadow following the exact curved metaball silhouette
    if (sd > 0.6) {
        float sh = exp(-sd * 0.145) * 0.26 * surfaceAlpha;
        return half4(0.0, 0.0, 0.0, sh);
    }

    float aa = clamp(0.6 - sd, 0.0, 1.0);
    float bodyAlpha = aa * surfaceAlpha;

    // Analytic-grade central-difference surface normal on unified metaball SDF
    float eps = 1.25;
    float gx = sdUnion(coord + float2(eps, 0.0)) - sdUnion(coord - float2(eps, 0.0));
    float gy = sdUnion(coord + float2(0.0, eps)) - sdUnion(coord - float2(0.0, eps));
    float gLen = max(length(float2(gx, gy)), 0.0001);
    float2 n = float2(gx, gy) / gLen;

    // Edge-concentrated liquid glass refraction + mild center lens magnification
    float edge = max(optics.x, 1.0);
    float z = clamp(1.0 + sd / edge, 0.0, 1.0);
    float disp = (sqrt(max(0.0, 1.0 - z * z)) - 1.0) * optics.y;
    float2 rel = coord - plateRect.xy;
    float2 refrBase = coord + n * disp - rel * 0.032;

    float2 safeMin = float2(1.0, 1.0);
    float2 safeMax = max(envSize - float2(1.0, 1.0), safeMin);

    // Subtle spectral dispersion along glass curvature
    float chroma = 0.18 * clamp(4.0 * rel.x * rel.y / max(plateRect.z * plateRect.w * 4.0, 1.0), -1.0, 1.0);
    float2 dVec = n * disp;
    float2 cR = clamp(refrBase + dVec * chroma, safeMin, safeMax);
    float2 cG = clamp(refrBase, safeMin, safeMax);
    float2 cB = clamp(refrBase - dVec * chroma, safeMin, safeMax);

    half r = content.eval(cR).r;
    half g = content.eval(cG).g;
    half b = content.eval(cB).b;
    half3 rgb = half3(r, g, b);

    // Smoothly morph tint from the resting button's light frosted glass (u=0)
    // into the dark translucent menu crystal (u=1) — eliminates both open flash and close pop!
    float u = clamp(params.w, 0.0, 1.0);
    float uDark = smoothstep(0.04, 0.34, u);
    half3 lightTint = half3(1.0, 1.0, 1.0);
    half3 darkTint = half3(0.095, 0.105, 0.130);
    rgb = mix(rgb, lightTint, half(0.14 * (1.0 - uDark)));
    rgb = mix(rgb, darkTint, half((0.16 + 0.16 * u) * uDark));

    // Directional specular rim highlight along the curved droplet silhouette
    float2 lightDir = float2(cos(optics.w), sin(optics.w));
    float rimWidth = mix(2.2, 2.4, uDark);
    float rimMask = clamp(1.0 + sd / rimWidth, 0.0, 1.0);
    float dirLight = pow(abs(dot(n, lightDir)), 1.25);
    float topSheen = pow(clamp(0.5 - rel.y / max(plateRect.w * 2.0, 1.0), 0.0, 1.0), 3.0) * 0.055 * uDark;
    float baseRim = mix(0.26, 0.14, uDark);
    float dirRim = mix(0.46, 0.36, uDark);

    // Counter-clockwise circular rim wipe (12 -> 9 -> 6 -> 3 -> 12) when returning to button!
    float arcVis = 1.0;
    float tipGlow = 0.0;
    if (rimArc.w > 0.5 && rimArc.x < 0.995) {
        if (rimArc.x <= 0.004) {
            arcVis = 0.0;
        } else {
            float2 dRel = coord - dropRect.xy;
            float raw = atan(dRel.y, dRel.x);
            // 0 at 12 o'clock (-pi/2), increasing strictly counter-clockwise (12->9->6->3->12)
            float ccwNorm = mod((-1.5707963) - raw, 6.2831853) / 6.2831853;
            float wiped = 1.0 - clamp(rimArc.x, 0.0, 1.0);
            float fth = max(rimArc.z, 0.02);
            arcVis = smoothstep(wiped - fth, wiped + fth, ccwNorm);
            // Subtle luminous bead riding the counter-clockwise erasing tip
            float distTip = abs(ccwNorm - wiped);
            tipGlow = exp(-(distTip * distTip) / 0.0028) * 0.42 * smoothstep(0.0, 0.12, rimArc.x);
        }
    }

    float rimFactor = rimMask * arcVis;
    half rimGlow = half(rimFactor * (baseRim + dirRim * dirLight + tipGlow) + topSheen);
    half3 bodyRgb = clamp(rgb + half3(rimGlow), half3(0.0), half3(1.0));

    // When closing, keep the crisp counter-clockwise circular ring tracing smoothly even after
    // the inner glass body fades out, so the ring un-draws smoothly instead of snapping away!
    float ringOnlyAlpha = aa * rimMask * arcVis * ringHold * (0.48 + 0.34 * dirLight + tipGlow);
    float outAlpha = max(bodyAlpha, ringOnlyAlpha);
    half3 ringRgb = half3(0.96, 0.97, 1.0);
    half3 outRgb = (bodyAlpha >= ringOnlyAlpha)
        ? bodyRgb * half(bodyAlpha)
        : mix(bodyRgb * half(bodyAlpha), ringRgb * half(ringOnlyAlpha), half(1.0 - bodyAlpha));

    return half4(outRgb, half(outAlpha));
}
"""

/**
 * Anchored liquid glass menu.
 * - Keep frame reads outside composition and layout (all live geometry is read
 *   inside Draw / RenderEffect / graphicsLayer lambdas over a single fixed-size GPU envelope!)
 * - Real GPU smooth-union metaball SDF merging the ••• trigger droplet and expanding menu card
 * - Seamless mid-open freeze & reverse directly back into the exact ••• anchor
 */
@Composable
fun WaterDropMenuOverlay(
    expanded: Boolean,
    anchor: DropPane?,
    backdrop: Backdrop,
    lightAngleDeg: Float,
    anchorSkinAlphaState: MutableFloatState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    anchorRimSweepState: MutableFloatState? = null,
    menuWidth: Dp = 246.dp,
    estimatedHeight: Dp = 328.dp,
    fixedHeight: Dp? = null,
    anchorEdge: DropAnchorEdge = DropAnchorEdge.TOP_END,
    anchorIcon: ImageVector = Icons.Rounded.MoreHoriz,
    anchorIconSize: Dp = 20.dp,
    horizontalRightBiasDp: Float = 0f,
    motionEnabled: Boolean = true,
    durationScale: Float = 1f,
    content: @Composable () -> Unit
) {
    val dismiss by rememberUpdatedState(onDismiss)
    val speedScale = if (motionEnabled && durationScale.isFinite()) durationScale.coerceAtLeast(0f) else 0f
    val latestScale by rememberUpdatedState(speedScale)
    val density = LocalDensity.current
    val runtimeShaderSupported = isRuntimeShaderSupported()
    val renderEffectSupported = isRenderEffectSupported()

    var phase by remember { mutableStateOf(DropPhase.CLOSED) }
    var measuredHeightDp by remember { mutableFloatStateOf((fixedHeight ?: estimatedHeight).value) }
    // Frame holder read ONLY inside draw / graphicsLayer / RenderEffect scopes (deferred reads)
    val frameState = remember { mutableStateOf<DropGlassFrame?>(null) }
    var activeMotion by remember { mutableStateOf<DropMotion?>(null) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerWidthDp = maxWidth.value.toDouble().coerceAtLeast(320.0)
        val resolvedTarget = remember(
            anchor,
            menuWidth,
            measuredHeightDp,
            fixedHeight,
            anchorEdge,
            horizontalRightBiasDp,
            containerWidthDp
        ) {
            if (anchor == null) null
            else {
                val w = min(menuWidth.value.toDouble(), containerWidthDp - 24.0).coerceAtLeast(160.0)
                val h = max(140.0, (fixedHeight?.value ?: measuredHeightDp).toDouble())
                val rightEdge = anchor.x + anchor.w / 2.0 + horizontalRightBiasDp.toDouble()
                val minCx = 12.0 + w / 2.0
                val maxCx = (containerWidthDp - 12.0 - w / 2.0).coerceAtLeast(minCx)
                when (anchorEdge) {
                    DropAnchorEdge.TOP_END -> {
                        val centerX = (rightEdge - w / 2.0).coerceIn(minCx, maxCx)
                        val topEdge = anchor.y - anchor.h / 2.0 + 6.0
                        DropPane(
                            x = centerX,
                            y = topEdge + h / 2.0,
                            w = w,
                            h = h,
                            r = 24.0
                        )
                    }
                    DropAnchorEdge.BOTTOM_END -> {
                        val centerX = (rightEdge - w / 2.0).coerceIn(minCx, maxCx)
                        val bottomEdge = anchor.y + anchor.h / 2.0 - 6.0
                        DropPane(
                            x = centerX,
                            y = bottomEdge - h / 2.0,
                            w = w,
                            h = h,
                            r = 26.0
                        )
                    }
                    DropAnchorEdge.BOTTOM_CENTER -> {
                        val centerX = (containerWidthDp / 2.0).coerceIn(minCx, maxCx)
                        val bottomEdge = anchor.y + anchor.h / 2.0 - 6.0
                        DropPane(
                            x = centerX,
                            y = bottomEdge - h / 2.0,
                            w = w,
                            h = h,
                            r = 26.0
                        )
                    }
                }
            }
        }

    LaunchedEffect(expanded, anchor != null, speedScale == 0f) {
        if (anchor == null || (speedScale == 0f && !expanded)) {
            phase = DropPhase.CLOSED
            frameState.value = null
            anchorSkinAlphaState.floatValue = 1f
            anchorRimSweepState?.floatValue = 1f
            return@LaunchedEffect
        }
        if (expanded) {
            val a = anchor
            val target = resolvedTarget ?: return@LaunchedEffect
            val motion = DropMotion(a, target)
            activeMotion = motion
            if (speedScale == 0f || phase == DropPhase.OPEN) {
                frameState.value = motion.opening(0.45)
                anchorSkinAlphaState.floatValue = 0f
                anchorRimSweepState?.floatValue = 0f
                phase = DropPhase.OPEN
                return@LaunchedEffect
            }
            // Populate frame 0 BEFORE changing phase so the very first composed overlay frame is ready
            val f0 = motion.opening(0.0)
            frameState.value = f0
            anchorSkinAlphaState.floatValue = f0.originalSkin.toFloat().coerceIn(0f, 1f)
            anchorRimSweepState?.floatValue = f0.rimSweep.toFloat().coerceIn(0f, 1f)
            phase = DropPhase.OPENING
            var lastNanos = withFrameNanos { it }
            var elapsed = 0.0
            while (true) {
                val now = withFrameNanos { it }
                elapsed += (now - lastNanos) / 1_000_000_000.0 / latestScale.coerceAtLeast(0.001f)
                lastNanos = now
                val f = motion.opening(elapsed)
                frameState.value = f
                anchorSkinAlphaState.floatValue = f.originalSkin.toFloat().coerceIn(0f, 1f)
                anchorRimSweepState?.floatValue = f.rimSweep.toFloat().coerceIn(0f, 1f)
                if (elapsed >= 0.45) {
                    phase = DropPhase.OPEN
                    anchorSkinAlphaState.floatValue = 0f
                    anchorRimSweepState?.floatValue = 0f
                    break
                }
            }
        } else if (phase == DropPhase.OPENING || phase == DropPhase.OPEN) {
            val frozen = frameState.value
            val motion = activeMotion
            if (frozen != null && motion != null) {
                frameState.value = frozen.copy(rimSweep = 1.0 - frozen.rimSweep)
                phase = DropPhase.CLOSING
                var lastNanos = withFrameNanos { it }
                var elapsed = 0.0
                while (true) {
                    val now = withFrameNanos { it }
                    elapsed += (now - lastNanos) / 1_000_000_000.0 / latestScale.coerceAtLeast(0.001f)
                    lastNanos = now
                    val f = motion.closing(elapsed, frozen)
                    frameState.value = f
                    // Continuous smooth cross-fade + counter-clockwise circular ring wipe (0.58s unhurried)
                    anchorSkinAlphaState.floatValue = f.originalSkin.toFloat().coerceIn(0f, 1f)
                    anchorRimSweepState?.floatValue = (1.0 - f.rimSweep).toFloat().coerceIn(0f, 1f)
                    if (elapsed >= 0.58) {
                        anchorSkinAlphaState.floatValue = 1f
                        anchorRimSweepState?.floatValue = 1f
                        phase = DropPhase.CLOSED
                        frameState.value = null
                        break
                    }
                }
            } else {
                anchorSkinAlphaState.floatValue = 1f
                anchorRimSweepState?.floatValue = 1f
                phase = DropPhase.CLOSED
                frameState.value = null
            }
        }
    }

    // Update resting open frame cleanly if menu height expands (e.g. toggling source list)
    LaunchedEffect(phase, resolvedTarget) {
        if (phase == DropPhase.OPEN && anchor != null && resolvedTarget != null) {
            val updated = DropMotion(anchor, resolvedTarget)
            activeMotion = updated
            frameState.value = updated.opening(0.45)
        }
    }

    val a = anchor
    val target = resolvedTarget
    if (phase == DropPhase.CLOSED || a == null || target == null) return@BoxWithConstraints

    // Fixed-size envelope for the anchor, menu, overshoot and shadow.
    val padDp = 36.0
    val envLeftDp = (min(a.x - a.w / 2.0, target.x - target.w / 2.0) - padDp).coerceAtLeast(0.0)
    val envTopDp = (min(a.y - a.h / 2.0, target.y - target.h / 2.0) - padDp).coerceAtLeast(0.0)
    val envRightDp = max(a.x + a.w / 2.0, target.x + target.w / 2.0) + padDp
    val envBottomDp = max(a.y + a.h / 2.0, target.y + target.h / 2.0) + padDp + 18.0
    val envWDp = (envRightDp - envLeftDp).toFloat().coerceAtLeast(64f)
    val envHDp = (envBottomDp - envTopDp).toFloat().coerceAtLeast(64f)

    val lightAngleRad = (lightAngleDeg * PI / 180.0).toFloat()

    Box(modifier = Modifier.fillMaxSize()) {
        // Pure transparent tap-outside catcher checking exact visible card bounds (top, left, right, bottom!)
        // Zero fullscreen black dim scrim — tapping ANY blank area outside the popup retracts it to its icon!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(target) {
                    detectTapGestures { offset ->
                        val d = this.density
                        val frame = frameState.value ?: return@detectTapGestures
                        if (phase != DropPhase.CLOSING &&
                            frame.distance((offset.x / d).toDouble(), (offset.y / d).toDouble()) > 0.0
                        ) dismiss()
                    }
                }
        )

        // LAYER 1: Fixed-size GPU Smooth-Union Water-Droplet Glass Surface 
        if (runtimeShaderSupported) {
            Box(
                modifier = Modifier
                    .absoluteOffset(x = envLeftDp.toFloat().dp, y = envTopDp.toFloat().dp)
                    .size(width = envWDp.dp, height = envHDp.dp)
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        highlight = null,
                        shadow = null,
                        effects = {
                            val f = frameState.value ?: return@drawBackdrop
                            val d = this.density
                            val envL = envLeftDp.toFloat() * d
                            val envT = envTopDp.toFloat() * d
                            val p = f.plate
                            val b = f.drop
                            val openU = ((p.w - a.w * 0.41) / max(1.0, target.w - a.w * 0.41)).toFloat().coerceIn(0f, 1f)
                            vibrancy()
                            blur(2.4f.dp.toPx())
                            val pad = this.padding
                            runtimeShaderEffect(
                                key = "WaterDropMenuSdf",
                                shaderString = WATER_DROP_SDF_AGSL,
                                uniformShaderName = "content"
                            ) {
                                setFloatUniform(
                                    "plateRect",
                                    (p.x.toFloat() * d) - envL + pad,
                                    (p.y.toFloat() * d) - envT + pad,
                                    (p.w.toFloat() * d) * 0.5f,
                                    (p.h.toFloat() * d) * 0.5f
                                )
                                setFloatUniform(
                                    "dropRect",
                                    (b.x.toFloat() * d) - envL + pad,
                                    (b.y.toFloat() * d) - envT + pad,
                                    (b.w.toFloat() * d) * 0.5f,
                                    (b.h.toFloat() * d) * 0.5f
                                )
                                val isBottomAnchor = anchorEdge != DropAnchorEdge.TOP_END
                                val effectiveU = if (isBottomAnchor) {
                                    (0.45f + 0.55f * openU).coerceIn(0f, 1f)
                                } else {
                                    openU
                                }
                                setFloatUniform(
                                    "params",
                                    p.r.toFloat() * d,
                                    b.r.toFloat() * d,
                                    f.blend.toFloat() * d,
                                    effectiveU
                                )
                                val isClosingNow = phase == DropPhase.CLOSING
                                val rimSweepVal = if (isClosingNow) f.rimSweep.toFloat().coerceIn(0f, 1f) else 1f
                                // Keep crisp glowing ring alive during CCW un-draw even as glass fill softens
                                val ringHoldAlpha = if (isClosingNow) {
                                    (rimSweepVal * 1.15f).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                setFloatUniform(
                                    "optics",
                                    (12f + 2f * openU) * d,
                                    (20f - 4f * openU) * d,
                                    f.surface.toFloat().coerceIn(0f, 1f),
                                    lightAngleRad
                                )
                                setFloatUniform(
                                    "rimArc",
                                    rimSweepVal,
                                    ringHoldAlpha,
                                    0.075f,
                                    if (isClosingNow) 1f else 0f
                                )
                                setFloatUniform(
                                    "envSize",
                                    size.width + pad * 2f,
                                    size.height + pad * 2f
                                )
                            }
                        }
                    )
            )
        } else {
            // Graceful fallback for API < 33 without RuntimeShader
            Box(
                modifier = Modifier
                    .absoluteOffset(
                        x = (target.x - target.w / 2.0).toFloat().dp,
                        y = (target.y - target.h / 2.0).toFloat().dp
                    )
                    .size(width = target.w.toFloat().dp, height = target.h.toFloat().dp)
                    .graphicsLayer {
                        val f = frameState.value ?: return@graphicsLayer
                        val sx = (f.plate.w / target.w).toFloat().coerceIn(0.15f, 1.05f)
                        val sy = (f.plate.h / target.h).toFloat().coerceIn(0.15f, 1.05f)
                        scaleX = sx
                        scaleY = sy
                        translationX = ((f.plate.x - target.x) * density.density).toFloat()
                        translationY = ((f.plate.y - target.y) * density.density).toFloat()
                        alpha = f.surface.toFloat().coerceIn(0f, 1f)
                        clip = true
                        shape = RoundedCornerShape(24.dp)
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RoundedCornerShape(24.dp) },
                        effects = {
                            if (renderEffectSupported) {
                                vibrancy()
                                blur(8f.dp.toPx())
                                lens(10f.dp.toPx(), 16f.dp.toPx())
                            }
                        },
                        onDrawSurface = { drawRect(Color(0xFF181A20).copy(alpha = 0.72f)) }
                    )
            )
        }

        // LAYER 2: Clipped menu content.
        val clipPathObj = remember { Path() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    val f = frameState.value ?: return@drawWithContent
                    if (f.rows <= 0.01) return@drawWithContent
                    val d = this.density
                    val p = f.plate
                    val l = (p.x - p.w / 2.0).toFloat() * d
                    val t = (p.y - p.h / 2.0).toFloat() * d
                    val r = l + p.w.toFloat() * d
                    val b = t + p.h.toFloat() * d
                    val rad = p.r.toFloat() * d
                    clipPathObj.reset()
                    clipPathObj.addRoundRect(RoundRect(l, t, r, b, CornerRadius(rad, rad)))
                    clipPath(clipPathObj) {
                        this@drawWithContent.drawContent()
                    }
                }
        ) {
            val contentW = target.w.toFloat().dp
            val contentBoxModifier = Modifier
                .requiredWidth(contentW)
                .then(
                    if (fixedHeight != null) {
                        Modifier.requiredHeight(fixedHeight)
                    } else {
                        Modifier
                            .wrapContentHeight(unbounded = true)
                            .onSizeChanged { size ->
                                val hDp = with(density) { size.height.toDp().value }
                                if (hDp > 90f) measuredHeightDp = hDp
                            }
                    }
                )
                .graphicsLayer {
                    val f = frameState.value ?: run {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val d = this.density
                    val s = f.contentScale.toFloat().coerceIn(0.35f, 1.02f)
                    if (anchorEdge != DropAnchorEdge.TOP_END) {
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        scaleX = s
                        scaleY = s
                        translationX = (f.plate.x.toFloat() - target.w.toFloat() * 0.5f) * d
                        val contentH = (fixedHeight?.value ?: measuredHeightDp)
                        translationY = (f.plate.y + f.plate.h / 2.0 - contentH).toFloat() * d
                    } else {
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        scaleX = s
                        scaleY = s
                        translationX = (f.plate.x.toFloat() - target.w.toFloat() * 0.5f) * d
                        translationY = (f.plate.y - f.plate.h / 2.0).toFloat() * d
                    }
                    alpha = f.rows.toFloat().coerceIn(0f, 1f)
                }
            Column(modifier = contentBoxModifier) {
                content()
            }
        }

        // LAYER 3: Morphing anchor glyph riding directly inside frame.drop (moves & scales with the droplet!)
        Box(
            modifier = Modifier
                .size(width = a.w.toFloat().dp, height = a.h.toFloat().dp)
                .graphicsLayer {
                    val f = frameState.value ?: run {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val d = this.density
                    val b = f.drop
                    translationX = (b.x - a.w / 2.0).toFloat() * d
                    translationY = (b.y - a.h / 2.0).toFloat() * d
                    scaleX = (b.w / a.w).toFloat().coerceIn(0.25f, 1.15f)
                    scaleY = (b.h / a.h).toFloat().coerceIn(0.25f, 1.15f)
                    // Cross-fade with resting button so anchor glyph never double-renders or flickers
                    val handoff = (1f - f.originalSkin.toFloat()).coerceIn(0f, 1f)
                    alpha = (f.dots.toFloat().coerceIn(0f, 1f) * handoff).coerceIn(0f, 1f)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = anchorIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(anchorIconSize)
            )
        }
    }
    }
}
