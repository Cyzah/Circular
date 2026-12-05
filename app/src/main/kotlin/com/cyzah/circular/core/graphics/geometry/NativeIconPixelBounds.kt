package com.cyzah.circular.core.graphics.geometry

/** Visible alpha bounds for a rasterized native icon, in sampled pixel coordinates. */
object NativeIconPixelBounds {
    @JvmStatic
    fun findAlphaBounds(
        width: Int,
        height: Int,
        pixels: IntArray,
        minimumAlpha: Int,
        out: FloatArray
    ): Boolean {
        if (width <= 0 || height <= 0 || out.size < 4
            || width.toLong() * height.toLong() > pixels.size.toLong()
        ) return false

        var left = width
        var top = height
        var right = -1
        var bottom = -1
        val threshold = minimumAlpha.coerceIn(0, 255)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if ((pixels[row + x] ushr 24) > threshold) {
                    left = minOf(left, x)
                    top = minOf(top, y)
                    right = maxOf(right, x)
                    bottom = maxOf(bottom, y)
                }
            }
        }
        if (right < left || bottom < top) return false

        out[0] = left.toFloat()
        out[1] = top.toFloat()
        out[2] = (right + 1).toFloat()
        out[3] = (bottom + 1).toFloat()
        return true
    }
}
