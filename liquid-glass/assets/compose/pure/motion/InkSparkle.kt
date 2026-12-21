// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.motion

import android.graphics.Paint as AndroidPaint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import liquidglass.pure.liquid.liquidJellyDrag
import kotlinx.coroutines.launch
import kotlin.math.hypot

private const val INK_SPARKLE_AGSL = """
uniform float2 uResolution;
uniform float2 uCenter;
uniform float uMaxRadius;
uniform float uProgress;
uniform float4 uColor;
uniform float uNoisePhase;

float hash21(float2 p) {
    float2 n = fract(p * float2(5.3987, 5.4421));
    n += dot(n.yx, n.xy + float2(21.5351, 14.3137));
    return fract(n.x * n.y * 95.4307);
}

float cellGrid(float2 uv, float angle, float cellDiameter) {
    float c = cos(angle);
    float s = sin(angle);
    float2 rot = float2(uv.x * c - uv.y * s, uv.x * s + uv.y * c) / max(cellDiameter, 0.02);
    float2 idx = floor(rot);
    float2 f = fract(rot) - 0.5;
    float seed = hash21(idx);
    float dist = length(f);
    float dotMask = smoothstep(0.32, 0.06, dist);
    float twinkle = 0.5 + 0.5 * sin(uNoisePhase * 6.2831853 + seed * 6.2831853);
    return dotMask * step(0.45, seed) * twinkle;
}

half4 main(float2 fragCoord) {
    if (uProgress <= 0.001 || uProgress >= 0.999) {
        return half4(0.0);
    }

    float p = clamp(uProgress, 0.0, 1.0);
    float dist = distance(fragCoord, uCenter);
    float radius = max(uMaxRadius, 12.0) * p;

    // Soft expanding radial wash
    float waveFade = (1.0 - p);
    float waveBody = smoothstep(radius + 14.0, radius * 0.25, dist) * waveFade * 0.65;

    // Expanding edge ring
    float ringBand = exp(-pow((dist - radius) / max(radius * 0.24, 16.0), 2.0)) * waveFade;

    // 3 counter-rotating stardust noise grids scaled neatly to physical pixels
    float2 uv = (fragCoord - uCenter) / max(uResolution.x, 120.0);
    float g1 = cellGrid(uv, p * 0.22, 0.065);
    float g2 = cellGrid(uv, -p * 0.18 + 1.047, 0.052);
    float g3 = cellGrid(uv, p * 0.14 + 2.094, 0.085);
    float turbulence = clamp((g1 * g1 + g2 * 0.85 + g3 * 0.45), 0.0, 1.0);

    float sparkle = ringBand * turbulence * 0.95;
    float baseA = clamp(waveBody * uColor.a, 0.0, 0.45);
    float3 rgb = mix(uColor.rgb * baseA, float3(1.0), sparkle * 0.72);
    float outA = clamp(baseA + sparkle * 0.42, 0.0, 0.75);
    return half4(rgb, outA);
}
"""

/**
 * Combines ElasticPress spring rebound with a clean-room AGSL stardust ripple
 * emanating from the exact tap point on API 33+ (soft circle fallback on <33).
 */
fun Modifier.inkSparkleClickable(
    sparkleColor: Color = Color(0xFFFA233B),
    scaleDown: Float = 0.96f,
    enabled: Boolean = true,
    pressDip: androidx.compose.ui.unit.Dp = 2.dp,
    onClick: () -> Unit
): Modifier = composed {
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    var tapOrigin by remember { mutableStateOf(Offset.Zero) }
    val progress = remember { Animatable(0f) }
    val dipAnim = remember { Animatable(0f) }
    var wasPressed by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(pressed) {
        if (pressed) {
            wasPressed = true
            dipAnim.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 780f))
        } else if (wasPressed) {
            wasPressed = false
            if (dipAnim.value < 0.62f) {
                dipAnim.animateTo(0.76f, tween(durationMillis = 48, easing = FastOutSlowInEasing))
            }
            dipAnim.animateTo(0f, spring(dampingRatio = 0.46f, stiffness = 480f))
        }
    }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(INK_SPARKLE_AGSL) }.getOrNull()
        } else null
    }
    val paint = remember(shader) {
        if (shader != null) {
            AndroidPaint().apply {
                isAntiAlias = true
                this.shader = shader
            }
        } else null
    }

    this
        .liquidJellyDrag(
            enabled = enabled,
            maxPull = 8.dp,
            sensitivity = 0.12f,
            pressLift = 1.5.dp,
            dragStretch = 3.dp
        )
        .graphicsLayer {
            val dip = dipAnim.value
            val s = 1f - (1f - scaleDown) * dip
            translationY = dip * pressDip.toPx()
            scaleX = s
            scaleY = s
        }
        .clipToBounds()
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onPress = { offset ->
                    tapOrigin = offset
                    pressed = true
                    scope.launch {
                        progress.snapTo(0.02f)
                        progress.animateTo(
                            1f,
                            tween(durationMillis = 520, easing = FastOutSlowInEasing)
                        )
                        progress.snapTo(0f)
                    }
                    tryAwaitRelease()
                    pressed = false
                },
                onTap = { onClick() }
            )
        }
        .drawWithContent {
            drawContent()
            val p = progress.value
            if (p > 0.005f && p < 0.995f) {
                val maxR = hypot(size.width.toDouble(), size.height.toDouble()).toFloat() * 0.88f
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null && paint != null) {
                    shader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                    shader.setFloatUniform("uCenter", tapOrigin.x, tapOrigin.y)
                    shader.setFloatUniform("uMaxRadius", maxR)
                    shader.setFloatUniform("uProgress", p)
                    shader.setFloatUniform(
                        "uColor",
                        sparkleColor.red,
                        sparkleColor.green,
                        sparkleColor.blue,
                        0.28f
                    )
                    shader.setFloatUniform("uNoisePhase", p)
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
                    }
                } else {
                    drawCircle(
                        color = sparkleColor.copy(alpha = (1f - p) * 0.16f),
                        radius = maxR * p,
                        center = tapOrigin
                    )
                }
            }
        }
}
