package com.cyzah.circular.hook.runtime

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.widget.ImageView
import java.util.WeakHashMap
import kotlin.math.max
import kotlin.math.min

/** Measures drawable ink once per stable state so native signal motion keeps optical bounds. */
internal class NativeDrawableOpticalSampler {
    private data class Sample(
        val width: Int,
        val height: Int,
        val level: Int,
        val stateHash: Int,
        val tintHash: Int,
        val alpha: Int,
        val bounds: RectF
    )

    private val cache = WeakHashMap<Drawable, Sample>()

    fun bounds(image: ImageView, drawable: Drawable): RectF? {
        val state = drawable.constantState ?: return null
        val width = drawable.bounds.width()
        val height = drawable.bounds.height()
        if (width <= 0 || height <= 0 || width > 512 || height > 512) return null
        val stateHash = drawable.state.contentHashCode()
        val tintHash = image.imageTintList?.hashCode() ?: 0
        cache[drawable]?.let { sample ->
            if (sample.width == width && sample.height == height && sample.level == drawable.level
                && sample.stateHash == stateHash && sample.tintHash == tintHash
                && sample.alpha == drawable.alpha
            ) return RectF(sample.bounds)
        }
        val scale = min(4, max(1, 512 / max(width, height)))
        val bitmap = try { Bitmap.createBitmap(width * scale, height * scale, Bitmap.Config.ARGB_8888) }
        catch (_: Throwable) { return null }
        try {
            val clone = state.newDrawable(image.resources).mutate()
            clone.bounds = android.graphics.Rect(0, 0, bitmap.width, bitmap.height)
            clone.state = drawable.state
            clone.level = drawable.level
            clone.alpha = drawable.alpha
            clone.colorFilter = drawable.colorFilter
            clone.setTintList(image.imageTintList)
            clone.draw(Canvas(bitmap))
            val pixel = IntArray(bitmap.width)
            var left = bitmap.width
            var top = bitmap.height
            var right = -1
            var bottom = -1
            for (y in 0 until bitmap.height) {
                bitmap.getPixels(pixel, 0, bitmap.width, 0, y, bitmap.width, 1)
                for (x in pixel.indices) if ((pixel[x] ushr 24) > 8) {
                    left = min(left, x)
                    top = min(top, y)
                    right = max(right, x)
                    bottom = max(bottom, y)
                }
            }
            if (right < left || bottom < top) return null
            val ink = RectF(
                left / scale.toFloat(), top / scale.toFloat(),
                (right + 1) / scale.toFloat(), (bottom + 1) / scale.toFloat()
            )
            if (cache.size >= 16) cache.clear()
            cache[drawable] = Sample(width, height, drawable.level, stateHash, tintHash, drawable.alpha, RectF(ink))
            return ink
        } catch (_: Throwable) {
            return null
        } finally { bitmap.recycle() }
    }
}
