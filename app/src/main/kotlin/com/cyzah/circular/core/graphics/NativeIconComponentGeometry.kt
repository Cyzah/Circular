package com.cyzah.circular.core.graphics

import android.graphics.RectF
import com.cyzah.circular.core.graphics.geometry.DuoLayout
import com.cyzah.circular.core.graphics.geometry.EqualRingGeometry
import com.cyzah.circular.core.graphics.geometry.IconGeometry
import com.cyzah.circular.core.graphics.geometry.RingGapPolicy
import com.cyzah.circular.core.graphics.geometry.StackedRingGeometry
import com.cyzah.circular.core.network.IconState
import kotlin.math.max

/** Visible component bounds in the same 120-unit frame used by [IconPainter]. */
internal object NativeIconComponentGeometry {
    internal class EndpointFrame {
        var originX = 0f
        var originY = 0f
        var unitX = 0f
        var unitY = 0f
        var projected = false
    }

    /** Selects one painter frame for every component at the closed endpoint. */
    fun endpointFrame(
        widthPx: Int, heightPx: Int, unit: Float,
        projected: Boolean, projectedX: Float, projectedY: Float,
        projectedUnitX: Float, projectedUnitY: Float, out: EndpointFrame
    ): Boolean {
        if (projected) {
            if (!projectedX.isFinite() || !projectedY.isFinite()
                || !projectedUnitX.isFinite() || projectedUnitX <= 0f
                || !projectedUnitY.isFinite() || projectedUnitY <= 0f
            ) return false
            out.originX = projectedX
            out.originY = projectedY
            out.unitX = projectedUnitX
            out.unitY = projectedUnitY
            out.projected = true
            return true
        }
        if (widthPx <= 0 || heightPx <= 0 || !unit.isFinite() || unit <= 0f) return false
        out.originX = (widthPx - unit * 120f) / 2f
        out.originY = (heightPx - unit * 120f) / 2f
        out.unitX = unit
        out.unitY = unit
        out.projected = false
        return true
    }

    /** Scales the centered 120-unit icon frame to the configured size even when the host slot is shorter. */
    fun iconUnit(requestedPx: Float, widthPx: Int, heightPx: Int): Float {
        if (!requestedPx.isFinite() || requestedPx <= 0f || widthPx <= 0 || heightPx <= 0) return 0f
        return requestedPx / 120f
    }

    /** Maps painter-frame bounds into the drawable frame inside a padded View. */
    fun mapToViewBounds(
        iconBounds: RectF,
        unit: Float,
        insetLeft: Float,
        insetTop: Float,
        out: RectF
    ): Boolean {
        val left = iconBounds.left
        val top = iconBounds.top
        val right = iconBounds.right
        val bottom = iconBounds.bottom
        if (!finiteRect(iconBounds) || !unit.isFinite() || unit <= 0f
            || !insetLeft.isFinite() || insetLeft < 0f
            || !insetTop.isFinite() || insetTop < 0f
        ) {
            out.setEmpty()
            return false
        }

        val mappedLeft = insetLeft + left * unit
        val mappedTop = insetTop + top * unit
        val mappedRight = insetLeft + right * unit
        val mappedBottom = insetTop + bottom * unit
        if (!mappedLeft.isFinite() || !mappedTop.isFinite() || !mappedRight.isFinite()
            || !mappedBottom.isFinite() || mappedRight <= mappedLeft || mappedBottom <= mappedTop
        ) {
            out.setEmpty()
            return false
        }
        out.set(mappedLeft, mappedTop, mappedRight, mappedBottom)
        return true
    }

