package com.cyzah.circular.domain.settings

/** 按可用宽度计算网络制式编辑项每行可以放几个。  */
object TechnologyEditLayout {
    const val MIN_CELL_WIDTH_DP: Float = 112f
    const val SPACING_DP: Float = 8f

    @JvmStatic fun columns(availableWidthDp: Float): Int {
        if (!availableWidthDp.isFinite() || availableWidthDp <= 0f) {
            return 1
        }
        val count = ((availableWidthDp + SPACING_DP) / (MIN_CELL_WIDTH_DP + SPACING_DP)).toInt()
        return if (count < 1) 1 else count
    }
}