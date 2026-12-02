package com.cyzah.circular.core.graphics

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.cyzah.circular.core.graphics.geometry.ChargeGlyphLayout

/** The caller-provided charging SVG, drawn in its original 9.63 × 16.56 viewBox. */
object ChargingBoltGlyph {
    @JvmField val path: Path = Path().apply {
        moveTo(7.57f, 0.13f)
        cubicTo(7.61f, 0.03f, 7.48f, -0.05f, 7.41f, 0.03f)
        lineTo(0.04f, 8.88f)
        cubicTo(-0.04f, 8.98f, 0.03f, 9.13f, 0.15f, 9.13f)
        lineTo(4.60f, 9.13f)
        cubicTo(4.73f, 9.13f, 4.83f, 9.26f, 4.78f, 9.39f)
        lineTo(2.52f, 16.44f)
        cubicTo(2.49f, 16.54f, 2.62f, 16.61f, 2.69f, 16.53f)
        lineTo(9.60f, 7.44f)
        cubicTo(9.68f, 7.34f, 9.60f, 7.20f, 9.48f, 7.20f)
        lineTo(5.01f, 7.14f)
        cubicTo(4.91f, 7.14f, 4.84f, 7.04f, 4.87f, 6.94f)
        lineTo(7.57f, 0.13f)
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