    fun wifiBounds(painter: IconPainter, state: IconState, out: RectF): Boolean = with(painter) {
        out.setEmpty()
        val glyph = wifiGlyphs.bounds()
        if (!state.showWifi() || glyph.isEmpty || !finiteRect(glyph)) return@with false

        val centreX: Float
        val centreY: Float
        val scale: Float
        when {
            stackedRingDual -> {
                centreX = ring.centerX() + contentX(1)
                centreY = ring.centerY() + StackedRingGeometry.WIFI_DY + contentY(1)
                scale = wifiScale
            }
            equalRingDual -> {
                centreX = ring.centerX()
                centreY = if (showPercent) EqualRingGeometry.wifiEyebrowY(ring.centerY()) else ring.centerY()
                scale = wifiScale
            }
            capsuleDual -> {
                centreX = capsuleTextX(state)
                centreY = 60f + contentY(1)
                scale = capsuleWifiScale(state)
            }
            duoRenderer.enabled() -> {
                centreX = 60f + contentX(1)
                centreY = DuoLayout.wifiCentreY() + contentY(1)
                scale = wifiScale
            }
            swapContents -> {
                prepareNetworkHeader(state)
                centreX = 60f + contentX(0)
                centreY = headerY - (if (state.iconDualSim()) 2f else 0f) + contentY(0)
                scale = headerWifiScale
            }
            else -> {
                val wifiY = if (state.iconDualSim())
                    RingGapPolicy.wifiCentreY(currentDualStyle(), showPercent, normalWifiY())
                else normalWifiY()
                centreX = 60f + contentX(1)
                centreY = wifiY + contentY(1)
                scale = wifiScale
            }
        }
        if (!scale.isFinite() || scale <= 0f || !centreX.isFinite() || !centreY.isFinite()) return@with false
        out.set(
            centreX + (glyph.left - glyph.centerX()) * scale,
            centreY + (glyph.top - glyph.centerY()) * scale,
            centreX + (glyph.right - glyph.centerX()) * scale,
            centreY + (glyph.bottom - glyph.centerY()) * scale
        )
        finiteRect(out)
    }

