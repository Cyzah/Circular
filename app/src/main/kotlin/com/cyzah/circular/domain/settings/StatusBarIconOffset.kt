package com.cyzah.circular.domain.settings

/** Half-physical-pixel steps for the collapsed status-bar merged icon position. */
class StatusBarIconOffset(xHalfPx: Int, yHalfPx: Int) {
    @JvmField val xHalfPx: Int = clampHalfSteps(xHalfPx)
    @JvmField val yHalfPx: Int = clampHalfSteps(yHalfPx)

    fun xPx(): Float = xHalfPx * 0.5f

    fun yPx(): Float = yHalfPx * 0.5f

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StatusBarIconOffset) return false
        return xHalfPx == other.xHalfPx && yHalfPx == other.yHalfPx
    }

    override fun hashCode(): Int {
        return 31 * xHalfPx + yHalfPx
    }

    companion object {
        const val MIN_HALF_STEPS: Int = -48
        const val MAX_HALF_STEPS: Int = 48
        @JvmField val DEFAULT: StatusBarIconOffset = StatusBarIconOffset(0, 0)

        @JvmStatic fun clampHalfSteps(value: Int): Int = value.coerceIn(MIN_HALF_STEPS, MAX_HALF_STEPS)

        /**
         * Integer growth of the status-bar reserved width needed to keep the neighbour
         * gap when the icon shifts toward its sibling side.  The reservation never
         * shrinks: a shift away from the siblings leaves extra space and can never
         * overlap them while the offset fades during the panel animation.
         */
        @JvmStatic fun reservedWidthDelta(halfSteps: Int, rtl: Boolean): Int {
            val clamped = clampHalfSteps(halfSteps)
            return if (rtl)
                maxOf(0, Math.floorDiv(clamped + 1, 2))
            else
                maxOf(0, -Math.floorDiv(clamped, 2))
        }
    }
}
