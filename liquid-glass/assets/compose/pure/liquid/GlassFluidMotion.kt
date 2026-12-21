// PureMusic UI adaptation · see references/pure.md for integration and provenance.
package liquidglass.pure.liquid

import liquidglass.pure.HeroBounds
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Water-droplet anchored menu geometry (ported from liquid-glass skill DropMotion.kt).
 * Inputs use dp and elapsed seconds; keeps one instance per anchored popup and supports
 * seamless mid-open interruption reversal from the exact frozen frame.
 */
data class DropPane(
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
    val r: Double
) {
    fun distance(px: Double, py: Double): Double {
        val u = abs(px - x) - w / 2.0 + r
        val v = abs(py - y) - h / 2.0 + r
        return hypot(max(u, 0.0), max(v, 0.0)) + min(max(u, v), 0.0) - r
    }
}

data class DropGlassFrame(
    val plate: DropPane,
    val drop: DropPane,
    val blend: Double,
    val dots: Double,
    val rows: Double,
    val contentScale: Double,
    val surface: Double,
    val originalSkin: Double,
    val rimSweep: Double = 1.0
) {
    fun distance(x: Double, y: Double): Double {
        val a = plate.distance(x, y)
        val b = drop.distance(x, y)
        val overlap = max(0.0, blend - abs(a - b))
        return min(a, b) - if (blend <= 0.0) 0.0 else overlap * overlap / (4.0 * blend)
    }
}

class DropMotion(private val a: DropPane, private val m: DropPane) {
    private val seed = 0.41 * min(a.w, a.h)
    private val base = seed + max(0.0, a.w - a.h)

    init {
        require(a.w > 0 && a.h > 0 && m.w > base && m.h > 0)
    }

    private fun mix(x: Double, y: Double, t: Double) = x + (y - x) * t
    private fun mix(x: DropPane, y: DropPane, t: Double) = DropPane(
        mix(x.x, y.x, t),
        mix(x.y, y.y, t),
        mix(x.w, y.w, t),
        mix(x.h, y.h, t),
        mix(x.r, y.r, t)
    )

    private fun smooth(lo: Double, hi: Double, value: Double): Double {
        val f = ((value - lo) / (hi - lo)).coerceIn(0.0, 1.0)
        return f * f * (3.0 - 2.0 * f)
    }

    private fun spring(t: Double, k: Double, z: Double): Double {
        val w = sqrt(k)
        val d = w * sqrt(1.0 - z * z)
        return 1.0 - exp(-w * z * t) * (cos(d * t) + z * w / d * sin(d * t))
    }

    private fun pulse(t: Double, peak: Double, n: Double): Double =
        (t / peak).pow(n) * exp(n * (1.0 - t / peak))

    private fun box(x: Double, y: Double, w: Double, h: Double, r: Double = Double.MAX_VALUE) =
        DropPane(x, y, w, h, minOf(w / 2.0, h / 2.0, r).coerceAtLeast(0.0))

    private fun frame(p: DropPane, b: DropPane): DropGlassFrame {
        val u = ((p.w - base) / (m.w - base)).coerceIn(0.0, 1.0)
        val inset = 0.25 * p.w * smooth(0.22, 0.50, p.r / p.w.coerceAtLeast(0.001))
        return DropGlassFrame(
            plate = p,
            drop = b,
            blend = 28.0 * smooth(0.005, 0.24, u),
            dots = 1.0 - smooth(0.12, 0.51, u),
            rows = smooth(0.27, 0.91, u),
            contentScale = ((p.w - inset * 0.78) / m.w).coerceIn(0.25, 1.05),
            surface = smooth(0.0, 0.073, u),
            originalSkin = 1.0 - smooth(0.062, 0.125, u)
        )
    }

