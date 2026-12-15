package com.cyzah.circular.core.graphics

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import com.cyzah.circular.core.graphics.animation.Motion
import com.cyzah.circular.core.graphics.geometry.ContourLengths
import com.cyzah.circular.core.graphics.geometry.RingGeometry
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Android path cache for an exact [RingGeometry].
 */
class RingPathAdapter {
    private val path = Path()
    private val segment = Path()
    private val measure = PathMeasure()
    private val oval = RectF()
    private val position = FloatArray(2)
    private val tangent = FloatArray(2)
    private val contours = ContourLengths()
    private val contentStroke = ContentClippedStroke()
    private var revision = Int.MIN_VALUE
    private var geometry: RingGeometry? = null

    fun update(geometry: RingGeometry?) {
        val sameGeometry = this.geometry == geometry
        this.geometry = geometry
        if (geometry == null || !geometry.valid()) {
            this.revision = Int.MIN_VALUE
            this.contours.reset()
            return
        }
        if (sameGeometry && this.revision == geometry.revision) {
            return
        }
        this.revision = geometry.revision
        this.path.reset()
        this.contentStroke.update(
            geometry.topContentOutline(), geometry.topContentExtension(true),
            geometry.topContentExtension(false)
        )
        if (geometry.hasContentCutouts()) {
            for (i in 0..<geometry.contourPointCount()) {
                if (geometry.contourStartsAt(i)) this.path.moveTo(geometry.contourPointX(i), geometry.contourPointY(i))
                else this.path.lineTo(geometry.contourPointX(i), geometry.contourPointY(i))
            }
        } else if (geometry.kind == RingGeometry.Kind.CAPSULE) {
            buildCapsule(geometry)
        } else if (geometry.kind == RingGeometry.Kind.CIRCULAR) {
            buildCircular(geometry)
        }
        this.measure.setPath(this.path, false)
        this.contours.reset()
        do {
            this.contours.add(this.measure.getLength())
        } while (this.measure.nextContour())
    }

    fun valid(): Boolean {
        return this.geometry != null && this.geometry!!.valid()
                && this.contours.total() > 0.0f
    }

    fun length(): Float {
        return if (valid()) this.contours.total() else 0.0f
    }

    fun getPositionX(progress: Float): Float {
        sample(progress)
        return this.position[0]
    }

    fun getPositionY(progress: Float): Float {
        sample(progress)
        return this.position[1]
    }

    fun getTangentX(progress: Float): Float {
        sample(progress)
        return this.tangent[0]
    }

    fun getTangentY(progress: Float): Float {
        sample(progress)
        return this.tangent[1]
    }

    fun drawPrefix(
        canvas: Canvas,
        progress: Float,
        paint: Paint?
    ) {
        drawRange(canvas, 0.0f, Motion.clamp(progress), paint)
    }

    fun drawSuffix(
        canvas: Canvas,
        progress: Float,
        paint: Paint?
    ) {
        drawRange(
            canvas,
            1.0f - Motion.clamp(progress),
            1.0f,
            paint
        )
    }

    fun drawTrack(canvas: Canvas, paint: Paint?) {
        if (!valid()) {
            return
        }
        if (this.contentStroke.active()) {
            this.contentStroke.draw(canvas, this.path, this.measure, this.contours, paint!!, 0f, 1f)
        } else {
            canvas.drawPath(this.path, paint!!)
        }
    }

    fun drawRange(
        canvas: Canvas,
        start: Float,
        end: Float,
        paint: Paint?
    ) {
        if (!valid() || end <= start) {
            return
        }
        if (this.contentStroke.active()) {
            this.contentStroke.draw(canvas, this.path, this.measure, this.contours, paint!!, start, end)
            return
        }
        val globalStart = this.contours.total() * Motion.clamp(start)
        val globalEnd = this.contours.total() * Motion.clamp(end)
        this.measure.setPath(this.path, false)
        for (contour in 0..<this.contours.count()) {
            val contourStart = this.contours.start(contour)
            val contourEnd = (contourStart
                    + this.contours.length(contour))
            val localStart = max(globalStart, contourStart) - contourStart
            val localEnd = min(globalEnd, contourEnd) - contourStart
            if (localEnd > localStart) {
                this.segment.reset()
                val extracted = this.measure.getSegment(
                    localStart,
                    localEnd,
                    this.segment,
                    true
                )
                if (extracted) {
                    canvas.drawPath(this.segment, paint!!)
                }
            }
            if (!this.measure.nextContour()) {
                break
            }
        }
    }

    private fun sample(progress: Float) {
        this.position[0] = 0.0f
        this.position[1] = 0.0f
        this.tangent[0] = 0.0f
        this.tangent[1] = 0.0f
        if (!valid()) {
            return
        }
        val contour = this.contours.contourAt(progress)
        if (contour < 0 || !moveToContour(contour)) {
            return
        }
        this.measure.getPosTan(
            this.contours.localDistance(contour, progress),
            this.position,
            this.tangent
        )
    }

