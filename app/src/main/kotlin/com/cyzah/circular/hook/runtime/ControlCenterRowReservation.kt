package com.cyzah.circular.hook.runtime

import android.view.View
import com.cyzah.circular.core.graphics.animation.BatteryTransferPolicy
import com.cyzah.circular.core.graphics.geometry.CompactGeometry
import com.cyzah.circular.domain.settings.StatusBarIconOffset
import kotlin.math.max
import kotlin.math.min

/** Reserves the same attached row that the painter projects into each host.  */
object ControlCenterRowReservation {
    /** Shared by measurement and expansion so subpixel motion cannot force a layout. */
    @JvmStatic fun requestedWidth(session: IconSession): Int {
        val module = session.module
        val size = session.dp(module.size)
        val controlCenter = session.from == 5 || session.from == 6
        val componentSize = if (controlCenter) session.dp(module.controlCenterSettings().size()) else size
        val unit = if (session.stockHeight > 0) min(size, session.stockHeight) else size
        val closed = if (module.capsuleDual)
            Math.round(unit * module.capsuleReserveUnits() / 120f) else size
        val solved = measuredWidth(session)
        if (solved > 0) return solved
        if (!session.merge) return reserveStatusBarOffset(session, closed)
        val base = SessionPaintPolicy.measuredControlCenterHostBaseWidth(
            closed, componentSize, session.stockWidth, session.progress,
            controlCenter && !module.stackedOn() && !module.oemKeepMergedShade()
        )
        return reserveStatusBarOffset(
            session,
            SessionPaintPolicy.mergedControlCenterWidth(base, session.networkWidth, session.progress)
        )
    }

    /** Keeps the icon's left neighbour gap fixed while its status-bar offset changes. */
    private fun reserveStatusBarOffset(session: IconSession, width: Int): Int {
        if (session.from != 0 || session.ambient) {
            return width
        }
        val offset = session.module.sessionSettings().statusBarIconOffset()
        val rtl = session.battery.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
        return max(1, width + StatusBarIconOffset.reservedWidthDelta(offset.xHalfPx, rtl))
    }

    @JvmStatic fun measuredWidth(session: IconSession): Int {
        if (!session.module.stackedOn() || (session.from != 5 && session.from != 6)) {
            return 0
        }
        if (session.from == 6) {
            return session.controlCenterRow.measuredHostWidthPx()
        }
        invalidateExpandedBoundaryIfGeometryChanged(session)
        val closedWidth = closedHostWidth(session)
        if (session.notificationCopy()) {
            // The notification copy stays in its native row with a complete
            // local icon; a projected narrower CC handoff slot would clip it.
            return closedWidth
        }
        return fixedHostWidth(session, closedWidth)
    }

    private fun fixedHostWidth(session: IconSession, closedWidth: Int): Int {
        val settings = session.module.controlCenterSettings()
        val primary = session.module.preferredAttachedControlCenterHost()
        val available = primary != null && primary !== session && primary.from == 6
                && primary.battery.isAttachedToWindow() && primary.controlCenterRow.currentSnapshot().valid()
                && session.battery.isAttachedToWindow()
        var width = 0
        if (available) {
            val rowWidth = primary!!.controlCenterRow.measuredHostWidthPx()
            if (rowWidth > 0) {
                primary.battery.getLocationOnScreen(primary.transitionRowOrigin)
                session.battery.getLocationOnScreen(session.transitionRowOrigin)
                width = ControlCenterRowHostPolicy.projectedHostWidth(
                    rowWidth,
                    primary.transitionRowOrigin[0].toFloat(), primary.battery.getWidth().toFloat(),
                    session.transitionRowOrigin[0].toFloat(), session.battery.getWidth().toFloat()
                )
            }
        }
        if (width <= 0) {
            val cached = session.stackedFixedHostWidth
            if (cached > 0
                && session.stackedFixedHostWidthNetwork == session.networkWidth
                && session.stackedFixedHostWidthSettings == settings
            ) {
                return cached
            }
            val componentSize = session.dp(settings.size())
            val base = SessionPaintPolicy.measuredControlCenterHostBaseWidth(
                closedWidth, componentSize, session.stockWidth, 1f, false
            )
            width = base + Math.max(0, session.networkWidth)
        }
        if (width <= 0) {
            return 0
        }
        val fixed = Math.max(closedWidth, width)
        session.stackedFixedHostWidth = fixed
        session.stackedFixedHostWidthNetwork = session.networkWidth
        session.stackedFixedHostWidthSettings = settings
        session.stackedFixedHostWidthConfiguration = session.battery.getResources()
            .getConfiguration().hashCode()
        session.stackedFixedHostWidthRtl = session.battery.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
        session.stackedFixedHostWidthRootWidth = session.battery.getRootView().getWidth()
        session.stackedFixedHostWidthRootHeight = session.battery.getRootView().getHeight()
        return fixed
    }