    fun opening(seconds: Double, pressed: DropPane = a): DropGlassFrame {
        val t = seconds.coerceIn(0.0, 0.45)
        val p = if (t >= 0.45) 1.0 else spring(t, 400.0, 0.754)
        val s = mix(seed / m.w, 1.0, p)
        val h = mix(m.w, m.h, p)
        val dy = m.y - a.y
        val dip = sign(dy) * (min(1.0, abs(dy) / 30.0) * 23.0 + 0.124 * abs(dy)) * pulse(t, 0.098, 3.3)
        val radius = 24.0 + 0.48 * m.w * (1.0 - spring(max(0.0, t - 0.07), 324.0, 0.75))
        val tail = 1.0 - p.coerceIn(0.0, 1.0)
        val plate = box(
            mix(a.x, m.x, p),
            mix(a.y, m.y, p) + dip,
            m.w * s + max(0.0, a.w - a.h) * tail,
            h * s + max(0.0, a.h - a.w) * tail,
            min(h / 2.0, radius) * s
        )
        val pad = max(a.w, a.h) / 8.0 + 36.0
        fun target(x: Double, y: Double, w: Double) =
            if (min(m.w, m.h) <= 2.0 * pad) y
            else mix(x, y, 0.25).coerceIn(y - w / 2.0 + pad, y + w / 2.0 - pad)
        val anchor = mix(pressed, a, smooth(0.0, 0.095, t))
        val drop = box(
            mix(a.x, target(a.x, m.x, m.w), p) + anchor.x - a.x,
            mix(a.y, target(a.y, m.y, m.h), p) + anchor.y - a.y,
            anchor.w * (1.0 - 0.75 * p),
            anchor.h * (1.0 - 0.75 * p)
        )
        val baseFrame = frame(mix(plate, m, smooth(0.31, 0.45, t)), drop)
        // Smooth ~260ms counter-clockwise circular rim wipe on open (zero sudden button ring vanish!)
        val smoothSkin = 1.0 - smooth(0.02, 0.26, t)
        val smoothSurface = max(1.0 - smoothSkin, smooth(0.0, 0.14, t))
        val openRimSweep = 1.0 - smooth(0.0, 0.28, t)
        return baseFrame.copy(
            surface = smoothSurface,
            originalSkin = smoothSkin,
            rimSweep = openRimSweep
        )
    }

    /** Capture [from] once when dismissal starts (including mid-open dismissal). */
    fun closing(seconds: Double, from: DropGlassFrame): DropGlassFrame {
        if (seconds <= 0.0) return from
        val t = min(0.58, seconds)
        val motionT = min(0.42, t) / 0.42 * 0.50
        val f = from.plate
        val b = from.drop
        val ring = 1.0 - smooth(0.38, 0.50, motionT)
        val p = 1.0 + (spring(motionT, 165.0, 0.80) - 1.0) * ring
        val dy = f.y - a.y
        val dip = min(0.21 * abs(dy), 22.0) * pulse(motionT, 0.072, 2.4)
        val lift = min(0.25 * abs(dy), 19.0) * pulse(motionT, 0.176, 4.9)
        val s = mix(1.0, seed / f.w, p)
        val plate = box(
            mix(f.x, a.x, p),
            mix(f.y, a.y, p) + sign(dy) * dip * ring,
            f.w * s + max(0.0, a.w - a.h) * p.coerceIn(0.0, 1.0),
            mix(f.h, f.w, p) * s + max(0.0, a.h - a.w) * p.coerceIn(0.0, 1.0),
            mix(f.r, f.w / 2.0, p) * s
        )
        val drop = box(
            mix(b.x, a.x, p),
            mix(b.y, a.y, p) - sign(dy) * lift * ring,
            mix(b.w, a.w, p),
            mix(b.h, a.h, p)
        )
        val join = smooth(0.0, 0.018, t)
        val finalPlate = mix(f, plate, join)
        val finalDrop = mix(b, drop, join)
        val baseFrame = frame(finalPlate, finalDrop)
        // An interrupted opening already has a partially visible button.
        val settleSkin = mix(from.originalSkin, 1.0, smooth(0.28, 0.52, t))
        val settleSurface = mix(from.surface, 0.0, smooth(0.28, 0.52, t))
        val closeRimSweep = (1.0 - from.rimSweep) * (1.0 - smooth(0.26, 0.58, t))
        return baseFrame.copy(
            surface = settleSurface,
            originalSkin = settleSkin,
            rimSweep = closeRimSweep
        )
    }
}

/**
 * Root-coordinate pixel geometry for in-place panel flights (Search / Settings / Modals).
 * Ported from liquid-glass skill GlassMotion.kt.
 */
data class GlassBox(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val radius: Float = 0f
) {
    val isValid: Boolean get() = width > 1f && height > 1f
    val cx: Float get() = left + width / 2f
    val cy: Float get() = top + height / 2f
}

