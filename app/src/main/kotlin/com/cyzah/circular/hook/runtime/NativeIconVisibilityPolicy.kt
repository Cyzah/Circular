package com.cyzah.circular.hook.runtime

import com.cyzah.circular.core.graphics.animation.Motion

object NativeIconVisibilityPolicy {
    private const val MAX_DEPTH = 32

    /** Only selected signal/Wi-Fi roots on the transient FAKE host may be hidden by a closing overlay. */
    @JvmStatic
    fun <T> fakeNativeSlots(
        candidates: Iterable<T>,
        fakeHost: Boolean,
        slot: (T) -> String?,
        wanted: (T) -> Boolean
    ): List<T> {
        if (!fakeHost) return emptyList()
        return candidates.filter { candidate ->
            (slot(candidate) == "mobile" || slot(candidate) == "wifi") && wanted(candidate)
        }
    }

    @JvmStatic fun <T> alpha(battery: T?, icons: T?, nodes: Nodes<T?>?): Float {
        if (battery == null || icons == null || battery === icons || nodes == null) return 1.0f
        try {
            val common = commonAncestor<T?>(battery, icons, nodes)
            if (common == null) return 1.0f
            return gain(branchAlphaBelow<T?>(battery, common, nodes), branchAlphaBelow<T?>(icons, common, nodes))
        } catch (unavailable: RuntimeException) {
            return 1.0f
        } catch (unavailable: LinkageError) {
            return 1.0f
        }
    }

    /** Absolute alpha from a native view through, but excluding, its drawing host. */
    @JvmStatic fun <T> branchAlpha(view: T?, host: T?, nodes: Nodes<T?>?): Float {
        if (view == null || host == null || nodes == null) return Float.NaN
        return try {
            branchAlphaBelow(view, host, nodes)
        } catch (_: RuntimeException) {
            Float.NaN
        } catch (_: LinkageError) {
            Float.NaN
        }
    }

    private fun <T> commonAncestor(battery: T?, icons: T?, nodes: Nodes<T?>): T? {
        var ancestor = battery
        var depth = 0
        while (ancestor != null && depth < MAX_DEPTH) {
            var candidate = icons
            var otherDepth = 0
            while (candidate != null && otherDepth < MAX_DEPTH) {
                if (ancestor === candidate) return ancestor
                candidate = nodes.parent(candidate)
                otherDepth++
            }
            ancestor = nodes.parent(ancestor)
            depth++
        }
        return null
    }

    private fun <T> branchAlphaBelow(start: T?, common: T?, nodes: Nodes<T?>): Float {
        var node = start
        var alpha = 1.0f
        var depth = 0
        while (node !== common && depth < MAX_DEPTH) {
            if (node == null) return Float.NaN
            if (!nodes.visible(node)) return 0.0f
            val value = nodes.alpha(node)
            if (!java.lang.Float.isFinite(value)) return Float.NaN
            alpha *= Motion.clamp(value)
            node = nodes.parent(node)
            depth++
        }
        return if (node === common) alpha else Float.NaN
    }

    @JvmStatic fun gain(batteryAlpha: Float, iconAlpha: Float): Float {
        if (!java.lang.Float.isFinite(batteryAlpha) || !java.lang.Float.isFinite(iconAlpha)) return 1.0f
        if (batteryAlpha <= 0.0f || iconAlpha <= 0.0f) return 0.0f
        return Motion.clamp(iconAlpha / batteryAlpha)
    }

    interface Nodes<T> {
        fun parent(node: T?): T?
        fun alpha(node: T?): Float
        fun visible(node: T?): Boolean
    }
}

/** Owns actual native visibility while retaining the latest system request for restoration. */
class NativeIconVisibilityLease<T : Any>(private val hidden: Int, private val nodes: Nodes<T>) {
    private val desired = java.util.IdentityHashMap<T, Int>()
    private var writing = false

    fun visibility(node: T): Int = desired[node] ?: nodes.visibility(node)

    fun requestedVisibility(node: T, requested: Int): Int {
        if (writing || !desired.containsKey(node)) return requested
        desired[node] = requested
        return if (requested == GONE) GONE else hidden
    }

    fun acquire(views: List<T>): Boolean {
        var acquired = false
        try {
            for (view in views) if (!desired.containsKey(view)) desired[view] = nodes.visibility(view)
            writing = true
            for (view in views) if (nodes.visibility(view) != hidden && nodes.visibility(view) != GONE) nodes.setVisibility(view, hidden)
            acquired = views.all { nodes.visibility(it) == hidden || nodes.visibility(it) == GONE }
        } catch (_: RuntimeException) {
            acquired = false
        } finally {
            writing = false
        }
        if (!acquired) release()
        return acquired
    }

    fun release() {
        writing = true
        try {
            for ((view, visibility) in desired) {
                try {
                    if (nodes.visibility(view) == hidden) nodes.setVisibility(view, visibility)
                } catch (_: RuntimeException) {
                    // Continue restoring the other captured views if a detached view rejects a write.
                }
            }
        } finally {
            desired.clear()
            writing = false
        }
    }

    companion object { private const val GONE = 8 }

    interface Nodes<T> {
        fun visibility(node: T): Int
        fun setVisibility(node: T, visibility: Int)
    }
}
