// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.liquid

import android.content.Context
import android.graphics.Paint as AndroidPaint
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Quantizes raw tilt angles to discrete steps so micro hand tremors
 * never trigger redundant Compose invalidations.
 */
object TiltLightQuantizer {
    fun quantizeAngle(rawDeg: Float, stepDeg: Float = 3f): Float {
        if (stepDeg <= 0f) return rawDeg
        return (rawDeg / stepDeg).roundToInt() * stepDeg
    }
}

/**
 * Monotonically accumulating sweep angle so edge-traveling highlights
 * never rewind backwards across interactions.
 */
class MonotonicShineAccumulator(initialDeg: Float = 0f) {
    var currentDeg: Float = initialDeg
        private set

    fun advanceToAtLeast(candidateDeg: Float): Float {
        if (candidateDeg > currentDeg) {
            currentDeg = candidateDeg
        }
        return currentDeg
    }

    fun triggerSweep(deltaDeg: Float = 180f): Float {
        val safeDelta = deltaDeg.coerceAtLeast(0f)
        currentDeg += safeDelta
        return currentDeg
    }
}

/**
 * Asymptotic rubber-band drag curve inspired by FlClash / iOS overscroll damping.
 */
object RubberBandMath {
    fun rubberBand(offset: Float, limit: Float): Float {
        if (limit <= 0f || offset == 0f) return 0f
        val d = abs(offset)
        val damped = limit * (1f - 1f / (1f + d / limit))
        return sign(offset) * damped
    }
}

val LocalTiltLightAngle = compositionLocalOf { 45f }

