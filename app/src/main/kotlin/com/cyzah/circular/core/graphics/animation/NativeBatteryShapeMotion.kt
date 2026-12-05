package com.cyzah.circular.core.graphics.animation

import com.cyzah.circular.core.graphics.geometry.BatteryShapeGeometry

/** Reuses the replacement-mode battery collapse for a native-icon source frame. */
object NativeBatteryShapeMotion {
    @JvmStatic
    fun update(
        geometry: BatteryShapeGeometry,
        source: NativeClosingMotion.Bounds,
        target: NativeClosingMotion.Bounds,
        progress: Float,
        lineWidth: Float,
        pointDiameter: Float
    ): Boolean {
        if (!progress.isFinite() || !lineWidth.isFinite() || lineWidth <= 0f
            || !pointDiameter.isFinite() || pointDiameter <= 0f
        ) return false

        geometry.update(
            BatteryTransferPolicy.stagedBatteryCollapse(progress),
            (source.left + source.right) / 2f,
            (source.top + source.bottom) / 2f,
            source.right - source.left,
            source.bottom - source.top,
            (target.left + target.right) / 2f,
            (target.top + target.bottom) / 2f,
            lineWidth,
            pointDiameter
        )
        return true
    }
}
