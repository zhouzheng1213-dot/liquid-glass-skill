// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.motion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import liquidglass.pure.theme.PureColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Fluid geometric morphing switch: thumb smoothly elongates horizontally
 * into a droplet mid-travel with spring overshoot.
 */
@Composable
fun LiquidSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = PureColors.AppleCrimson
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }

    val progress = remember { Animatable(if (checked) 1f else 0f) }
    val stretchScale by animateFloatAsState(
        targetValue = if (pressed) 1.22f else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = 460f
        ),
        label = "liquidSwitchStretch"
    )

    LaunchedEffect(checked) {
        progress.animateTo(
            targetValue = if (checked) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.66f,
                stiffness = 440f
            )
        )
    }

    val trackColor by animateColorAsState(
        targetValue = if (checked) activeColor else PureColors.Hairline,
        animationSpec = tween(220),
        label = "liquidSwitchTrack"
    )

    val p = progress.value.coerceIn(0f, 1f)
    // Mid-transition fluid elongation (peaks at p = 0.5)
    val motionStretch = 1f + (1f - abs(p - 0.5f) * 2f).coerceIn(0f, 1f) * 0.28f
    val totalScaleX = motionStretch * stretchScale
    val totalScaleY = if (pressed) 0.92f else 1f - (motionStretch - 1f) * 0.25f

    Box(
        modifier = modifier
            .width(52.dp)
            .height(31.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(0.6.dp, Color.Black.copy(alpha = 0.06f), CircleShape)
            .pointerInput(checked) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCheckedChange(!checked)
                    }
                )
            }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset {
                    val travelPx = (52.dp - 25.dp - 6.dp).toPx()
                    IntOffset((travelPx * p).roundToInt(), 0)
                }
                .graphicsLayer {
                    scaleX = totalScaleX
                    scaleY = totalScaleY
                }
                .shadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.16f),
                    spotColor = Color.Black.copy(alpha = 0.22f)
                )
                .size(25.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}
