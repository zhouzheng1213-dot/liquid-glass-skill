// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import liquidglass.pure.theme.ThemeAccent

object PureColors {
    val Canvas = Color(0xFFFFFFFF)
    val WarmPorcelain = Color(0xFFF7F6F3)
    val CardWhite = Color(0xFFFFFFFF)
    val SubtleSurface = Color(0xFFF2F1ED)
    val Hairline = Color(0xFFE9E7E2)
    val TextPrimary = Color(0xFF18181A)
    val TextSecondary = Color(0xFF6E6E73)
    val TextMuted = Color(0xFFA0A0A5)

    private var accentState by mutableStateOf(Color(ThemeAccent.CRIMSON.colorHex))

    val AppleCrimson: Color
        get() = accentState

    val AppleCrimsonSoft: Color
        get() = accentState.copy(alpha = 0.12f)

    fun applyAccent(color: Color) {
        if (accentState != color) {
            accentState = color
        }
    }
}

private val PureTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 32.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.6).sp,
        color = PureColors.TextPrimary
    ),
    headlineSmall = TextStyle(
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        color = PureColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = PureColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        color = PureColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = PureColors.TextSecondary
    )
)

@Composable
fun PureMusicTheme(
    accent: ThemeAccent = ThemeAccent.CRIMSON,
    content: @Composable () -> Unit
) {
    val accentColor by animateColorAsState(
        targetValue = Color(accent.colorHex),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "themeAccentCrossFade"
    )
    PureColors.applyAccent(accentColor)
    val colorScheme = lightColorScheme(
        primary = accentColor,
        onPrimary = Color.White,
        background = PureColors.Canvas,
        onBackground = PureColors.TextPrimary,
        surface = PureColors.CardWhite,
        onSurface = PureColors.TextPrimary,
        surfaceVariant = PureColors.WarmPorcelain,
        onSurfaceVariant = PureColors.TextSecondary,
        outlineVariant = PureColors.Hairline
    )
    MaterialTheme(
        colorScheme = colorScheme,
        typography = PureTypography,
        content = content
    )
}
