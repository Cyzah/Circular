package com.cyzah.circular.hook.runtime

import android.view.View
import android.view.ViewGroup
import com.cyzah.circular.core.graphics.animation.NativeClosingMotion
import java.util.Collections
import java.util.IdentityHashMap

/** Keeps native charging/readout siblings out of the battery shell's source bounds. */
internal object NativeBatteryIconSource {
    interface Nodes<T> {
        fun visible(node: T): Boolean
        fun icon(node: T): Boolean
        fun children(node: T): Iterable<T>
    }

    fun find(battery: View): View? = find(battery, iconReference(battery) as? View, viewNodes)

    fun <T : Any> find(root: T, referencedIcon: T?, nodes: Nodes<T>): T? {
        val visited = Collections.newSetFromMap(IdentityHashMap<T, Boolean>())
        var reference: T? = null
        var candidate: T? = null
        var candidates = 0
        fun visit(node: T, depth: Int) {
            if (depth > 16 || !visited.add(node) || !nodes.visible(node)) return
            // The meter container can draw decorations and own accessory children.
            if (node !== root) {
                if (node === referencedIcon) reference = node
                if (nodes.icon(node)) {
                    candidate = node
                    candidates++
                }
            }
            for (child in nodes.children(node)) visit(child, depth + 1)
        }
        visit(root, 0)
        return reference ?: if (candidates == 1) candidate else null
    }

    fun isIcon(resourceName: String?, className: String): Boolean =
        resourceName == "battery_icon"
                || resourceName == "battery_image" || resourceName == "hollow_battery_image"
                || className == "com.android.systemui.statusbar.views.MiuiBatteryMeterIconView"
                || className == "com.android.systemui.statusbar.views.MiuiHollowBatteryMeterIconView"

    /** Space whose native readout/charging children are hidden with the meter. */
    fun compactOffset(
        contentStart: Float, contentEnd: Float, iconStart: Float, iconEnd: Float, rtl: Boolean,
        keepOutsideSpace: Boolean = false
    ): Float {
        if (keepOutsideSpace || !contentStart.isFinite() || !contentEnd.isFinite()
            || !iconStart.isFinite() || !iconEnd.isFinite() || contentEnd <= contentStart
            || iconEnd <= iconStart || iconStart < contentStart || iconEnd > contentEnd
        ) return 0f
        return if (rtl) contentStart - iconStart else contentEnd - iconEnd
    }

    fun translated(bounds: NativeClosingMotion.Bounds, x: Float, y: Float) =
        NativeClosingMotion.Bounds(bounds.left + x, bounds.top + y, bounds.right + x, bounds.bottom + y)

    private fun iconReference(battery: View): Any? {
        var current: Class<*>? = battery.javaClass
        while (current != null && current != View::class.java) {
            try {
                return current.getDeclaredField("mBatteryIconView").also {
                    it.isAccessible = true
                }.get(battery)
            } catch (_: NoSuchFieldException) {
                current = current.superclass
            } catch (_: ReflectiveOperationException) {
                return null
            } catch (_: RuntimeException) {
                return null
            }
        }
        return null
    }

    private val viewNodes = object : Nodes<View> {
        override fun visible(node: View): Boolean =
            node.visibility == View.VISIBLE && node.alpha.isFinite() && node.alpha > 0f

        override fun icon(node: View): Boolean {
            val name = try {
                if (node.id == View.NO_ID) null else node.resources.getResourceEntryName(node.id)
            } catch (_: RuntimeException) { null }
            return isIcon(name, node.javaClass.name)
        }

        override fun children(node: View): Iterable<View> =
            if (node is ViewGroup) (0 until node.childCount).map(node::getChildAt) else emptyList()
    }
}
