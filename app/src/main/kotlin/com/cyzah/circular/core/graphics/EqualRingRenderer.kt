package com.cyzah.circular.core.graphics

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Paint.Align
import android.graphics.Rect
import android.graphics.RectF
import com.cyzah.circular.core.graphics.animation.BatteryTransferPolicy
import com.cyzah.circular.core.graphics.geometry.ChargeGlyphLayout
import com.cyzah.circular.core.graphics.geometry.EqualRingGeometry
import com.cyzah.circular.core.network.IconState
import com.cyzah.circular.domain.settings.AppearanceScale
import com.cyzah.circular.domain.settings.DisplayPolicy
import kotlin.math.max
import kotlin.math.min

/** Draws the steady-state "等分环" style: full battery ring, equal segments, centre stack. */
class EqualRingRenderer {
    private val arcOval = RectF()
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val digitInk = Rect()

    private var readoutDigits: String = ""
    private var readoutLeft: Float = 0f
    private var readoutBaseline: Float = 0f
    private var readoutGlyphHeight: Float = 0f
    private var readoutGlyphLeft: Float = 0f
    private var readoutGlyphTop: Float = 0f
    private var readoutHasGlyph: Boolean = false
    private var singleGapDegrees: Float = EqualRingGeometry.DEFAULT_SINGLE_GAP_DEGREES.toFloat()
    private var dualGapDegrees: Float = EqualRingGeometry.DEFAULT_DUAL_GAP_DEGREES.toFloat()
    private val metrics = Paint.FontMetrics()

    fun setSignalGaps(singleGapDegrees: Float, dualGapDegrees: Float) {
        this.singleGapDegrees = singleGapDegrees
        this.dualGapDegrees = dualGapDegrees
    }

    fun singleSignalGap(): Float = singleGapDegrees

    fun dualSignalGap(): Float = dualGapDegrees

    fun draw(
        canvas: Canvas,
        painter: IconPainter,
        state: IconState,
        batteryTint: Int,
        statusTint: Int,
        mask: Int
    ) {
        val cx = painter.ring.centerX()
        val cy = painter.ring.centerY()
        val opacity = painter.opacity

        if (BatteryTransferPolicy.drawsBatteryRing(mask)) {
            painter.drawCircularBatteryRing(canvas, state, batteryTint, statusTint, 0f, 0f)
        }
        if (BatteryTransferPolicy.drawsBatteryContent(mask)) {
            drawReadout(canvas, painter, state, batteryTint)
        }

        val hideCentre = (mask and BatteryTransferPolicy.MASK_HIDE_CENTRE) != 0
        val hasReadout = painter.showPercent && state.battery >= 0
        if (!hideCentre) {
            if (state.showWifi()) {
                if ((mask and BatteryTransferPolicy.MASK_HIDE_WIFI) == 0) {
                    painter.wifiGlyphs.drawCentred(
                        canvas,
                        statusTint,
                        painter.wifiGlyphLevel(state),
                        cx,
                        if (hasReadout) EqualRingGeometry.wifiEyebrowY(cy) else cy,
                        painter.wifiScale,
                        opacity
                    )
                }
            } else if ((mask and BatteryTransferPolicy.MASK_HIDE_TECHNOLOGY) == 0) {
                val technology = state.centreTechnology()
                if (technology.isNotEmpty()) {
                    val size = AppearanceScale.technologyTextSize(painter.technologyPercent)
                    painter.networkPaint.setTextSize(size)
                    painter.networkPaint.getFontMetrics(metrics)
                    val centreY = if (hasReadout) EqualRingGeometry.techEyebrowY(cy) else cy
                    val baseline = centreY - ((metrics.ascent + metrics.descent) / 2.0f)
                    painter.technologyText(canvas, technology, cx, baseline, statusTint)
                }
            }
        }

        if ((mask and BatteryTransferPolicy.MASK_HIDE_SIGNALS) == 0) {
            drawSignalRing(canvas, painter, state, statusTint, cx, cy)
        }
    }