private fun glassBlend(a: Float, b: Float, t: Float) = a + (b - a) * t
internal fun glassRamp(x: Float): Float = x.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/**
 * Pure nonlinear badge exit/enter math for cover corner labels ("网易云" / "QQ音乐" / play count):
 * - Enter (progress 0 -> 1): smoothly glides UPWARD and fades out over the opening 38% of flight.
 * - Return (progress 1 -> 0): glides DOWNWARD from above and fades back in as cover settles.
 */
data class BadgeFlightFrame(
    val translationYPx: Float,
    val alpha: Float,
    val scale: Float
)

object BadgeFlightMath {
    fun compute(progress: Float, liftPx: Float): BadgeFlightFrame {
        val u = (progress / 0.38f).coerceIn(0f, 1f)
        // Nonlinear ease-in-out curve for crisp, liquid rise on exit & settle on return
        val smooth = u * u * (3f - 2f * u)
        val rise = u * u * (2f - u)
        return BadgeFlightFrame(
            translationYPx = -liftPx * rise,
            alpha = (1f - smooth).coerceIn(0f, 1f),
            scale = 1f - 0.12f * smooth
        )
    }
}

/**
 * Coupled frame state for Mini Player <-> Fullscreen Player flight:
 * - [shell]: morphing rounded aperture from mini capsule -> fullscreen with plush 4-corner rounding.
 * - [cover]: album artwork bounds anchored strictly inside [shell]'s coordinate frame.
 * - [playerSurfaceAlpha]: dark blurred player opacity fading smoothly into the refractive Liquid Glass
 *   morphing shell as [shell] approaches the mini capsule.
 * - [liquidGlassShellAlpha]: real Kyant Liquid Glass morphing card visibility bridging the dark player
 *   and the white liquid-glass mini capsule (replaces flat transparent grey box!).
 * - [miniCapsuleAlpha]: underlying white liquid-glass mini capsule handoff alpha.
 * - [miniTextBlurDp] & [miniTextAlpha]: lyric text emerging smoothly from soft glass blur to crisp focus.
 */
data class PlayerFlightFrame(
    val shell: GlassBox,
    val cover: HeroBounds,
    val playerSurfaceAlpha: Float,
    val liquidGlassShellAlpha: Float,
    val miniCapsuleAlpha: Float,
    val miniTextBlurDp: Float,
    val miniTextAlpha: Float
)

/**
 * Nonlinear capsule-to-fullscreen player morph bounds ("从哪儿来回哪儿去"):
 * - At progress = 0: matches the exact mini-player capsule (left, top, width, height, pill radius).
 * - At progress = 1: matches the exact full-screen root box with 0 radius and 0 subpixel snap.
 * - Immediately rounds all 4 corners to a plush 40dp card as soon as drag/close begins (zero sharp
 *   right angles while pulling down!).
 */
fun computePlayerMorphBounds(
    mini: GlassBox,
    full: GlassBox,
    progress: Float,
    density: Float = 1f
): GlassBox {
    if (progress <= 0.0005f) return mini
    if (progress >= 0.9965f) return full
    val p = progress.coerceIn(0f, 1.02f)
    val t = 1f + (p - 1f) * glassRamp((abs(1f - p) - 0.0035f) / 0.022f)
    val u = (t + 0.14f * t * (1f - t)).coerceIn(0f, 1.02f)
    val v = (t + 0.14f * t * (1f - t)).coerceIn(0f, 1.02f)
    val w = glassBlend(mini.width, full.width, u).coerceAtLeast(1f)
    val h = glassBlend(mini.height, full.height, v).coerceAtLeast(1f)
    val cx = glassBlend(mini.cx, full.cx, u)
    val cy = glassBlend(mini.cy, full.cy, v)
    val maxR = min(w, h) * 0.5f
    val plushCorner = 40f * density
    // Plush rounded corners bloom quickly on pull-down (t: 1.0 -> 0.86) and melt into capsule radius near 0
    val baseR = when {
        t >= 0.86f -> glassBlend(plushCorner, full.radius, glassRamp((t - 0.86f) / 0.14f))
        t >= 0.24f -> plushCorner
        else -> glassBlend(mini.radius, plushCorner, glassRamp(t / 0.24f))
    }
    return GlassBox(
        left = cx - w * 0.5f,
        top = cy - h * 0.5f,
        width = w,
        height = h,
        radius = baseR.coerceIn(0f, maxR)
    )
}

