package com.cyzah.circular.core.graphics

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Caches rendered top-content ink and its clear, horizontally filled exterior. */
class RingContentOutline {
    private class Part(var key: List<Any?>, val localInk: Path, val ink: Path, var valid: Boolean) {
        var x = 0f
        var y = 0f
        var scaleX = 1f
        var scaleY = 1f
        var relativeX = Float.NaN
        var relativeY = Float.NaN
        var placedScaleX = Float.NaN
        var placedScaleY = Float.NaN
        var revision = 0
        var placedRevision = -1
        var needsPlacement = true
    }

    private val parts = ArrayList<Part>()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint()
    private val matrix = Matrix()
    private val bounds = RectF()
    private var count = 0
    private var cachedCount = -1
    private var cachedClearance = Float.NaN
    private var cachedAnchorX = Float.NaN
    private var cachedAnchorY = Float.NaN
    private var changed = true
    private var failed = false
    private var localEnvelope = EMPTY
    private var envelope = EMPTY

    fun begin() {
        count = 0
        changed = false
        failed = false
    }

    fun addText(text: String, x: Float, y: Float, paint: Paint) {
        if (text.isEmpty()) return
        val key = try {
            if (!finite(x, y, paint.textSize, paint.textScaleX, paint.textSkewX, paint.strokeWidth)) {
                failed = true
                return
            }
            listOf(
                0, text, paint.typeface, paint.textSize, paint.textScaleX, paint.textSkewX,
                paint.textAlign, paint.style, paint.strokeWidth, paint.strokeMiter, paint.strokeJoin,
                paint.strokeCap, paint.flags, paint.hinting, paint.fontFeatureSettings,
                paint.fontVariationSettings, paint.textLocales, paint.isElegantTextHeight
            )
        } catch (_: RuntimeException) {
            failed = true
            return
        } catch (_: LinkageError) {
            failed = true
            return
        }
        part(key, x, y) { ink ->
            textPaint.set(paint)
            val glyphs = Path()
            textPaint.getTextPath(text, 0, text.length, 0f, 0f, glyphs)
            textPaint.getFillPath(glyphs, ink) && !ink.isEmpty
        }
    }

    @JvmOverloads
    fun addPath(
        path: Path, token: Any, x: Float = 0f, y: Float = 0f,
        scaleX: Float = 1f, scaleY: Float = 1f, strokeWidth: Float = 0f
    ) {
        if (!finite(x, y, scaleX, scaleY, strokeWidth) || scaleX == 0f || scaleY == 0f) {
            failed = true
            return
        }
        part(listOf(1, path, token, strokeWidth), x, y, scaleX, scaleY) { ink ->
            if (strokeWidth > 0f) {
                configureFill(strokeWidth)
                if (!fillPaint.getFillPath(path, ink)) return@part false
            } else {
                ink.set(path)
            }
            !ink.isEmpty
        }
    }

    fun addCircle(x: Float, y: Float, radius: Float) {
        if (!finite(x, y, radius) || radius <= 0f) {
            failed = true
            return
        }
        part(listOf(2, radius), x, y) { ink ->
            ink.addCircle(0f, 0f, radius, Path.Direction.CW)
            true
        }
    }

    /** Read-only to callers; rigid translations refresh only this reusable output buffer. */
    fun finish(clearance: Float): FloatArray {
        if (!clearance.isFinite() || clearance < 0f || failed || count == 0) return EMPTY
        val anchorX = parts[0].x
        val anchorY = parts[0].y
        var rebuild = changed || cachedCount != count || cachedClearance != clearance
        for (index in 0..<count) {
            val part = parts[index]
            val relativeX = part.x - anchorX
            val relativeY = part.y - anchorY
            if (part.placedRevision != part.revision
                || !sameRelative(part.relativeX, relativeX) || !sameRelative(part.relativeY, relativeY)
                || part.placedScaleX != part.scaleX || part.placedScaleY != part.scaleY
            ) {
                part.relativeX = relativeX
                part.relativeY = relativeY
                part.placedScaleX = part.scaleX
                part.placedScaleY = part.scaleY
                part.placedRevision = part.revision
                part.needsPlacement = true
                rebuild = true
            }
        }
        if (rebuild) {
            cachedCount = count
            cachedClearance = clearance
            localEnvelope = safely {
                positionParts()
                buildEnvelope(clearance)
            }
            changed = false
        } else if (cachedAnchorX == anchorX && cachedAnchorY == anchorY) {
            return envelope
        }
        cachedAnchorX = anchorX
        cachedAnchorY = anchorY
        if (localEnvelope.isEmpty()) {
            envelope = EMPTY
            return EMPTY
        }
        if (envelope.size != localEnvelope.size) envelope = FloatArray(localEnvelope.size)
        for (index in localEnvelope.indices step 2) {
            envelope[index] = localEnvelope[index] + anchorX
            envelope[index + 1] = localEnvelope[index + 1] + anchorY
        }
        return envelope
    }

