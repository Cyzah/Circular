package com.cyzah.circular.core.graphics.geometry

import com.cyzah.circular.domain.settings.DualStyle
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geometry and fixed proportions for the "等分环" (equal-ring) merged status style.
 *
 * All values use the 120-unit icon frame. The outer battery ring uses the painter's
 * regular circular ring; the signal ring and the centre stack live inside it.
 */
object EqualRingGeometry {
    const val CENTER_X: Float = 60.0f
    const val CENTER_Y: Float = 58.0f

    const val SIGNAL_RADIUS: Float = 39.0f
    /** Signal-ring stroke at signal weight 100% (IconPainter stores 1.2 for 100%). */
    const val SIGNAL_STROKE: Float = 5.8f
    const val SIGNAL_STROKE_REFERENCE: Float = 1.2f

    /** Secondary-card lit strokes stay slightly softer so both cards remain distinguishable. */
    const val SECONDARY_LIT_ALPHA: Float = 0.72f
    const val UNLIT_ALPHA: Float = 0.17f

    /** Centre stack offsets relative to the ring centre. */
    const val WIFI_EYEBROW_DY: Float = -18.5f
    const val TECH_EYEBROW_DY: Float = -17.0f
    const val DIGITS_DY: Float = 9.5f
    /** Maximum width of the centre digits + optional charge bolt. */
    const val READOUT_MAX_WIDTH: Float = 54.0f

    val SINGLE_CENTERS: FloatArray = floatArrayOf(135.0f, 225.0f, 315.0f, 45.0f)
    /** Default half sweep at 14-degree single-card gaps. */
    const val SINGLE_HALF_SPAN: Float = 38.0f
    const val MIN_GAP_DEGREES: Int = 8
    const val MAX_GAP_DEGREES: Int = 30
    const val DEFAULT_SINGLE_GAP_DEGREES: Int = 14
    const val DEFAULT_DUAL_GAP_DEGREES: Int = 15

    /** Dual SIM left/right: left half fills bottom -> top clockwise; right half bottom -> top counter-clockwise. */
    val DUAL_PRIMARY_CENTERS: FloatArray = floatArrayOf(112.5f, 157.5f, 202.5f, 247.5f)
    val DUAL_SECONDARY_CENTERS: FloatArray = floatArrayOf(67.5f, 22.5f, 337.5f, 292.5f)
    /** Dual SIM top/bottom: top four (card one) fill left -> right; bottom four (card two) fill left -> right. */
    val DUAL_VERTICAL_PRIMARY_CENTERS: FloatArray = floatArrayOf(202.5f, 247.5f, 292.5f, 337.5f)
    val DUAL_VERTICAL_SECONDARY_CENTERS: FloatArray = floatArrayOf(157.5f, 112.5f, 67.5f, 22.5f)
    /** Default half sweep at 15-degree dual-card gaps. */
    const val DUAL_HALF_SPAN: Float = 15.0f

    @JvmStatic fun signalStroke(signalWeight: Float): Float {
        return SIGNAL_STROKE * (signalWeight / SIGNAL_STROKE_REFERENCE)
    }

    @JvmStatic fun wifiEyebrowY(centerY: Float): Float {
        return centerY + WIFI_EYEBROW_DY
    }

    @JvmStatic fun techEyebrowY(centerY: Float): Float {
        return centerY + TECH_EYEBROW_DY
    }

    @JvmStatic fun digitsY(centerY: Float): Float {
        return centerY + DIGITS_DY
    }

    /** Horizontal left/right or vertical top/bottom segment centres; `endSide` selects right or bottom. */
    @JvmStatic fun segmentCenters(dual: Boolean, endSide: Boolean, vertical: Boolean = false): FloatArray {
        if (!dual) {
            return SINGLE_CENTERS
        }
        if (vertical) {
            return if (endSide) DUAL_VERTICAL_SECONDARY_CENTERS else DUAL_VERTICAL_PRIMARY_CENTERS
        }
        return if (endSide) DUAL_SECONDARY_CENTERS else DUAL_PRIMARY_CENTERS
    }

    /** Angle of the no-service cross gap for one card: bottom for single, left/right or top/bottom for dual. */
    @JvmStatic fun crossAngle(dual: Boolean, vertical: Boolean, endSide: Boolean): Float {
        if (!dual) {
            return 90.0f
        }
        if (vertical) {
            return if (endSide) 90.0f else 270.0f
        }
        return if (endSide) 0.0f else 180.0f
    }

    /** Maps a physical card row to the ring side it occupies for the chosen data-card layout. */
    @JvmStatic fun endSideForRow(row: Int, dataCardRow: Int, dataCardEnd: Boolean): Boolean {
        return if (row == dataCardRow) dataCardEnd else !dataCardEnd
    }

