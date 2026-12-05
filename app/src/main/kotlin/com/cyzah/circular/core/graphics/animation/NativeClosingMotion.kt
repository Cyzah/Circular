package com.cyzah.circular.core.graphics.animation

/** Stateless geometry policy for morphing a native icon into its merged endpoint while closing. */
object NativeClosingMotion {
    private const val CLOSING_THRESHOLD = 0.0001f

    data class Bounds(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    ) {
        init {
            require(
                left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite()
                        && right > left && bottom > top
                        && (right - left).isFinite() && (bottom - top).isFinite()
            ) { "Bounds must be a finite, positive rectangle" }
        }
    }

    data class Element(
        val bounds: Bounds,
        val alpha: Float = 1f,
        val radius: Float = 0f
    ) {
        init {
            require(alpha.isFinite() && alpha in 0f..1f) { "Alpha must be finite and between 0 and 1" }
            require(radius.isFinite() && radius >= 0f) { "Radius must be finite and non-negative" }
        }
    }

    data class CaptureAnchor(val opening: Boolean, val startControl: Float)

    /** Re-capture geometry without changing the gesture direction or its original anchor. */
    @JvmStatic
    fun recaptureAnchor(opening: Boolean, startControl: Float, currentControl: Float): CaptureAnchor? {
        if (!startControl.isFinite() || !currentControl.isFinite()) return null
        val start = Motion.clamp(if (opening) startControl else currentControl)
        val current = Motion.clamp(currentControl)
        if (current <= CLOSING_THRESHOLD) return CaptureAnchor(true, 0f)
        return CaptureAnchor(opening, start)
    }

    /** A visible FAKE still needs the merged frame at zero until the native window handoff ends. */
    @JvmStatic
    fun usesFakeFrame(control: Float, shade: Float, fakeVisible: Boolean): Boolean =
        fakeVisible && control.isFinite() && shade.isFinite()
                && control >= 0f && control < 1f && (control > 0.02f || shade <= 0.02f)

    @JvmStatic
    fun eligible(replacement: Boolean, keepMerged: Boolean): Boolean = !replacement && !keepMerged

    /** Commit the replacement only when native-source ownership has been acquired. */
    @JvmStatic
    fun shouldRenderOverlay(prepared: Boolean, nativeVisibilityAcquired: Boolean): Boolean =
        prepared && nativeVisibilityAcquired

    /** A pending or ready transition owns its first closing anchor until geometry is captured. */
    @JvmStatic
    fun shouldCaptureStart(
        ready: Boolean,
        capturePending: Boolean,
        routeEligible: Boolean,
        candidate: Float,
        current: Float
    ): Boolean = !ready && !capturePending && routeEligible && closing(candidate, current)

    @JvmStatic
    fun shouldCaptureOpeningStart(
        ready: Boolean,
        capturePending: Boolean,
        routeEligible: Boolean,
        previous: Float,
        current: Float
    ): Boolean {
        if (ready || capturePending || !routeEligible || !previous.isFinite() || !current.isFinite()) return false
        val start = Motion.clamp(previous)
        val now = Motion.clamp(current)
        return start <= OPENING_START_MAX && now > start + CLOSING_THRESHOLD
    }

    /** Remember an opening gesture's collapsed anchor while host dependencies become ready. */
    @JvmStatic
    fun openingCandidate(previous: Float, current: Float, existing: Float): Float {
        if (!previous.isFinite() || !current.isFinite()
            || Motion.clamp(current) <= Motion.clamp(previous) + CLOSING_THRESHOLD
        ) return Float.NaN
        val candidate = if (existing.isFinite()) Motion.clamp(existing) else Motion.clamp(previous)
        return if (candidate <= OPENING_START_MAX) candidate else Float.NaN
    }

    @JvmStatic
    fun openingProgress(startControl: Float, current: Float): Float {
        if (!startControl.isFinite() || !current.isFinite()) return 0f
        val start = Motion.clamp(startControl)
        if (start >= 1f) return 0f
        return Motion.clamp((Motion.clamp(current) - start) / (1f - start))
    }

    @JvmStatic
    fun closing(previous: Float, current: Float): Boolean {
        if (!previous.isFinite() || !current.isFinite()) return false
        return Motion.clamp(current) < Motion.clamp(previous) - CLOSING_THRESHOLD
    }

    /** Progress is measured from the captured control toward its closed value of zero. */
    @JvmStatic
    fun progress(startControl: Float, current: Float): Float {
        if (!startControl.isFinite() || !current.isFinite()) return 0f
        val start = Motion.clamp(startControl)
        if (start <= 0f) return 0f
        val now = Motion.clamp(current)
        return Motion.clamp((start - now) / start)
    }

    /** Component alpha is sampled from the native view and stays fixed while it moves into the merged icon. */
    @JvmStatic
    fun componentOpacity(nativeAlpha: Float): Float =
        if (nativeAlpha.isFinite()) Motion.clamp(nativeAlpha) else 0f

    /** Interpolates each SIM's native bounds to its own merged target using smoothstep easing. */
    @JvmStatic
    fun frame(source: Element, target: Element, p: Float): Element {
        val fraction = Motion.clamp(p)
        if (fraction <= 0f) return source
        if (fraction >= 1f) return target

        val eased = Motion.ease(fraction)
        return Element(
            bounds = Bounds(
                left = mix(source.bounds.left, target.bounds.left, eased),
                top = mix(source.bounds.top, target.bounds.top, eased),
                right = mix(source.bounds.right, target.bounds.right, eased),
                bottom = mix(source.bounds.bottom, target.bounds.bottom, eased)
            ),
            alpha = mix(source.alpha, target.alpha, eased),
            radius = mix(source.radius, target.radius, eased)
        )
    }

    @JvmStatic
    fun componentViewport(
        sourceBounds: Bounds,
        mergedIconBounds: Bounds,
        progress: Float
    ): Bounds = frame(Element(sourceBounds), Element(mergedIconBounds), progress).bounds

    /** Cellular bars use a staged motion curve, so their clip must cover the whole source-to-target path. */
    @JvmStatic
    fun signalComponentViewport(
        sourceBounds: Bounds,
        mergedIconBounds: Bounds
    ): Bounds = Bounds(
        left = minOf(sourceBounds.left, mergedIconBounds.left),
        top = minOf(sourceBounds.top, mergedIconBounds.top),
        right = maxOf(sourceBounds.right, mergedIconBounds.right),
        bottom = maxOf(sourceBounds.bottom, mergedIconBounds.bottom)
    )

    private fun mix(from: Float, to: Float, fraction: Float): Float {
        val t = fraction.toDouble()
        return (from.toDouble() + (to.toDouble() - from.toDouble()) * t).toFloat()
    }

    private const val OPENING_START_MAX = 0.02f
}