    private inline fun part(
        key: List<Any?>, x: Float, y: Float, scaleX: Float = 1f, scaleY: Float = 1f,
        extract: (Path) -> Boolean
    ) {
        val index = count++
        val existing = parts.getOrNull(index)
        if (existing != null && existing.key == key) {
            existing.x = x
            existing.y = y
            existing.scaleX = scaleX
            existing.scaleY = scaleY
            if (!existing.valid) failed = true
            return
        }
        changed = true
        val ink = existing?.localInk ?: Path()
        ink.reset()
        val valid = try {
            extract(ink)
        } catch (_: RuntimeException) {
            false
        } catch (_: LinkageError) {
            false
        }
        val part = existing ?: Part(key, ink, Path(), valid).also { parts.add(it) }
        part.key = key
        part.valid = valid
        part.revision++
        part.x = x
        part.y = y
        part.scaleX = scaleX
        part.scaleY = scaleY
        if (!valid) failed = true
    }

    private fun positionParts() {
        for (index in 0..<count) {
            val part = parts[index]
            if (!part.needsPlacement) continue
            part.ink.set(part.localInk)
            matrix.setScale(part.placedScaleX, part.placedScaleY)
            matrix.postTranslate(part.relativeX, part.relativeY)
            part.ink.transform(matrix)
            part.needsPlacement = false
        }
    }

    private fun buildEnvelope(clearance: Float): FloatArray {
        val union = Path(parts[0].ink)
        for (index in 1..<count) if (!union.op(parts[index].ink, Path.Op.UNION)) return EMPTY
        val flat = union.approximate(FLATNESS)
        if (flat.size < 9 || flat.any { !it.isFinite() }) return EMPTY
        union.computeBounds(bounds, true)
        if (bounds.isEmpty || bounds.width() > MAX_EXTENT || bounds.height() > MAX_EXTENT) return EMPTY
        val rows = max(1, ceil((bounds.height() / ROW_STEP).toDouble()).toInt())
        val left = ArrayList<Float>()
        val right = ArrayList<Float>()
        val y = ArrayList<Float>()
        for (row in 0..rows) {
            val at = bounds.top + bounds.height() * row / rows
            var lo = Float.POSITIVE_INFINITY
            var hi = Float.NEGATIVE_INFINITY
            for (index in 3 until flat.size step 3) {
                // Equal fractions mark a move between disconnected ink contours.
                if (flat[index] == flat[index - 3]) continue
                val ax = flat[index - 2]
                val ay = flat[index - 1]
                val bx = flat[index + 1]
                val by = flat[index + 2]
                if (at < min(ay, by) || at > max(ay, by)) continue
                if (ay == by) {
                    lo = min(lo, min(ax, bx))
                    hi = max(hi, max(ax, bx))
                } else {
                    val x = ax + (bx - ax) * (at - ay) / (by - ay)
                    lo = min(lo, x)
                    hi = max(hi, x)
                }
            }
            // Joining the adjacent nonempty rows also fills gaps between Wi-Fi arcs.
            if (lo <= hi) {
                left.add(lo)
                right.add(hi)
                y.add(at)
            }
        }
        if (y.size < 2) return EMPTY
        val exterior = Path()
        exterior.moveTo(left[0], y[0])
        for (index in 1..<y.size) exterior.lineTo(left[index], y[index])
        for (index in y.indices.reversed()) exterior.lineTo(right[index], y[index])
        exterior.close()
        if (clearance == 0f) return exteriorPolygon(exterior)
        configureFill(clearance * 2f)
        val expanded = Path()
        if (!fillPaint.getFillPath(exterior, expanded)) return EMPTY
        if (!expanded.op(exterior, Path.Op.UNION)) return EMPTY
        return exteriorPolygon(expanded)
    }

    private fun configureFill(strokeWidth: Float) {
        fillPaint.style = Paint.Style.FILL_AND_STROKE
        fillPaint.strokeWidth = strokeWidth
        fillPaint.strokeJoin = Paint.Join.ROUND
        fillPaint.strokeCap = Paint.Cap.ROUND
    }

    private fun exteriorPolygon(path: Path): FloatArray {
        val flat = path.approximate(FLATNESS)
        if (flat.size < 9 || flat.any { !it.isFinite() }) return EMPTY
        var start = 0
        var best = EMPTY
        var bestArea = 0f
        for (end in 3..flat.size step 3) {
            if (end < flat.size && flat[end] != flat[end - 3]) continue
            val points = (end - start) / 3
            if (points >= 3) {
                val polygon = FloatArray(points * 2)
                for (index in 0..<points) {
                    polygon[index * 2] = flat[start + index * 3 + 1]
                    polygon[index * 2 + 1] = flat[start + index * 3 + 2]
                }
                var area = 0f
                for (index in 0..<points) {
                    val next = (index + 1) % points
                    area += polygon[index * 2] * polygon[next * 2 + 1]
                    area -= polygon[next * 2] * polygon[index * 2 + 1]
                }
                if (abs(area) > bestArea) {
                    bestArea = abs(area)
                    best = polygon
                }
            }
            start = end
        }
        return best
    }

    private inline fun safely(action: () -> FloatArray): FloatArray = try {
        action()
    } catch (_: RuntimeException) {
        EMPTY
    } catch (_: LinkageError) {
        EMPTY
    }

    companion object {
        const val TOP_CLEARANCE = 8f
        private val EMPTY = FloatArray(0)
        private const val ROW_STEP = 0.2f
        private const val FLATNESS = 0.025f
        private const val MAX_EXTENT = 2048f
        private fun finite(vararg values: Float): Boolean = values.all { it.isFinite() }
        private fun sameRelative(a: Float, b: Float): Boolean = abs(a - b) <= 0.0001f
    }
}
