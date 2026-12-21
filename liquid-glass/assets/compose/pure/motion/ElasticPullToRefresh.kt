// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import liquidglass.pure.theme.PureColors
import kotlinx.coroutines.launch

/**
 * Pure geometry helpers for [ElasticPullToRefreshBox] so the revealed status slot
 * strictly sits below the system status bar and above the sinking page edge with
 * generous unobstructed margin (zero occlusion on punch-hole / tall-notch screens).
 */
internal object ElasticPullMath {
    const val TRIGGER_GAP_DP = 68f
    const val REFRESH_HOLD_GAP_DP = 76f
    const val MAX_EXTRA_PULL_DP = 152f

    fun triggerThresholdPx(statusBarPx: Float, density: Float): Float =
        statusBarPx.coerceAtLeast(0f) + TRIGGER_GAP_DP * density

    fun refreshHoldPx(statusBarPx: Float, density: Float): Float =
        statusBarPx.coerceAtLeast(0f) + REFRESH_HOLD_GAP_DP * density

    fun maxPullPx(statusBarPx: Float, density: Float): Float =
        statusBarPx.coerceAtLeast(0f) + MAX_EXTRA_PULL_DP * density

    /** Smooth hyperbolic rubber-band curve: responsive early, soft elastic ceiling near [maxPullPx]. */
    fun dampedSinkPx(rawPullPx: Float, maxPullPx: Float): Float {
        if (rawPullPx <= 0f || maxPullPx <= 0f) return 0f
        val k = maxPullPx * 0.58f
        return (maxPullPx * rawPullPx) / (rawPullPx + k)
    }

    /** Exact unobstructed vertical gap strictly between status bar bottom and sinking page top. */
    fun visibleGapPx(currentSinkPx: Float, statusBarPx: Float): Float =
        (currentSinkPx - statusBarPx.coerceAtLeast(0f)).coerceAtLeast(0f)
}

/**
 * Custom elastic sink-down pull-to-refresh container:
 * Pulling down at the top of a list sinks the entire page smoothly downward with rounded
 * top corners and shadow, revealing a warm porcelain backdrop veil behind it with
 * animated status ("下拉刷新" / "松手立即更新" / "正在刷新...").
 */
