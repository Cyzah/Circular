package com.cyzah.circular.core.graphics

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.cyzah.circular.core.graphics.animation.Motion
import com.cyzah.circular.core.graphics.geometry.RingGeometry
import com.cyzah.circular.core.graphics.geometry.RingTrackStyle
import com.cyzah.circular.domain.settings.DisplayPolicy
import kotlin.math.max
import kotlin.math.min

/** Draws positioned capsule contours as native end arcs and straight segments. */
class CapsuleRingCanvasRenderer {
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val oval = RectF()
    private val topContentClip = Path()
    private var clippedGeometry: RingGeometry? = null
    private var clippedRevision = Int.MIN_VALUE
    private var topContentClipReady = false
    private var measuredGeometry: RingGeometry? = null
    private var measuredRevision = Int.MIN_VALUE
    private var runs = FloatArray(0)
    private var runCount = 0
    private var totalLength = 0.0f
    private val segmentBoundaries = FloatArray(7)

    fun drawPositioned(
        canvas: Canvas,
        geometry: RingGeometry,
        battery: Int,
        plainTint: Int,
        batteryTint: Int,
        opacity: Float
    ) {
        if (geometry.kind != RingGeometry.Kind.CAPSULE || !geometry.valid() || opacity <= 0.0f) return
        updateGeometry(geometry)
        if (this.runCount == 0 || this.totalLength <= 0.0f) return

        var clipSave = -1
        try {
            if (geometry.hasTopContentOutline() && updateTopContentClip(geometry)) {
                clipSave = canvas.save()
                canvas.clipOutPath(this.topContentClip)
            }

            val trackTint = RingTrackStyle.tint(true, battery, plainTint, batteryTint)
            configure(this.trackPaint, trackTint, RingTrackStyle.alpha(true), geometry.strokeWidth, opacity)
            drawRange(canvas, geometry, 0.0f, this.totalLength, this.trackPaint)
            if (battery <= 0) return

            configure(this.fillPaint, batteryTint, 255, geometry.strokeWidth, opacity)
            val progress = Motion.clamp(min(100, battery) / 100.0f)
            drawRange(
                canvas,
                geometry,
                this.totalLength * (1.0f - progress),
                this.totalLength,
                this.fillPaint
            )
        } finally {
            if (clipSave >= 0) canvas.restoreToCount(clipSave)
        }
    }

    /** Draws capsule transfer layers and their moving head using analytic line/arc segments. */
    @JvmOverloads
    fun drawTransfer(
        canvas: Canvas,
        geometry: RingGeometry,
        trackTint: Int,
        trackAlpha: Int,
        trackVisible: Boolean,
        traceProgress: Float,
        traceAlpha: Float,
        batteryTint: Int,
        fillProgress: Float,
        pointVisible: Boolean,
        pointProgress: Float,
        opacity: Float,
        retraction: Float = 0f
    ): Boolean {
        if (geometry.kind != RingGeometry.Kind.CAPSULE || !geometry.valid() || opacity <= 0.0f) return false
        updateGeometry(geometry)
        if (this.runCount == 0 || this.totalLength <= 0.0f) return false
        val start = this.totalLength * Motion.clamp(retraction)

        var clipSave = -1
        try {
            if (geometry.hasTopContentOutline() && updateTopContentClip(geometry)) {
                clipSave = canvas.save()
                canvas.clipOutPath(this.topContentClip)
            }
            if (trackVisible) {
                configure(this.trackPaint, trackTint, trackAlpha, geometry.strokeWidth, opacity)
                drawRange(canvas, geometry, start, this.totalLength, this.trackPaint)
            }
            if (traceAlpha > 0.0f) {
                configure(this.trackPaint, trackTint, trackAlpha, geometry.strokeWidth, opacity * traceAlpha)
                drawRange(
                    canvas, geometry, start,
                    this.totalLength * Motion.clamp(traceProgress), this.trackPaint
                )
            }
            if (fillProgress > 0.0f) {
                configure(this.fillPaint, batteryTint, 255, geometry.strokeWidth, opacity)
                val progress = Motion.clamp(fillProgress)
                drawRange(
                    canvas, geometry, max(start, this.totalLength * (1.0f - progress)), this.totalLength, this.fillPaint
                )
            }
            if (pointVisible) {
                val source = sourceAtPositionedDistance(
                    geometry, this.totalLength * Motion.clamp(pointProgress)
                )
                configure(this.fillPaint, batteryTint, 255, geometry.strokeWidth, opacity)
                this.fillPaint.setStyle(Paint.Style.FILL)
                canvas.drawCircle(
                    geometry.rawPointX(source), geometry.rawPointY(source),
                    geometry.strokeWidth / 2.0f, this.fillPaint
                )
            }
        } finally {
            if (clipSave >= 0) canvas.restoreToCount(clipSave)
        }
        return true
    }

