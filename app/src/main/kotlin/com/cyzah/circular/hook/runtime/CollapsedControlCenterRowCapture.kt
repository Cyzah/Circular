package com.cyzah.circular.hook.runtime

/** Shares the compact row captured by the status-bar host with the expanded host. */
class CollapsedControlCenterRowCapture {
    private val snapshot = ControlCenterRowSnapshot()
    private var sourceHost: Any? = null
    private var sourceOriginX = Int.MIN_VALUE

    fun capture(snapshot: ControlCenterRowSnapshot, sourceHost: Any, sourceOriginX: Int): Boolean {
        if (!this.snapshot.copyFrom(snapshot)) {
            invalidate()
            return false
        }
        this.sourceHost = sourceHost
        this.sourceOriginX = sourceOriginX
        return true
    }

    fun copyTo(
        targetOriginX: Int,
        expectedSourceHost: Any,
        expectedGeneration: Long,
        output: ControlCenterRowSnapshot
    ): Boolean {
        if (this.sourceHost !== expectedSourceHost
            || this.sourceOriginX == Int.MIN_VALUE
            || !this.snapshot.valid()
            || this.snapshot.generation() != expectedGeneration
        ) {
            output.clear()
            return false
        }
        return output.copyTranslatedFrom(
            this.snapshot,
            (this.sourceOriginX - targetOriginX).toFloat()
        )
    }

    fun invalidate() {
        this.snapshot.clear()
        this.sourceHost = null
        this.sourceOriginX = Int.MIN_VALUE
    }
}