@Composable
fun ProvideTiltLightDirection(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var angle by remember { mutableFloatStateOf(45f) }

    DisposableEffect(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (manager == null || sensor == null) {
            onDispose { }
        } else {
            var smoothX = 0f
            var smoothY = 9.8f
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val alpha = 0.14f
                    smoothX += (event.values[0] - smoothX) * alpha
                    smoothY += (event.values[1] - smoothY) * alpha
                    val mag = abs(smoothX) + abs(smoothY)
                    if (mag > 0.8f) {
                        val rawDeg = (atan2(smoothX, smoothY) * (180.0 / PI)).toFloat() + 45f
                        val q = TiltLightQuantizer.quantizeAngle(rawDeg, stepDeg = 3f)
                        if (abs(q - angle) >= 3f) {
                            angle = q
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            onDispose {
                manager.unregisterListener(listener)
            }
        }
    }

    CompositionLocalProvider(LocalTiltLightAngle provides angle) {
        content()
    }
}

private const val LIQUID_RIM_AGSL = """
uniform float2 uSize;
uniform float uCornerRadius;
uniform float uDensity;
uniform float uLightAngleRad;
uniform float uSweepAngleRad;
uniform float uSweepIntensity;
uniform float uLightMode;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 halfSize = max(uSize * 0.5, float2(1.0));
    float r = clamp(uCornerRadius, 1.0, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - halfSize;

    float d = sdRoundedBox(p, halfSize, r);
    // Keep strictly inside bounds with 1px AA feather
    float inside = clamp(-d / max(uDensity, 1.0) + 0.5, 0.0, 1.0);
    if (d > uDensity * 0.75) {
        return half4(0.0);
    }

    float edgeDist = max(-d, 0.0);
    float px = max(uDensity, 1.0);

    // 0.67px crisp optical hairline border
    float hairlineBand = clamp(1.0 - edgeDist / (0.85 * px), 0.0, 1.0) * inside;

    // Gravity-driven directional rim specular
    float theta = atan(p.y, p.x);
    float lightDirDot = 0.5 + 0.5 * cos(theta - uLightAngleRad);
    float oppDirDot = 0.5 + 0.5 * cos(theta - (uLightAngleRad + 3.14159265));
    float rimDecay = exp(-edgeDist / (4.2 * px));
    float dirRim = pow(lightDirDot, 2.2) * rimDecay * inside;
    float backRim = pow(oppDirDot, 3.2) * exp(-edgeDist / (3.0 * px)) * 0.42 * inside;

    // Subtle BloomStroke inner glow
    float innerBloom = exp(-edgeDist / (11.0 * px)) * (0.35 + 0.65 * lightDirDot) * inside;

    // Monotonic traveling sweep highlight around perimeter
    float sweepDelta = abs(atan(sin(theta - uSweepAngleRad), cos(theta - uSweepAngleRad)));
    float sweepSpot = exp(-(sweepDelta * sweepDelta) / 0.36) * exp(-edgeDist / (5.5 * px)) * uSweepIntensity * inside;

    if (uLightMode > 0.5) {
        // Light canvas mode: subtle 0.67px dark edge definition + bright specular crest
        float darkHairlineAlpha = hairlineBand * 0.095 * (1.0 - 0.45 * lightDirDot);
        float brightAlpha = clamp(dirRim * 0.68 + backRim * 0.42 + innerBloom * 0.12 + sweepSpot * 0.85, 0.0, 0.92);
        float outA = clamp(max(darkHairlineAlpha, brightAlpha), 0.0, 0.95);
        float whiteMix = brightAlpha / max(outA, 0.001);
        float3 col = mix(float3(0.08, 0.08, 0.10), float3(1.0, 1.0, 1.0), whiteMix);
        return half4(col * outA, outA);
    } else {
        // Dark cover backdrop mode: crisp luminous glass edge + caustic sweep
        float rimAlpha = clamp(hairlineBand * 0.28 + dirRim * 0.48 + backRim * 0.30 + innerBloom * 0.10 + sweepSpot * 0.72, 0.0, 0.90);
        return half4(float3(1.0, 1.0, 1.0) * rimAlpha, rimAlpha);
    }
}
"""

/**
 * Adds a hardware-accelerated AGSL optical rim, 0.67px hairline, BloomStroke glow,
 * gravity-reactive specular crest, and monotonic perimeter highlight sweep on API 33+.
 */
fun Modifier.liquidGlassRim(
    cornerRadius: Dp = 24.dp,
    lightAngleDeg: Float = 45f,
    sweepAngleDeg: Float = 0f,
    sweepIntensity: Float = 0f,
    lightTheme: Boolean = true,
    sweepAngleProvider: (() -> Float)? = null,
    sweepIntensityProvider: (() -> Float)? = null
): Modifier = composed {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        val borderCol = if (lightTheme) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.20f)
        return@composed this.border(0.75.dp, borderCol, RoundedCornerShape(cornerRadius))
    }

    val densityPx = LocalDensity.current.density
    val cornerPx = with(LocalDensity.current) { cornerRadius.toPx() }
    val shader = remember {
        runCatching { RuntimeShader(LIQUID_RIM_AGSL) }.getOrNull()
    }
    if (shader == null) {
        val borderCol = if (lightTheme) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.20f)
        return@composed this.border(0.75.dp, borderCol, RoundedCornerShape(cornerRadius))
    }

    val paint = remember {
        AndroidPaint().apply {
            isAntiAlias = true
            this.shader = shader
        }
    }

    this.drawWithCache {
        onDrawWithContent {
            drawContent()
            shader.setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
            shader.setFloatUniform("uCornerRadius", cornerPx)
            shader.setFloatUniform("uDensity", densityPx)
            shader.setFloatUniform("uLightAngleRad", (lightAngleDeg * (PI / 180.0)).toFloat())
            shader.setFloatUniform("uSweepAngleRad", ((sweepAngleProvider?.invoke() ?: sweepAngleDeg) * (PI / 180.0)).toFloat())
            shader.setFloatUniform("uSweepIntensity", (sweepIntensityProvider?.invoke() ?: sweepIntensity).coerceIn(0f, 1.5f))
            shader.setFloatUniform("uLightMode", if (lightTheme) 1f else 0f)
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
            }
        }
    }
}