    private fun updateGeometry(geometry: RingGeometry) {
        if (this.measuredGeometry === geometry && this.measuredRevision == geometry.revision) return
        this.measuredGeometry = geometry
        this.measuredRevision = geometry.revision
        updateSegments(geometry)
        this.runCount = 0
        val pointCount = geometry.contourPointCount()
        if (pointCount <= 0) {
            val boundary = geometry.rawContourBoundary()
            val length = geometry.baseLength()
            if (boundary > 0.0f && boundary < length) {
                val separation = min(0.0001f, min(boundary, length - boundary) * 0.5f)
                ensureRunCapacity(2)
                storeRun(0, 0.0f, boundary - separation, 0.0f, boundary, -1, -1)
                storeRun(1, boundary + separation, length, boundary, length, -1, -1)
            } else {
                ensureRunCapacity(1)
                storeRun(0, 0.0f, length, 0.0f, length, -1, -1)
            }
            this.totalLength = length
            return
        }

        ensureRunCapacity(pointCount)
        var first = 0
        for (index in 1 until pointCount) {
            if (geometry.contourStartsAt(index)) {
                storeRun(
                    this.runCount,
                    geometry.contourPointSourceDistance(first),
                    geometry.contourPointSourceDistance(index - 1),
                    geometry.contourPointDistance(first),
                    geometry.contourPointDistance(index - 1),
                    first,
                    index - 1
                )
                first = index
            }
        }
        storeRun(
            this.runCount,
            geometry.contourPointSourceDistance(first),
            geometry.contourPointSourceDistance(pointCount - 1),
            geometry.contourPointDistance(first),
            geometry.contourPointDistance(pointCount - 1),
            first,
            pointCount - 1
        )
        this.totalLength = geometry.contourPointDistance(pointCount - 1)
    }

    private fun updateSegments(geometry: RingGeometry) {
        val scale = geometry.capsuleScale
        val radius = geometry.radius
        var distance = 0.0f
        this.segmentBoundaries[0] = distance
        distance += max(0.0f, geometry.right - radius - geometry.bottomRightX) * scale
        this.segmentBoundaries[1] = distance
        distance += Math.PI.toFloat() * radius * scale
        this.segmentBoundaries[2] = distance
        distance += max(0.0f, geometry.right - radius - geometry.topRightX) * scale
        this.segmentBoundaries[3] = distance
        distance += max(0.0f, geometry.topLeftX - radius) * scale
        this.segmentBoundaries[4] = distance
        distance += Math.PI.toFloat() * radius * scale
        this.segmentBoundaries[5] = distance
        distance += max(0.0f, geometry.bottomLeftX - radius) * scale
        this.segmentBoundaries[6] = distance
    }

    private fun ensureRunCapacity(maximumRuns: Int) {
        val required = maximumRuns * RUN_STRIDE
        if (this.runs.size < required) this.runs = FloatArray(required)
    }

