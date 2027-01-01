package com.cyzah.circular.core.graphics

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.cyzah.circular.core.graphics.animation.Motion
import com.cyzah.circular.core.graphics.geometry.EqualRingGeometry
import com.cyzah.circular.core.graphics.geometry.RingGeometry
import com.cyzah.circular.domain.settings.DisplayPolicy
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Draws circular battery tracks as native arcs, clipping only the top-content clearance. */
class CircularRingArcRenderer {
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val batteryPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val topContentClip = Path()
    private val positionedOval = RectF()
    private var clippedGeometry: RingGeometry? = null
    private var clippedRevision = Int.MIN_VALUE
    private var topContentClipReady = false
    private var measuredGeometry: RingGeometry? = null
    private var measuredRevision = Int.MIN_VALUE
    private var measuredLeft = Float.NaN
    private var measuredTop = Float.NaN
    private var measuredRight = Float.NaN
    private var measuredBottom = Float.NaN
    private var measuredStart = Float.NaN
    private var measuredSweep = Float.NaN
    private var hiddenArcIntervals = FloatArray(0)
    private var positionedGeometry: RingGeometry? = null
    private var positionedRevision = Int.MIN_VALUE
    private var positionedRuns = FloatArray(0)
    private var positionedRunCount = 0
    private var positionedLength = 0.0f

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
        val trackSweep = sideSweep * 2.0f
        val topClosed = effectiveTopHalf <= 0.0f
        val trackTint = if (battery == 0) batteryTint else statusTint
        configure(this.trackPaint, trackTint, 48, 7.5f * weight, opacity)

        var clipSave = -1
        try {
            var hiddenIntervals = EMPTY_INTERVALS
            if (hasTopOutline && updateTopContentClip(geometry)) {
                hiddenIntervals = updateHiddenArcIntervals(geometry, ring, leftStart, trackSweep)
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
            configure(this.batteryPaint, batteryTint, 255, 7.5f * weight, opacity)
            if (topClosed) {
                val visibleSweep = max(0.0f, trackSweep - hiddenSweep(hiddenIntervals))
                val visibleFill = visibleSweep * min(100, battery) / 100.0f
                val fillSweep = sweepForVisibleProgress(visibleFill, hiddenIntervals, trackSweep)
                if (fillSweep <= 0.0f) return
                val fillStart = leftStart + EqualRingGeometry.fillStartOffsetDegrees(
                    geometry.style, topClosed, 7.5f * weight, ring.width() / 2.0f
                )
                canvas.drawArc(ring, fillStart, fillSweep, false, this.batteryPaint)
            } else {
                val fillSweep = trackSweep * min(100, battery) / 100.0f
                canvas.drawArc(ring, leftStart, min(sideSweep, fillSweep), false, this.batteryPaint)
                if (fillSweep > sideSweep) {
                    canvas.drawArc(ring, rightStart, fillSweep - sideSweep, false, this.batteryPaint)
                }
            }
        } finally {
            if (clipSave >= 0) canvas.restoreToCount(clipSave)
        }
    }

    /** Draws positioned circular contours as native arcs split at their visible cutout runs. */
    fun drawPositioned(
        canvas: Canvas,
        geometry: RingGeometry,
        battery: Int,
        statusTint: Int,
        batteryTint: Int,
        opacity: Float
    ) {
        if (geometry.kind != RingGeometry.Kind.CIRCULAR || !geometry.valid() || opacity <= 0.0f) return
        updatePositionedRuns(geometry)
        if (this.positionedRunCount == 0 || this.positionedLength <= 0.0f) return

        var clipSave = -1
        try {
            if (geometry.hasTopContentOutline() && updateTopContentClip(geometry)) {
                clipSave = canvas.save()
                canvas.clipOutPath(this.topContentClip)
            }

            val trackTint = if (battery <= 0) batteryTint else statusTint
            configure(this.trackPaint, trackTint, 48, geometry.strokeWidth, opacity)
            drawPositionedRange(canvas, geometry, this.trackPaint, 0.0f, this.positionedLength)
            if (battery <= 0) return

            configure(this.batteryPaint, batteryTint, 255, geometry.strokeWidth, opacity)
            val progress = min(100, battery) / 100.0f
            drawPositionedRange(
                canvas,
                geometry,
                this.batteryPaint,
                this.positionedLength * (1.0f - progress),
                this.positionedLength
            )
        } finally {
            if (clipSave >= 0) canvas.restoreToCount(clipSave)
        }
    }

