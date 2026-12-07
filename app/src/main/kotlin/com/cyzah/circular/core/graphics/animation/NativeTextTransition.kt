package com.cyzah.circular.core.graphics.animation

/** Geometry and ownership for text carried by the native control-center handoff. */
object NativeTextTransition {
    data class Frame(
        val bounds: NativeClosingMotion.Bounds,
        val nativeAlpha: Float,
        val endpointAlpha: Float
    )

    /**
     * Move native text toward its endpoint. When the merged icon has no matching
     * label, keep the native text visible while it follows its signal slot.
     */
    @JvmStatic
    fun frame(
        source: NativeClosingMotion.Bounds,
        target: NativeClosingMotion.Bounds,
        progress: Float,
        targetVisible: Boolean,
        sourceOpacity: Float = 1f,
        endpointOpacity: Float = 1f
    ): Frame {
        val eased = Motion.ease(Motion.clamp(progress))
        return Frame(
            bounds = NativeClosingMotion.componentViewport(source, target, progress),
            nativeAlpha = (if (targetVisible) 1f - eased else 1f) * Motion.clamp(sourceOpacity),
            endpointAlpha = (if (targetVisible) eased else 0f) * Motion.clamp(endpointOpacity)
        )
    }
}