    /** `cardIndex` uses Circular's card order: 0 is slot one, 1 slot two, -1 is both. */
    fun signalBounds(painter: IconPainter, state: IconState, cardIndex: Int, out: RectF): Boolean = with(painter) {
        out.setEmpty()
        if (cardIndex !in -1..1 || (!state.iconDualSim() && cardIndex == 1)) return@with false

        var included = false
        val offsetX = contentX(2)
        val offsetY = contentY(2)
        if (stackedRingDual) {
            val cx = ring.centerX()
            val cy = ring.centerY()
            val layoutDual = state.iconDualSim()
            val blockCx = cx + StackedRingGeometry.signalOffsetX(layoutDual) + offsetX
            val blockCy = cy + StackedRingGeometry.signalOffsetY(layoutDual) + offsetY
            val layout = FloatArray(StackedSignals.ELEMENTS * 4)
            StackedSignals.ringBarLayout(
                layoutDual,
                StackedRingGeometry.BAR_SCALE * signalWeight,
                layout
            )
            val rows = if (layoutDual) StackedSignals.ROWS else 1
            val dataCardRow = if (state.mobileIsSlot0()) 0 else 1
            for (row in 0 until rows) {
                if (layoutDual && cardIndex >= 0 && cardIndex != row) continue
                var rowTop = Float.POSITIVE_INFINITY
                var rowBottom = Float.NEGATIVE_INFINITY
                var widest = 0f
                for (i in 0..<StackedSignals.BARS) {
                    val base = (row * StackedSignals.BARS + i) * 4
                    val w = layout[base + 2]
                    val h = layout[base + 3]
                    if (w <= 0f || h <= 0f) continue
                    val x = blockCx + layout[base]
                    val y = blockCy + layout[base + 1]
                    included = includeInk(
                        out, x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f, included
                    )
                    rowTop = minOf(rowTop, y - h / 2f)
                    rowBottom = maxOf(rowBottom, y + h / 2f)
                    widest = max(widest, max(w, h))
                }
                val cross = if (layoutDual) {
                    if (row == 0) state.card1Cross() else state.card2Cross()
                } else if (state.dualSim() && state.dataOnlyDual) {
                    if (dataCardRow == 0) state.card1Cross() else state.card2Cross()
                } else {
                    state.showMobileCross()
                }
                if (cross && rowTop.isFinite() && rowBottom.isFinite()) {
                    included = includeCross(
                        painter, out, blockCx, (rowTop + rowBottom) / 2f, widest / 2f, included
                    )
                }
            }
            return@with included && finiteRect(out)
        }
        if (equalRingDual) {
            val cx = ring.centerX()
            val cy = ring.centerY()
            val stroke = EqualRingGeometry.signalStroke(signalWeight)
            val radius = EqualRingGeometry.SIGNAL_RADIUS
            val vertical = equalRingVertical
            val singleGap = equalRingRenderer.singleSignalGap()
            val dualGap = equalRingRenderer.dualSignalGap()
            val cardOneEnd = EqualRingGeometry.endSideForRow(0, if (state.mobileIsSlot0()) 0 else 1, equalRingDataCardEnd)
            val cardTwoEnd = !cardOneEnd
            if (!state.iconDualSim()) {
                val bounds = EqualRingGeometry.arcBounds(false, false, cx, cy, stroke, false, singleGap)
                included = includeInk(out, bounds[0], bounds[1], bounds[2], bounds[3], included)
                if (state.showMobileCross()) {
                    val angle = EqualRingGeometry.crossAngle(false, vertical, false)
                    included = includeCross(
                        painter, out,
                        EqualRingGeometry.pointX(cx, radius, angle),
                        EqualRingGeometry.pointY(cy, radius, angle),
                        stroke / 2f, included
                    )
                }
                return@with included && finiteRect(out)
            }
            if (cardIndex == -1 || cardIndex == 0) {
                val bounds = EqualRingGeometry.arcBounds(true, cardOneEnd, cx, cy, stroke, vertical, dualGap)
                included = includeInk(out, bounds[0], bounds[1], bounds[2], bounds[3], included)
                if (state.card1Cross()) {
                    val angle = EqualRingGeometry.crossAngle(true, vertical, cardOneEnd)
                    included = includeCross(
                        painter, out,
                        EqualRingGeometry.pointX(cx, radius, angle),
                        EqualRingGeometry.pointY(cy, radius, angle),
                        stroke / 2f, included
                    )
                }
            }
            if (cardIndex == -1 || cardIndex == 1) {
                val bounds = EqualRingGeometry.arcBounds(true, cardTwoEnd, cx, cy, stroke, vertical, dualGap)
                included = includeInk(out, bounds[0], bounds[1], bounds[2], bounds[3], included)
                if (state.card2Cross()) {
                    val angle = EqualRingGeometry.crossAngle(true, vertical, cardTwoEnd)
                    included = includeCross(
                        painter, out,
                        EqualRingGeometry.pointX(cx, radius, angle),
                        EqualRingGeometry.pointY(cy, radius, angle),
                        stroke / 2f, included
                    )
                }
            }
            return@with included && finiteRect(out)
        }
        if (capsuleDual) {
            if (state.iconDualSim()) {
                for (row in 0..1) {
                    if (cardIndex >= 0 && cardIndex != row) continue
                    val y = capsuleDotY(state, row)
                    val radius = capsuleDotRadius(state)
                    for (dot in 0..<IconPainter.CAPSULE_DOTS) {
                        val x = capsuleDotX(state, row, dot)
                        included = includeInk(out, x - radius, y - radius, x + radius, y + radius, included)
                    }
                    val cross = if (row == 0) state.card1Cross() else state.card2Cross()
                    if (cross) included = includeCross(
                        painter, out, capsuleRowCrossX(painter, state, row), y, radius, included
                    )
                }
            } else {
                val radius = capsuleDotRadius(state)
                val y = capsuleDotY(state, 1)
                for (dot in 0 until IconPainter.CAPSULE_DOTS) {
                    val x = capsuleDotX(state, 1, dot)
                    included = includeInk(out, x - radius, y - radius, x + radius, y + radius, included)
                }
                if (state.showMobileCross()) {
                    included = includeCross(
                        painter, out, capsuleDotX(state, 1, 1), y, radius, included
                    )
                }
            }
            return@with included && finiteRect(out)
        }

        if (duoRenderer.enabled()) {
            val progress = duoWifiProgressValue
            val rowOffsetX = DuoStyleRenderer.contentOffset(contentX(1), contentX(2), progress)
            val rowOffsetY = DuoStyleRenderer.contentOffset(contentY(1), contentY(2), progress)
            if (!state.iconDualSim()) {
                val radius = DuoLayout.singleSignalWidth(progress, signalWeight, duoSingleDotWeight) / 2f
                for (dot in 0..3) {
                    val x = DuoLayout.singleSignalX(dot, progress, signalWeight, duoSingleDotWeight) + rowOffsetX
                    val top = DuoLayout.singleSignalTop(dot, progress, signalWeight, duoSingleDotWeight) + rowOffsetY
                    val bottom = DuoLayout.singleSignalBottom(dot, progress, signalWeight, duoSingleDotWeight) + rowOffsetY
                    included = includeInk(out, x - radius, top - radius, x + radius, bottom + radius, included)
                }
                if (state.showMobileCross()) included = includeCross(
                    painter, out, 60f + rowOffsetX,
                    DuoLayout.singleSignalCrossY(progress, duoSingleDotWeight) + rowOffsetY, radius, included,
                    DuoLayout.singleSignalCrossWeight(progress, signalWeight, duoSingleDotWeight)
                )
                return@with included && finiteRect(out)
            }
            val radius = signalWeight * 4.9f
            for (row in 0..1) {
                if (cardIndex >= 0 && cardIndex != row) continue
                val y = DuoLayout.dotY(row, progress, signalWeight) + rowOffsetY
                for (dot in 0..3) {
                    val x = DuoLayout.dotX(dot, signalWeight) + rowOffsetX
                    included = includeInk(out, x - radius, y - radius, x + radius, y + radius, included)
                }
                val cross = if (row == 0) state.card1Cross() else state.card2Cross()
                if (cross) included = includeCross(painter, out, 60f + rowOffsetX, y, radius, included)
            }
            return@with included && finiteRect(out)
        }

        if (state.iconDualSim() && groupedDots) {
            val radius = weight * 4.9f
            for (dot in 0..3) {
                val card = if (dot < 2) 0 else 1
                if (cardIndex >= 0 && cardIndex != card) continue
                val x = IconGeometry.groupedDotX(dot, motion, weight) + offsetX
                val y = IconGeometry.groupedDotY(dot, weight) + offsetY
                included = includeInk(out, x - radius, y - radius, x + radius, y + radius, included)
            }
            val crossY = (IconGeometry.groupedDotY(0, weight)
                    + IconGeometry.groupedDotY(1, weight)) / 2f + offsetY
            for (card in 0..1) {
                if (cardIndex >= 0 && cardIndex != card) continue
                val cross = if (card == 0) state.card1Cross() else state.card2Cross()
                if (cross) {
                    val first = if (card == 0) 0 else 2
                    val centreX = (IconGeometry.groupedDotX(first, motion, weight)
                            + IconGeometry.groupedDotX(first + 1, motion, weight)) / 2f + offsetX
                    included = includeCross(painter, out, centreX, crossY, radius, included)
                }
            }
            return@with included && finiteRect(out)
        }

        if (state.iconDualSim()) {
            val radius = weight * 4.9f
            if (cardIndex == -1 || cardIndex == 1) {
                for (dot in 0..3) {
                    val x = IconGeometry.outerDotX(dot, weight) + offsetX
                    val y = IconGeometry.outerDotY(dot, weight) + offsetY
                    included = includeInk(out, x - radius, y - radius, x + radius, y + radius, included)
                }
                if (state.card2Cross()) included = includeCross(
                    painter, out, 60f + offsetX, IconGeometry.outerDotY(1, weight) + offsetY, radius, included
                )
            }
            if (cardIndex == -1 || cardIndex == 0) {
                for (dot in 0..2) {
                    val x = IconGeometry.innerDotX(dot, motion, weight) + offsetX
                    val y = IconGeometry.innerDotY(dot, motion, weight) + offsetY
                    included = includeInk(out, x - radius, y - radius, x + radius, y + radius, included)
                }
                if (state.card1Cross()) included = includeCross(
                    painter, out, 60f + offsetX,
                    IconGeometry.innerDotY(1, motion, weight) + offsetY, radius, included
                )
            }
            return@with included && finiteRect(out)
        }

        val radius = signalWeight * 4.9f
        for (dot in 0..3) {
            val x = IconGeometry.singleDotX(dot, signalWeight) + offsetX
            val y = IconGeometry.singleDotY(dot, signalWeight) + offsetY
            included = includeInk(out, x - radius, y - radius, x + radius, y + radius, included)
        }
        if (state.showMobileCross()) included = includeCross(
            painter, out, 60f + offsetX,
            IconGeometry.singleDotY(1, signalWeight) + offsetY, radius, included
        )
        included && finiteRect(out)
    }