/**
 * Computes synchronized shell + cover geometry + refractive Liquid Glass cross-fade & blur-to-clear
 * text alphas for Mini Player <-> Fullscreen Player transitions ("从哪儿来回哪儿去").
 */
fun computeSynchronizedPlayerFlight(
    mini: GlassBox,
    full: GlassBox,
    miniCover: HeroBounds,
    fullCover: HeroBounds,
    progress: Float,
    density: Float = 1f,
    lyricsMode: Boolean = false
): PlayerFlightFrame {
    val p = progress.coerceIn(0f, 1f)
    val shell = computePlayerMorphBounds(mini, full, p, density)

    val cover = when {
        p <= 0.0005f -> miniCover
        p >= 0.9965f -> fullCover
        lyricsMode -> {
            // Fast-lead ease-out arrival for the 42dp Lyrics top header cover so it lands
            // briskly in lockstep with (never lagging behind) the appearing Lyrics header & text!
            val t = 1f + (p - 1f) * glassRamp((abs(1f - p) - 0.0035f) / 0.022f)
            val inv = (1f - t).coerceIn(0f, 1f)
            val lead = (1f - inv * inv).coerceIn(0f, 1f)
            val side = glassBlend(miniCover.width, fullCover.width, lead)
                .coerceIn(1f, min(shell.width, shell.height).coerceAtLeast(1f))
            val idealLeft = glassBlend(miniCover.left, fullCover.left, lead)
            val idealTop = glassBlend(miniCover.top, fullCover.top, lead)
            val maxLeft = (shell.left + shell.width - side).coerceAtLeast(shell.left)
            val maxTop = (shell.top + shell.height - side).coerceAtLeast(shell.top)
            HeroBounds(
                left = idealLeft.coerceIn(shell.left, maxLeft),
                top = idealTop.coerceIn(shell.top, maxTop),
                width = side,
                height = side
            )
        }
        else -> {
            val t = 1f + (p - 1f) * glassRamp((abs(1f - p) - 0.0035f) / 0.022f)
            val u = (t + 0.14f * t * (1f - t)).coerceIn(0f, 1.02f)
            val v = (t + 0.14f * t * (1f - t)).coerceIn(0f, 1.02f)
            val sizeT = (u + v) * 0.5f
            val side = glassBlend(miniCover.width, fullCover.width, sizeT)
                .coerceIn(1f, min(shell.width, shell.height).coerceAtLeast(1f))

            val startRelLeft = miniCover.left - mini.left
            val startRelTop = miniCover.top - mini.top
            val endRelLeft = fullCover.left - full.left
            val endRelTop = fullCover.top - full.top

            val relLeft = glassBlend(startRelLeft, endRelLeft, u)
                .coerceIn(0f, (shell.width - side).coerceAtLeast(0f))
            val relTop = glassBlend(startRelTop, endRelTop, v)
                .coerceIn(0f, (shell.height - side).coerceAtLeast(0f))

            HeroBounds(
                left = shell.left + relLeft,
                top = shell.top + relTop,
                width = side,
                height = side
            )
        }
    }

    // Dark player background progressively yields to real Kyant Liquid Glass as user pulls toward mini capsule
    val playerSurfaceAlpha = glassRamp((p - 0.14f) / 0.48f)
    // Liquid Glass morphing card holds the capsule material smoothly from pull-down all the way into rest
    val liquidGlassShellAlpha = (1f - glassRamp((p - 0.62f) / 0.34f)).coerceIn(0f, 1f)
    // Real mini capsule hands off cleanly at the final landing with matching Liquid Glass material
    val miniCapsuleAlpha = (1f - glassRamp((p - 0.01f) / 0.14f)).coerceIn(0f, 1f)
    // Mini lyric text emerges gently from soft glass blur into sharp focus as card settles
    val textBlurT = glassRamp((p - 0.005f) / 0.24f)
    val miniTextBlurDp = (textBlurT * 6.5f).coerceIn(0f, 6.5f)
    val miniTextAlpha = (1f - glassRamp((p - 0.015f) / 0.22f)).coerceIn(0f, 1f)

    return PlayerFlightFrame(
        shell = shell,
        cover = cover,
        playerSurfaceAlpha = playerSurfaceAlpha,
        liquidGlassShellAlpha = liquidGlassShellAlpha,
        miniCapsuleAlpha = miniCapsuleAlpha,
        miniTextBlurDp = miniTextBlurDp,
        miniTextAlpha = miniTextAlpha
    )
}

