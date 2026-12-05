package com.cyzah.circular.core.graphics.geometry

import kotlin.math.max
import android.graphics.Rect
import com.cyzah.circular.core.graphics.StatusNumberPaint

/** Shared readout sizing for the charging glyph that follows the battery digits. */
object ChargeGlyphLayout {
    const val SVG_WIDTH = 9.17f
    const val SVG_HEIGHT = 14.75f
    const val GLYPH_TO_DIGIT_HEIGHT_RATIO = 0.9f
    const val DIGIT_GAP = 4f

    @JvmStatic fun glyphWidth(height: Float): Float {
        val safeHeight = positive(height)
        return safeHeight * SVG_WIDTH / SVG_HEIGHT
    }

    @JvmStatic fun contentWidth(digitsWidth: Float, glyphHeight: Float): Float {
        val digits = positive(digitsWidth)
        val glyph = glyphWidth(glyphHeight)
        return digits + glyph + if (digits > 0f && glyph > 0f) DIGIT_GAP else 0f
    }

    @JvmStatic fun glyphHeight(paint: StatusNumberPaint, digits: String, enabled: Boolean, out: Rect): Float =
        if (enabled) {
            paint.numberBounds(if (digits.isEmpty()) "88" else digits, out)
            glyphHeight(out.height().toFloat())
        } else 0f

    /** Returns a bolt height at 90% of the measured digit ink height. */
    @JvmStatic fun glyphHeight(digitInkHeight: Float): Float =
        positive(digitInkHeight) * GLYPH_TO_DIGIT_HEIGHT_RATIO

    @JvmStatic fun totalReadoutWidth(digitsWidth: Float, glyphHeight: Float, leadingBolt: Boolean): Float {
        val content = contentWidth(digitsWidth, glyphHeight)
        return content + (if (leadingBolt) 15f + (if (content > 0f) DIGIT_GAP else 0f) else 0f)
    }

    @JvmStatic fun groupLeft(centreX: Float, width: Float): Float {
        return finite(centreX) - positive(width) / 2f
    }

    @JvmStatic fun glyphLeft(groupLeft: Float, digitsWidth: Float, glyphHeight: Float): Float {
        val digits = positive(digitsWidth)
        val gap = if (digits > 0f && glyphWidth(glyphHeight) > 0f) DIGIT_GAP else 0f
        return finite(groupLeft) + digits + gap
    }

    @JvmStatic fun glyphTop(
        digitsTop: Float, digitsHeight: Float, glyphHeight: Float, referenceCentreY: Float
    ): Float {
        val height = positive(glyphHeight)
        return if (positive(digitsHeight) > 0f) {
            finite(digitsTop) + (positive(digitsHeight) - height) / 2f
        } else {
            finite(referenceCentreY) - height / 2f
        }
    }

    private fun positive(value: Float): Float = if (value.isFinite()) max(0f, value) else 0f
    private fun finite(value: Float): Float = if (value.isFinite()) value else 0f
}
