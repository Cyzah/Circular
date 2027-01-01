package com.cyzah.circular.core.graphics

import android.graphics.RectF
import com.cyzah.circular.core.graphics.geometry.DuoLayout
import com.cyzah.circular.core.network.IconState
import com.cyzah.circular.domain.settings.DualStyle

class TechnologyEndpointGeometry {
    @JvmField val bounds: RectF = RectF()
    @JvmField var centreX: Float = 0f
    @JvmField var baseline: Float = 0f
    @JvmField var textSize: Float = 0f
    @JvmField var compact: Boolean = false
}

/** Actual technology ink and painter parameters for the configured trinity endpoint. */
fun IconPainter.technologyEndpoint(state: IconState, text: String, out: TechnologyEndpointGeometry): Boolean {
    out.bounds.setEmpty()
    if (text.isEmpty()) return false

    when (currentDualStyle()) {
        DualStyle.CAPSULE -> {
            out.centreX = capsuleTextX(state)
            out.baseline = capsuleTextBaseline(state)
            out.textSize = capsuleTextSize(state)
            out.compact = false
        }
        DualStyle.DUO -> {
            out.centreX = 60f + contentX(2)
            out.baseline = DuoLayout.technologyBaseline() + contentY(2)
            out.textSize = duoTechnologyTextSize(state)
            out.compact = state.iconDualSim()
        }
        DualStyle.EQUAL_RING -> {
            out.centreX = ring.centerX()
            out.baseline = centreBaseline(state)
            out.textSize = centreTextSize()
            out.compact = false
        }
        DualStyle.STACKED_RING -> {
            out.centreX = ring.centerX() + contentX(1)
            out.baseline = centreBaseline(state)
            out.textSize = centreTextSize()
            out.compact = false
        }
        else -> {
            val slot = technologyContentSlot(state)
            out.centreX = 60f + contentX(slot)
            out.baseline = centreBaseline(state)
            out.textSize = centreTextSize()
            out.compact = state.iconDualSim()
        }
    }
    if (!out.centreX.isFinite() || !out.baseline.isFinite()
        || !out.textSize.isFinite() || out.textSize <= 0f
    ) return false
    technologyBounds(text, out.textSize, out.compact, out.bounds)
    val width = measureTechnology(text, out.textSize, out.compact)
    if (out.bounds.isEmpty() || !width.isFinite() || width <= 0f) return false
    out.bounds.offset(out.centreX - width / 2f, out.baseline)
    return out.bounds.left.isFinite() && out.bounds.top.isFinite()
            && out.bounds.right.isFinite() && out.bounds.bottom.isFinite()
            && out.bounds.right > out.bounds.left && out.bounds.bottom > out.bounds.top
}