    private fun drawSignalRing(
        canvas: Canvas,
        painter: IconPainter,
        state: IconState,
        tint: Int,
        cx: Float,
        cy: Float
    ) {
        val dual = state.iconDualSim()
        val stroke = EqualRingGeometry.signalStroke(painter.signalWeight)
        val radius = EqualRingGeometry.SIGNAL_RADIUS
        arcOval.set(cx - radius, cy - radius, cx + radius, cy + radius)
        arcPaint.style = Paint.Style.STROKE
        arcPaint.strokeCap = Paint.Cap.ROUND
        arcPaint.strokeJoin = Paint.Join.ROUND
        arcPaint.strokeWidth = max(0.1f, stroke)
        val half = EqualRingGeometry.halfSpan(dual, if (dual) dualGapDegrees else singleGapDegrees)

        if (!dual) {
            val level = EqualRingGeometry.litCount(state.singleBars())
            val centers = EqualRingGeometry.segmentCenters(false, false)
            for (i in centers.indices) {
                drawArc(canvas, centers[i], half, stroke, tint, if (i < level) 1.0f else EqualRingGeometry.UNLIT_ALPHA, painter.opacity)
            }
            if (state.showMobileCross()) {
                painter.drawSignalCross(canvas, tint, cx, cy + radius)
            }
            return
        }

        val dataCardRow = if (state.mobileIsSlot0()) 0 else 1
        val dataCardEnd = painter.equalRingDataCardEnd
        val primaryLevel = EqualRingGeometry.litCount(state.card1Bars())
        val secondaryLevel = EqualRingGeometry.litCount(state.card2Bars())
        val vertical = painter.equalRingVertical
        val cardOneEnd = EqualRingGeometry.endSideForRow(0, dataCardRow, dataCardEnd)
        val primaryLitAlpha = if (dataCardRow == 0) 1.0f else EqualRingGeometry.SECONDARY_LIT_ALPHA
        val secondaryLitAlpha = if (dataCardRow == 1) 1.0f else EqualRingGeometry.SECONDARY_LIT_ALPHA
        val primary = EqualRingGeometry.segmentCenters(true, cardOneEnd, vertical)
        for (i in primary.indices) {
            drawArc(canvas, primary[i], half, stroke, tint, if (i < primaryLevel) primaryLitAlpha else EqualRingGeometry.UNLIT_ALPHA, painter.opacity)
        }
        val secondary = EqualRingGeometry.segmentCenters(true, !cardOneEnd, vertical)
        for (i in secondary.indices) {
            val alpha = if (i < secondaryLevel) secondaryLitAlpha else EqualRingGeometry.UNLIT_ALPHA
            drawArc(canvas, secondary[i], half, stroke, tint, alpha, painter.opacity)
        }
        if (state.card1Cross()) {
            val angle = EqualRingGeometry.crossAngle(true, vertical, cardOneEnd)
            painter.drawSignalCross(
                canvas, tint,
                EqualRingGeometry.pointX(cx, radius, angle),
                EqualRingGeometry.pointY(cy, radius, angle)
            )
        }
        if (state.card2Cross()) {
            val angle = EqualRingGeometry.crossAngle(true, vertical, !cardOneEnd)
            painter.drawSignalCross(
                canvas, tint,
                EqualRingGeometry.pointX(cx, radius, angle),
                EqualRingGeometry.pointY(cy, radius, angle)
            )
        }
    }

    private fun drawArc(
        canvas: Canvas,
        centerDegrees: Float,
        halfSpan: Float,
        stroke: Float,
        tint: Int,
        alpha: Float,
        opacity: Float
    ) {
        arcPaint.color = tint
        arcPaint.strokeWidth = max(0.1f, stroke)
        arcPaint.alpha = DisplayPolicy.paintAlpha(tint, Math.round(alpha * 255f), opacity)
        canvas.drawArc(arcOval, centerDegrees - halfSpan, halfSpan * 2.0f, false, arcPaint)
    }

