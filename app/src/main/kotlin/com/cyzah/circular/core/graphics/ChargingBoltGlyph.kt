package com.cyzah.circular.core.graphics

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.cyzah.circular.core.graphics.geometry.ChargeGlyphLayout

/** The caller-provided charging SVG, drawn in its original 9.17 × 14.75 viewBox. */
object ChargingBoltGlyph {
    @JvmField val path: Path = Path().apply {
        moveTo(6.24f, 0.11f)
        lineTo(0.10f, 7.64f)
        cubicTo(-0.14f, 7.93f, 0.07f, 8.37f, 0.45f, 8.37f)
        lineTo(3.92f, 8.37f)
        cubicTo(4.23f, 8.37f, 4.44f, 8.67f, 4.35f, 8.96f)
        lineTo(2.56f, 14.35f)
        cubicTo(2.45f, 14.67f, 2.88f, 14.90f, 3.08f, 14.63f)
        lineTo(9.11f, 6.70f)
        cubicTo(9.26f, 6.50f, 9.11f, 6.22f, 8.87f, 6.22f)
        lineTo(5.13f, 6.22f)
        cubicTo(4.81f, 6.22f, 4.60f, 5.90f, 4.71f, 5.61f)
        lineTo(6.75f, 0.41f)
        cubicTo(6.88f, 0.09f, 6.45f, -0.15f, 6.24f, 0.11f)
        close()
    }

    @JvmStatic fun draw(canvas: Canvas, x: Float, y: Float, height: Float, paint: Paint) {
        if (!height.isFinite() || height <= 0f) return
        val save = canvas.save()
        try {
            val scale = height / ChargeGlyphLayout.SVG_HEIGHT
            canvas.translate(x, y)
            canvas.scale(scale, scale)
            canvas.drawPath(path, paint)
        } finally {
            canvas.restoreToCount(save)
        }
    }

    @JvmStatic fun addOutline(
        outline: RingContentOutline, groupLeft: Float, digitsWidth: Float, top: Float, height: Float
    ) {
        if (!height.isFinite() || height <= 0f) return
        val scale = height / ChargeGlyphLayout.SVG_HEIGHT
        outline.addPath(
            path, this, ChargeGlyphLayout.glyphLeft(groupLeft, digitsWidth, height), top, scale, scale
        )
    }
}
