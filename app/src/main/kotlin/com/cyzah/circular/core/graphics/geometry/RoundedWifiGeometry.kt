package com.cyzah.circular.core.graphics.geometry

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path

/**
 * WiFi图标.svg：两条 8 单位圆头描边弧线和底部填充轮廓。
 * 按原始 58.9 × 42.76 viewBox 等比换算，外缘宽 49，居中于 (60, 57)。
 * 坐标系 120 x 120，返回顺序 {底部, 中间弧, 外弧}。
 */
object RoundedWifiGeometry {
    @JvmStatic fun create(): Array<Path?> {
        val outer = Path()
        outer.moveTo(4f, 13.9f)
        outer.cubicTo(10.62f, 7.77f, 19.58f, 4f, 29.45f, 4f)
        outer.cubicTo(39.32f, 4f, 48.28f, 7.76f, 54.9f, 13.9f)
        val middle = Path()
        middle.moveTo(14.58f, 24.66f)
        middle.cubicTo(18.48f, 21.42f, 23.68f, 19.45f, 29.39f, 19.45f)
        middle.cubicTo(35.1f, 19.45f, 40.29f, 21.42f, 44.2f, 24.66f)
        val dot = Path()
        dot.moveTo(36.26f, 37.93f)
        dot.lineTo(32.95f, 41.3f)
        dot.cubicTo(30.94f, 43.22f, 28.12f, 43.25f, 25.99f, 41.28f)
        dot.lineTo(22.72f, 37.92f)
        dot.cubicTo(20.89f, 35.91f, 21.46f, 34.13f, 23.33f, 32.83f)
        dot.cubicTo(25.09f, 31.61f, 27.25f, 31.04f, 29.49f, 31.04f)
        dot.cubicTo(31.73f, 31.04f, 33.84f, 31.69f, 35.65f, 32.83f)
        dot.cubicTo(37.46f, 33.97f, 38.14f, 35.88f, 36.26f, 37.92f)
        dot.close()
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 8f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.MITER
            strokeMiter = 10f
        }
        val middleInk = Path()
        val outerInk = Path()
        stroke.getFillPath(middle, middleInk)
        stroke.getFillPath(outer, outerInk)
        val scale = 49f / 58.9f
        val transform = Matrix().apply {
            setScale(scale, scale)
            postTranslate(35.5f, 57f - 42.76f * scale / 2f)
        }
        return arrayOf<Path?>(dot, middleInk, outerInk).also { paths ->
            for (path in paths) path!!.transform(transform)
        }
    }
}
