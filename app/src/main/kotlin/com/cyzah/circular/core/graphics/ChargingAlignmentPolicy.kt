package com.cyzah.circular.core.graphics

/** Holds the measured native alignment captured while the charging panel is closed. */
class ChargingAlignmentPolicy {
    data class GeometryKey(
        val controller: Any,
        val sourceHost: Any,
        val panelHost: Any,
        val sourceWidth: Int,
        val panelWidth: Int,
        val densityBits: Int,
        val sourceLayoutDirection: Int,
        val panelLayoutDirection: Int,
        val sourceDisplayId: Int,
        val panelDisplayId: Int
    )

    private var capturedOffset = 0
    private var captured = false
    private var geometryKey: GeometryKey? = null
    private var hasGeometryKey = false

    /** Null keeps the native offset when no stable closed charging frame has been captured. */
    fun resolve(
        rawOffset: Int,
        charging: Boolean,
        panelClosed: Boolean,
        geometry: GeometryKey? = null
    ): Int? {
        if (!charging) {
            clear()
            return rawOffset
        }
        if (panelClosed) {
            if (this.hasGeometryKey && this.geometryKey != geometry) {
                this.capturedOffset = 0
                this.captured = false
            }
            this.geometryKey = geometry
            this.hasGeometryKey = true
            if (rawOffset != 0) {
                this.capturedOffset = rawOffset
                this.captured = true
            }
        }
        return if (this.captured) this.capturedOffset else null
    }

    fun invalidate() {
        clear()
    }

    private fun clear() {
        this.capturedOffset = 0
        this.captured = false
        this.geometryKey = null
        this.hasGeometryKey = false
    }
}