    @JvmStatic fun clampGapDegrees(gapDegrees: Int): Int {
        return gapDegrees.coerceIn(MIN_GAP_DEGREES, MAX_GAP_DEGREES)
    }

    @JvmStatic fun halfSpan(dual: Boolean, gapDegrees: Float = Float.NaN): Float {
        val gap = if (gapDegrees.isFinite()) {
            gapDegrees.coerceIn(MIN_GAP_DEGREES.toFloat(), MAX_GAP_DEGREES.toFloat())
        } else {
            (if (dual) DEFAULT_DUAL_GAP_DEGREES else DEFAULT_SINGLE_GAP_DEGREES).toFloat()
        }
        return ((if (dual) 45.0f else 90.0f) - gap) / 2.0f
    }

    @JvmStatic fun litCount(level: Int): Int {
        return max(0, min(4, level))
    }

    @JvmStatic fun pointX(centerX: Float, radius: Float, angleDegrees: Float): Float {
        return centerX + radius * cos(Math.toRadians(angleDegrees.toDouble())).toFloat()
    }

    @JvmStatic fun pointY(centerY: Float, radius: Float, angleDegrees: Float): Float {
        return centerY + radius * sin(Math.toRadians(angleDegrees.toDouble())).toFloat()
    }

    /** Radius available inside the signal ring stroke for the centre stack. */
    @JvmStatic fun innerRadius(stroke: Float): Float {
        return SIGNAL_RADIUS - stroke / 2.0f
    }

    /**
     * Bounds of the 4 arcs belonging to one card, including stroke width. Used by
     * [com.cyzah.circular.core.graphics.NativeIconComponentGeometry].
     */
    @JvmStatic fun arcBounds(
        dual: Boolean,
        secondary: Boolean,
        centerX: Float,
        centerY: Float,
        stroke: Float,
        vertical: Boolean = false,
        gapDegrees: Float = Float.NaN
    ): FloatArray {
        val out = FloatArray(4)
        val centers = segmentCenters(dual, secondary, vertical)
        val half = halfSpan(dual, gapDegrees)
        val halfStroke = stroke / 2.0f
        var left = Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        for (center in centers) {
            var angle = center - half
            val end = center + half
            while (angle <= end + 0.001f) {
                val x = pointX(centerX, SIGNAL_RADIUS, angle)
                val y = pointY(centerY, SIGNAL_RADIUS, angle)
                left = min(left, x - halfStroke)
                right = max(right, x + halfStroke)
                top = min(top, y - halfStroke)
                bottom = max(bottom, y + halfStroke)
                angle += 2.0f
            }
        }
        out[0] = left
        out[1] = top
        out[2] = right
        out[3] = bottom
        return out
    }

    /** The centre digits stack needs slightly more room for three digits; shrink size to fit. */
    @JvmStatic fun fitReadoutWidth(startSize: Float, maxWidth: Float, measureAtSize: (Float) -> Float): Float {
        val width = measureAtSize(startSize)
        if (width <= 0.0f || maxWidth <= 0.0f || width <= maxWidth) {
            return startSize
        }
        return startSize * (maxWidth / width)
    }

    @JvmStatic fun chordHalfWidth(centerY: Float, ringY: Float, stroke: Float): Float {
        val dy = max(0.0f, Math.abs(centerY - ringY))
        val inner = innerRadius(stroke)
        if (dy >= inner) return 0.0f
        return sqrt(max(0.0f, inner * inner - dy * dy))
    }

    /** Visible ink of a round cap reaches this far past its arc endpoint. */
    @JvmStatic fun roundCapExtensionDegrees(strokeWidth: Float, radius: Float): Float {
        if (!strokeWidth.isFinite() || !radius.isFinite() || strokeWidth <= 0.0f || radius <= 0.0f) {
            return 0.0f
        }
        val ratio = (strokeWidth / 2.0f) / (2.0f * radius)
        if (!ratio.isFinite() || ratio <= 0.0f || ratio >= 1.0f) return 0.0f
        return Math.toDegrees(2.0 * asin(ratio.toDouble())).toFloat()
    }

    /** Static and animated equal-ring fills must retract the round cap back to the bottom axis. */
    @JvmStatic fun fillStartOffsetDegrees(
        style: DualStyle?,
        topClosed: Boolean,
        strokeWidth: Float,
        radius: Float
    ): Float {
        return if (style == DualStyle.EQUAL_RING && topClosed) {
            roundCapExtensionDegrees(strokeWidth, radius)
        } else {
            0.0f
        }
    }
}
