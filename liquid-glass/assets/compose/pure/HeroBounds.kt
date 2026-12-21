package liquidglass.pure

data class HeroBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val isValid: Boolean get() = width > 1f && height > 1f
    val centerX: Float get() = left + width * 0.5f
    val centerY: Float get() = top + height * 0.5f
}

/**
 * Pure quadratic-Bezier curved arc interpolation for shared-element hero cover flights
 * ("从哪儿来到哪儿去"): lifting smoothly along an organic nonlinear curve instead of a stiff linear line.
 */
object HeroArcMath {
    fun interpolate(
        from: HeroBounds,
        to: HeroBounds,
        progress: Float,
        arcLiftPx: Float
    ): HeroBounds {
        val t = progress.coerceIn(0f, 1f)
        val inv = 1f - t
        val w = from.width + (to.width - from.width) * t
        val h = from.height + (to.height - from.height) * t

        // Quadratic Bezier control point for the cover center (lifts gently along the arc)
        val ctrlX = (from.centerX + to.centerX) * 0.5f
        val ctrlY = minOf(from.centerY, to.centerY) - arcLiftPx

        val cx = inv * inv * from.centerX + 2f * inv * t * ctrlX + t * t * to.centerX
        val cy = inv * inv * from.centerY + 2f * inv * t * ctrlY + t * t * to.centerY

        return HeroBounds(
            left = cx - w * 0.5f,
            top = cy - h * 0.5f,
            width = w,
            height = h
        )
    }
}