    private fun moveToContour(contour: Int): Boolean {
        this.measure.setPath(this.path, false)
        for (index in 0..<contour) {
            if (!this.measure.nextContour()) {
                return false
            }
        }
        return true
    }

    private fun buildCircular(geometry: RingGeometry) {
        this.oval.set(
            geometry.left,
            geometry.top,
            geometry.right,
            geometry.bottom
        )
        val start = 90.0f - geometry.bottomRightAngle
        this.path.moveTo(geometry.startX, geometry.startY)
        if (geometry.rightSideSweep > 0) {
            this.path.arcTo(this.oval, start, -geometry.rightSideSweep, false)
        }
        val leftStart = 270.0f - geometry.topLeftAngle
        val leftStartRadians = Math.toRadians(leftStart.toDouble()).toFloat()
        if (!geometry.continuousContour()) {
            this.path.moveTo(
                geometry.centreX
                        + (geometry.width * .5f
                        * cos(leftStartRadians.toDouble()).toFloat()),
                geometry.centreY
                        + (geometry.height * .5f
                        * sin(leftStartRadians.toDouble()).toFloat())
            )
        }
        if (geometry.leftSideSweep > 0) {
            this.path.arcTo(this.oval, leftStart, -geometry.leftSideSweep, false)
        }
    }

    private fun buildCapsule(geometry: RingGeometry) {
        val radius = geometry.radius
        this.path.moveTo(geometry.startX, geometry.startY)
        this.path.lineTo(
            capsuleX(geometry, geometry.right - radius),
            capsuleY(geometry, geometry.height)
        )
        this.oval.set(
            capsuleX(geometry, geometry.right - (radius * 2.0f)),
            capsuleY(geometry, 0.0f),
            capsuleX(geometry, geometry.right),
            capsuleY(geometry, geometry.height)
        )
        this.path.arcTo(this.oval, 90.0f, -180.0f, false)
        this.path.lineTo(
            capsuleX(geometry, geometry.topRightX),
            capsuleY(geometry, 0.0f)
        )
        if (!geometry.continuousContour()) {
            this.path.moveTo(
                capsuleX(geometry, geometry.topLeftX),
                capsuleY(geometry, 0.0f)
            )
        }
        this.path.lineTo(
            capsuleX(geometry, radius),
            capsuleY(geometry, 0.0f)
        )
        this.oval.set(
            capsuleX(geometry, 0.0f),
            capsuleY(geometry, 0.0f),
            capsuleX(geometry, radius * 2.0f),
            capsuleY(geometry, geometry.height)
        )
        this.path.arcTo(this.oval, 270.0f, -180.0f, false)
        this.path.lineTo(geometry.endX, geometry.endY)
    }

    companion object {
        private fun capsuleX(geometry: RingGeometry, localX: Float): Float {
            return geometry.capsuleOriginX + (localX * geometry.capsuleScale)
        }

        private fun capsuleY(geometry: RingGeometry, localY: Float): Float {
            return geometry.capsuleOriginY + (localY * geometry.capsuleScale)
        }
    }
}

/** Builds the painted stroke before removing the actual expanded top-content outline. */
internal class ContentClippedStroke {
    private val mask = Path()
    private val centreline = Path()
    private val filled = Path()
    private val combined = Path()
    private val circle = Path()
    private val segment = Path()
    private val strokePaint = Paint()
    private val fillPaint = Paint()
    private val startPosition = FloatArray(2)
    private val endPosition = FloatArray(2)
    private var rightExtension = EMPTY
    private var leftExtension = EMPTY
    private var enabled = false

    fun active(): Boolean = enabled

    fun update(outline: FloatArray, rightExtension: FloatArray, leftExtension: FloatArray) {
        enabled = false
        this.rightExtension = if (validPoints(rightExtension, 2)) rightExtension else EMPTY
        this.leftExtension = if (validPoints(leftExtension, 2)) leftExtension else EMPTY
        mask.reset()
        if (!validPoints(outline, 3)) {
            enabled = this.rightExtension.isNotEmpty() || this.leftExtension.isNotEmpty()
            return
        }
        try {
            mask.moveTo(outline[0], outline[1])
            for (index in 2 until outline.size step 2) mask.lineTo(outline[index], outline[index + 1])
            mask.close()
            enabled = !mask.isEmpty
        } catch (_: RuntimeException) {
            enabled = false
        } catch (_: LinkageError) {
            enabled = false
        }
    }

