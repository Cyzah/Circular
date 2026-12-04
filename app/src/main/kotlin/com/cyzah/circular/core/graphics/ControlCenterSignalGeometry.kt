package com.cyzah.circular.core.graphics

/** View-box geometry for the single-card control-center signal artwork. */
object ControlCenterSignalGeometry {
    const val WIDTH: Float = 64.6f
    const val HEIGHT: Float = 42.03f
    const val STROKE_WIDTH: Float = 10.5f

    private const val BAR_COUNT = 4
    private const val LINE_BOTTOM = 36.78f
    private val BAR_CENTERS_X = floatArrayOf(5.25f, 23.28f, 41.32f, 59.35f)
    private val LINE_TOPS = floatArrayOf(28.27f, 21.53f, 13.53f, 5.25f)
    private val visibleBottom = LINE_BOTTOM + STROKE_WIDTH / 2.0f

    /** Horizontal line center in the SVG view box. */
    @JvmStatic fun barCenterX(index: Int): Float = BAR_CENTERS_X[index.coerceIn(0, BAR_COUNT - 1)]

    /** Top edge including the round stroke cap. */
    @JvmStatic fun barTop(index: Int): Float =
        LINE_TOPS[index.coerceIn(0, BAR_COUNT - 1)] - STROKE_WIDTH / 2.0f

    /** Full visible height, including both round stroke caps. */
    @JvmStatic fun barHeight(index: Int): Float = visibleBottom - barTop(index)

    /** Whether a round-capped bar remains visible beside the single-card no-service cross. */
    @JvmStatic fun shouldDrawBar(index: Int, crossVisible: Boolean, crossWeight: Float): Boolean {
        if (!crossVisible) return true
        val centerX = WIDTH / 2.0f
        val centerY = HEIGHT / 2.0f
        val radius = STROKE_WIDTH / 2.0f
        return !SignalCrossPolicy.coversBar(
            barCenterX(index), barTop(index), visibleBottom,
            centerX, centerY, radius, crossWeight
        )
    }
}