    private fun storeRun(
        run: Int,
        sourceStart: Float,
        sourceEnd: Float,
        pathStart: Float,
        pathEnd: Float,
        pointStart: Int,
        pointEnd: Int
    ) {
        if (sourceEnd <= sourceStart || pathEnd <= pathStart) return
        val offset = run * RUN_STRIDE
        this.runs[offset] = sourceStart
        this.runs[offset + 1] = sourceEnd
        this.runs[offset + 2] = pathStart
        this.runs[offset + 3] = pathEnd
        this.runs[offset + 4] = pointStart.toFloat()
        this.runs[offset + 5] = pointEnd.toFloat()
        this.runCount++
    }

    private fun drawRange(canvas: Canvas, geometry: RingGeometry, start: Float, end: Float, paint: Paint) {
        if (end <= start) return
        drawCapsuleStrokeLayer(
            canvas, paint, geometry.capsuleOriginX, geometry.capsuleOriginY,
            geometry.capsuleOriginX + geometry.width * geometry.capsuleScale,
            geometry.capsuleOriginY + geometry.height * geometry.capsuleScale
        ) {
            drawVisibleRuns(canvas, geometry, start, end, paint)
        }
    }

    private fun drawVisibleRuns(canvas: Canvas, geometry: RingGeometry, start: Float, end: Float, paint: Paint) {
        for (run in 0 until this.runCount) {
            val offset = run * RUN_STRIDE
            val sourceStart = this.runs[offset]
            val sourceEnd = this.runs[offset + 1]
            val pathStart = this.runs[offset + 2]
            val pathEnd = this.runs[offset + 3]
            val from = max(start, pathStart)
            val to = min(end, pathEnd)
            if (to <= from) continue
            val pointStart = this.runs[offset + 4].toInt()
            val pointEnd = this.runs[offset + 5].toInt()
            val sourceFrom = sourceAtPathDistance(
                geometry, from, pathStart, pathEnd, sourceStart, sourceEnd, pointStart, pointEnd
            )
            val sourceTo = sourceAtPathDistance(
                geometry, to, pathStart, pathEnd, sourceStart, sourceEnd, pointStart, pointEnd
            )
            drawSourceRange(canvas, geometry, sourceFrom, sourceTo, paint)
        }
    }

    private fun sourceAtPathDistance(
        geometry: RingGeometry,
        distance: Float,
        pathStart: Float,
        pathEnd: Float,
        sourceStart: Float,
        sourceEnd: Float,
        pointStart: Int,
        pointEnd: Int
    ): Float {
        if (pointStart < 0 || pointEnd <= pointStart) {
            return sourceStart + (sourceEnd - sourceStart) * ((distance - pathStart) / (pathEnd - pathStart))
        }
        var low = pointStart
        var high = pointEnd
        while (low < high) {
            val middle = (low + high) ushr 1
            if (geometry.contourPointDistance(middle) < distance) low = middle + 1 else high = middle
        }
        if (low <= pointStart) return sourceStart
        val before = low - 1
        val beforeDistance = geometry.contourPointDistance(before)
        val afterDistance = geometry.contourPointDistance(low)
        if (afterDistance <= beforeDistance) return geometry.contourPointSourceDistance(low)
        val fraction = (distance - beforeDistance) / (afterDistance - beforeDistance)
        val beforeSource = geometry.contourPointSourceDistance(before)
        val afterSource = geometry.contourPointSourceDistance(low)
        return beforeSource + (afterSource - beforeSource) * fraction
    }

    private fun sourceAtPositionedDistance(geometry: RingGeometry, distance: Float): Float {
        for (run in 0 until this.runCount) {
            val offset = run * RUN_STRIDE
            val pathStart = this.runs[offset + 2]
            val pathEnd = this.runs[offset + 3]
            if (distance < pathStart || distance > pathEnd) continue
            return sourceAtPathDistance(
                geometry, distance, pathStart, pathEnd,
                this.runs[offset], this.runs[offset + 1],
                this.runs[offset + 4].toInt(), this.runs[offset + 5].toInt()
            )
        }
        val last = (this.runCount - 1) * RUN_STRIDE
        return this.runs[last + 1]
    }