    fun draw(
        canvas: Canvas, source: Path, measure: PathMeasure, contours: ContourLengths,
        paint: Paint, start: Float, end: Float
    ) {
        val from = Motion.clamp(start)
        val to = Motion.clamp(end)
        if (to <= from || contours.total() <= 0f) return
        // With no extended terminals, clipping the native round stroke is the
        // same geometry as expanding and subtracting its fill on the CPU.
        if (enabled && rightExtension.isEmpty() && leftExtension.isEmpty()
            && !mask.isEmpty && canvas.isHardwareAccelerated
            && paint.style == Paint.Style.STROKE && paint.strokeCap == Paint.Cap.ROUND
        ) {
            val save = canvas.save()
            try {
                canvas.clipOutPath(mask)
                drawLegacy(canvas, source, measure, contours, paint, from, to)
            } finally {
                canvas.restoreToCount(save)
            }
            return
        }
        val ready = if (enabled) try {
            build(source, measure, contours, paint, from, to)
        } catch (_: RuntimeException) {
            false
        } catch (_: LinkageError) {
            false
        } else false
        if (ready) {
            fillPaint.set(paint)
            fillPaint.style = Paint.Style.FILL
            canvas.drawPath(combined, fillPaint)
        } else {
            drawLegacy(canvas, source, measure, contours, paint, from, to)
        }
    }

    private fun build(
        source: Path, measure: PathMeasure, contours: ContourLengths,
        paint: Paint, start: Float, end: Float
    ): Boolean {
        if (!paint.strokeWidth.isFinite() || paint.strokeWidth <= 0f) return false
        strokePaint.set(paint)
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeCap = Paint.Cap.BUTT
        combined.reset()
        measure.setPath(source, false)
        val globalStart = contours.total() * start
        val globalEnd = contours.total() * end
        for (contour in 0..<contours.count()) {
            val length = contours.length(contour)
            val offset = contours.start(contour)
            val localStart = max(0f, globalStart - offset)
            val localEnd = min(length, globalEnd - offset)
            if (localEnd > localStart) {
                if (!buildContour(measure, length, localStart, localEnd, paint.strokeWidth / 2f)) return false
                if (combined.isEmpty) combined.set(filled)
                else if (!combined.op(filled, Path.Op.UNION)) return false
            }
            if (!measure.nextContour()) break
        }
        return combined.op(mask, Path.Op.DIFFERENCE)
    }

    private fun buildContour(
        measure: PathMeasure, length: Float, start: Float, end: Float, radius: Float
    ): Boolean {
        if (!measure.getPosTan(start, startPosition, null)
            || !measure.getPosTan(end, endPosition, null)
        ) return false
        val extendStart = start == 0f && matches(leftExtension, startPosition)
        val extendEnd = end == length && matches(rightExtension, endPosition)
        centreline.reset()
        if (extendStart) {
            centreline.moveTo(leftExtension[leftExtension.size - 2], leftExtension.last())
            for (index in leftExtension.size - 4 downTo 0 step 2) {
                centreline.lineTo(leftExtension[index], leftExtension[index + 1])
            }
        }
        if (!measure.getSegment(start, end, centreline, !extendStart)) return false
        if (extendEnd) for (index in 2 until rightExtension.size step 2) {
            centreline.lineTo(rightExtension[index], rightExtension[index + 1])
        }
        filled.reset()
        if (!strokePaint.getFillPath(centreline, filled)) return false
        if (!extendStart && !addRoundCap(startPosition, radius)) return false
        if (!extendEnd && !addRoundCap(endPosition, radius)) return false
        return true
    }

    private fun addRoundCap(position: FloatArray, radius: Float): Boolean {
        circle.reset()
        circle.addCircle(position[0], position[1], radius, Path.Direction.CW)
        return filled.op(circle, Path.Op.UNION)
    }

    private fun drawLegacy(
        canvas: Canvas, source: Path, measure: PathMeasure, contours: ContourLengths,
        paint: Paint, start: Float, end: Float
    ) {
        val globalStart = contours.total() * start
        val globalEnd = contours.total() * end
        measure.setPath(source, false)
        for (contour in 0..<contours.count()) {
            val offset = contours.start(contour)
            val localStart = max(0f, globalStart - offset)
            val localEnd = min(contours.length(contour), globalEnd - offset)
            if (localEnd > localStart) {
                segment.reset()
                if (measure.getSegment(localStart, localEnd, segment, true)) canvas.drawPath(segment, paint)
            }
            if (!measure.nextContour()) break
        }
    }

    companion object {
        private val EMPTY = FloatArray(0)
        private const val MATCH_DISTANCE_SQUARED = 0.03f * 0.03f

        private fun validPoints(points: FloatArray, minimum: Int): Boolean {
            return points.size >= minimum * 2 && points.size % 2 == 0 && points.all { it.isFinite() }
        }

        private fun matches(extension: FloatArray, position: FloatArray): Boolean {
            if (extension.isEmpty()) return false
            val dx = extension[0] - position[0]
            val dy = extension[1] - position[1]
            return dx * dx + dy * dy <= MATCH_DISTANCE_SQUARED
        }
    }
}
