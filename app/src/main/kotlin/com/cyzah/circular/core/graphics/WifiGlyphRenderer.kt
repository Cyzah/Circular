package com.cyzah.circular.core.graphics

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Paint.Join
import android.graphics.Path
import android.graphics.RectF
import com.cyzah.circular.core.graphics.animation.Motion
import com.cyzah.circular.core.graphics.geometry.RoundedWifiGeometry
import com.cyzah.circular.domain.settings.DisplayPolicy
import kotlin.math.abs

class WifiGlyphRenderer {
    private val original: Array<Path?> = RoundedWifiGeometry.create()
    private val weighted = arrayOf<Path?>(Path(), Path(), Path())
    private val outline = Path()
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bounds = RectF()
    private val pathBounds = RectF()
    private var weightPercent = -1

    fun setWeightPercent(percent: Int) {
        val normalized = DisplayPolicy.weight(percent)
        if (this.weightPercent == normalized) {
            return
        }
        this.weightPercent = normalized
        val scale = normalized / 100.0f
        this.outlinePaint.setStyle(Paint.Style.STROKE)
        this.outlinePaint.setStrokeJoin(Join.ROUND)
        this.outlinePaint.setStrokeCap(Paint.Cap.ROUND)
        this.bounds.setEmpty()
        for (index in original.indices) {
            this.weighted[index]!!.reset()
            this.weighted[index]!!.set(this.original[index]!!)
            if (normalized != 100) {
                this.outlinePaint.setStrokeWidth(abs(scale - 1.0f) * 7.0f)
                this.outline.reset()
                this.outlinePaint.getFillPath(this.original[index], this.outline)
                if (!this.weighted[index]!!.op(
                        this.outline,
                        if (scale > 1.0f) Path.Op.UNION else Path.Op.DIFFERENCE
                    )
                ) {
                    this.weighted[index]!!.set(this.original[index]!!)
                }
            }
            this.weighted[index]!!.computeBounds(this.pathBounds, true)
            this.bounds.union(this.pathBounds)
        }
    }

    fun bounds(): RectF {
        return this.bounds
    }

    fun drawCentred(
        canvas: Canvas?, tint: Int, level: Int,
        centreX: Float, centreY: Float, scale: Float, opacity: Float
    ) {
        if (!java.lang.Float.isFinite(scale) || scale <= 0.0f || opacity <= 0.0f) {
            return
        }
        val save = canvas!!.save()
        try {
            canvas.translate(
                centreX - (this.bounds.centerX() * scale),
                centreY - (this.bounds.centerY() * scale)
            )
            canvas.scale(scale, scale)
            drawAtOrigin(canvas, tint, level, Motion.clamp(opacity))
        } finally {
            canvas.restoreToCount(save)
        }
    }

    fun appendOutline(
        outline: RingContentOutline, centreX: Float, centreY: Float, scale: Float
    ) {
        if (!scale.isFinite() || scale <= 0f) return
        val x = centreX - bounds.centerX() * scale
        val y = centreY - bounds.centerY() * scale
        for (path in weighted) {
            if (path != null) outline.addPath(path, weightPercent, x, y, scale, scale)
        }
    }

    @JvmOverloads
    fun drawAtOrigin(
        canvas: Canvas,
        tint: Int,
        level: Int,
        opacity: Float,
        alphaScale: Float = 1.0f
    ) {
        for (arc in this.weighted.indices) {
            val alpha: Int = Math.round(arcAlpha(level, arc) * alphaScale)
            this.fillPaint.setColor(tint)
            this.fillPaint.setAlpha(DisplayPolicy.paintAlpha(tint, alpha, opacity))
            this.fillPaint.setStyle(Paint.Style.FILL)
            canvas.drawPath(this.weighted[arc]!!, this.fillPaint)
        }
    }

    companion object {
        private const val LIT_ALPHA = 255
        private const val TRACK_ALPHA = 102

        @JvmStatic fun arcAlpha(level: Int, arc: Int): Int {
            return if (level > arc) LIT_ALPHA else TRACK_ALPHA
        }
    }
}