    private fun drawSourceRange(canvas: Canvas, geometry: RingGeometry, start: Float, end: Float, paint: Paint) {
        val scale = geometry.capsuleScale
        val radius = geometry.radius
        for (segment in 0 until SEGMENT_COUNT) {
            val segmentStart = this.segmentBoundaries[segment]
            val segmentEnd = this.segmentBoundaries[segment + 1]
            val length = segmentEnd - segmentStart
            if (length <= 0.0f || segmentEnd <= start || segmentStart >= end) continue
            val from = max(0.0f, (start - segmentStart) / length)
            val to = min(1.0f, (end - segmentStart) / length)
            if (to <= from) continue
            drawSegment(canvas, geometry, segment, from, to, radius, scale, paint)
        }
    }

    private fun drawSegment(
        canvas: Canvas,
        geometry: RingGeometry,
        segment: Int,
        from: Float,
        to: Float,
        radius: Float,
        scale: Float,
        paint: Paint
    ) {
        val originX = geometry.capsuleOriginX
        val originY = geometry.capsuleOriginY
        when (segment) {
            RIGHT_ARC -> {
                this.oval.set(
                    originX + (geometry.right - 2.0f * radius) * scale,
                    originY,
                    originX + geometry.right * scale,
                    originY + geometry.height * scale
                )
                canvas.drawArc(this.oval, 270.0f + 180.0f * (1.0f - to), 180.0f * (to - from), false, paint)
            }
            LEFT_ARC -> {
                this.oval.set(
                    originX,
                    originY,
                    originX + 2.0f * radius * scale,
                    originY + geometry.height * scale
                )
                canvas.drawArc(this.oval, 90.0f + 180.0f * (1.0f - to), 180.0f * (to - from), false, paint)
            }
            else -> {
                val startX: Float
                val endX: Float
                val y: Float
                when (segment) {
                    BOTTOM_RIGHT_LINE -> {
                        startX = geometry.bottomRightX
                        endX = geometry.right - radius
                        y = geometry.height
                    }
                    TOP_RIGHT_LINE -> {
                        startX = geometry.right - radius
                        endX = geometry.topRightX
                        y = 0.0f
                    }
                    TOP_LEFT_LINE -> {
                        startX = geometry.topLeftX
                        endX = radius
                        y = 0.0f
                    }
                    else -> {
                        startX = radius
                        endX = geometry.bottomLeftX
                        y = geometry.height
                    }
                }
                val x1 = originX + (startX + ((endX - startX) * from)) * scale
                val x2 = originX + (startX + ((endX - startX) * to)) * scale
                val localY = originY + y * scale
                canvas.drawLine(x1, localY, x2, localY, paint)
            }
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
        for (index in 2 until outline.size step 2) this.topContentClip.lineTo(outline[index], outline[index + 1])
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

    private companion object {
        const val RUN_STRIDE = 6
        const val SEGMENT_COUNT = 6
        const val BOTTOM_RIGHT_LINE = 0
        const val RIGHT_ARC = 1
        const val TOP_RIGHT_LINE = 2
        const val TOP_LEFT_LINE = 3
        const val LEFT_ARC = 4
    }
}

/** Applies opacity once to overlapping native arc/line joins within one logical stroke. */
internal inline fun drawCapsuleStrokeLayer(
    canvas: Canvas, paint: Paint, left: Float, top: Float, right: Float, bottom: Float,
    draw: () -> Unit
) {
    val alpha = paint.alpha
    if (alpha <= 0) return
    if (alpha >= 255) {
        draw()
        return
    }
    val margin = paint.strokeWidth / 2.0f + 1.0f
    val save = canvas.saveLayerAlpha(left - margin, top - margin, right + margin, bottom + margin, alpha)
    try {
        paint.alpha = 255
        draw()
    } finally {
        paint.alpha = alpha
        canvas.restoreToCount(save)
    }
}
