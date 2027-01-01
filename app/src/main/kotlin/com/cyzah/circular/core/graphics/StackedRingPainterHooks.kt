package com.cyzah.circular.core.graphics

import com.cyzah.circular.core.graphics.geometry.StackedRingGeometry
import com.cyzah.circular.core.network.IconState
import com.cyzah.circular.domain.settings.AppearanceScale

internal fun IconPainter.applyStackedRingGeometry(state: IconState) {
    this.compactTechnology = false
    this.stackedRingRenderer.applyTransferGeometry(this, state, this.batteryRingGeometry)
}

internal fun IconPainter.stackedRingAnchorY(i: Int, state: IconState): Float {
    if (i != 1) return ring.centerY()
    return if (state.showWifi()) {
        ring.centerY() + StackedRingGeometry.WIFI_DY + contentY(1)
    } else {
        ring.centerY() + StackedRingGeometry.TECH_DY + contentY(1)
    }
}

internal fun IconPainter.stackedRingCentreBaseline(): Float {
    this.compactTechnology = false
    this.networkPaint.setTextSize(AppearanceScale.technologyTextSize(this.technologyPercent))
    this.networkPaint.getFontMetrics(this.textMetrics)
    val centreY = this.ring.centerY() + StackedRingGeometry.TECH_DY + contentY(1)
    return centreY - ((this.textMetrics.ascent + this.textMetrics.descent) / 2.0f)
}

internal fun IconPainter.stackedRingWifiCentreX(): Float = ring.centerX() + contentX(1)

internal fun IconPainter.stackedRingWifiCentreY(): Float =
    ring.centerY() + StackedRingGeometry.WIFI_DY + contentY(1)