@Composable
fun ElasticPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    pullHint: String = "下拉刷新今日最新推荐",
    releaseHint: String = "松手立即更新",
    refreshingHint: String = "正在刷新...",
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val statusBarPx = WindowInsets.statusBars.getTop(density).toFloat()
    val statusBarDp = with(density) { statusBarPx.toDp() }
    val triggerThresholdPx = ElasticPullMath.triggerThresholdPx(statusBarPx, density.density)
    val refreshHoldPx = ElasticPullMath.refreshHoldPx(statusBarPx, density.density)
    val maxPullPx = ElasticPullMath.maxPullPx(statusBarPx, density.density)

    val sinkOffsetPx = remember { Animatable(0f) }
    var rawPullPx by remember { mutableFloatStateOf(0f) }
    var hapticArmed by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing, refreshHoldPx) {
        if (isRefreshing) {
            sinkOffsetPx.animateTo(
                targetValue = refreshHoldPx,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = 340f)
            )
        } else {
            rawPullPx = 0f
            hapticArmed = false
            sinkOffsetPx.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
            )
        }
    }

    val nestedScrollConnection = remember(isRefreshing, triggerThresholdPx, refreshHoldPx, maxPullPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || isRefreshing) return Offset.Zero
                // User pushing back up while page is currently pulled down
                if (available.y < 0f && rawPullPx > 0f) {
                    val prev = rawPullPx
                    rawPullPx = (rawPullPx + available.y).coerceAtLeast(0f)
                    val damped = ElasticPullMath.dampedSinkPx(rawPullPx, maxPullPx)
                    if (damped < triggerThresholdPx * 0.88f) hapticArmed = false
                    scope.launch { sinkOffsetPx.snapTo(damped) }
                    val consumed = rawPullPx - prev
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput || isRefreshing) return Offset.Zero
                if (available.y > 0f) {
                    rawPullPx = (rawPullPx + available.y).coerceAtMost(maxPullPx * 3.5f)
                    val damped = ElasticPullMath.dampedSinkPx(rawPullPx, maxPullPx)
                    if (!hapticArmed && damped >= triggerThresholdPx) {
                        hapticArmed = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    scope.launch { sinkOffsetPx.snapTo(damped) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (isRefreshing) return Velocity.Zero
                val currentDamped = sinkOffsetPx.value
                rawPullPx = 0f
                hapticArmed = false
                if (currentDamped >= triggerThresholdPx) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onRefresh()
                    sinkOffsetPx.animateTo(
                        targetValue = refreshHoldPx,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f)
                    )
                    return Velocity(0f, available.y)
                } else if (currentDamped > 0.5f) {
                    sinkOffsetPx.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 400f)
                    )
                    return Velocity(0f, available.y)
                }
                return Velocity.Zero
            }
        }
    }

    val currentSink = sinkOffsetPx.value.coerceAtLeast(0f)
    val visibleGapPx = ElasticPullMath.visibleGapPx(currentSink, statusBarPx)
    val visibleGapDp = with(density) { visibleGapPx.toDp() }
    val triggerGapPx = with(density) { ElasticPullMath.TRIGGER_GAP_DP.dp.toPx() }
    val pullProgress = (visibleGapPx / triggerGapPx).coerceIn(0f, 1.25f)
    val sinkProgress = (currentSink / triggerThresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val isReady = currentSink >= triggerThresholdPx
    val topCornerDp = (sinkProgress * 24f).dp
    val pageShadowDp = (sinkProgress * 14f).dp

    val pulseTransition = rememberInfiniteTransition(label = "refreshPulse")
    val wavePhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val auraBreath by pulseTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraBreath"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFF8F6F2),
                        PureColors.WarmPorcelain
                    )
                )
            )
            .nestedScroll(nestedScrollConnection)
    ) {
        // Revealed backdrop veil behind the sinking page — extends seamlessly from y=0
        // behind the status bar down behind the sinking page's rounded top corners.
        if (currentSink > 1f || isRefreshing) {
            val veilHeightDp = with(density) { currentSink.toDp() } + 28.dp
            val fadeStartPx = with(density) { 10.dp.toPx() }
            val fadeSpanPx = with(density) { 36.dp.toPx() }
            val pillAlpha = if (isRefreshing) {
                1f
            } else {
                ((visibleGapPx - fadeStartPx) / fadeSpanPx).coerceIn(0f, 1f)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(veilHeightDp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFFFFFFFF),
                                Color(0xFFFAF7F3),
                                Color(0xFFF5F1EB)
                            )
                        )
                    )
            ) {
                // Soft warm ambient wash across the entire top veil (no hard line at status bar)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    PureColors.AppleCrimson.copy(alpha = 0.045f * auraBreath * sinkProgress),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Status pill strictly centered inside the unobstructed gap [statusBarDp .. currentSink]
                if (visibleGapPx > 2f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = statusBarDp)
                            .height(visibleGapDp)
                            .clipToBounds(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .alpha(pillAlpha)
                                .graphicsLayer {
                                    val s = 0.90f + 0.10f * pillAlpha
                                    scaleX = s
                                    scaleY = s
                                }
                        ) {
                            val activeAccent = isRefreshing || isReady
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .shadow(
                                        elevation = 4.dp,
                                        shape = RoundedCornerShape(20.dp),
                                        ambientColor = Color.Black.copy(alpha = 0.06f),
                                        spotColor = Color.Black.copy(alpha = 0.08f)
                                    )
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White.copy(alpha = 0.96f))
                                    .border(
                                        width = 0.75.dp,
                                        color = if (activeAccent) {
                                            PureColors.AppleCrimson.copy(alpha = 0.18f)
                                        } else {
                                            Color.Black.copy(alpha = 0.06f)
                                        },
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .padding(horizontal = 16.dp, vertical = 7.dp)
                            ) {
                                // Animated 3-dot equalizer pulse when refreshing, or progress dots when pulling
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    for (dot in 0 until 3) {
                                        val activeScale = if (isRefreshing) {
                                            val shifted = (wavePhase + dot * 0.28f) % 1f
                                            0.55f + 0.75f * kotlin.math.sin(shifted * Math.PI).toFloat()
                                        } else {
                                            val stepThreshold = (dot + 1) * 0.28f
                                            if (pullProgress >= stepThreshold) 1.05f else 0.45f
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .graphicsLayer {
                                                    scaleX = activeScale
                                                    scaleY = activeScale
                                                }
                                                .clip(CircleShape)
                                                .background(
                                                    if (activeAccent) PureColors.AppleCrimson
                                                    else PureColors.TextMuted.copy(alpha = 0.7f)
                                                )
                                        )
                                    }
                                }
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = when {
                                        isRefreshing -> refreshingHint
                                        isReady -> releaseHint
                                        else -> pullHint
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (activeAccent) PureColors.AppleCrimson else PureColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Entire page sinks downward smoothly with rounded top corners & soft elevation
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = currentSink
                }
                .then(
                    if (currentSink > 1f) {
                        Modifier
                            .shadow(
                                elevation = pageShadowDp,
                                shape = RoundedCornerShape(topStart = topCornerDp, topEnd = topCornerDp),
                                ambientColor = Color.Black.copy(alpha = 0.10f),
                                spotColor = Color.Black.copy(alpha = 0.14f)
                            )
                            .clip(RoundedCornerShape(topStart = topCornerDp, topEnd = topCornerDp))
                    } else {
                        Modifier
                    }
                )
                .background(PureColors.WarmPorcelain)
        ) {
            content()
        }
    }
}
