package com.cyzah.circular.core.graphics

/** Holds the measured native alignment captured while the charging panel is closed. */
class ChargingAlignmentPolicy {
    private var capturedOffset = 0
    private var captured = false

    /** Null keeps the native offset when no stable closed charging frame has been captured. */
    fun resolve(
        rawOffset: Int,
        charging: Boolean,
        panelClosed: Boolean
    ): Int? {
        if (!charging) {
            clear()
            return rawOffset
        }
        if (panelClosed && rawOffset != 0) {
            this.capturedOffset = rawOffset
            this.captured = true
        }
        return if (this.captured) this.capturedOffset else null
    }

    private fun clear() {
        this.capturedOffset = 0
        this.captured = false
    }
}
