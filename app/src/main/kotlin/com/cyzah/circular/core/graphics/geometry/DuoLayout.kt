package com.cyzah.circular.core.graphics.geometry

import com.cyzah.circular.core.graphics.BatteryHeader
import com.cyzah.circular.core.graphics.animation.Motion
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object DuoLayout {
    private const val DEFAULT_WEIGHT = 1.2f
    private const val DOT_EDGE_GAP = 4.4f
    private const val ROW_WIDTH = 84.0f
    private const val RING_CENTRE_X = 60.0f
    private const val CENTRE_ROWS_Y = 58.0f
    private const val DOCKED_ROWS_Y = 95.5f
    private val SIGNAL_OFFSET_Y = -1.0f

    @JvmStatic @JvmOverloads
    fun dotX(dot: Int, weightScale: Float = DEFAULT_WEIGHT): Float {
        return SignalSpacing.rowCentre(
            dot,
            4,
            RING_CENTRE_X,
            weightScale,
            DOT_EDGE_GAP,
            ROW_WIDTH
        )
    }

    @JvmStatic @JvmOverloads
    fun dotY(row: Int, wifiProgress: Float, weightScale: Float = DEFAULT_WEIGHT): Float {
        val safeRow = max(0, min(1, row))
        val progress = clamp(wifiProgress)
        val centreRow = SignalSpacing.pairCentre(
            safeRow,
            CENTRE_ROWS_Y,
            weightScale,
            DOT_EDGE_GAP
        )
        val dockedRow = SignalSpacing.pairCentre(
            safeRow,
            DOCKED_ROWS_Y,
            weightScale,
            DOT_EDGE_GAP
        )
        return (centreRow + ((dockedRow - centreRow) * progress)
                + SIGNAL_OFFSET_Y)
    }

    @JvmStatic fun singleSignalX(index: Int, weightScale: Float): Float =
        IconGeometry.singleBarX(index, weightScale)

    @JvmStatic fun singleSignalWidth(weightScale: Float): Float =
        IconGeometry.singleBarWidth(weightScale)

    @JvmStatic fun singleSignalX(
        index: Int, wifiProgress: Float, weightScale: Float, dotWeightScale: Float
    ): Float = Motion.mix(
        IconGeometry.singleBarX(index, weightScale),
        IconGeometry.singleDotX(index, singleDotWeight(dotWeightScale)), clamp(wifiProgress)
    )

    @JvmStatic fun singleSignalWidth(wifiProgress: Float, weightScale: Float, dotWeightScale: Float): Float =
        Motion.mix(IconGeometry.singleBarWidth(weightScale),
            2f * SignalSpacing.radius(singleDotWeight(dotWeightScale)), clamp(wifiProgress))

    @JvmStatic @JvmOverloads
    fun singleSignalTop(
        index: Int, wifiProgress: Float, weightScale: Float, dotWeightScale: Float = DEFAULT_WEIGHT
    ): Float {
        val top = wifiCentreY() + IconGeometry.singleBarTop(index, weightScale) -
                IconGeometry.singleBarCentreY(weightScale)
        return Motion.mix(top, IconGeometry.singleDotY(index, singleDotWeight(dotWeightScale)), clamp(wifiProgress))
    }

    @JvmStatic fun singleSignalBottom(wifiProgress: Float, weightScale: Float): Float =
        singleSignalBottom(1, wifiProgress, weightScale, DEFAULT_WEIGHT)

    @JvmStatic fun singleSignalBottom(
        index: Int, wifiProgress: Float, weightScale: Float, dotWeightScale: Float
    ): Float {
        val bottom = wifiCentreY() + IconGeometry.singleBarBottom(weightScale) -
                IconGeometry.singleBarCentreY(weightScale)
        return Motion.mix(bottom, IconGeometry.singleDotY(index, singleDotWeight(dotWeightScale)), clamp(wifiProgress))
    }

    @JvmStatic fun singleSignalCrossY(wifiProgress: Float, dotWeightScale: Float): Float =
        Motion.mix(wifiCentreY(), IconGeometry.singleDotY(1, singleDotWeight(dotWeightScale)), clamp(wifiProgress))

    @JvmStatic fun singleSignalCrossWeight(wifiProgress: Float, weightScale: Float, dotWeightScale: Float): Float =
        Motion.mix(weightScale, singleDotWeight(dotWeightScale), clamp(wifiProgress))

    /** The lower ring cap must clear the whole moving round-capped stroke. */
    @JvmStatic fun singleSignalHalfAngle(
        wifiProgress: Float, ringWeightScale: Float, weightScale: Float, dotWeightScale: Float
    ): Float {
        val progress = clamp(wifiProgress)
        val capRadius = 3.75f * max(.01f, ringWeightScale) + 1f
        val startClearance = singleSignalWidth(0f, weightScale, dotWeightScale) / 2f + capRadius
        val endClearance = singleSignalWidth(1f, weightScale, dotWeightScale) / 2f + capRadius
        val clearance = Motion.mix(startClearance, endClearance, progress)
        var angle = 0f
        for (index in 0..3) {
            val startX = abs(singleSignalX(index, 0f, weightScale, dotWeightScale) - RING_CENTRE_X)
            val endX = abs(singleSignalX(index, 1f, weightScale, dotWeightScale) - RING_CENTRE_X)
            val startTop = singleSignalTop(index, 0f, weightScale, dotWeightScale) - CENTRE_ROWS_Y
            val startBottom = singleSignalBottom(index, 0f, weightScale, dotWeightScale) - CENTRE_ROWS_Y
            val endY = singleSignalBottom(index, 1f, weightScale, dotWeightScale) - CENTRE_ROWS_Y
            val x = Motion.mix(startX, endX, progress)
            val top = Motion.mix(startTop, endY, progress)
            val bottom = Motion.mix(startBottom, endY, progress)
            angle = max(angle, movingCapHalfAngle(startX, startTop, endX, endY, startClearance, endClearance, progress))
            angle = max(angle, movingCapHalfAngle(startX, startBottom, endX, endY, startClearance, endClearance, progress))
            if (bottom >= 0f && top <= 50f && x - clearance <= 50f) {
                val start = max(asin(max(0f, (x - clearance) / 50f)),
                    acos(min(1f, bottom / 50f)))
                val end = min(asin(min(1f, (x + clearance) / 50f)),
                    acos(max(0f, top / 50f)))
                if (end >= start) angle = max(angle, end)
            }
        }
        return Math.toDegrees(angle.toDouble()).toFloat()
    }

    private fun movingCapHalfAngle(
        startX: Float, startY: Float, endX: Float, endY: Float,
        startClearance: Float, endClearance: Float, progress: Float
    ): Float {
        val dx = endX - startX
        val dy = endY - startY
        val dr = endClearance - startClearance
        val available = 50f - startClearance
        val a = dx * dx + dy * dy - dr * dr
        val b = 2f * (startX * dx + startY * dy + available * dr)
        val c = startX * startX + startY * startY - available * available
        val discriminant = b * b - 4f * a * c
        if (abs(a) > .0001f && discriminant >= 0f) {
            val contact = (-b + sqrt(discriminant)) / (2f * a)
            if (contact > 0f && contact <= 1f && progress < contact) {
                val contactAngle = atan2(Motion.mix(startX, endX, contact), Motion.mix(startY, endY, contact))
                if (contactAngle <= Math.PI.toFloat() / 2f) {
                    val t = progress / contact
                    // Anticipate radial contact so the opening never jumps to its tangent angle.
                    return contactAngle * t * t * (3f - 2f * t)
                }
            }
        }
        return capDiscHalfAngle(Motion.mix(startX, endX, progress), Motion.mix(startY, endY, progress),
            Motion.mix(startClearance, endClearance, progress))
    }

    private fun capDiscHalfAngle(x: Float, y: Float, clearance: Float): Float {
        val distance = sqrt(x * x + y * y)
        if (distance + clearance < 50f || distance > 50f + clearance) return 0f
        if (clearance >= 50f + distance) return (Math.PI / 2).toFloat()
        val centre = atan2(x, y)
        val half = acos(((2500f + distance * distance - clearance * clearance) /
                (100f * distance)).coerceIn(-1f, 1f))
        val side = (Math.PI / 2).toFloat()
        return if (centre - half > side) 0f else min(side, centre + half)
    }

    private fun singleDotWeight(weightScale: Float): Float =
        if (weightScale.isFinite() && weightScale > 0f) weightScale else DEFAULT_WEIGHT

    @JvmStatic fun wifiAlpha(wifiProgress: Float): Float {
        return clamp(wifiProgress)
    }

    @JvmStatic fun technologyAlpha(wifiProgress: Float): Float {
        return 1.0f - clamp(wifiProgress)
    }

    @JvmStatic fun technologyAlpha(wifiProgress: Float, dataEnabled: Boolean): Float {
        return if (dataEnabled) technologyAlpha(wifiProgress) else 0.0f
    }

    @JvmStatic fun batteryMovesBelow(wifiConnected: Boolean, dataEnabled: Boolean): Boolean {
        return !wifiConnected && !dataEnabled
    }

    @JvmStatic fun dotAlpha(available: Boolean, level: Int, dot: Int): Int {
        return if (available && dot < max(0, min(4, level))) 255 else 48
    }

    @JvmStatic fun batteryCentreY(): Float {
        return 14.0f
    }

    @JvmStatic fun batteryCentreY(below: Boolean): Float {
        return if (below) 102.0f else batteryCentreY()
    }

    @JvmStatic fun wifiCentreY(): Float {
        return 55.0f
    }

    @JvmStatic fun wifiCentreX(): Float {
        return RING_CENTRE_X
    }

    @JvmStatic fun technologyBaseline(): Float {
        return 112.0f
    }

    @JvmStatic fun fitBatteryReadout(measuredWidth: Float, measuredHeight: Float, maxWidth: Float): Float {
        return BatteryHeader.fit(measuredWidth, measuredHeight, maxWidth, 44.0f)
    }

    @JvmStatic fun batteryReadoutWidth(digitsWidth: Float, charging: Boolean): Float {
        return digitsWidth
    }

    @JvmStatic fun showBatteryDigits(showPercent: Boolean, batteryKnown: Boolean): Boolean {
        return showPercent && batteryKnown
    }

    @JvmStatic fun gapHalfAngle(contentWidth: Float, weightScale: Float): Float {
        return BatteryHeader.halfGap(max(0.0f, contentWidth), weightScale)
    }

    /** The bottom opening when the DUO signal row is fully docked below the ring.  */
    @JvmStatic fun dockedSignalHalfAngle(weightScale: Float): Float {
        val safeWeight = if (java.lang.Float.isFinite(weightScale))
            max(0.01f, weightScale)
        else
            DEFAULT_WEIGHT
        val radius = SignalSpacing.radius(safeWeight)
        val signalWidth = (dotX(3, safeWeight) + radius) - (dotX(0, safeWeight) - radius)
        return gapHalfAngle(bottomContentWidth(0.0f, signalWidth, 1.0f), safeWeight)
    }

    @JvmStatic fun bottomContentWidth(technologyWidth: Float, dockedSignalsWidth: Float, wifiProgress: Float): Float {
        val technologyBase = technologyWidth + 9.0f
        val dockedBase = dockedSignalsWidth + 9.0f
        return technologyBase + ((dockedBase - technologyBase) * clamp(wifiProgress))
    }

    @JvmStatic fun sideArcSweep(topHalfAngle: Float, bottomHalfAngle: Float): Float {
        return max(0.0f, 180.0f - topHalfAngle - bottomHalfAngle)
    }

    private fun clamp(value: Float): Float {
        return if (java.lang.Float.isFinite(value)) max(0.0f, min(1.0f, value)) else 0.0f
    }
}
