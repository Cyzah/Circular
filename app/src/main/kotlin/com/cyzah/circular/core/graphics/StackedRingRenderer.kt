package com.cyzah.circular.core.graphics

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import com.cyzah.circular.core.graphics.animation.BatteryTransferPolicy
import com.cyzah.circular.core.graphics.geometry.ChargeGlyphLayout
import com.cyzah.circular.core.graphics.geometry.RingGeometry
import com.cyzah.circular.core.graphics.geometry.StackedRingGeometry
import com.cyzah.circular.core.network.IconState
import com.cyzah.circular.domain.settings.DisplayPolicy
import com.cyzah.circular.domain.settings.DualStyle
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Stacked ring: a complete battery ring cut around the digits and control-center signal bars. */
class StackedRingRenderer {
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val batteryPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val oval = RectF()
    private val rect = RectF()
    private val digitInk = Rect()
    private val layoutScratch = FloatArray(StackedSignals.ELEMENTS * 4)
    private val barRects = FloatArray(StackedSignals.ELEMENTS * 4)
    private val crossX = FloatArray(2)
    private val crossY = FloatArray(2)
    private var crossCount = 0
    private var barCount = 0
    private var dualLayout = true
    private var blockCenterX = 0f
    private var blockCenterY = 0f
    private var transferGapStart = 90f
    private var transferGapWidth = 0f
    private var transferHiddenRanges = FloatArray(0)

    private val hiddenSamples = BooleanArray(SAMPLE_COUNT)
    private var visibleStarts = FloatArray(12)
    private var visibleEnds = FloatArray(12)
    private var visibleCount = 0
    private var fillStart = 90f
    private var fillInterval = 0
    private var totalVisible = 0f

    private val outlinePath = Path()
    private val pathMeasurePoint = FloatArray(2)
    private var outlinePoints = FloatArray(512)
    private var outlineSize = 0
    private var outlineMinX = 0f
    private var outlineMinY = 0f
    private var outlineMaxX = 0f
    private var outlineMaxY = 0f

    private var cacheValid = false
    private var cCenterX = Float.NaN
    private var cCenterY = Float.NaN
    private var cRadius = Float.NaN
    private var cStroke = Float.NaN
    private var cNarrowStroke = Float.NaN
    private var cClearance = Float.NaN
    private var cSignalWeight = Float.NaN
    private var cTopX = Float.NaN
    private var cTopY = Float.NaN
    private var cCenterOffsetX = Float.NaN
    private var cCenterOffsetY = Float.NaN
    private var cBottomX = Float.NaN
    private var cBottomY = Float.NaN
    private var cFixedActive = false
    private var cFixedHalf = Float.NaN
    private var cDualLayout = false
    private var cBatteryDrawn = false
    private var cCard1Cross = false
    private var cCard2Cross = false
    private var cSingleCross = false
    private var cBattery = -1
    private var cPercentScale = -1
    private var cCharging = false
    private var cShowChargeGlyph = false
    private var cShowPercent = false
    private var cTextScaleX = Float.NaN
    private var cTypeface: Typeface? = null

    private var readoutDigits = ""
    private var readoutTextSize = 0f
    private var readoutLeft = 0f
    private var readoutBaseline = 0f
    private var readoutGlyphHeight = 0f
    private var readoutGlyphLeft = 0f
    private var readoutGlyphTop = 0f
    private var readoutHasGlyph = false

    fun draw(
        canvas: Canvas,
        painter: IconPainter,
        state: IconState,
        batteryTint: Int,
        statusTint: Int,
        mask: Int
    ) {
        val contentVisible = BatteryTransferPolicy.drawsBatteryContent(mask)
        val ringVisible = BatteryTransferPolicy.drawsBatteryRing(mask)
        val signalsDrawn = (mask and IconPainter.Companion.MASK_HIDE_SIGNALS) == 0
        measureReadout(painter, state)
        ensureGeometry(painter, state, contentVisible)

        if (ringVisible && visibleCount > 0) {
            drawRing(canvas, painter, state, batteryTint, statusTint)
        }
        if (signalsDrawn) {
            drawSignals(canvas, painter, state, statusTint)
        }
        if ((mask and IconPainter.Companion.MASK_HIDE_CENTRE) == 0) {
            drawCentre(canvas, painter, state, statusTint, mask)
        }
        if (contentVisible) {
            drawReadout(canvas, painter, batteryTint)
        }
    }