    private fun closedHostWidth(session: IconSession): Int {
        val settings = session.module.sessionSettings()
        val status = session.module.transferHost(0)
        val ruler = if (status == null) session else status
        val size = ruler.dp(settings.size())
        val unit = if (ruler.stockHeight > 0) min(size, ruler.stockHeight) else size
        val requested = if (settings.capsuleDual())
            Math.round(unit * session.module.capsuleReserveUnits() / 120.0f)
        else
            size
        return if (ruler.hasBatteryWidthMeasureSpec)
            resolveWidth(ruler, requested, ruler.batteryWidthMeasureSpec)
        else
            requested
    }

    @JvmStatic fun readyAfterAlignment(session: IconSession): Boolean {
        captureExpandedBoundary(session)
        if (session.from != 5) return true
        if (session.from != 5 || !session.draw || !session.merge || session.ambient
            || !session.battery.isAttachedToWindow() || !session.hasBatteryWidthMeasureSpec
        ) {
            session.widthPreDrawGuard.reset()
            session.nativeRowMotion.discard()
            return true
        }
        val closedEndpoint = BatteryTransferPolicy.closedSettled(
            session.module.control,
            0.0f, session.module.morphValue()
        )
        val primary = session.module.preferredAttachedControlCenterHost()
        val anchored =
            primary != null && primary.from == 6 && !closedEndpoint && java.lang.Float.isFinite(session.expandedRowBoundary)
                    && java.lang.Float.isFinite(session.expandedNeighbourBoundary)
                    && session.battery.getLayoutDirection() != View.LAYOUT_DIRECTION_RTL && (!BatteryTransferPolicy.openSettled(
                session.module.control,
                session.module.morphValue()
            )
                    || session.expandedNeighbourCapture.closing())
        if (anchored) {
            session.nativeRowMotion.prepare(
                session, primary, session.expandedRowBoundary,
                primary!!.controlCenterRow.measuredHostWidthPx()
            )
        } else {
            session.nativeRowMotion.releaseHostAlignment()
        }
        val resolved = resolveWidth(session, measuredWidth(session), session.batteryWidthMeasureSpec)
        session.nativeRowMotion.alignIcons(
            session, primary, session.module.transferHost(0),
            session.module.morphValue()
        )
        if (!ControlCenterRowHostPolicy.needsWidthBeforeDraw(
                session.battery.getWidth(), resolved, closedEndpoint
            )
        ) {
            session.widthPreDrawGuard.reset()
            session.widthPreDrawFallbackLogged = false
            return true
        }
        // Bridge the current frame with a reversible native-icon translation.
        // Layout catches up without cancelling the whole window's draw pass.
        // An OEM layout may reject this width. Do not let pre-draw keep the
        // entire SystemUI window rendering forever when the geometry cannot settle.
        if (!session.battery.isLayoutRequested() && session.widthPreDrawGuard.shouldDefer(
                session.battery.getWidth(), resolved, session.module.morphValue(),
                closedEndpoint
            )
        ) {
            session.requestLayout()
            session.battery.invalidate()
        }
        return true
    }