    private fun includeCross(
        painter: IconPainter, out: RectF, x: Float, y: Float, glyphRadius: Float, hadBounds: Boolean,
        crossWeight: Float = painter.signalWeight
    ): Boolean {
        val extent = SignalCrossPolicy.ARM + SignalCrossPolicy.STROKE_WIDTH * max(0.01f, crossWeight) / 2f
        val padding = max(glyphRadius, extent)
        return includeInk(out, x - padding, y - padding, x + padding, y + padding, hadBounds)
    }

    private fun includeInk(out: RectF, left: Float, top: Float, right: Float, bottom: Float, hadBounds: Boolean): Boolean {
        if (!left.isFinite() || !top.isFinite() || !right.isFinite() || !bottom.isFinite()
            || right <= left || bottom <= top
        ) return hadBounds
        if (!hadBounds) out.set(left, top, right, bottom) else out.union(left, top, right, bottom)
        return true
    }

    private fun finiteRect(rect: RectF): Boolean = rect.left.isFinite() && rect.top.isFinite()
            && rect.right.isFinite() && rect.bottom.isFinite() && rect.right > rect.left && rect.bottom > rect.top

    private fun capsuleRowCrossX(painter: IconPainter, state: IconState, row: Int): Float =
        painter.capsuleDotX(state, row, 1)
}