    /** Draws transfer layers and their moving head over the same native visible arc runs. */
    @JvmOverloads
    fun drawTransfer(
        canvas: Canvas,
        geometry: RingGeometry,
        trackTint: Int,
        trackAlpha: Int,
        trackVisible: Boolean,
        traceAlpha: Float,
        traceProgress: Float,
        batteryTint: Int,
        fillProgress: Float,
        pointVisible: Boolean,
        pointProgress: Float,
        opacity: Float,
        retraction: Float = 0f
    ): Boolean {
        if (geometry.kind != RingGeometry.Kind.CIRCULAR || !geometry.valid() || opacity <= 0.0f) return false
        updatePositionedRuns(geometry)
        if (this.positionedRunCount == 0 || this.positionedLength <= 0.0f) return false
        val start = this.positionedLength * Motion.clamp(retraction)
        var clipSave = -1
        try {
            if (geometry.hasTopContentOutline() && updateTopContentClip(geometry)) {
                clipSave = canvas.save()
                canvas.clipOutPath(this.topContentClip)
            }
            if (trackVisible) {
                configure(this.trackPaint, trackTint, trackAlpha, geometry.strokeWidth, opacity)
                drawPositionedRange(canvas, geometry, this.trackPaint, start, this.positionedLength)
            }
            if (traceAlpha > 0.0f) {
                configure(this.trackPaint, trackTint, trackAlpha, geometry.strokeWidth, opacity * traceAlpha)
                drawPositionedRange(
                    canvas, geometry, this.trackPaint, start,
                    this.positionedLength * Motion.clamp(traceProgress)
                )
            }
            if (fillProgress > 0.0f) {
                configure(this.batteryPaint, batteryTint, 255, geometry.strokeWidth, opacity)
                val progress = Motion.clamp(fillProgress)
                drawPositionedRange(
                    canvas, geometry, this.batteryPaint,
                    max(start, this.positionedLength * (1.0f - progress)), this.positionedLength,
                    EqualRingGeometry.fillStartOffsetDegrees(
                        geometry.style,
                        geometry.hasTopContentOutline() || max(0.0f, geometry.topHalfAngle) <= 0.0f,
                        geometry.strokeWidth,
                        geometry.radius
                    )
                )
            }
            if (pointVisible) {
                val source = positionedSourceAt(geometry, this.positionedLength * Motion.clamp(pointProgress))
                configure(this.batteryPaint, batteryTint, 255, geometry.strokeWidth, opacity)
                this.batteryPaint.setStyle(Paint.Style.FILL)
                canvas.drawCircle(
                    geometry.rawPointX(source), geometry.rawPointY(source),
                    geometry.strokeWidth / 2.0f, this.batteryPaint
                )
            }
        } finally {
            if (clipSave >= 0) canvas.restoreToCount(clipSave)
        }
        return true
    }