    private fun captureExpandedBoundary(session: IconSession) {
        // Native SystemUI fades host 5 to alpha zero when fully expanded.
        // Its committed layout remains the starting position for closing.
        if (session.from != 5 || !session.module.stackedOn()) {
            return
        }
        val primary = session.module.preferredAttachedControlCenterHost()
        val sourceWidth = if (primary != null && primary.from == 6)
            primary.controlCenterRow.measuredHostWidthPx() else 0
        // Both layouts must commit before combining screen positions and measured row width.
        // Pending frames still reach sample below so closing direction is retained.
        val ready = session.battery.isAttachedToWindow() && session.hasBatteryWidthMeasureSpec
                && session.battery.getLayoutDirection() != View.LAYOUT_DIRECTION_RTL && !session.host.isLayoutRequested() && !session.battery.isLayoutRequested()
                && primary != null && primary.from == 6 && sourceWidth > 0
                && primary.controlCenterRow.currentSnapshot().valid()
                && !primary.host.isLayoutRequested() && !primary.battery.isLayoutRequested()
        if (!session.expandedNeighbourCapture.sample(
                session.module.control,
                session.module.morphValue(), ready
            )
        ) {
            return
        }
        val resolved = resolveWidth(session, measuredWidth(session), session.batteryWidthMeasureSpec)
        if (resolved <= 0 || session.battery.getWidth() < resolved) {
            return
        }
        // A wider committed slot is legitimate: record the neighbour's actual
        // position instead of waiting forever for an unnecessary shrink.
        session.battery.getLocationOnScreen(session.transitionRowOrigin)
        session.expandedNeighbourBoundary = session.nativeRowMotion.rawTargetBatteryLeft(session)
        session.expandedRowBoundary = session.nativeRowMotion.rawSourceBoundary(primary, sourceWidth)
        session.expandedNeighbourSettings = session.module.controlCenterSettings()
        session.expandedNeighbourRtl = session.battery.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
        session.expandedNeighbourConfiguration = session.battery.getResources()
            .getConfiguration().hashCode()
        session.expandedNeighbourRootWidth = session.battery.getRootView().getWidth()
        session.expandedNeighbourRootHeight = session.battery.getRootView().getHeight()
    }

    @JvmStatic fun resolveWidth(session: IconSession, requested: Int, measureSpec: Int): Int {
        if (requested <= 0) {
            return 0
        }
        val resolved = View.resolveSize(requested, measureSpec)
        return if (View.MeasureSpec.getMode(measureSpec) == View.MeasureSpec.EXACTLY)
            CompactGeometry.width(requested, resolved, session.parentWidthLimit)
        else
            resolved
    }

    private fun invalidateExpandedBoundaryIfGeometryChanged(session: IconSession) {
        val settings = session.module.controlCenterSettings()
        val rtl = session.battery.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
        val configuration = session.battery.getResources().getConfiguration().hashCode()
        val rootWidth = session.battery.getRootView().getWidth()
        val rootHeight = session.battery.getRootView().getHeight()
        if (session.stackedFixedHostWidth > 0
            && (session.stackedFixedHostWidthSettings != settings
                || session.stackedFixedHostWidthRtl != rtl
                || session.stackedFixedHostWidthConfiguration != configuration
                || session.stackedFixedHostWidthRootWidth != rootWidth
                || session.stackedFixedHostWidthRootHeight != rootHeight)
        ) {
            session.stackedFixedHostWidth = 0
            session.stackedFixedHostWidthNetwork = -1
        }
        if (!java.lang.Float.isFinite(session.expandedNeighbourBoundary)) {
            return
        }
        if (session.expandedNeighbourSettings != settings || session.expandedNeighbourRtl != rtl
            || session.expandedNeighbourConfiguration != configuration
            || session.expandedNeighbourRootWidth != rootWidth
            || session.expandedNeighbourRootHeight != rootHeight
        ) {
            session.expandedNeighbourBoundary = Float.NaN
            session.expandedRowBoundary = Float.NaN
            session.nativeRowMotion.discard()
            session.expandedNeighbourSettings = null
        }
    }
}