    private fun measureReadout(painter: IconPainter, state: IconState) {
        readoutDigits = ""
        readoutLeft = 0f
        readoutBaseline = 0f
        readoutGlyphHeight = 0f
        readoutGlyphLeft = 0f
        readoutGlyphTop = 0f
        readoutHasGlyph = false
        val centerX = painter.ring.centerX()
        val centerY = painter.ring.centerY()

        if (!painter.showPercent || state.battery < 0) {
            return
        }
        val digits = IconPainter.NUMBERS[min(100, state.battery)]
        val glyph = ChargeBoltPolicy.showBolt(state.charging, painter.showChargeGlyph)
        if (digits.isEmpty() && !glyph) {
            return
        }
        val paint = painter.textPaint
        val savedAlign = paint.textAlign
        paint.textAlign = Align.LEFT
        try {
            val baseSize = max(4.0f, BatteryHeader.textSize(painter.percentScale))
            val measured = if (digits.isEmpty()) "88" else digits
            var size = baseSize
            paint.setTextSize(size)
            paint.numberBounds(measured, digitInk)
            var digitsWidth = if (digits.isEmpty()) 0.0f else paint.measureNumber(digits)
            var glyphHeight = if (glyph) ChargeGlyphLayout.glyphHeight(digitInk.height().toFloat()) else 0.0f
            var total = ChargeGlyphLayout.totalReadoutWidth(digitsWidth, glyphHeight, false)
            if (total > EqualRingGeometry.READOUT_MAX_WIDTH && total > 0.0f) {
                size *= EqualRingGeometry.READOUT_MAX_WIDTH / total
                paint.setTextSize(size)
                paint.numberBounds(measured, digitInk)
                digitsWidth = if (digits.isEmpty()) 0.0f else paint.measureNumber(digits)
                glyphHeight = if (glyph) ChargeGlyphLayout.glyphHeight(digitInk.height().toFloat()) else 0.0f
                total = ChargeGlyphLayout.totalReadoutWidth(digitsWidth, glyphHeight, false)
            }
            readoutDigits = digits
            readoutLeft = centerX - total / 2.0f
            readoutBaseline = EqualRingGeometry.digitsY(centerY) - (digitInk.top + digitInk.bottom) / 2.0f
            readoutHasGlyph = glyph && glyphHeight > 0.0f
            readoutGlyphHeight = glyphHeight
            if (readoutHasGlyph) {
                val digitTop = if (digits.isNotEmpty()) readoutBaseline + digitInk.top else 0f
                readoutGlyphLeft = ChargeGlyphLayout.glyphLeft(readoutLeft, digitsWidth, glyphHeight)
                readoutGlyphTop = ChargeGlyphLayout.glyphTop(
                    digitTop,
                    if (digits.isNotEmpty()) digitInk.height().toFloat() else 0f,
                    glyphHeight,
                    EqualRingGeometry.digitsY(centerY)
                )
            }
        } finally {
            paint.textAlign = savedAlign
        }
    }

    private fun drawReadout(
        canvas: Canvas,
        painter: IconPainter,
        state: IconState,
        tint: Int
    ) {
        measureReadout(painter, state)
        if (readoutDigits.isEmpty() && !readoutHasGlyph) {
            return
        }
        val paint = painter.textPaint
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
            ChargingBoltGlyph.draw(canvas, readoutGlyphLeft, readoutGlyphTop, readoutGlyphHeight, boltPaint)
        }
    }

    /** Fills [out] with the current centre readout ink bounds in the 120-unit frame. */
    fun readoutBounds(
        painter: IconPainter,
        state: IconState,
        out: RectF,
        includeGlyph: Boolean
    ): Boolean {
        out.setEmpty()
        val cx = painter.ring.centerX()
        val cy = painter.ring.centerY()
        measureReadout(painter, state)
        if (readoutDigits.isEmpty() && !readoutHasGlyph) {
            return false
        }
        if (readoutDigits.isNotEmpty()) {
            val paint = painter.textPaint
            val left = readoutLeft + paint.leftPadding()
            out.union(
                left + digitInk.left,
                readoutBaseline + digitInk.top,
                left + digitInk.right,
                readoutBaseline + digitInk.bottom
            )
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
}