    private fun updatePositionedRuns(geometry: RingGeometry) {
        if (this.positionedGeometry === geometry && this.positionedRevision == geometry.revision) return
        this.positionedGeometry = geometry
        this.positionedRevision = geometry.revision
        this.positionedRunCount = 0
        val pointCount = geometry.contourPointCount()
        if (pointCount <= 0) {
            val boundary = geometry.rawContourBoundary()
            val length = geometry.baseLength()
            if (boundary > 0.0f && boundary < length) {
                val separation = min(0.0001f, min(boundary, length - boundary) * 0.5f)
                ensurePositionedRunCapacity(2)
                storePositionedRun(geometry, 0, 0.0f, boundary - separation, 0.0f, boundary, -1, -1)
                storePositionedRun(geometry, 1, boundary + separation, length, boundary, length, -1, -1)
            } else {
                ensurePositionedRunCapacity(1)
                storePositionedRun(geometry, 0, 0.0f, length, 0.0f, length, -1, -1)
            }
            this.positionedLength = length
            return
        }

        ensurePositionedRunCapacity(pointCount)
        var first = 0
        for (index in 1 until pointCount) {
            if (geometry.contourStartsAt(index)) {
                storePositionedRun(
                    geometry,
                    this.positionedRunCount,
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
        storePositionedRun(
            geometry,
            this.positionedRunCount,
            geometry.contourPointSourceDistance(first),
            geometry.contourPointSourceDistance(pointCount - 1),
            geometry.contourPointDistance(first),
            geometry.contourPointDistance(pointCount - 1),
            first,
            pointCount - 1
        )
        this.positionedLength = geometry.contourPointDistance(pointCount - 1)
    }

    private fun ensurePositionedRunCapacity(maximumRuns: Int) {
        val required = maximumRuns * POSITIONED_RUN_STRIDE
        if (this.positionedRuns.size < required) this.positionedRuns = FloatArray(required)
    }

    private fun storePositionedRun(
        geometry: RingGeometry,
        run: Int,
        sourceStart: Float,
        sourceEnd: Float,
        pathStart: Float,
        pathEnd: Float,
        pointStart: Int,
        pointEnd: Int
    ) {
        if (sourceEnd <= sourceStart || pathEnd <= pathStart) return
        val offset = run * POSITIONED_RUN_STRIDE
        this.positionedRuns[offset] = sourceStart
        this.positionedRuns[offset + 1] = sourceEnd
        this.positionedRuns[offset + 2] = pathStart
        this.positionedRuns[offset + 3] = pathEnd
        this.positionedRuns[offset + 4] = pointStart.toFloat()
        this.positionedRuns[offset + 5] = pointEnd.toFloat()
        this.positionedRuns[offset + 6] = extendedOutlineSource(geometry, sourceStart, false)
        this.positionedRuns[offset + 7] = extendedOutlineSource(geometry, sourceEnd, true)
        this.positionedRunCount++
    }

    /** Continue fixed outline terminals under the clip without adding hidden length to progress. */
    private fun extendedOutlineSource(geometry: RingGeometry, source: Float, forward: Boolean): Float {
        val extension = geometry.topContentExtension(forward)
        if (extension.size < 4) return source
        val x = geometry.rawPointX(source)
        val y = geometry.rawPointY(source)
        val dx = x - extension[0]
        val dy = y - extension[1]
        if (dx * dx + dy * dy > OUTLINE_ENDPOINT_DISTANCE_SQUARED) return source
        val radiusX = geometry.width / 2.0f
        val radiusY = geometry.height / 2.0f
        val terminalAngle = atan2(
            ((y - geometry.centreY) / radiusY).toDouble(),
            ((x - geometry.centreX) / radiusX).toDouble()
        )
        val hiddenAngle = atan2(
            ((extension.last() - geometry.centreY) / radiusY).toDouble(),
            ((extension[extension.size - 2] - geometry.centreX) / radiusX).toDouble()
        )
        val angle = normalizeAngle(Math.toDegrees(
            if (forward) terminalAngle - hiddenAngle else hiddenAngle - terminalAngle
        ).toFloat())
        val distance = geometry.radius * Math.toRadians(angle.toDouble()).toFloat()
        return (source + if (forward) distance else -distance).coerceIn(0.0f, geometry.baseLength())
    }

    private fun drawPositionedRange(
        canvas: Canvas,
        geometry: RingGeometry,
        paint: Paint,
        pathStart: Float,
        pathEnd: Float,
        startAngleOffsetDegrees: Float = 0f
    ) {
        for (run in 0 until this.positionedRunCount) {
            val offset = run * POSITIONED_RUN_STRIDE
            val sourceStart = this.positionedRuns[offset]
            val sourceEnd = this.positionedRuns[offset + 1]
            val contourStart = this.positionedRuns[offset + 2]
            val contourEnd = this.positionedRuns[offset + 3]
            val from = max(pathStart, contourStart)
            val to = min(pathEnd, contourEnd)
            if (to <= from) continue
            val firstPoint = this.positionedRuns[offset + 4].toInt()
            val lastPoint = this.positionedRuns[offset + 5].toInt()
            val fromSource = if (from == contourStart) this.positionedRuns[offset + 6] else sourceAtPositionedDistance(
                geometry, from, contourStart, contourEnd, sourceStart, sourceEnd, firstPoint, lastPoint
            )
            val toSource = if (to == contourEnd) this.positionedRuns[offset + 7] else sourceAtPositionedDistance(
                geometry, to, contourStart, contourEnd, sourceStart, sourceEnd, firstPoint, lastPoint
            )
            drawCircularSourceRange(canvas, geometry, fromSource, toSource, paint, startAngleOffsetDegrees)
        }
    }

    private fun positionedSourceAt(geometry: RingGeometry, distance: Float): Float {
        for (run in 0 until this.positionedRunCount) {
            val offset = run * POSITIONED_RUN_STRIDE
            val pathStart = this.positionedRuns[offset + 2]
            val pathEnd = this.positionedRuns[offset + 3]
            if (distance < pathStart || distance > pathEnd) continue
            return sourceAtPositionedDistance(
                geometry, distance, pathStart, pathEnd,
                this.positionedRuns[offset], this.positionedRuns[offset + 1],
                this.positionedRuns[offset + 4].toInt(), this.positionedRuns[offset + 5].toInt()
            )
        }
        val last = (this.positionedRunCount - 1) * POSITIONED_RUN_STRIDE
        return this.positionedRuns[last + 1]
    }

    private fun sourceAtPositionedDistance(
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

    private fun drawCircularSourceRange(
        canvas: Canvas,
        geometry: RingGeometry,
        sourceStart: Float,
        sourceEnd: Float,
        paint: Paint,
        startAngleOffsetDegrees: Float = 0f
    ) {
        if (sourceEnd <= sourceStart) return
        val radiusX = geometry.width / 2.0f
        val radiusY = geometry.height / 2.0f
        if (radiusX <= 0.0f || radiusY <= 0.0f) return
        val startX = (geometry.rawPointX(sourceEnd) - geometry.centreX) / radiusX
        val startY = (geometry.rawPointY(sourceEnd) - geometry.centreY) / radiusY
        val start = normalizeAngle(
            Math.toDegrees(atan2(startY.toDouble(), startX.toDouble())).toFloat() +
                startAngleOffsetDegrees
        )
        // Source distance encodes angle; endpoint subtraction loses a complete revolution.
        val sweep = Math.toDegrees(((sourceEnd - sourceStart) / geometry.radius).toDouble())
            .toFloat().coerceIn(0.0f, 360.0f)
        if (sweep <= ANGLE_EPSILON) return
        this.positionedOval.set(geometry.left, geometry.top, geometry.right, geometry.bottom)
        if (sweep >= 359.999f) {
            canvas.drawOval(this.positionedOval, paint)
            return
        }
        canvas.drawArc(this.positionedOval, start, sweep, false, paint)
    }

    private fun normalizeAngle(angle: Float): Float {
        var normalized = angle % 360.0f
        if (normalized < 0.0f) normalized += 360.0f
        return normalized
    }

    private fun updateHiddenArcIntervals(
        geometry: RingGeometry,
        ring: RectF,
        start: Float,
        sweep: Float
    ): FloatArray {
        if (this.measuredGeometry === geometry && this.measuredRevision == geometry.revision
            && java.lang.Float.compare(this.measuredLeft, ring.left) == 0
            && java.lang.Float.compare(this.measuredTop, ring.top) == 0
            && java.lang.Float.compare(this.measuredRight, ring.right) == 0
            && java.lang.Float.compare(this.measuredBottom, ring.bottom) == 0
            && java.lang.Float.compare(this.measuredStart, start) == 0
            && java.lang.Float.compare(this.measuredSweep, sweep) == 0
        ) {
            return this.hiddenArcIntervals
        }
        this.measuredGeometry = geometry
        this.measuredRevision = geometry.revision
        this.measuredLeft = ring.left
        this.measuredTop = ring.top
        this.measuredRight = ring.right
        this.measuredBottom = ring.bottom
        this.measuredStart = start
        this.measuredSweep = sweep
        this.hiddenArcIntervals = findHiddenArcIntervals(geometry.topContentOutline(), ring, start, sweep)
        return this.hiddenArcIntervals
    }

    /** Returns hidden ranges as pairs of sweep offsets from the native arc start. */
    private fun findHiddenArcIntervals(outline: FloatArray, ring: RectF, start: Float, sweep: Float): FloatArray {
        val radiusX = ring.width() / 2.0f
        val radiusY = ring.height() / 2.0f
        if (outline.size < 6 || outline.size % 2 != 0 || outline.any { !it.isFinite() }
            || !radiusX.isFinite() || !radiusY.isFinite() || radiusX <= 0.0f || radiusY <= 0.0f
            || !start.isFinite() || !sweep.isFinite() || sweep <= 0.0f
        ) {
            return EMPTY_INTERVALS
        }

        val centreX = ring.centerX()
        val centreY = ring.centerY()
        val cuts = ArrayList<Float>(outline.size + 2)
        cuts.add(0.0f)
        cuts.add(sweep)
        val vertexCount = outline.size / 2
        for (index in 0 until vertexCount) {
            val next = (index + 1) % vertexCount
            val x0 = (outline[index * 2] - centreX) / radiusX
            val y0 = (outline[index * 2 + 1] - centreY) / radiusY
            val x1 = (outline[next * 2] - centreX) / radiusX
            val y1 = (outline[next * 2 + 1] - centreY) / radiusY
            val dx = x1 - x0
            val dy = y1 - y0
            val a = dx * dx + dy * dy
            if (a <= INTERSECTION_EPSILON) continue
            val b = 2.0f * (x0 * dx + y0 * dy)
            val c = x0 * x0 + y0 * y0 - 1.0f
            val discriminant = b * b - 4.0f * a * c
            if (discriminant < -INTERSECTION_EPSILON) continue
            val root = sqrt(max(0.0f, discriminant))
            val denominator = 2.0f * a
            val first = (-b - root) / denominator
            val second = (-b + root) / denominator
            appendIntersection(cuts, first, x0, y0, dx, dy, start, sweep)
            if (second - first > INTERSECTION_EPSILON) {
                appendIntersection(cuts, second, x0, y0, dx, dy, start, sweep)
            }
        }

        cuts.sort()
        val intervals = ArrayList<Float>()
        var hiddenStart = -1.0f
        var previous = cuts[0]
        for (index in 1 until cuts.size) {
            val current = cuts[index]
            if (current - previous <= INTERSECTION_EPSILON) continue
            val middle = (previous + current) / 2.0f
            val radians = Math.toRadians((start + middle).toDouble())
            val x = centreX + radiusX * cos(radians).toFloat()
            val y = centreY + radiusY * sin(radians).toFloat()
            if (contains(outline, x, y)) {
                if (hiddenStart < 0.0f) hiddenStart = previous
            } else if (hiddenStart >= 0.0f) {
                intervals.add(hiddenStart)
                intervals.add(previous)
                hiddenStart = -1.0f
            }
            previous = current
        }
        if (hiddenStart >= 0.0f) {
            intervals.add(hiddenStart)
            intervals.add(sweep)
        }
        return intervals.toFloatArray()
    }

    private fun appendIntersection(
        cuts: MutableList<Float>,
        parameter: Float,
        x0: Float,
        y0: Float,
        dx: Float,
        dy: Float,
        start: Float,
        sweep: Float
    ) {
        if (parameter < -INTERSECTION_EPSILON || parameter > 1.0f + INTERSECTION_EPSILON) return
        val x = x0 + dx * parameter.coerceIn(0.0f, 1.0f)
        val y = y0 + dy * parameter.coerceIn(0.0f, 1.0f)
        var offset = Math.toDegrees(atan2(y.toDouble(), x.toDouble())).toFloat() - start
        offset %= 360.0f
        if (offset < 0.0f) offset += 360.0f
        if (offset > sweep + INTERSECTION_EPSILON) return
        cuts.add(offset.coerceIn(0.0f, sweep))
    }

    private fun contains(outline: FloatArray, x: Float, y: Float): Boolean {
        var inside = false
        var previous = outline.size - 2
        var index = 0
        while (index < outline.size) {
            val x1 = outline[index]
            val y1 = outline[index + 1]
            val x0 = outline[previous]
            val y0 = outline[previous + 1]
            if ((y1 > y) != (y0 > y) && x < (x0 - x1) * (y - y1) / (y0 - y1) + x1) {
                inside = !inside
            }
            previous = index
            index += 2
        }
        return inside
    }

    private fun hiddenSweep(intervals: FloatArray): Float {
        var total = 0.0f
        for (index in intervals.indices step 2) total += intervals[index + 1] - intervals[index]
        return total
    }

    private fun sweepForVisibleProgress(progress: Float, intervals: FloatArray, maximum: Float): Float {
        var skipped = 0.0f
        for (index in intervals.indices step 2) {
            val visibleBefore = intervals[index] - skipped
            if (progress <= visibleBefore) return min(maximum, progress + skipped)
            skipped += intervals[index + 1] - intervals[index]
        }
        return min(maximum, progress + skipped)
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

    private companion object {
        val EMPTY_INTERVALS = FloatArray(0)
        const val INTERSECTION_EPSILON = 0.00001f
        const val POSITIONED_RUN_STRIDE = 8
        const val ANGLE_EPSILON = 0.00001f
        const val OUTLINE_ENDPOINT_DISTANCE_SQUARED = 0.03f * 0.03f
    }
}