/**
 * Pure translucent surface cross-fade alpha for light panels (Comments / Queue) expanding from
 * dark surfaces (ApplePlayerScreen) so there is zero harsh white <-> dark flash at origin.
 */
fun computeTranslucentOriginAlpha(progress: Float): Float =
    glassRamp(((progress.coerceIn(0f, 1f)) - 0.03f) / 0.40f)

/**
 * Computes the local-space corner radius (in px) for a GPU-scaled shared-element cover so its
 * visual corner shape morphs continuously (e.g. 50% circular mini cover <-> 22dp rounded square)
 * without ever snapping or distorting under graphicsLayer scaleX/scaleY.
 */
object HeroCoverCornerMath {
    fun localCornerRadiusPx(
        baseSidePx: Float,
        startRadiusRatio: Float,
        endCornerPx: Float,
        progress: Float
    ): Float {
        if (baseSidePx <= 1f) return 0f
        val t = glassRamp(progress.coerceIn(0f, 1f))
        val endRatio = (endCornerPx / baseSidePx).coerceIn(0f, 0.5f)
        val curRatio = startRadiusRatio + (endRatio - startRadiusRatio) * t
        return (curRatio * baseSidePx).coerceIn(0f, baseSidePx * 0.5f)
    }
}

/**
 * Nonlinear spring-arc bounds for Search/Settings panel flights matching both endpoints
 * with zero residual subpixel jump at rest.
 */
fun computeToolFlightBounds(
    button: GlassBox,
    panel: GlassBox,
    progress: Float,
    density: Float = 1f
): GlassBox {
    if (progress <= 0f) return button
    if (abs(1f - progress) <= 0.0035f) return panel
    val t = 1f + (progress - 1f) * glassRamp((abs(1f - progress) - 0.0035f) / 0.0195f)
    val u = t + 0.32f * t * (1f - t)
    val v = t * t * (1.55f - 0.55f * t)
    val bend = t * (1f - t)
    val w = glassBlend(button.width, panel.width, u).coerceAtLeast(1f)
    val h = glassBlend(button.height, panel.height, v).coerceAtLeast(1f)
    val x = glassBlend(button.cx, panel.cx, u) - 18f * density * bend
    val y = glassBlend(button.cy, panel.cy, v) + 54f * density * bend
    val r = glassBlend(button.radius, panel.radius, glassRamp((t - 0.46f) / 0.54f)) +
        15f * density * sin(PI.toFloat() * t)
    return GlassBox(x - w / 2f, y - h / 2f, w, h, r.coerceIn(0f, min(w, h) / 2f))
}

/**
 * Direct symmetric 4-edge card-to-sheet nonlinear morph bounds ("从哪儿来回哪儿去"):
 * Unlike [computeToolFlightBounds] (which adds a downward hook for small corner buttons),
 * this expands all four edges smoothly from the exact hero card rect to the full target rect
 * and returns along the identical path with zero detour, zero flash, and zero endpoint snap.
 */
fun computeCardExpandBounds(
    card: GlassBox,
    target: GlassBox,
    progress: Float
): GlassBox {
    if (progress <= 0.0005f) return card
    if (progress >= 0.9965f) return target
    val p = progress.coerceIn(0f, 1.015f)
    val t = 1f + (p - 1f) * glassRamp((abs(1f - p) - 0.0035f) / 0.022f)
    val u = (t + 0.10f * t * (1f - t)).coerceIn(0f, 1.015f)
    val v = (t + 0.06f * t * (1f - t)).coerceIn(0f, 1.015f)
    val left = glassBlend(card.left, target.left, u)
    val right = glassBlend(card.left + card.width, target.left + target.width, u)
    val top = glassBlend(card.top, target.top, v)
    val bottom = glassBlend(card.top + card.height, target.top + target.height, v)
    val w = (right - left).coerceAtLeast(1f)
    val h = (bottom - top).coerceAtLeast(1f)
    val r = glassBlend(card.radius, target.radius, glassRamp((t - 0.18f) / 0.82f))
        .coerceIn(0f, min(w, h) * 0.5f)
    return GlassBox(left = left, top = top, width = w, height = h, radius = r)
}

