package com.cyzah.circular.core.graphics.animation

import kotlin.math.ceil
import kotlin.math.floor

/** Geometry and ownership for text carried by the native control-center handoff. */
object NativeTextTransition {
    data class Frame(
        val bounds: NativeClosingMotion.Bounds,
        val nativeAlpha: Float,
        val endpointAlpha: Float
    )

    /**
     * Move native text toward its endpoint. Native-only labels fade by halfway
     * through closing, while data-SIM and battery text can retain their native ink.
     * Wi-Fi connection merges the row without a technology readout, so the label
     * must fade before the merge instead of riding to the signal dot.
     * Use actual control expansion so geometry recaptures cannot restart the fade.
     */
    @JvmStatic
    fun frame(
        source: NativeClosingMotion.Bounds,
        target: NativeClosingMotion.Bounds,
        progress: Float,
        targetVisible: Boolean,
        sourceOpacity: Float = 1f,
        endpointOpacity: Float = 1f,
        retainWithoutEndpoint: Boolean = false,
        controlExpansion: Float = 1f - progress
    ): Frame {
        val eased = Motion.ease(Motion.clamp(progress))
        val nativeAlpha = when {
            targetVisible -> 1f - eased
            retainWithoutEndpoint -> 1f
            else -> Motion.ease((Motion.clamp(controlExpansion) - 0.5f) * 2f)
        }
        return Frame(
            bounds = NativeClosingMotion.componentViewport(source, target, progress),
            nativeAlpha = nativeAlpha * Motion.clamp(sourceOpacity),
            endpointAlpha = (if (targetVisible) eased else 0f) * Motion.clamp(endpointOpacity)
        )
    }

    /** Pixel-aligned carrier for the full ink path; keep the real handoff coordinates intact. */
    @JvmStatic
    fun drawingViewport(
        viewport: NativeClosingMotion.Bounds, source: NativeClosingMotion.Bounds, target: NativeClosingMotion.Bounds
    ): NativeClosingMotion.Bounds = NativeClosingMotion.Bounds(
        floor(minOf(viewport.left, source.left - 1f, target.left - 1f)),
        floor(minOf(viewport.top, source.top - 1f, target.top - 1f)),
        ceil(maxOf(viewport.right, source.right + 1f, target.right + 1f)),
        ceil(maxOf(viewport.bottom, source.bottom + 1f, target.bottom + 1f))
    )
}
