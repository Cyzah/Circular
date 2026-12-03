package com.cyzah.circular.core.graphics

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.cyzah.circular.core.graphics.geometry.RingGeometry
import com.cyzah.circular.domain.settings.DisplayPolicy
import kotlin.math.max
import kotlin.math.min

/** Draws circular battery tracks as native arcs, clipping only the top-content clearance. */
class CircularRingArcRenderer {
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val batteryPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val topContentClip = Path()
    private var clippedGeometry: RingGeometry? = null
    private var clippedRevision = Int.MIN_VALUE
    private var topContentClipReady = false

    fun draw(
        canvas: Canvas,
        geometry: RingGeometry,
        ring: RectF,
        topHalfAngle: Float,
        bottomHalfAngle: Float,
        battery: Int,
        statusTint: Int,
        batteryTint: Int,
        weight: Float,
        opacity: Float
    ) {
        val hasTopOutline = geometry.hasTopContentOutline()
        val effectiveTopHalf = if (hasTopOutline) 0.0f else max(0.0f, topHalfAngle)
        val bottom = max(0.0f, bottomHalfAngle)
        val sideSweep = max(0.0f, 180.0f - effectiveTopHalf - bottom)
        val leftStart = 90.0f + bottom
        val rightStart = 270.0f + effectiveTopHalf
        val topClosed = effectiveTopHalf <= 0.0f
        val trackTint = if (battery == 0) batteryTint else statusTint
        configure(this.trackPaint, trackTint, 48, 7.5f * weight, opacity)

        var clipSave = -1
        try {
            if (hasTopOutline && updateTopContentClip(geometry)) {
                clipSave = canvas.save()
                canvas.clipOutPath(this.topContentClip)
            }
            if (topClosed) {
                canvas.drawArc(ring, leftStart, sideSweep * 2.0f, false, this.trackPaint)
            } else {
                canvas.drawArc(ring, leftStart, sideSweep, false, this.trackPaint)
                canvas.drawArc(ring, rightStart, sideSweep, false, this.trackPaint)
            }

            if (battery <= 0) return
            val fillSweep = sideSweep * 2.0f * min(100, battery) / 100.0f
            configure(this.batteryPaint, batteryTint, 255, 7.5f * weight, opacity)
            if (topClosed) {
                canvas.drawArc(ring, leftStart, fillSweep, false, this.batteryPaint)
            } else {
                canvas.drawArc(ring, leftStart, min(sideSweep, fillSweep), false, this.batteryPaint)
                if (fillSweep > sideSweep) {
                    canvas.drawArc(ring, rightStart, fillSweep - sideSweep, false, this.batteryPaint)
                }
            }
        } finally {
            if (clipSave >= 0) canvas.restoreToCount(clipSave)
        }
    }

    private fun updateTopContentClip(geometry: RingGeometry): Boolean {
        if (this.clippedGeometry === geometry && this.clippedRevision == geometry.revision) {
            return this.topContentClipReady
        }
        val outline = geometry.topContentOutline()
        if (outline.size < 6 || outline.size % 2 != 0 || outline.any { !it.isFinite() }) {
            this.topContentClip.reset()
            this.clippedGeometry = geometry
            this.clippedRevision = geometry.revision
            this.topContentClipReady = false
            return false
        }
        this.topContentClip.reset()
        this.topContentClip.moveTo(outline[0], outline[1])
        for (index in 2 until outline.size step 2) {
            this.topContentClip.lineTo(outline[index], outline[index + 1])
        }
        this.topContentClip.close()
        this.clippedGeometry = geometry
        this.clippedRevision = geometry.revision
        this.topContentClipReady = true
        return true
    }

    private fun configure(paint: Paint, tint: Int, alpha: Int, strokeWidth: Float, opacity: Float) {
        paint.setColor(tint)
        paint.setAlpha(DisplayPolicy.paintAlpha(tint, alpha, opacity))
        paint.setStyle(Paint.Style.STROKE)
        paint.setStrokeWidth(strokeWidth)
        paint.setStrokeCap(Paint.Cap.ROUND)
        paint.setStrokeJoin(Paint.Join.ROUND)
    }
}
