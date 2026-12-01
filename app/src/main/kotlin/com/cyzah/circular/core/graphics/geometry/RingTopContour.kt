package com.cyzah.circular.core.graphics.geometry

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Immutable ink-clearance silhouette and its intersections with the source ring. */
internal class RingTopContour(ring: RingGeometry, values: FloatArray) {
    val outline = values.clone()
    private val minX = values.indices.step(2).minOf { values[it] }
    private val maxX = values.indices.step(2).maxOf { values[it] }
    private val minY = (1 until values.size step 2).minOf { values[it] }
    private val maxY = (1 until values.size step 2).maxOf { values[it] }
    private var first = Float.POSITIVE_INFINITY
    private var last = Float.NEGATIVE_INFINITY
    val rightExtension: FloatArray
    val leftExtension: FloatArray

    init {
        val boundary = ring.rawContourBoundary()
        if (boundary > 0f && boundary < ring.baseLength()) {
            scan(ring, 0f, boundary - .0001f)
            scan(ring, boundary + .0001f, ring.baseLength())
        } else {
            scan(ring, 0f, ring.baseLength())
        }
        if (first < last) {
            val middle = (first + last) / 2f
            val rightLimit = if (boundary > first && boundary < middle) boundary - .0001f else middle
            val leftLimit = if (boundary < last && boundary > middle) boundary + .0001f else middle
            rightExtension = sample(ring, first, rightLimit)
            leftExtension = sample(ring, last, leftLimit)
        } else {
            rightExtension = EMPTY
            leftExtension = EMPTY
        }
    }

    fun hides(distance: Float): Boolean = distance > first && distance < last

    private fun scan(ring: RingGeometry, from: Float, to: Float) {
        if (to <= from) return
        val steps = max(1, min(8192, ceil((to - from) / .2f).toInt()))
        var previous = from
        var inside = contains(ring.rawPointX(from), ring.rawPointY(from))
        if (inside) { first = min(first, from); last = max(last, from) }
        for (i in 1..steps) {
            val current = from + (to - from) * i / steps
            val next = contains(ring.rawPointX(current), ring.rawPointY(current))
            if (next != inside) {
                var a = previous
                var b = current
                repeat(16) {
                    val mid = (a + b) / 2f
                    if (contains(ring.rawPointX(mid), ring.rawPointY(mid)) == inside) a = mid else b = mid
                }
                val edge = (a + b) / 2f
                first = min(first, edge)
                last = max(last, edge)
            }
            if (next) { first = min(first, current); last = max(last, current) }
            previous = current
            inside = next
        }
    }

    private fun contains(x: Float, y: Float): Boolean {
        if (x < minX || x > maxX || y < minY || y > maxY) return false
        var inside = false
        var j = outline.size - 2
        var i = 0
        while (i < outline.size) {
            val xi = outline[i]
            val yi = outline[i + 1]
            val xj = outline[j]
            val yj = outline[j + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
            j = i
            i += 2
        }
        return inside
    }

    private fun sample(ring: RingGeometry, from: Float, to: Float): FloatArray {
        if (kotlin.math.abs(to - from) <= .0001f) return EMPTY
        val count = max(2, min(2048, ceil(kotlin.math.abs(to - from) / .35f).toInt() + 1))
        return FloatArray(count * 2).also { points ->
            for (i in 0 until count) {
                val at = from + (to - from) * i / (count - 1)
                points[i * 2] = ring.rawPointX(at)
                points[i * 2 + 1] = ring.rawPointY(at)
            }
        }
    }

    companion object {
        private val EMPTY = FloatArray(0)
        fun valid(values: FloatArray): Boolean =
            values.size >= 6 && values.size % 2 == 0 && values.size <= 65536 && values.all { it.isFinite() }
    }
}