/**
 * Maps fullscreen-player collapse progress (`1f` = resting fullscreen -> `0f` = mini player)
 * to a simultaneous, smooth 3D Y-axis unflip angle (`startFlipDeg` -> `0°`) across the upper
 * 68% of the descent so pulling down or dismissing rotates back to the front artwork in one
 * continuous motion with zero sequential pause or stutter.
 */
fun computeCollapseFlipDeg(
    startFlipDeg: Float,
    flightProgress: Float
): Float {
    if (startFlipDeg <= 0.5f) return 0f
    val p = flightProgress.coerceIn(0f, 1f)
    val rawU = ((1f - p) / 0.68f).coerceIn(0f, 1f)
    val easedU = rawU * rawU * (3f - 2f * rawU)
    return (startFlipDeg * (1f - easedU)).coerceAtLeast(0f)
}

/**
 * Spatial tuck-into-capsule progress for player sub-controls (top bar, title/lyric, progress bar,
 * transport buttons, and utility icons) when pulling down / collapsing into the bottom mini capsule.
 */
data class CapsuleTuckTransform(
    val pull: Float,
    val alpha: Float
)

fun computeCapsuleTuck(
    flightProgress: Float,
    tuckEnd: Float = 0.14f,
    fadeStart: Float = 0.18f,
    fadeEnd: Float = 0.80f
): CapsuleTuckTransform {
    val p = flightProgress.coerceIn(0f, 1f)
    val conv = glassRamp((p - tuckEnd) / (1f - tuckEnd).coerceAtLeast(0.01f))
    val pull = (1f - conv).coerceIn(0f, 1f)
    val alpha = glassRamp((p - fadeStart) / (fadeEnd - fadeStart).coerceAtLeast(0.01f))
    return CapsuleTuckTransform(pull = pull, alpha = alpha)
}

/**
 * Shared-element flight state for the active lyric line gliding between the fullscreen Lyrics page
 * (24sp pure white, left-aligned) and the bottom Liquid Glass Mini Capsule (12sp dark ink, centered).
 */
data class LyricsMiniFlightFrame(
    val left: Float,
    val centerY: Float,
    val scale: Float,
    val whiteColorBlend: Float,
    val flyingAlpha: Float,
    val miniTextAlpha: Float
)

fun computeLyricsMiniFlight(
    miniLyric: HeroBounds,
    fullLyricLeft: Float,
    fullLyricCenterY: Float,
    measuredFullWidthPx: Float,
    progress: Float
): LyricsMiniFlightFrame {
    val p = progress.coerceIn(0f, 1f)
    val t = glassRamp(p)
    val fullW = measuredFullWidthPx.coerceAtLeast(1f)
    val scaledAtMiniW = fullW * 0.50f
    // Short lyrics land dead-center inside miniLyric; long lyrics align flush-left with the ellipsized ticker!
    val startLeft = miniLyric.left + ((miniLyric.width - scaledAtMiniW) * 0.5f).coerceAtLeast(0f)
    val startCy = miniLyric.top + miniLyric.height * 0.5f

    val u = (t + 0.08f * t * (1f - t)).coerceIn(0f, 1f)
    val v = (t + 0.04f * t * (1f - t)).coerceIn(0f, 1f)
    val left = glassBlend(startLeft, fullLyricLeft, u)
    val cy = glassBlend(startCy, fullLyricCenterY, v)

    // Smooth enlargement 0.50 (12sp) <-> 1.00 (24sp)
    val scale = glassBlend(0.50f, 1.00f, t)
    // Luminance-matched color shift matching dark player <-> bright frosted white mini capsule
    val whiteBlend = glassRamp((p - 0.22f) / 0.46f)
    // Crisp zero-ghosting handoff right at the mini capsule resting state
    val handoff = glassRamp(p / 0.055f)

    return LyricsMiniFlightFrame(
        left = left,
        centerY = cy,
        scale = scale,
        whiteColorBlend = whiteBlend,
        flyingAlpha = handoff,
        miniTextAlpha = 1f - handoff
    )
}