    private fun drawRing(
        canvas: Canvas,
        painter: IconPainter,
        state: IconState,
        batteryTint: Int,
        statusTint: Int
    ) {
        val cx = painter.ring.centerX()
        val cy = painter.ring.centerY()
        val radius = StackedRingGeometry.RING_RADIUS
        val stroke = max(0.1f, StackedRingGeometry.RING_STROKE * painter.weight)
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius)
        trackPaint.style = Paint.Style.STROKE
        trackPaint.strokeCap = Paint.Cap.ROUND
        trackPaint.strokeJoin = Paint.Join.ROUND
        trackPaint.strokeWidth = stroke
        val trackTint = if (state.battery == 0) batteryTint else statusTint
        trackPaint.color = trackTint
        trackPaint.alpha = DisplayPolicy.paintAlpha(trackTint, 48, painter.opacity)
        drawTrack(canvas, trackPaint)
        val battery = max(0, min(100, state.battery))
        if (battery <= 0 || totalVisible <= 0f) return
        batteryPaint.style = Paint.Style.STROKE
        batteryPaint.strokeCap = Paint.Cap.ROUND
        batteryPaint.strokeJoin = Paint.Join.ROUND
        batteryPaint.strokeWidth = stroke
        batteryPaint.color = batteryTint
        batteryPaint.alpha = DisplayPolicy.paintAlpha(batteryTint, 255, painter.opacity)
        if (battery >= 100) {
            drawTrack(canvas, batteryPaint)
            return
        }
        var remaining = totalVisible * battery / 100f
        var index = fillInterval
        var first = true
        var guard = 0
        var pendingStart = 0f
        var pendingSweep = 0f
        var hasPending = false
        while (remaining > 0.001f && guard <= visibleCount + 2) {
            val start = if (first) fillStart else visibleStarts[index]
            val end = visibleEnds[index]
            val available = end - start
            if (available > 0.001f) {
                val sweep = min(available, remaining)
                val normalizedStart = StackedRingGeometry.normalizeDegrees(start)
                if (hasPending && normalizedStart <= 0.001f &&
                    pendingStart + pendingSweep >= 360f - 0.001f
                ) {
                    pendingSweep += sweep
                } else {
                    if (hasPending) drawSweep(canvas, pendingStart, pendingSweep, batteryPaint)
                    pendingStart = normalizedStart
                    pendingSweep = sweep
                    hasPending = true
                }
                remaining -= sweep
            }
            index = (index + 1) % visibleCount
            first = false
            guard++
        }
        if (hasPending) drawSweep(canvas, pendingStart, pendingSweep, batteryPaint)
    }

    /** Draws every visible arc once, merging the two halves that meet at 0°/360° into one continuous stroke. */
    private fun drawTrack(canvas: Canvas, paint: Paint) {
        if (visibleCount <= 0) return
        val last = visibleCount - 1
        val wraps = visibleCount > 1 &&
            visibleStarts[0] <= 0.001f && visibleEnds[last] >= 359.999f
        if (wraps) {
            val sweep = (visibleEnds[last] - visibleStarts[last]) + visibleEnds[0]
            drawSweep(canvas, visibleStarts[last], sweep, paint)
            for (i in 1 until last) {
                drawSweep(canvas, visibleStarts[i], visibleEnds[i] - visibleStarts[i], paint)
            }
        } else {
            for (i in 0..last) drawSweep(canvas, visibleStarts[i], visibleEnds[i] - visibleStarts[i], paint)
        }
    }

    private fun drawSweep(canvas: Canvas, start: Float, sweep: Float, paint: Paint) {
        if (sweep <= 0.001f) return
        if (sweep >= 359.999f) {
            canvas.drawOval(oval, paint)
            return
        }
        canvas.drawArc(oval, StackedRingGeometry.normalizeDegrees(start), sweep, false, paint)
    }

    private fun drawSignals(
        canvas: Canvas,
        painter: IconPainter,
        state: IconState,
        statusTint: Int
    ) {
        val rows = if (dualLayout) StackedSignals.ROWS else 1
        val firstLevel = if (dualLayout) state.card1Bars() else singleBars(state)
        val secondLevel = if (dualLayout) state.card2Bars() else 0
        barPaint.style = Paint.Style.FILL
        barPaint.color = statusTint
        for (row in 0 until rows) {
            val level = if (row == 0) firstLevel else secondLevel
            for (i in 0..<StackedSignals.BARS) {
                val base = (row * StackedSignals.BARS + i) * 4
                val w = barRects[base + 2]
                val h = barRects[base + 3]
                if (w <= 0.001f || h <= 0.001f) continue
                val alpha = if (i < level) 1f else StackedRingGeometry.UNLIT_ALPHA
                barPaint.alpha = DisplayPolicy.paintAlpha(statusTint, (alpha * 255f).roundToInt(), painter.opacity)
                val x = barRects[base]
                val y = barRects[base + 1]
                rect.set(x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f)
                val radius = min(w, h) / 2f
                canvas.drawRoundRect(rect, radius, radius, barPaint)
            }
        }
        for (i in 0 until crossCount) {
            painter.drawSignalCross(canvas, statusTint, crossX[i], crossY[i])
        }
    }

    private fun drawCentre(
        canvas: Canvas,
        painter: IconPainter,
        state: IconState,
        statusTint: Int,
        mask: Int
    ) {
        if (state.showWifi()) {
            if ((mask and IconPainter.Companion.MASK_HIDE_WIFI) != 0) return
            painter.wifiGlyphs.drawCentred(
                canvas,
                statusTint,
                painter.wifiGlyphLevel(state),
                painter.wifiReadoutCentreX(state),
                painter.wifiReadoutCentreY(state),
                painter.wifiReadoutScale(state),
                painter.opacity
            )
            return
        }
        if ((mask and IconPainter.Companion.MASK_HIDE_TECHNOLOGY) != 0) return
        val technology = state.centreTechnology()
        if (technology.isEmpty()) return
        val baseline = painter.centreBaseline(state)
        val x = painter.ring.centerX() + painter.contentX(painter.technologyContentSlot(state))
        painter.technologyText(canvas, technology, x, baseline, statusTint)
    }

    private fun drawReadout(canvas: Canvas, painter: IconPainter, tint: Int) {
        if (readoutDigits.isEmpty() && !readoutHasGlyph) return
        val paint = painter.textPaint
        val savedAlign = paint.textAlign
        val savedSize = paint.textSize
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = readoutTextSize
        try {
            if (readoutDigits.isNotEmpty()) {
                paint.color = tint
                paint.alpha = DisplayPolicy.paintAlpha(tint, 255, painter.opacity)
                canvas.drawText(
                    readoutDigits,
                    readoutLeft + paint.leftPadding(),
                    readoutBaseline,
                    paint
                )
            }
            if (readoutHasGlyph) {
                boltPaint.style = Paint.Style.FILL
                boltPaint.color = tint
                boltPaint.alpha = DisplayPolicy.paintAlpha(tint, 255, painter.opacity)
                ChargingBoltGlyph.draw(
                    canvas, readoutGlyphLeft, readoutGlyphTop, readoutGlyphHeight, boltPaint
                )
            }
        } finally {
            paint.textSize = savedSize
            paint.textAlign = savedAlign
        }
    }

    private fun measureReadout(painter: IconPainter, state: IconState) {
        readoutDigits = ""
        readoutTextSize = 0f
        readoutLeft = 0f
        readoutBaseline = 0f
        readoutGlyphHeight = 0f
        readoutGlyphLeft = 0f
        readoutGlyphTop = 0f
        readoutHasGlyph = false
        if (!painter.showPercent || state.battery < 0) return
        val digits = IconPainter.NUMBERS[min(100, state.battery)]
        val glyph = ChargeBoltPolicy.showBolt(state.charging, painter.showChargeGlyph)
        if (digits.isEmpty() && !glyph) return
        val paint = painter.textPaint
        val savedSize = paint.textSize
        val savedScaleX = paint.textScaleX
        val savedAlign = paint.textAlign
        paint.textAlign = Paint.Align.LEFT
        try {
            val measured = if (digits.isEmpty()) "88" else digits
            var size = max(4f, BatteryHeader.textSize(painter.percentScale))
            paint.textSize = size
            paint.numberBounds(measured, digitInk)
            var digitsWidth = if (digits.isEmpty()) 0f else paint.measureNumber(digits)
            var glyphHeight = if (glyph) ChargeGlyphLayout.glyphHeight(digitInk.height().toFloat()) else 0f
            var total = ChargeGlyphLayout.totalReadoutWidth(digitsWidth, glyphHeight, false)
            var fit = 1f
            if (total > StackedRingGeometry.READOUT_MAX_WIDTH && total > 0f) {
                fit = min(fit, StackedRingGeometry.READOUT_MAX_WIDTH / total)
            }
            if (digitInk.height() > StackedRingGeometry.READOUT_MAX_HEIGHT && digitInk.height() > 0) {
                fit = min(fit, StackedRingGeometry.READOUT_MAX_HEIGHT / digitInk.height())
            }
            if (fit < 0.9999f) {
                size *= fit
                paint.textSize = size
                paint.numberBounds(measured, digitInk)
                digitsWidth = if (digits.isEmpty()) 0f else paint.measureNumber(digits)
                glyphHeight = if (glyph) ChargeGlyphLayout.glyphHeight(digitInk.height().toFloat()) else 0f
                total = ChargeGlyphLayout.totalReadoutWidth(digitsWidth, glyphHeight, false)
            }
            val anchorX = painter.ring.centerX() + StackedRingGeometry.DIGIT_OFFSET + painter.contentX(0)
            val anchorY = painter.ring.centerY() + StackedRingGeometry.DIGIT_OFFSET + painter.contentY(0)
            readoutDigits = digits
            readoutTextSize = size
            readoutLeft = anchorX - total / 2f
            readoutBaseline = anchorY - (digitInk.top + digitInk.bottom) / 2f
            readoutHasGlyph = glyph && glyphHeight > 0f
            readoutGlyphHeight = glyphHeight
            if (readoutHasGlyph) {
                val digitTop = if (digits.isNotEmpty()) readoutBaseline + digitInk.top else 0f
                readoutGlyphLeft = ChargeGlyphLayout.glyphLeft(readoutLeft, digitsWidth, glyphHeight)
                readoutGlyphTop = ChargeGlyphLayout.glyphTop(
                    digitTop,
                    if (digits.isNotEmpty()) digitInk.height().toFloat() else 0f,
                    glyphHeight,
                    anchorY
                )
            }
        } finally {
            paint.textSize = savedSize
            paint.textScaleX = savedScaleX
            paint.textAlign = savedAlign
        }
    }

    fun readoutBounds(
        painter: IconPainter,
        state: IconState,
        out: RectF,
        includeGlyph: Boolean
    ): Boolean {
        out.setEmpty()
        measureReadout(painter, state)
        if (readoutDigits.isEmpty() && !readoutHasGlyph) return false
        val paint = painter.textPaint
        if (readoutDigits.isNotEmpty()) {
            val savedSize = paint.textSize
            val savedAlign = paint.textAlign
            try {
                paint.textAlign = Paint.Align.LEFT
                paint.textSize = readoutTextSize
                paint.numberBounds(readoutDigits, digitInk)
                val left = readoutLeft + paint.leftPadding()
                out.union(
                    left + digitInk.left,
                    readoutBaseline + digitInk.top,
                    left + digitInk.right,
                    readoutBaseline + digitInk.bottom
                )
            } finally {
                paint.textSize = savedSize
                paint.textAlign = savedAlign
            }
        }
        if (includeGlyph && readoutHasGlyph) {
            out.union(
                readoutGlyphLeft,
                readoutGlyphTop,
                readoutGlyphLeft + ChargeGlyphLayout.glyphWidth(readoutGlyphHeight),
                readoutGlyphTop + readoutGlyphHeight
            )
        }
        return !out.isEmpty
    }

    /** Rebuilds the shared transfer ring contour (including gaps and true start) for this painter. */
    fun applyTransferGeometry(painter: IconPainter, state: IconState, geometry: RingGeometry) {
        measureReadout(painter, state)
        ensureGeometry(painter, state, contentVisible = true)
        writeTransferGeometry(painter, geometry)
    }

    private fun ensureGeometry(
        painter: IconPainter,
        state: IconState,
        contentVisible: Boolean
    ) {
        val cx = painter.ring.centerX()
        val cy = painter.ring.centerY()
        val radius = StackedRingGeometry.RING_RADIUS
        val stroke = max(0.1f, StackedRingGeometry.RING_STROKE * painter.weight)
        val clearance = StackedRingGeometry.CLEARANCE
        val narrowStroke = stroke / 2f + clearance
        val dualLayoutNow = state.iconDualSim()
        val topX = painter.contentX(0)
        val topY = painter.contentY(0)
        val centerX = painter.contentX(1)
        val centerY = painter.contentY(1)
        val bottomX = painter.contentX(2)
        val bottomY = painter.contentY(2)
        val fixedActive = painter.hasFixedBottomOpening()
        val fixedHalf = if (fixedActive) painter.resolveBottomOpeningAngle(0f) else 0f
        val batteryDrawn = contentVisible && (readoutDigits.isNotEmpty() || readoutHasGlyph)
        val dataCardRow = if (state.mobileIsSlot0()) 0 else 1
        val card1Cross = if (dualLayoutNow) state.card1Cross() else false
        val card2Cross = if (dualLayoutNow) state.card2Cross() else false
        val singleCross = if (!dualLayoutNow) {
            if (state.dualSim() && state.dataOnlyDual) {
                if (dataCardRow == 0) state.card1Cross() else state.card2Cross()
            } else {
                state.showMobileCross()
            }
        } else false
        val textPaint = painter.textPaint
        if (cacheValid
            && cCenterX == cx && cCenterY == cy && cRadius == radius
            && cStroke == stroke && cNarrowStroke == narrowStroke && cClearance == clearance
            && cSignalWeight == painter.signalWeight
            && cTopX == topX && cTopY == topY
            && cCenterOffsetX == centerX && cCenterOffsetY == centerY
            && cBottomX == bottomX && cBottomY == bottomY
            && cFixedActive == fixedActive && cFixedHalf == fixedHalf
            && cDualLayout == dualLayoutNow && cBatteryDrawn == batteryDrawn
            && cCard1Cross == card1Cross && cCard2Cross == card2Cross && cSingleCross == singleCross
            && cBattery == state.battery && cPercentScale == painter.percentScale
            && cCharging == state.charging && cShowChargeGlyph == painter.showChargeGlyph
            && cShowPercent == painter.showPercent && cTextScaleX == textPaint.textScaleX
            && cTypeface === textPaint.typeface
        ) {
            writeTransferGeometry(painter)
            return
        }
        cacheValid = true
        cCenterX = cx
        cCenterY = cy
        cRadius = radius
        cStroke = stroke
        cNarrowStroke = narrowStroke
        cClearance = clearance
        cSignalWeight = painter.signalWeight
        cTopX = topX
        cTopY = topY
        cCenterOffsetX = centerX
        cCenterOffsetY = centerY
        cBottomX = bottomX
        cBottomY = bottomY
        cFixedActive = fixedActive
        cFixedHalf = fixedHalf
        cDualLayout = dualLayoutNow
        cBatteryDrawn = batteryDrawn
        cCard1Cross = card1Cross
        cCard2Cross = card2Cross
        cSingleCross = singleCross
        cBattery = state.battery
        cPercentScale = painter.percentScale
        cCharging = state.charging
        cShowChargeGlyph = painter.showChargeGlyph
        cShowPercent = painter.showPercent
        cTextScaleX = textPaint.textScaleX
        cTypeface = textPaint.typeface

        dualLayout = dualLayoutNow
        buildBars(painter, cx, cy, bottomX, bottomY)
        buildCrosses(true, card1Cross, card2Cross, singleCross)
        buildOutline(painter, batteryDrawn)
        buildVisibleArcs(batteryDrawn, fixedActive, fixedHalf, cx, cy, radius, narrowStroke)
        writeTransferGeometry(painter)
    }

    private fun writeTransferGeometry(painter: IconPainter, geometry: RingGeometry = painter.batteryRingGeometry) {
        val gapEnd = StackedRingGeometry.normalizeDegrees(transferGapStart + transferGapWidth)
        val right = signedDegrees(90f - transferGapStart)
        val left = signedDegrees(gapEnd - 90f)
        val cx = painter.ring.centerX()
        val cy = painter.ring.centerY()
        val radius = StackedRingGeometry.RING_RADIUS
        geometry.setCircularOpenings(
            DualStyle.STACKED_RING,
            cx - radius, cy - radius, cx + radius, cy + radius,
            0f, 0f, left, right,
            max(0.1f, StackedRingGeometry.RING_STROKE * painter.weight)
        )
        geometry.setHiddenRanges(transferHiddenRanges)
    }

    private fun signedDegrees(value: Float): Float {
        var normalized = StackedRingGeometry.normalizeDegrees(value)
        if (normalized > 180f) normalized -= 360f
        return normalized.coerceIn(-179f, 179f)
    }

    private fun singleBars(state: IconState): Int {
        if (state.dualSim() && state.dataOnlyDual) {
            return if (state.mobileIsSlot0()) state.card1Bars() else state.card2Bars()
        }
        return state.singleBars()
    }

    private fun buildBars(painter: IconPainter, cx: Float, cy: Float, offsetX: Float, offsetY: Float) {
        blockCenterX = cx + StackedRingGeometry.signalOffsetX(dualLayout) + offsetX
        blockCenterY = cy + StackedRingGeometry.signalOffsetY(dualLayout) + offsetY
        StackedSignals.ringBarLayout(
            dualLayout,
            StackedRingGeometry.BAR_SCALE * painter.signalWeight,
            layoutScratch
        )
        barCount = if (dualLayout) StackedSignals.ELEMENTS else StackedSignals.BARS
        for (i in 0 until barCount) {
            val src = i * 4
            val dst = i * 4
            barRects[dst] = blockCenterX + layoutScratch[src]
            barRects[dst + 1] = blockCenterY + layoutScratch[src + 1]
            barRects[dst + 2] = layoutScratch[src + 2]
            barRects[dst + 3] = layoutScratch[src + 3]
        }
    }

    private fun buildCrosses(
        adaptive: Boolean,
        card1: Boolean,
        card2: Boolean,
        single: Boolean
    ) {
        crossCount = 0
        if (!adaptive) return
        if (dualLayout) {
            val rowCenters = FloatArray(2)
            for (row in 0..1) {
                var top = Float.POSITIVE_INFINITY
                var bottom = Float.NEGATIVE_INFINITY
                for (i in 0..<StackedSignals.BARS) {
                    val base = (row * StackedSignals.BARS + i) * 4
                    val cy = barRects[base + 1]
                    val half = barRects[base + 3] / 2f
                    top = min(top, cy - half)
                    bottom = max(bottom, cy + half)
                }
                rowCenters[row] = (top + bottom) / 2f
            }
            if (card1) addCross(blockCenterX, rowCenters[0])
            if (card2) addCross(blockCenterX, rowCenters[1])
        } else if (single) {
            addCross(blockCenterX, blockCenterY)
        }
    }

    private fun addCross(x: Float, y: Float) {
        if (crossCount >= crossX.size) return
        crossX[crossCount] = x
        crossY[crossCount] = y
        crossCount++
    }

    private fun buildOutline(painter: IconPainter, batteryDrawn: Boolean) {
        outlineSize = 0
        outlineMinX = Float.POSITIVE_INFINITY
        outlineMinY = Float.POSITIVE_INFINITY
        outlineMaxX = Float.NEGATIVE_INFINITY
        outlineMaxY = Float.NEGATIVE_INFINITY
        if (!batteryDrawn) return
        val paint = painter.textPaint
        val savedSize = paint.textSize
        val savedAlign = paint.textAlign
        try {
            paint.textSize = readoutTextSize
            paint.textAlign = Paint.Align.LEFT
            if (readoutDigits.isNotEmpty()) {
                outlinePath.reset()
                paint.getTextPath(
                    readoutDigits,
                    0,
                    readoutDigits.length,
                    readoutLeft + paint.leftPadding(),
                    readoutBaseline,
                    outlinePath
                )
                appendPathOutline(outlinePath)
            }
            if (readoutHasGlyph) {
                val scale = readoutGlyphHeight / ChargeGlyphLayout.SVG_HEIGHT
                appendPathOutline(
                    ChargingBoltGlyph.path,
                    readoutGlyphLeft,
                    readoutGlyphTop,
                    scale,
                    scale
                )
            }
        } finally {
            paint.textSize = savedSize
            paint.textAlign = savedAlign
        }
    }

    private fun appendPathOutline(path: Path, offsetX: Float = 0f, offsetY: Float = 0f,
                                  scaleX: Float = 1f, scaleY: Float = 1f) {
        val measure = PathMeasure(path, false)
        do {
            val length = measure.length
            if (length.isFinite() && length > 0f) {
                var distance = 0f
                while (distance < length) {
                    if (measure.getPosTan(distance, pathMeasurePoint, null)) {
                        addOutlinePoint(
                            offsetX + pathMeasurePoint[0] * scaleX,
                            offsetY + pathMeasurePoint[1] * scaleY
                        )
                    }
                    distance += OUTLINE_STEP
                }
                if (measure.getPosTan(length, pathMeasurePoint, null)) {
                    addOutlinePoint(
                        offsetX + pathMeasurePoint[0] * scaleX,
                        offsetY + pathMeasurePoint[1] * scaleY
                    )
                }
            }
        } while (measure.nextContour())
    }

    private fun addOutlinePoint(x: Float, y: Float) {
        if (!x.isFinite() || !y.isFinite()) return
        if (outlineSize * 2 + 1 >= outlinePoints.size) {
            outlinePoints = outlinePoints.copyOf(outlinePoints.size * 2)
        }
        outlinePoints[outlineSize * 2] = x
        outlinePoints[outlineSize * 2 + 1] = y
        outlineSize++
        outlineMinX = min(outlineMinX, x)
        outlineMinY = min(outlineMinY, y)
        outlineMaxX = max(outlineMaxX, x)
        outlineMaxY = max(outlineMaxY, y)
    }

    private fun buildVisibleArcs(
        batteryDrawn: Boolean,
        fixedActive: Boolean,
        fixedHalf: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        threshold: Float
    ) {
        val signalsAdaptive = !fixedActive
        val outlineInteractive = batteryDrawn && outlineSize > 0
        val axis = StackedRingGeometry.normalizeDegrees(
            Math.toDegrees(atan2((blockCenterY - cy).toDouble(), (blockCenterX - cx).toDouble())).toFloat()
        )
        val fillAxis = if (fixedActive && fixedHalf <= 0f) 90f else axis
        if (!signalsAdaptive && (!outlineInteractive) && (!fixedActive || fixedHalf <= 0f)) {
            setSingleVisibleArc(0f, 360f)
            resolveFillStart(fillAxis)
            rebuildTransferCutouts(radius, axis, fixedActive, fixedHalf)
            return
        }
        var anyHidden = false
        var anyVisible = false
        for (i in 0 until SAMPLE_COUNT) {
            val angle = i * SAMPLE_STEP
            val hidden = isHiddenAtAngle(
                angle, fixedActive, fixedHalf, axis, cx, cy, radius, threshold,
                signalsAdaptive, outlineInteractive
            )
            hiddenSamples[i] = hidden
            if (hidden) anyHidden = true else anyVisible = true
        }
        if (!anyHidden) {
            setSingleVisibleArc(0f, 360f)
            resolveFillStart(fillAxis)
            rebuildTransferCutouts(radius, axis, fixedActive, fixedHalf)
            return
        }
        if (!anyVisible) {
            visibleCount = 0
            totalVisible = 0f
            fillStart = 90f
            fillInterval = 0
            rebuildTransferCutouts(radius, axis, fixedActive, fixedHalf)
            return
        }
        visibleCount = 0
        var firstVisible = 0
        for (i in 0 until SAMPLE_COUNT) {
            if (!hiddenSamples[i] && hiddenSamples[(i - 1 + SAMPLE_COUNT) % SAMPLE_COUNT]) {
                firstVisible = i
                break
            }
        }
        val base = firstVisible * SAMPLE_STEP
        var inVisible = true
        var runStart = refineBoundary(
            base - SAMPLE_STEP, base, true,
            cx, cy, radius, threshold, signalsAdaptive, outlineInteractive,
            fixedActive, fixedHalf, axis
        )
        for (step in 0 until SAMPLE_COUNT - 1) {
            val i = (firstVisible + step) % SAMPLE_COUNT
            val j = (firstVisible + step + 1) % SAMPLE_COUNT
            val a0 = base + step * SAMPLE_STEP
            val a1 = a0 + SAMPLE_STEP
            val h0 = hiddenSamples[i]
            val h1 = hiddenSamples[j]
            if (h0 == h1) continue
            val boundary = refineBoundary(
                a0, a1, h0, cx, cy, radius, threshold, signalsAdaptive, outlineInteractive,
                fixedActive, fixedHalf, axis
            )
            if (h0 && !h1) {
                inVisible = true
                runStart = boundary
            } else {
                if (inVisible) addRun(runStart, boundary)
                inVisible = false
            }
        }
        sortVisibleArcs()
        visibleCount = StackedRingGeometry.mergeAdjacentVisibleArcs(
            visibleStarts, visibleEnds, visibleCount
        )
        totalVisible = 0f
        for (i in 0 until visibleCount) totalVisible += visibleEnds[i] - visibleStarts[i]
        resolveFillStart(fillAxis)
        rebuildTransferCutouts(radius, axis, fixedActive, fixedHalf)
    }

    /** Mirrors the static rounded-ring gaps into the circular transfer geometry. */
    private fun rebuildTransferCutouts(radius: Float, axis: Float, fixedActive: Boolean, fixedHalf: Float) {
        transferGapStart = 90f
        transferGapWidth = 0f
        transferHiddenRanges = FloatArray(0)
        if (visibleCount <= 0) return
        if (visibleCount == 1 && visibleStarts[0] <= 0.001f && visibleEnds[0] >= 359.999f) return
        val gapStarts = FloatArray(visibleCount)
        val gapWidths = FloatArray(visibleCount)
        var gapCount = 0
        for (i in 0 until visibleCount) {
            val end = visibleEnds[i]
            val next = if (i + 1 < visibleCount) visibleStarts[i + 1] else visibleStarts[0] + 360f
            val width = next - end
            if (width > 0.01f) {
                gapStarts[gapCount] = StackedRingGeometry.normalizeDegrees(end)
                gapWidths[gapCount] = width
                gapCount++
            }
        }
        if (gapCount == 0) return
        val needsSignalGap = if (fixedActive) fixedHalf > 0f else true
        var signalIndex = -1
        if (needsSignalGap) {
            val axisNorm = StackedRingGeometry.normalizeDegrees(axis)
            var nearest = -1
            var nearestDistance = Float.MAX_VALUE
            for (i in 0 until gapCount) {
                val delta = StackedRingGeometry.normalizeDegrees(axisNorm - gapStarts[i])
                if (delta <= gapWidths[i] + 0.05f) {
                    nearest = i
                    break
                }
                val distance = min(delta - gapWidths[i], 360f - delta)
                if (distance < nearestDistance) {
                    nearestDistance = distance
                    nearest = i
                }
            }
            signalIndex = nearest
        }
        val rawStart: Float
        val gapWidth: Float
        if (signalIndex >= 0) {
            rawStart = gapStarts[signalIndex]
            gapWidth = gapWidths[signalIndex].coerceIn(0f, 359f)
            transferGapStart = rawStart
            transferGapWidth = gapWidth
        } else {
            rawStart = 90f
            gapWidth = 0f
        }
        val visibleSweep = 360f - gapWidth
        val maxDistance = radius * Math.toRadians(visibleSweep.toDouble()).toFloat()
        val ranges = FloatArray(gapCount * 4)
        var size = 0
        for (i in 0 until gapCount) {
            if (i == signalIndex) continue
            val start = gapStarts[i]
            val end = start + gapWidths[i]
            if (end > 360f + 0.0001f) {
                size = appendTransferHiddenRange(ranges, size, radius, rawStart, start, 360f, maxDistance)
                size = appendTransferHiddenRange(ranges, size, radius, rawStart, 0f, end - 360f, maxDistance)
            } else {
                size = appendTransferHiddenRange(
                    ranges, size, radius, rawStart, start, min(end, 360f), maxDistance
                )
            }
        }
        if (size <= 0) return
        transferHiddenRanges = sortTransferHiddenRanges(ranges, size)
    }

    private fun appendTransferHiddenRange(
        ranges: FloatArray,
        size: Int,
        radius: Float,
        rawStart: Float,
        startAngle: Float,
        endAngle: Float,
        maxDistance: Float
    ): Int {
        if (endAngle - startAngle <= 0.01f || size + 2 > ranges.size) return size
        val low = radius * Math.toRadians(
            StackedRingGeometry.normalizeDegrees(rawStart - endAngle).toDouble()
        ).toFloat()
        val high = radius * Math.toRadians(
            StackedRingGeometry.normalizeDegrees(rawStart - startAngle).toDouble()
        ).toFloat()
        if (high <= low + 0.0001f) return size
        val from = low.coerceIn(0f, maxDistance)
        val to = high.coerceIn(0f, maxDistance)
        if (to - from <= 0.0001f) return size
        ranges[size] = from
        ranges[size + 1] = to
        return size + 2
    }

    private fun sortTransferHiddenRanges(ranges: FloatArray, size: Int): FloatArray {
        val pairs = size / 2
        for (i in 1 until pairs) {
            val start = ranges[i * 2]
            val end = ranges[i * 2 + 1]
            var j = i - 1
            while (j >= 0 && ranges[j * 2] > start) {
                ranges[(j + 1) * 2] = ranges[j * 2]
                ranges[(j + 1) * 2 + 1] = ranges[j * 2 + 1]
                j--
            }
            ranges[(j + 1) * 2] = start
            ranges[(j + 1) * 2 + 1] = end
        }
        val merged = FloatArray(size)
        var count = 0
        for (i in 0 until pairs) {
            val start = ranges[i * 2]
            val end = ranges[i * 2 + 1]
            if (count > 0 && start <= merged[count * 2 - 1] + 0.0001f) {
                if (end > merged[count * 2 - 1]) merged[count * 2 - 1] = end
            } else {
                merged[count * 2] = start
                merged[count * 2 + 1] = end
                count++
            }
        }
        return if (count * 2 == size) ranges.copyOf(size) else merged.copyOf(count * 2)
    }

    private fun setSingleVisibleArc(start: Float, end: Float) {
        visibleCount = 1
        visibleStarts[0] = start
        visibleEnds[0] = end
        totalVisible = end - start
    }

    private fun addVisibleInterval(start: Float, end: Float) {
        if (end - start <= 0.0001f) return
        if (visibleCount * 2 + 1 >= visibleStarts.size) {
            visibleStarts = visibleStarts.copyOf(visibleStarts.size * 2)
            visibleEnds = visibleEnds.copyOf(visibleEnds.size * 2)
        }
        visibleStarts[visibleCount] = start
        visibleEnds[visibleCount] = end
        visibleCount++
    }

    private fun addRun(startAbs: Float, endAbs: Float) {
        var start = startAbs
        var end = endAbs
        while (start >= 360f) {
            start -= 360f
            end -= 360f
        }
        while (start < 0f) {
            start += 360f
            end += 360f
        }
        if (end <= start + 0.0001f) return
        if (end <= 360f) {
            addVisibleInterval(start, end)
        } else {
            addVisibleInterval(start, 360f)
            addVisibleInterval(0f, end - 360f)
        }
    }

    private fun sortVisibleArcs() {
        for (i in 1 until visibleCount) {
            val s = visibleStarts[i]
            val e = visibleEnds[i]
            var j = i - 1
            while (j >= 0 && visibleStarts[j] > s) {
                visibleStarts[j + 1] = visibleStarts[j]
                visibleEnds[j + 1] = visibleEnds[j]
                j--
            }
            visibleStarts[j + 1] = s
            visibleEnds[j + 1] = e
        }
    }

    private fun resolveFillStart(axis: Float) {
        if (visibleCount <= 0) {
            fillStart = 90f
            fillInterval = 0
            return
        }
        if (visibleCount == 1 && visibleStarts[0] <= 0.0001f && visibleEnds[0] >= 359.999f) {
            fillStart = 90f
            fillInterval = 0
            return
        }
        for (i in 0 until visibleCount) {
            val prevEnd = visibleEnds[(i - 1 + visibleCount) % visibleCount]
            val gap = StackedRingGeometry.clockwiseDelta(prevEnd, visibleStarts[i])
            if (gap > 0.01f && StackedRingGeometry.clockwiseDelta(prevEnd, axis) <= gap + 0.001f) {
                fillStart = visibleStarts[i]
                fillInterval = i
                return
            }
        }
        for (i in 0 until visibleCount) {
            val span = visibleEnds[i] - visibleStarts[i]
            if (StackedRingGeometry.clockwiseDelta(visibleStarts[i], axis) <= span + 0.001f) {
                fillStart = axis
                fillInterval = i
                return
            }
        }
        fillStart = visibleStarts[0]
        fillInterval = 0
    }

    private fun refineBoundary(
        a0: Float,
        a1: Float,
        hidden0: Boolean,
        cx: Float,
        cy: Float,
        radius: Float,
        threshold: Float,
        signalsAdaptive: Boolean,
        outlineInteractive: Boolean,
        fixedActive: Boolean,
        fixedHalf: Float,
        axis: Float
    ): Float {
        var lo = a0
        var hi = a1
        repeat(10) {
            val mid = (lo + hi) / 2f
            val hidden = isHiddenAtAngle(
                mid, fixedActive, fixedHalf, axis, cx, cy, radius, threshold,
                signalsAdaptive, outlineInteractive
            )
            if (hidden == hidden0) lo = mid else hi = mid
        }
        return (lo + hi) / 2f
    }

    private fun isHiddenAtAngle(
        angle: Float,
        fixedActive: Boolean,
        fixedHalf: Float,
        axis: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        threshold: Float,
        signalsAdaptive: Boolean,
        outlineInteractive: Boolean
    ): Boolean {
        if (fixedActive && fixedHalf > 0f) {
            val delta = abs(
                ((StackedRingGeometry.normalizeDegrees(angle) - axis + 540f) % 360f) - 180f
            )
            if (delta < fixedHalf) return true
        }
        val radians = Math.toRadians(angle.toDouble())
        val px = cx + radius * cos(radians).toFloat()
        val py = cy + radius * sin(radians).toFloat()
        if (signalsAdaptive) {
            for (i in 0 until barCount) {
                val base = i * 4
                val w = barRects[base + 2]
                val h = barRects[base + 3]
                if (w <= 0f || h <= 0f) continue
                val distance = StackedRingGeometry.roundedRectDistance(
                    px, py, barRects[base], barRects[base + 1],
                    w / 2f, h / 2f, min(w, h) / 2f
                )
                if (distance < threshold) return true
            }
            val crossHalfStroke = SignalCrossPolicy.STROKE_WIDTH * max(0.01f, cSignalWeight) / 2f
            for (i in 0 until crossCount) {
                val x = crossX[i]
                val y = crossY[i]
                val arm = SignalCrossPolicy.ARM
                val d1 = StackedRingGeometry.segmentDistance(
                    px, py, x - arm, y - arm, x + arm, y + arm
                )
                val d2 = StackedRingGeometry.segmentDistance(
                    px, py, x + arm, y - arm, x - arm, y + arm
                )
                if (min(d1, d2) - crossHalfStroke < threshold) return true
            }
        }
        if (outlineInteractive && outlineSize > 0) {
            if (px >= outlineMinX - threshold && px <= outlineMaxX + threshold
                && py >= outlineMinY - threshold && py <= outlineMaxY + threshold
            ) {
                val limit = threshold * threshold
                for (i in 0 until outlineSize) {
                    val dx = px - outlinePoints[i * 2]
                    val dy = py - outlinePoints[i * 2 + 1]
                    if (dx * dx + dy * dy < limit) return true
                }
            }
        }
        return false
    }

    private companion object {
        const val SAMPLE_COUNT = 720
        const val SAMPLE_STEP = 360f / SAMPLE_COUNT
        const val OUTLINE_STEP = 0.5f
    }
}
