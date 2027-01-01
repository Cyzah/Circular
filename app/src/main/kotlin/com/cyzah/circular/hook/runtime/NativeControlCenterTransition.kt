package com.cyzah.circular.hook.runtime

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.cyzah.circular.core.graphics.IconPainter
import com.cyzah.circular.core.graphics.BatteryShapeRenderer
import com.cyzah.circular.core.graphics.BatteryTransferRingRenderer
import com.cyzah.circular.core.graphics.NativeIconComponentGeometry
import com.cyzah.circular.core.graphics.PainterConfigurator
import com.cyzah.circular.core.graphics.StackedOverlayRenderer
import com.cyzah.circular.core.graphics.StackedSignals
import com.cyzah.circular.core.graphics.animation.BatteryTransferPolicy
import com.cyzah.circular.core.graphics.animation.BatteryTransferConfig
import com.cyzah.circular.core.graphics.animation.BatteryTransferProjection
import com.cyzah.circular.core.graphics.animation.NativeClosingMotion
import com.cyzah.circular.core.graphics.animation.NativeTextTransition
import com.cyzah.circular.core.graphics.animation.NativeBatteryShapeMotion
import com.cyzah.circular.core.graphics.animation.Motion
import com.cyzah.circular.core.graphics.animation.NativeRowMotionPolicy
import com.cyzah.circular.core.graphics.geometry.BatteryShapeGeometry
import com.cyzah.circular.core.graphics.geometry.DuoLayout
import com.cyzah.circular.core.graphics.geometry.RingGeometry
import com.cyzah.circular.core.graphics.geometry.NativeIconPixelBounds
import com.cyzah.circular.core.graphics.geometry.WifiEndpointGeometry
import com.cyzah.circular.core.network.IconState
import com.cyzah.circular.core.network.SingleSubscriptionSignalState
import com.cyzah.circular.domain.settings.BatteryNumberPlacement
import java.lang.reflect.Method
import java.util.HashMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.abs

/** FAKE-only replacement pass. FINAL is only observed by SystemUI itself. */
class NativeControlCenterTransition {
    private enum class Kind { BATTERY, WIFI, MOBILE }

    private data class Source(
        val view: View,
        val kind: Kind,
        var bounds: NativeClosingMotion.Bounds,
        val drawable: Drawable? = null,
        val drawableLevel: Int = 0,
        val drawableStateHash: Int = 0,
        var nativeAlpha: Float = 1f,
        val subscriptionId: Int = -1,
        val localInkBounds: RectF? = null,
        var viewportTarget: NativeClosingMotion.Bounds? = null,
        var target: NativeClosingMotion.Bounds? = null
    )

    private val mobileState = IconState()
    private val componentPainter = IconPainter()
    private val batteryShapeRenderer = BatteryShapeRenderer()
    private val batteryShapeGeometry = BatteryShapeGeometry()
    private val ringRenderer = BatteryTransferRingRenderer()
    private val ringGeometry = RingGeometry()
    private val ringProjection = BatteryTransferProjection()
    private val ringToHost = Matrix()
    private val endpointToHost = Matrix()
    private val endpointFrame = NativeIconComponentGeometry.EndpointFrame()
    private var ringTargetProjected = false
    private val ringViewport = RectF()
    private val singleSignalPainter = IconPainter()
    private val signalTargetRenderer = StackedOverlayRenderer()
    private val signalTarget = StackedSignals.Target()
    private val nativeSignalRenderer = StackedSignals()
    private val sources = ArrayList<Source>(4)
    private val textTransition = NativeControlCenterTextTransition()
    private val sourceViews = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<View, Boolean>())
    private val nativeSlots = ArrayList<View>()
    private val neighbourTranslations = java.util.IdentityHashMap<View, NativeRowMotionPolicy.Translation>()
    private val neighbourViews = ArrayList<View>()
    private val neighbourFrame = FloatArray(5)
    private val nativeVisibility = NativeIconVisibilityLease(View.INVISIBLE, object : NativeIconVisibilityLease.Nodes<View> {
        override fun visibility(node: View) = node.visibility
        override fun setVisibility(node: View, visibility: Int) { node.visibility = visibility }
    })
    private val opticalSampler = NativeDrawableOpticalSampler()
    private val hostMatrix = Matrix()
    private val viewMatrix = Matrix()
    private val imageRect = RectF()
    private val mappedRect = RectF()
    private val pointBuffer = FloatArray(2)
    private val capsuleViewport = FloatArray(4)
    private var frameBitmap: Bitmap? = null
    private var frameCanvas: Canvas? = null
    private var stagingBitmap: Bitmap? = null
    private var stagingCanvas: Canvas? = null
    private val framePixels = NativeFramePixels()
    private var frameInvalidationPending = false
    private var frameViewport: NativeClosingMotion.Bounds? = null
    private var owner: IconSession? = null
    private var finalSession: IconSession? = null
    private var unit = 0f
    private var textReferenceUnit = 0f
    private var tint = 0
    private var coloured = false
    private var ready = false
    private var transferReady = false
    private var transferSession: IconSession? = null
    private var capturePending = false
    private var openingTransition = false
    private var openingCandidateControl = Float.NaN
    private var captureStartControl = 0f
    private var closingCandidateControl = Float.NaN
    private var progress = 0f
    private var lastFrameControl = Float.NaN
    private var capturedHostWidth = 0
    private var capturedHostHeight = 0
    private var capturedBatteryWidth = 0
    private var capturedBatteryHeight = 0
    private var capturedFinalBatteryWidth = 0
    private var capturedFinalBatteryHeight = 0
    private var capturedChildCount = 0
    private var capturedShowWifi = false
    private var capturedDataEnabled = false
    private var capturedCentreTechnology = ""
    private var capturedDualSim = false
    private var capturedSubscriptions: List<Int> = emptyList()
    private var capturedSettingsSignature = 0
    private var lastDiagnostic = ""
    private var lastControlBucket = -1
    private var prepareCalls = 0
    private var preparedFrames = 0
    private var drawCalls = 0
    private var drawnFrames = 0
    private var lastPrepareFailure = "none"
    private var batteryInkSampleFailure = "not-sampled"
    private var batteryAccessoryOffset = 0f
    private var sourceOffsetX = 0f
    private var sourceOffsetY = 0f
    private var lastPrepareResult = false
    private var lastDrawResult = false

    fun active(): Boolean = ready
    fun batteryTransferReady(): Boolean = transferReady

    private fun route(session: IconSession): Boolean = session.nativeClosingOverlayRoute()

    fun observeControl(session: IconSession, previous: Float, current: Float) {
        if (!current.isFinite() || !previous.isFinite()) {
            clearFrame()
            return
        }
        if (current != previous) diagnoseControlBucket(session, current)
        if (current <= 0.0001f) {
            // Zero progress is not a window-visibility handoff. FAKE can remain on screen
            // while the finger is held down, and can reverse without another layout.
            openingTransition = true
            captureStartControl = 0f
            openingCandidateControl = Float.NaN
            closingCandidateControl = Float.NaN
            return
        }
        if (current < previous) {
            openingCandidateControl = Float.NaN
            if (!ready && !capturePending) {
                if (!closingCandidateControl.isFinite()) closingCandidateControl = previous
                if (NativeClosingMotion.shouldCaptureStart(
                        ready, capturePending, route(session), closingCandidateControl, current
                    )
                ) {
                    openingTransition = false
                    captureStartControl = current.coerceIn(0f, 1f)
                    capturePending = captureStartControl > 0f
                    closingCandidateControl = Float.NaN
                    if (capturePending) diagnose(session, "closing-start")
                }
            }
        } else if (current > previous) {
            closingCandidateControl = Float.NaN
            if (!ready && !capturePending) {
                openingCandidateControl = NativeClosingMotion.openingCandidate(
                    previous, current, openingCandidateControl
                )
                if (NativeClosingMotion.shouldCaptureOpeningStart(
                        ready, capturePending, route(session), openingCandidateControl, current
                    )
                ) {
                    openingTransition = true
                    captureStartControl = openingCandidateControl
                    capturePending = true
                    openingCandidateControl = Float.NaN
                    diagnose(session, "opening-start")
                }
            } else if ((ready || capturePending)
                && ((!openingTransition && current >= captureStartControl)
                        || (openingTransition && current >= 1f))
            ) {
                clearFrame(preserveBatteryTransfer = true)
            }
        }
    }

    fun prepare(session: IconSession): Boolean {
        prepareCalls++
        lastPrepareResult = false
        if (!route(session)) {
            val control = session.module.control
            if (openingCandidateControl.isFinite() && control.isFinite()
                && control > openingCandidateControl && control < 1f
            ) return false
            if (openingTransition && session.module.control.isFinite()
                && session.module.control > captureStartControl && session.module.control < 1f
            ) return unavailable("opening-route-temporarily-unavailable", session)
            val settings = session.module.sessionSettings()
            clearFrame(preserveBatteryTransfer = control.isFinite() && control >= 1f
                    && NativeClosingMotion.eligible(settings.stackedShade(), settings.keepMergedShade()))
            return false
        }
        if (!ready && !capturePending && session.module.control <= 0.0001f) {
            openingTransition = true
            captureStartControl = 0f
            capturePending = true
        }
        if (!ready && !capturePending) return false
        // FINAL may disappear before FAKE. Keep the last complete closed image in that
        // interval; rendering it needs neither a FINAL mutation nor another capture.
        if (ready && session.module.control <= 0.0001f
            && session.host.width == capturedHostWidth && session.host.height == capturedHostHeight
            && session.battery.width == capturedBatteryWidth && session.battery.height == capturedBatteryHeight
            && session.module.state.showWifi() == capturedShowWifi
            && subscriptions(session) == capturedSubscriptions
            && settingsSignature(session) == capturedSettingsSignature
        ) {
            val currentSlots = captureNativeSlots(session) ?: return unavailable("closed-native-slots")
            if (currentSlots.size != nativeSlots.size
                || currentSlots.any { current -> nativeSlots.none { it === current } }
            ) {
                // A network update can replace a root without changing dimensions or SIM IDs.
                // The held image is still usable, but ownership must cover the new FAKE roots.
                nativeVisibility.release()
                sourceViews.removeAll(nativeSlots.toSet())
                nativeSlots.clear()
                nativeSlots.addAll(currentSlots)
                sourceViews.addAll(currentSlots)
            }
            // Host 0 can move on the final zero-progress frame, after FINAL has gone.
            // Refresh every endpoint while retaining the last native source image.
            val target = finalSession
            if (target != null && session.module.transferHostAttached(0)) {
                if (!updateTargets(session, target)) return unavailable(lastPrepareFailure, session)
            }
            progress = 1f
            lastFrameControl = 0f
            refreshTint(session)
            if (!renderBitmap()) return false
            lastPrepareResult = true
            return true
        }
        val finalTarget = resolveFinalSession(session) ?: run {
            diagnose(session, "final-target-unavailable")
            return unavailable("final-target-unavailable", session)
        }
        if (ready && (finalSession !== finalTarget || !sameCapture(session, finalTarget))) {
            val recapture = NativeClosingMotion.recaptureAnchor(
                openingTransition, captureStartControl, session.module.control
            )
            clearFrame(preserveBatteryTransfer = recapture != null)
            if (recapture == null) return false
            openingTransition = recapture.opening
            captureStartControl = recapture.startControl
            capturePending = true
        }
        val transitionPending = capturePending || ready
        val prepared = try {
            if (ready) prepareCurrentFrame(session, finalTarget)
            else prepareFrame(session, finalTarget)
        } catch (_: Throwable) {
            unavailable(session = session)
        }
        lastPrepareResult = prepared
        if (prepared) preparedFrames++
        if (transitionPending) diagnose(session, if (prepared) "active-final-read-only" else "native-fallback")
        return prepared
    }

    private fun prepareCurrentFrame(session: IconSession, finalTarget: IconSession): Boolean {
        configurePainters(session, finalTarget.battery)
        val control = session.module.control
        if (!control.isFinite()) return unavailable("invalid-control")
        lastFrameControl = control
        progress = if (openingTransition)
            1f - NativeClosingMotion.openingProgress(captureStartControl, control)
        else
            NativeClosingMotion.progress(captureStartControl, control)
        pointBuffer[0] = batteryAccessoryOffset
        pointBuffer[1] = 0f
        val sourceMatrix = matrixToHost(session.battery, session.host) ?: return unavailable("source-offset-matrix")
        sourceMatrix.mapVectors(pointBuffer)
        sourceOffsetX = pointBuffer[0]
        sourceOffsetY = pointBuffer[1]
        if (!sourceOffsetX.isFinite() || !sourceOffsetY.isFinite()) return unavailable("source-offset-invalid")
        for (source in sources) {
            if (!updateNativeSource(source, session)) return unavailable("source-refresh-${source.kind}")
            source.bounds = NativeBatteryIconSource.translated(source.bounds, sourceOffsetX, sourceOffsetY)
        }
        if (!textTransition.refresh(
                session.host, { view, host -> sourceAlpha(view, host) },
                { view, ink -> mapTextInkToHost(view, session.host, ink) }
            )
        ) return unavailable("text-source-refresh")
        if (!updateTargets(session, finalTarget)) return unavailable(lastPrepareFailure)
        return renderBitmap()
    }

    private fun prepareFrame(session: IconSession, finalTarget: IconSession): Boolean {
        if (!capturePending || !route(session) || session.from != 5 || !session.battery.isAttachedToWindow()
            || !session.host.isAttachedToWindow() || session.battery.width <= 0
            || session.battery.height <= 0 || session.icons.windowToken !== session.host.windowToken
            || finalTarget.from != 6 || !finalTarget.battery.isAttachedToWindow()
            || finalTarget.battery.width <= 0 || finalTarget.battery.height <= 0
            || matrixToHost(finalTarget.battery, session.host) == null
        ) return false

        owner = session
        finalSession = finalTarget
        sourceViews.clear()
        nativeSlots.clear()
        textTransition.release()
        configurePainters(session, finalTarget.battery)

        val batteryInkBounds = nativeBatteryInkBounds(session, session.battery)
            ?: return unavailable("battery-ink-bounds-$batteryInkSampleFailure")
        mapFromView(session.battery, session.host, batteryInkBounds, mappedRect)
            ?: return unavailable("battery-ink-map")
        val batteryBounds = bounds(mappedRect) ?: return unavailable("battery-ink-bounds-invalid")

        val dual = session.module.state.dualSim()
        val subscriptions = subscriptions(session)
        val mobileSources = HashMap<Int, Source>(2)
        var wifiSource: Source? = null
        for (index in 0 until session.icons.childCount) {
            val root = session.icons.getChildAt(index) ?: continue
            when (root.javaClass.name) {
                ModuleMain.MOBILE -> {
                    if (!session.wanted(root)) continue
                    session.module.signals[root] = session
                    val subId = session.module.mobileSubId?.getInt(root) ?: -1
                    val signal = findImage(root) { image -> resourceName(image) == MOBILE_SIGNAL }
                    val signalSource = signal?.let { imageSource(it, session.host, Kind.MOBILE, subId) }
                    if (signalSource != null && subscriptions.contains(subId)) {
                        mobileSources[subId] = signalSource
                        val technology = findImage(root) {
                            it.drawable?.javaClass?.name == MOBILE_TECHNOLOGY_DRAWABLE
                        }
                        technology?.let {
                            if (captureTextSource(it, NativeTransitionTextKind.TECHNOLOGY, subId, session)) {
                                sourceViews.add(it)
                            }
                        }
                    }
                }
                ModuleMain.WIFI -> {
                    if (!session.wanted(root)) continue
                    session.module.signals[root] = session
                    val image = findImage(root) { it.drawable != null }
                    wifiSource = image?.let { imageSource(it, session.host, Kind.WIFI) }
                }
            }
        }
        if (mobileSources.size != subscriptions.distinct().size) return unavailable("mobile-source-count")
        if (session.module.state.showWifi() && wifiSource == null) return unavailable("wifi-source")
        if (session.module.state.showWifi() && wifiSource != null) sources.add(wifiSource)
        for (subId in subscriptions) mobileSources[subId]?.let(sources::add)

        if (sources.any { it.view.rootView !== session.host.rootView || it.view.windowToken !== session.host.windowToken }) {
            return unavailable("source-host-mismatch")
        }

        val batteryAlpha = sourceAlpha(session.battery, session.host)
        if (!batteryAlpha.isFinite() || batteryAlpha <= 0f) return unavailable("battery-alpha")
        sources.add(
            0, Source(
                session.battery, Kind.BATTERY, batteryBounds,
                nativeAlpha = batteryAlpha,
                localInkBounds = RectF(batteryInkBounds)
            )
        )
        sourceViews.add(session.battery)
        val capturedSlots = captureNativeSlots(session) ?: return unavailable("native-slot-snapshot")
        nativeSlots.addAll(capturedSlots)
        sourceViews.addAll(nativeSlots)
        if (!session.module.control.isFinite()) return unavailable()
        capturedHostWidth = session.host.width
        capturedHostHeight = session.host.height
        capturedBatteryWidth = session.battery.width
        capturedBatteryHeight = session.battery.height
        capturedFinalBatteryWidth = finalTarget.battery.width
        capturedFinalBatteryHeight = finalTarget.battery.height
        capturedChildCount = session.icons.childCount
        capturedShowWifi = session.module.state.showWifi()
        capturedDataEnabled = session.module.state.dataEnabled
        capturedCentreTechnology = session.module.state.centreTechnology()
        capturedDualSim = dual
        capturedSubscriptions = subscriptions
        capturedSettingsSignature = settingsSignature(session)
        if (capturedHostWidth <= 0 || capturedHostHeight <= 0) return unavailable()
        capturePending = false
        closingCandidateControl = Float.NaN
        ready = true
        if (!prepareCurrentFrame(session, finalTarget)) return false
        transferReady = true
        transferSession = session
        if (!openingTransition) session.module.batteryTransferState().beginNativeClosing()
        session.module.refreshBatteryTransferMotion()
        return renderBitmap()
    }

    /** Prepare before RenderNode reuse; only the captured FAKE leaves and battery are hidden. */
    fun beforeDraw(session: IconSession) {
        if (prepare(session) && acquireNativeSources()) invalidateFrame(session)
    }

    private fun invalidateFrame(session: IconSession) {
        if (!frameInvalidationPending) return
        // A culled host must not request the same output on every traversal.
        frameInvalidationPending = false
        session.host.invalidate()
    }

    fun acquireNativeSources(): Boolean {
        val session = owner ?: return false
        if (!ready || session.from != 5 || sources.isEmpty()) return false
        if (!nativeVisibility.acquire(sourceViews.toList())) return unavailable("native-visibility-rejected")
        try {
            if (!alignNeighbours()) return unavailable("native-neighbour-geometry")
        } catch (_: RuntimeException) {
            return unavailable("native-neighbour-detached")
        }
        session.module.drawingClips.update(session)
        return true
    }

    /** Keep only FAKE neighbours against the moving component edge; FINAL is never written. */
    private fun alignNeighbours(): Boolean {
        val session = owner ?: return false
        val rtl = session.host.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val direction = if (rtl) -1f else 1f
        val parentMatrix = matrixToHost(session.icons, session.host) ?: return false
        pointBuffer[0] = 1f
        pointBuffer[1] = 0f
        parentMatrix.mapVectors(pointBuffer)
        val scale = pointBuffer[0]
        if (!scale.isFinite() || abs(scale) < 0.0001f) return false
        neighbourViews.clear()
        var nativeEdge = Float.NEGATIVE_INFINITY
        for (index in 0 until session.icons.childCount) {
            val view = session.icons.getChildAt(index)
            if (view.javaClass.name == ModuleMain.MOBILE || view.javaClass.name == ModuleMain.WIFI
                || view.visibility != View.VISIBLE || view.width <= 0
            ) continue
            val area = viewBoundsInHost(view, session.host, session.host.rootView) ?: continue
            val applied = neighbourTranslations[view]?.applied(view.translationX) ?: 0f
            val edge = (if (rtl) -area.left else area.right) - applied * scale * direction
            nativeEdge = max(nativeEdge, edge)
            neighbourViews.add(view)
        }
        val stale = neighbourTranslations.entries.iterator()
        while (stale.hasNext()) {
            val entry = stale.next()
            if (entry.key !in neighbourViews) {
                entry.key.translationX = entry.value.release(entry.key.translationX)
                stale.remove()
            }
        }
        if (neighbourViews.isEmpty()) return true
        val merged = sources.firstOrNull { it.kind == Kind.BATTERY }?.viewportTarget ?: return false
        val closedEdge = if (rtl) -merged.right else merged.left
        var sourceEdge = Float.POSITIVE_INFINITY
        var frameEdge = Float.POSITIVE_INFINITY
        for (source in sources) {
            sourceEdge = min(sourceEdge, if (rtl) -source.bounds.right else source.bounds.left)
            val target = source.target ?: return false
            if (source.kind == Kind.MOBILE) {
                val row = capturedSubscriptions.indexOf(source.subscriptionId)
                for (bar in 0 until StackedSignals.BARS) {
                    if (!StackedSignals.nativeElementFrame(source.bounds.left, source.bounds.top,
                            source.bounds.right, source.bounds.bottom, bar, row, progress,
                            1f, source.nativeAlpha, signalTarget, neighbourFrame)
                        || neighbourFrame[4] <= 0f
                    ) continue
                    frameEdge = min(frameEdge, direction * neighbourFrame[0] - neighbourFrame[2] / 2f)
                }
            } else {
                val area = NativeClosingMotion.frame(NativeClosingMotion.Element(source.bounds),
                    NativeClosingMotion.Element(target), progress).bounds
                frameEdge = min(frameEdge, if (rtl) -area.right else area.left)
            }
        }
        val remaining = 1f - Motion.ease(progress)
        val compactShift = sourceOffsetX * direction
        val nativeGap = max(0f, sourceEdge - compactShift - nativeEdge)
        val desired = NativeNeighbourMotion.boundary(nativeEdge + compactShift, closedEdge, remaining,
            frameEdge - nativeGap * remaining)
        val correction = (desired - nativeEdge) * direction / scale
        if (!correction.isFinite()) return false
        for (view in neighbourViews) {
            val lease = neighbourTranslations.getOrPut(view) { NativeRowMotionPolicy.Translation() }
            val next = lease.apply(view.translationX, correction)
            if (next != view.translationX) view.translationX = next
        }
        return true
    }

    fun ownsNativeView(view: View): Boolean = sourceViews.contains(view)

    fun requestedVisibility(view: View, requested: Int): Int = nativeVisibility.requestedVisibility(view, requested)

    fun release() { clearFrame() }

    /** Sample the system's requested state instead of the INVISIBLE state owned by this transition. */
    private fun sourceAlpha(view: View, host: View): Float {
        var current: View? = view
        var alpha = 1f
        var depth = 0
        while (current !== host && depth++ < 32) {
            val node = current ?: return Float.NaN
            if (nativeVisibility.visibility(node) != View.VISIBLE) return 0f
            if (!node.alpha.isFinite()) return Float.NaN
            alpha *= node.alpha.coerceIn(0f, 1f)
            current = node.parent as? View
        }
        return if (current === host) alpha else Float.NaN
    }

    private fun updateNativeSource(source: Source, session: IconSession): Boolean {
        if (source.kind == Kind.BATTERY) {
            val localInkBounds = source.localInkBounds ?: return false
            val sourceBounds = mapFromView(source.view, session.host, localInkBounds, mappedRect) ?: return false
            val alpha = sourceAlpha(source.view, session.host)
            if (!alpha.isFinite() || alpha <= 0f) return false
            source.bounds = bounds(sourceBounds) ?: return false
            source.nativeAlpha = alpha
            return true
        }

        val image = source.view as? ImageView ?: return false
        val refreshed = imageSource(image, session.host, source.kind, source.subscriptionId) ?: return false
        if (refreshed.drawable !== source.drawable || refreshed.drawableLevel != source.drawableLevel
            || refreshed.drawableStateHash != source.drawableStateHash
        ) return false
        source.bounds = refreshed.bounds
        source.nativeAlpha = refreshed.nativeAlpha
        return true
    }

    private fun captureTextSource(
        view: View,
        kind: NativeTransitionTextKind,
        subscriptionId: Int,
        session: IconSession
    ): Boolean {
        val alpha = sourceAlpha(view, session.host)
        return textTransition.capture(view, kind, subscriptionId, session.host, alpha) { nativeView, ink ->
            mapTextInkToHost(nativeView, session.host, ink)
        }
    }

    private fun mapTextInkToHost(
        view: View,
        host: ViewGroup,
        localInk: RectF
    ): NativeClosingMotion.Bounds? {
        val hostInk = mapFromView(view, host, localInk, mappedRect) ?: return null
        hostInk.offset(sourceOffsetX, sourceOffsetY)
        return bounds(hostInk)
    }
    fun draw(canvas: Canvas): Boolean {
        drawCalls++
        lastDrawResult = false
        if (!ready) return false
        val bitmap = frameBitmap ?: return false
        val viewport = frameViewport ?: return false
        val drawn = try {
            canvas.drawBitmap(bitmap, viewport.left, viewport.top, null)
            true
        } catch (_: Throwable) {
            false
        }
        lastDrawResult = drawn
        if (drawn) {
            drawnFrames++
            frameInvalidationPending = false
        }
        return drawn
    }

    private fun configurePainters(session: IconSession, finalBattery: View) {
        val settings = session.module.sessionSettings()
        PainterConfigurator.apply(componentPainter, settings.appearance(), session.module.currentDuoWifiProgress())
        PainterConfigurator.apply(singleSignalPainter, settings.appearance(), session.module.currentDuoWifiProgress())
        componentPainter.setStatusFont(session.module.statusFont)
        componentPainter.setMotion(0f)
        componentPainter.setContentPixelUnit(session.module.contentPixelUnit(settings))
        refreshTint(session)
        coloured = settings.coloured()
        val requested = session.dp(settings.size()).toFloat()
        unit = NativeIconComponentGeometry.iconUnit(requested, finalBattery.width, finalBattery.height)
    }

    private fun refreshTint(session: IconSession) {
        // FAKE follows SystemUI's live dark dispatcher; FINAL only supplies geometry.
        val text = session.module.batteryText?.get(session.battery) as? TextView
        tint = session.module.nativeBatteryTints[session.battery] ?: text?.currentTextColor ?: -1
    }

    private fun resolveFinalSession(session: IconSession): IconSession? {
        return session.module.batteries.values.firstOrNull { candidate ->
            candidate !== session && candidate.from == 6 && !candidate.closed
                    && candidate.battery.isAttachedToWindow()
                    && candidate.battery.width > 0 && candidate.battery.height > 0
                    && matrixToHost(candidate.battery, session.host) != null
        }
    }

    private fun sameCapture(session: IconSession, finalTarget: IconSession): Boolean {
        if (owner !== session || session.from != 5 || !session.host.isAttachedToWindow()
            || !session.battery.isAttachedToWindow()
            || session.host.width != capturedHostWidth || session.host.height != capturedHostHeight
            || session.battery.width != capturedBatteryWidth || session.battery.height != capturedBatteryHeight
            || finalSession !== finalTarget || finalTarget.from != 6
            || !finalTarget.battery.isAttachedToWindow()
            || finalTarget.battery.width != capturedFinalBatteryWidth
            || finalTarget.battery.height != capturedFinalBatteryHeight
            || matrixToHost(finalTarget.battery, session.host) == null
            || session.icons.childCount != capturedChildCount
            || session.module.state.showWifi() != capturedShowWifi
            || session.module.state.dataEnabled != capturedDataEnabled
            || session.module.state.centreTechnology() != capturedCentreTechnology
            || session.module.state.dualSim() != capturedDualSim
            || subscriptions(session) != capturedSubscriptions
            || settingsSignature(session) != capturedSettingsSignature
        ) return false

        val currentSlots = captureNativeSlots(session) ?: return false
        if (currentSlots.size != nativeSlots.size
            || currentSlots.any { current -> nativeSlots.none { captured -> captured === current } }
        ) return false

        for (source in sources) {
            if (source.view.rootView !== session.host.rootView
                || source.view.windowToken !== session.host.windowToken
            ) return false
            if (source.kind == Kind.BATTERY) continue
            var statusRoot: View? = source.view
            while (statusRoot != null && statusRoot !== session.host.rootView
                && statusRoot.javaClass.name != ModuleMain.MOBILE && statusRoot.javaClass.name != ModuleMain.WIFI
            ) statusRoot = statusRoot.parent as? View
            if (statusRoot == null || statusRoot === session.host.rootView) return false
            try {
                if (!session.wanted(statusRoot)) return false
            } catch (_: Throwable) {
                return false
            }
            val image = source.view as? ImageView ?: continue
            val expectedImage = when (statusRoot.javaClass.name) {
                ModuleMain.MOBILE -> findImage(statusRoot) { resourceName(it) == MOBILE_SIGNAL }
                ModuleMain.WIFI -> findImage(statusRoot) { it.drawable != null }
                else -> null
            }
            if (expectedImage !== image) return false
            if (source.kind == Kind.MOBILE
                && session.module.mobileSubId?.getInt(statusRoot) != source.subscriptionId
            ) return false
            val drawable = image.drawable ?: return false
            if (drawable !== source.drawable || drawable.level != source.drawableLevel
                || drawable.state.contentHashCode() != source.drawableStateHash
            ) return false
        }
        return true
    }

    private fun subscriptions(session: IconSession): List<Int> {
        val state = session.module.state
        return if (state.dualSim()) {
            if (state.mobileIsSlot0()) listOf(state.subId, state.secondarySubId)
            else listOf(state.secondarySubId, state.subId)
        } else listOf(state.subId)
    }

    private fun settingsSignature(session: IconSession): Int {
        val settings = session.module.sessionSettings()
        return listOf(
            settings.mode(), settings.size(), settings.batterySize(), settings.weight(), settings.signalWeight(),
            settings.duoSingleDotWeight(),
            settings.wifiWeight(), settings.technologyWeight(), settings.wifiScale(),
            settings.technologyScale(), settings.percentScale(), settings.percentWeight(),
            settings.dualStyle(), settings.swapContents(), settings.groupedDots(),
            settings.capsuleDual(), settings.duoDual(), settings.coloured(), settings.dataOnly(), settings.equalRingVertical(), settings.equalRingDataCardEnd(), settings.equalRingSingleGap(), settings.equalRingDualGap(),
            settings.showPercent(), settings.batteryNumberPlacement(), settings.contentOffsets(),
            settings.appearance().fixedBottomOpening(), settings.appearance().fixedBottomOpeningAngleTenths()
        ).hashCode()
    }

    private fun updateTargets(session: IconSession, finalTarget: IconSession): Boolean {
        val targetBattery = finalTarget.battery
        val minimum = if (unit.isFinite() && unit > 0f) unit * 120f else 0f
        val insetLeft = (targetBattery.width - minimum) / 2f
        val insetTop = (targetBattery.height - minimum) / 2f
        val batteryPoint = updateBatteryRingTarget(session, finalTarget, insetLeft, insetTop)
            ?: return targetUnavailable("battery-ring-target")
        if (!NativeIconComponentGeometry.endpointFrame(
                targetBattery.width, targetBattery.height, unit, ringTargetProjected,
                ringProjection.ringLocalX, ringProjection.ringLocalY,
                ringProjection.ringUnitX, ringProjection.ringUnitY, endpointFrame
            )
        ) return targetUnavailable("endpoint-frame")
        val endpointView = if (endpointFrame.projected) session.battery else targetBattery
        val endpointMatrix = matrixToHost(endpointView, session.host)
            ?: return targetUnavailable("endpoint-matrix")
        endpointToHost.set(endpointMatrix)
        endpointToHost.preTranslate(endpointFrame.originX, endpointFrame.originY)
        endpointToHost.preScale(endpointFrame.unitX, endpointFrame.unitY)
        imageRect.set(0f, 0f, 120f, 120f)
        endpointToHost.mapRect(mappedRect, imageRect)
        val targetIcon = bounds(mappedRect) ?: return targetUnavailable("battery-bounds-invalid")
        val settings = session.module.sessionSettings()
        componentPainter.setContentPixelUnit(session.module.contentPixelUnit(settings))
        textReferenceUnit = if (endpointFrame.projected)
            componentPainter.contentPixelUnit()
        else
            endpointFrame.unitY
        signalTargetRenderer.prepareNativeSignalTarget(
            componentPainter,
            session.module.state,
            signalTarget,
            0f,
            0f,
            1f,
            session.module.currentDuoWifiProgress(),
            (if (endpointFrame.projected) session.module.transferHost(0)?.battery else targetBattery)
                ?.layoutDirection == View.LAYOUT_DIRECTION_RTL,
            settings.signalWeight(),
            settings.appearance().dualStyle(),
            settings.batteryNumberPlacement()
        )
        if (!mapNativeSignalTarget(endpointToHost)) return targetUnavailable("signal-target-map")
        var targetViewport = targetIcon
        if (capturedDualSim && componentPainter.capsuleDual) {
            if (!componentPainter.capsuleDualTransitionViewport(session.module.state, capsuleViewport)) {
                return targetUnavailable("capsule-viewport")
            }
            imageRect.set(capsuleViewport[0], capsuleViewport[1], capsuleViewport[2], capsuleViewport[3])
            endpointToHost.mapRect(mappedRect, imageRect)
            if (!mappedRect.isFinitePositive()) return targetUnavailable("capsule-viewport-map")
            val viewportRect = RectF(targetIcon.left, targetIcon.top, targetIcon.right, targetIcon.bottom)
            viewportRect.union(mappedRect)
            targetViewport = bounds(viewportRect) ?: return targetUnavailable("capsule-viewport-invalid")
        }
        val sourceSignals = sources.filter { it.kind == Kind.MOBILE }
        for (source in sources) {
            source.viewportTarget = targetViewport
            when (source.kind) {
                Kind.BATTERY -> {
                    source.target = batteryPoint
                    imageRect.set(targetViewport.left, targetViewport.top, targetViewport.right, targetViewport.bottom)
                    imageRect.union(ringViewport)
                    source.viewportTarget = bounds(imageRect) ?: return targetUnavailable("battery-ring-viewport")
                }
                Kind.WIFI -> {
                    if (!session.module.state.showWifi()) return targetUnavailable("wifi-not-visible")
                    val glyphBounds = componentPainter.wifiGlyphs.bounds()
                    if (!componentPainter.wifiBounds(session.module.state, imageRect)) {
                        return targetUnavailable("wifi-glyph-anchor-glyph=" + glyphBounds + "-scale=" + componentPainter.wifiScale)
                    }
                    endpointToHost.mapRect(mappedRect, imageRect)
                    if (!mappedRect.isFinitePositive()) return targetUnavailable("wifi-map")
                    source.target = bounds(mappedRect) ?: return targetUnavailable("wifi-target")
                }
                Kind.MOBILE -> {
                    val cardIndex = sourceSignals.indexOf(source)
                    if (cardIndex !in capturedSubscriptions.indices || !nativeSignalBounds(cardIndex, mappedRect)) {
                        return targetUnavailable("mobile-component-bounds-$cardIndex")
                    }
                    source.target = bounds(mappedRect) ?: return targetUnavailable("mobile-target-$cardIndex")
                }
            }
        }
        val textSignalTargets = sources.asSequence()
            .filter { it.kind == Kind.MOBILE }
            .mapNotNull { source ->
                source.target?.let { NativeSignalTextTarget(source.subscriptionId, source.bounds, it) }
            }.toList()
        val savedReferenceUnit = componentPainter.contentPixelUnit()
        return try {
            componentPainter.setContentPixelUnit(textReferenceUnit)
            val battery = sources.first { it.kind == Kind.BATTERY }
            val expansion = if (openingTransition)
                NativeBatteryShapeMotion.openingBatteryProgress(1f - progress) else 1f - progress
            textTransition.updateTargets(
                session.module.state, componentPainter, endpointToHost, textSignalTargets,
                batteryShapeRenderer, battery.bounds, settings.batteryNumberPlacement(), expansion, battery.nativeAlpha
            )
        } finally { componentPainter.setContentPixelUnit(savedReferenceUnit) }
    }

    private fun updateBatteryRingTarget(
        session: IconSession, finalTarget: IconSession, insetLeft: Float, insetTop: Float
    ): NativeClosingMotion.Bounds? {
        ringGeometry.copyForTransferFrom(session.module.transferRingGeometry(session.module.state))
        val point = NativeBatteryShapeMotion.ringPoint(ringGeometry) ?: return null
        val status = session.module.transferHost(0)
        val projected = status != null && status.battery.isAttachedToWindow()
                && ringProjection.project(status, ringGeometry, session, 0f)
        ringTargetProjected = projected
        val matrix = matrixToHost(if (projected) session.battery else finalTarget.battery, session.host)
            ?: return null
        ringToHost.set(matrix)
        ringToHost.preTranslate(
            if (projected) ringProjection.ringLocalX else insetLeft,
            if (projected) ringProjection.ringLocalY else insetTop
        )
        ringToHost.preScale(
            if (projected) ringProjection.ringUnitX else unit,
            if (projected) ringProjection.ringUnitY else unit
        )
        val capsule = ringGeometry.kind == RingGeometry.Kind.CAPSULE
        val left = if (capsule) ringGeometry.capsuleOriginX else ringGeometry.left
        val top = if (capsule) ringGeometry.capsuleOriginY else ringGeometry.top
        val width = if (capsule) ringGeometry.width * ringGeometry.capsuleScale else ringGeometry.width
        val height = if (capsule) ringGeometry.height * ringGeometry.capsuleScale else ringGeometry.height
        val padding = ringGeometry.strokeWidth / 2f
        imageRect.set(left - padding, top - padding, left + width + padding, top + height + padding)
        ringToHost.mapRect(ringViewport, imageRect)
        if (!ringViewport.isFinitePositive()) return null
        imageRect.set(point.left, point.top, point.right, point.bottom)
        ringToHost.mapRect(mappedRect, imageRect)
        return bounds(mappedRect)
    }

    private fun mapNativeSignalTarget(matrix: Matrix): Boolean {
        val rows = if (capturedDualSim) StackedSignals.ROWS else 1
        for (row in 0 until rows) {
            for (slot in 0..<StackedSignals.BARS) {
                val element = row * StackedSignals.BARS + slot
                val width = if (signalTarget.width[element] > 0f)
                    signalTarget.width[element] else signalTarget.radius[element] * 2f
                val height = if (signalTarget.height[element] > 0f)
                    signalTarget.height[element] else signalTarget.radius[element] * 2f
                if (width <= 0f || height <= 0f) continue
                imageRect.set(
                    signalTarget.x[element] - width / 2f,
                    signalTarget.y[element] - height / 2f,
                    signalTarget.x[element] + width / 2f,
                    signalTarget.y[element] + height / 2f
                )
                matrix.mapRect(mappedRect, imageRect)
                if (!mappedRect.isFinitePositive()) return false
                signalTarget.x[element] = mappedRect.centerX()
                signalTarget.y[element] = mappedRect.centerY()
                signalTarget.width[element] = mappedRect.width()
                signalTarget.height[element] = mappedRect.height()
                signalTarget.radius[element] = min(mappedRect.width(), mappedRect.height()) / 2f
            }
            pointBuffer[0] = signalTarget.rowAnchorX[row]
            pointBuffer[1] = signalTarget.rowAnchorY[row]
            matrix.mapPoints(pointBuffer)
            if (!pointBuffer[0].isFinite() || !pointBuffer[1].isFinite()) return false
            signalTarget.rowAnchorX[row] = pointBuffer[0]
            signalTarget.rowAnchorY[row] = pointBuffer[1]
            pointBuffer[0] = signalTarget.rowCrossX[row]
            pointBuffer[1] = signalTarget.rowCrossY[row]
            matrix.mapPoints(pointBuffer)
            if (!pointBuffer[0].isFinite() || !pointBuffer[1].isFinite()) return false
            signalTarget.rowCrossX[row] = pointBuffer[0]
            signalTarget.rowCrossY[row] = pointBuffer[1]
            signalTarget.rowCrossWeight[row] = matrix.mapRadius(signalTarget.rowCrossWeight[row])
        }
        return true
    }

    private fun nativeSignalBounds(row: Int, out: RectF): Boolean {
        val rows = if (capturedDualSim) StackedSignals.ROWS else 1
        if (row !in 0 until rows) return false
        out.setEmpty()
        for (slot in 0..<StackedSignals.BARS) {
            val element = row * StackedSignals.BARS + slot
            val width = if (signalTarget.width[element] > 0f)
                signalTarget.width[element] else signalTarget.radius[element] * 2f
            val height = if (signalTarget.height[element] > 0f)
                signalTarget.height[element] else signalTarget.radius[element] * 2f
            if (width <= 0f || height <= 0f || signalTarget.alpha[element] <= 0f) continue
            imageRect.set(
                signalTarget.x[element] - width / 2f,
                signalTarget.y[element] - height / 2f,
                signalTarget.x[element] + width / 2f,
                signalTarget.y[element] + height / 2f
            )
            out.union(imageRect)
        }
        return out.isFinitePositive()
    }

    private fun targetUnavailable(reason: String): Boolean {
        lastPrepareFailure = reason
        return false
    }

    private fun renderBitmap(): Boolean {
        val session = owner ?: return unavailable()
        val width = session.host.width
        val height = session.host.height
        if (width <= 0 || height <= 0) return unavailable()
        return try {
            val viewport = componentDrawingViewport(textTransition.drawingViewport(width, height, frameViewport),
                sources.flatMap { listOfNotNull(it.bounds, it.target, it.viewportTarget) })
            val bitmapWidth = (viewport.right - viewport.left).toInt()
            val bitmapHeight = (viewport.bottom - viewport.top).toInt()
            if (stagingBitmap?.width != bitmapWidth || stagingBitmap?.height != bitmapHeight) {
                stagingBitmap?.recycle()
                stagingBitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
                stagingCanvas = Canvas(checkNotNull(stagingBitmap))
            }
            val offscreen = checkNotNull(stagingCanvas)
            val save = offscreen.save()
            try {
                offscreen.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                offscreen.translate(-viewport.left, -viewport.top)
                renderFrame(offscreen)
            } finally {
                offscreen.restoreToCount(save)
            }
            // Native transforms, text and timed ring state can all change the actual pixels.
            if (frameViewport != viewport || !framePixels.same(frameBitmap, checkNotNull(stagingBitmap))) {
                val previousBitmap = frameBitmap
                val previousCanvas = frameCanvas
                frameBitmap = stagingBitmap
                frameCanvas = stagingCanvas
                stagingBitmap = previousBitmap
                stagingCanvas = previousCanvas
                frameViewport = viewport
                frameInvalidationPending = true
            }
            true
        } catch (_: Throwable) { unavailable() }
    }

    private fun renderFrame(canvas: Canvas) {
        val session = owner ?: return
        val p = progress
        val batterySource = sources.firstOrNull { it.kind == Kind.BATTERY }
        batterySource?.let {
            drawBatteryRing(canvas, session, it.nativeAlpha)
        }

        for (source in sources) {
            val target = source.target ?: continue
            val viewportTarget = source.viewportTarget ?: continue
            val sourceAlpha = NativeClosingMotion.componentOpacity(source.nativeAlpha)
            val frame = NativeClosingMotion.frame(
                NativeClosingMotion.Element(source.bounds, sourceAlpha),
                NativeClosingMotion.Element(target, sourceAlpha),
                p
            )
            val rect = rect(frame.bounds)
            val sourceFrameAlpha = frame.alpha
            val clipBounds = if (source.kind == Kind.MOBILE || source.kind == Kind.BATTERY)
                NativeClosingMotion.signalComponentViewport(source.bounds, viewportTarget)
            else
                NativeClosingMotion.componentViewport(source.bounds, viewportTarget, p)
            val clip = rect(if (source.kind == Kind.BATTERY)
                textTransition.batteryDrawingViewport(clipBounds) else clipBounds)
            val save = canvas.save()
            try {
                canvas.clipRect(clip)
                when (source.kind) {
                    Kind.BATTERY -> if (!drawBatteryShapeInBounds(canvas, source, session, sourceFrameAlpha)) {
                        throw IllegalStateException("Native battery shape geometry is unavailable")
                    }
                    Kind.WIFI -> drawWifiInBounds(canvas, rect, session.module.state, sourceFrameAlpha)
                    Kind.MOBILE -> {
                        val row = capturedSubscriptions.indexOf(source.subscriptionId)
                        imageRect.set(source.bounds.left, source.bounds.top, source.bounds.right, source.bounds.bottom)
                        if (row >= 0 && SingleSubscriptionSignalState.project(
                                session.module.state, source.subscriptionId, mobileState
                            )
                        ) nativeSignalRenderer.drawNativeElements(
                            canvas,
                            imageRect,
                            row,
                            p,
                            mobileState.singleBars(),
                            mobileState.mobileKnown && mobileState.simPresent && mobileState.inService && !mobileState.airplane,
                            mobileState.showMobileCross(),
                            source.nativeAlpha,
                            singleSignalPainter.signalWeight,
                            tint,
                            signalTarget
                        )
                    }
                }
            } finally {
                canvas.restoreToCount(save)
            }
        }
        textTransition.draw(
            canvas, progress, endpointToHost, componentPainter, session.module.state,
            tint, coloured, batterySource?.nativeAlpha ?: 0f,
            controlExpansion = lastFrameControl
        )
    }

    private fun drawBatteryRing(canvas: Canvas, session: IconSession, alpha: Float) {
        val closed = session.module.control <= BatteryTransferConfig.HANDOFF_MAX
        // Host 0 takes over the same projected ring as soon as it is visible.
        if (closed && session.module.transferHostAvailable(0)) return
        if (!closed && !openingTransition) return
        val state = session.module.state
        val settings = session.module.sessionSettings()
        val batteryTint = BatteryTransferPolicy.traceTint(
            state.battery, state.charging, state.powerSave, state.performanceMode,
            settings.coloured(), tint, settings.lowBatteryThreshold(), settings.chargeColor(),
            settings.lowColor(), settings.saverColor(), settings.performanceColor()
        )
        val save = canvas.save()
        try {
            canvas.concat(ringToHost)
            val transfer = session.module.batteryTransferState()
            if (closed && (transfer.pointVisible() || transfer.ringTransferVisible())) {
                ringRenderer.draw(canvas, ringGeometry, transfer, state.battery, tint, batteryTint, 0f, 0f, 1f)
            } else {
                if (!closed && transfer.reopenAlpha() > 0f && !session.module.transferHostAvailable(0)) {
                    ringRenderer.drawReopen(canvas, ringGeometry, transfer, state.battery,
                        tint, batteryTint, 0f, 0f, 1f)
                }
                if (closed) {
                    ringRenderer.drawSettled(canvas, ringGeometry, state.battery, tint, batteryTint, alpha)
                } else {
                    val ringProgress = NativeBatteryShapeMotion.openingRingProgress(1f - progress)
                    if (ringProgress < 1f) ringRenderer.drawOpening(
                        canvas, ringGeometry, state.battery, tint, batteryTint,
                        ringProgress, alpha * transfer.openingAlpha())
                }
            }
        } finally {
            canvas.restoreToCount(save)
        }
    }

    private fun drawBatteryShapeInBounds(
        canvas: Canvas,
        source: Source,
        session: IconSession,
        alpha: Float
    ): Boolean {
        if (alpha <= 0f || session.module.control <= BatteryTransferConfig.HANDOFF_MAX) return true
        val expansion = 1f - progress
        if (openingTransition && NativeBatteryShapeMotion.openingRingProgress(expansion) < 1f) return true
        val target = source.target ?: return false
        val pointDiameter = min(target.right - target.left, target.bottom - target.top)
        val updated = if (openingTransition) NativeBatteryShapeMotion.updateOpening(
            batteryShapeGeometry, source.bounds, target, expansion, pointDiameter, pointDiameter
        ) else NativeBatteryShapeMotion.update(
                batteryShapeGeometry, source.bounds, target, progress, pointDiameter, pointDiameter
            )
        if (!updated) return false

        val state = session.module.state
        val settings = session.module.sessionSettings()
        val batteryTint = BatteryTransferPolicy.traceTint(
            state.battery,
            state.charging,
            state.powerSave,
            state.performanceMode,
            settings.coloured(),
            tint,
            settings.lowBatteryThreshold(),
            settings.chargeColor(),
            settings.lowColor(),
            settings.saverColor(),
            settings.performanceColor()
        )
        textTransition.drawBattery(
            canvas, componentPainter, batteryShapeRenderer, state, batteryShapeGeometry,
            settings.batteryNumberPlacement(), batteryTint, tint, alpha, openingTransition
        )
        return true
    }

    private fun drawWifiInBounds(canvas: Canvas, target: RectF, state: IconState, alpha: Float) {
        if (target.width() <= 0f || target.height() <= 0f || alpha <= 0f) return
        val painter = componentPainter
        if (!painter.wifiBounds(state, imageRect)) return
        val glyph = painter.wifiGlyphs.bounds()
        if (glyph.width() <= 0f || glyph.height() <= 0f) return
        val module = owner?.module
        val endpointAlpha = if (module != null && module.sessionSettings().duoDual())
            DuoLayout.wifiAlpha(module.currentDuoWifiProgress())
        else 1f
        val opacity = alpha * WifiEndpointGeometry.alpha(endpointAlpha, 1f - progress)
        val save = canvas.save()
        try {
            canvas.translate(target.left, target.top)
            canvas.scale(target.width() / imageRect.width(), target.height() / imageRect.height())
            canvas.translate(-imageRect.left, -imageRect.top)
            painter.drawWifiOnly(
                canvas, state, tint,
                imageRect.centerX(), imageRect.centerY(), imageRect.width() / glyph.width(), opacity
            )
        } finally { canvas.restoreToCount(save) }
    }

    private fun imageSource(
        image: ImageView,
        host: ViewGroup,
        kind: Kind,
        subId: Int = -1
    ): Source? {
        val drawable = image.drawable ?: return null
        if (drawable.alpha <= 0 || nativeVisibility.visibility(image) != View.VISIBLE || image.alpha <= 0f) return null
        val nativeAlpha = sourceAlpha(image, host) * (drawable.alpha / 255f)
        if (!nativeAlpha.isFinite() || nativeAlpha <= 0f) return null
        val optical = opticalSampler.bounds(image, drawable) ?: return null
        optical.offset(drawable.bounds.left.toFloat(), drawable.bounds.top.toFloat())
        val matrix = image.imageMatrix
        matrix.mapRect(optical)
        optical.offset(image.paddingLeft.toFloat(), image.paddingTop.toFloat())
        val transform = matrixToHost(image, host) ?: return null
        transform.mapRect(optical)
        if (!optical.isFinitePositive()) return null
        return Source(
            view = image, kind = kind, bounds = bounds(optical) ?: return null, drawable = drawable,
            drawableLevel = drawable.level, drawableStateHash = drawable.state.contentHashCode(),
            nativeAlpha = nativeAlpha, subscriptionId = subId
        )
    }

    /** Own the full FAKE native slots so OEM label and badge children are hidden together. */
    private fun captureNativeSlots(session: IconSession): List<View>? {
        val roots = ArrayList<View>()
        for (index in 0 until session.icons.childCount) {
            val root = session.icons.getChildAt(index)
            if (root.javaClass.name == ModuleMain.MOBILE || root.javaClass.name == ModuleMain.WIFI) {
                session.module.signals[root] = session
                roots.add(root)
            }
        }
        return try {
            NativeIconVisibilityPolicy.fakeNativeSlots(
                roots,
                fakeHost = session.from == 5,
                slot = { root ->
                    when (root.javaClass.name) {
                        ModuleMain.MOBILE -> "mobile"
                        ModuleMain.WIFI -> "wifi"
                        else -> null
                    }
                },
                wanted = { root ->
                    session.wanted(root)
                            && (root.javaClass.name != ModuleMain.WIFI || session.module.state.showWifi())
                }
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun findImage(root: View, predicate: (ImageView) -> Boolean): ImageView? {
        if (root is ImageView && predicate(root)) return root
        if (root is ViewGroup) for (index in 0 until root.childCount) {
            findImage(root.getChildAt(index), predicate)?.let { return it }
        }
        return null
    }

    private fun collect(root: View, into: MutableList<View>, predicate: (View) -> Boolean) {
        if (predicate(root)) into.add(root)
        if (root is ViewGroup) for (index in 0 until root.childCount) collect(root.getChildAt(index), into, predicate)
    }

    private fun resourceName(view: View): String? = try {
        if (view.id == View.NO_ID) null else view.resources.getResourceEntryName(view.id)
    } catch (_: Throwable) { null }

    private fun viewBoundsInHost(view: View, host: ViewGroup, root: View): RectF? {
        if (view.rootView !== root || host.rootView !== root) return null
        val matrix = matrixToHost(view, host) ?: return null
        val rect = RectF(0f, 0f, view.width.toFloat(), view.height.toFloat())
        matrix.mapRect(rect)
        return if (rect.isFinitePositive()) rect else null
    }

    private fun nativeBatteryInkBounds(session: IconSession, battery: View): RectF? {
        val icon = NativeBatteryIconSource.find(battery)
        if (icon == null) {
            batteryInkSampleFailure = "battery-icon-unavailable-${nativeBatteryHierarchy(battery)}"
            return null
        }
        val host = battery as? ViewGroup ?: return null
        val localInk = nativeContentInkBounds(session, icon) ?: return null
        val iconFrame = mapFromView(icon, host,
            RectF(0f, 0f, icon.width.toFloat(), icon.height.toFloat()), RectF()) ?: return null
        batteryAccessoryOffset = NativeBatteryIconSource.compactOffset(
            battery.paddingLeft.toFloat(), (battery.width - battery.paddingRight).toFloat(),
            iconFrame.left, iconFrame.right, battery.layoutDirection == View.LAYOUT_DIRECTION_RTL,
            session.module.sessionSettings().batteryNumberPlacement() == BatteryNumberPlacement.OUTSIDE
        )
        // Capture only the icon's onDraw, but retain the meter's coordinate system:
        // prepareFrame and later source updates project these bounds from battery.
        return mapFromView(icon, host, localInk, RectF()).also {
            batteryInkSampleFailure = if (it == null) "battery-icon-map" else "none"
        }
    }

    private fun nativeBatteryHierarchy(root: View): String {
        val nodes = ArrayList<String>(8)
        fun visit(view: View, depth: Int) {
            if (nodes.size >= 8 || depth > 4) return
            nodes.add("${view.javaClass.simpleName}:${view.width}x${view.height}:${view.visibility}")
            if (view is ViewGroup) for (index in 0 until view.childCount) {
                visit(view.getChildAt(index), depth + 1)
            }
        }
        visit(root, 0)
        return nodes.joinToString(",")
    }

    private fun nativeContentInkBounds(session: IconSession, view: View): RectF? {
        val width = view.width
        val height = view.height
        batteryInkSampleFailure = "unknown"
        if (width <= 0 || height <= 0 || max(width, height) > 512) {
            batteryInkSampleFailure = "invalid-view-size-${width}x$height"
            return null
        }
        val nativeOnDraw = nativeBatteryOnDraw(view.javaClass) ?: run {
            batteryInkSampleFailure = "no-native-onDraw-${view.javaClass.simpleName}"
            return null
        }
        val bitmap = try { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
        catch (error: Throwable) {
            batteryInkSampleFailure = "bitmap-${error.javaClass.simpleName}"
            return null
        }
        val previousBypass = session.module.bypass
        val pixelBounds = FloatArray(4)
        try {
            session.module.bypass = true
            // View.draw() includes debug-layout decoration; sample each native image child directly.
            nativeOnDraw.invoke(view, Canvas(bitmap))
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            if (!NativeIconPixelBounds.findAlphaBounds(width, height, pixels, 8, pixelBounds)) {
                batteryInkSampleFailure = "empty-onDraw-${nativeOnDraw.declaringClass.simpleName}"
                return null
            }
            batteryInkSampleFailure = "none"
            return RectF(pixelBounds[0], pixelBounds[1], pixelBounds[2], pixelBounds[3])
        } catch (error: Throwable) {
            val cause = error.cause ?: error
            batteryInkSampleFailure = "onDraw-${cause.javaClass.simpleName}"
            return null
        } finally {
            session.module.bypass = previousBypass
            bitmap.recycle()
        }
    }

    private fun nativeBatteryOnDraw(viewClass: Class<*>): Method? {
        var current: Class<*>? = viewClass
        var depth = 0
        while (current != null && current != View::class.java && depth++ < 16) {
            try {
                return current.getDeclaredMethod("onDraw", Canvas::class.java).also {
                    it.isAccessible = true
                }
            } catch (_: NoSuchMethodException) {
                current = current.superclass
            } catch (_: Throwable) {
                return null
            }
        }
        return null
    }

    private fun mapFromView(view: View, host: ViewGroup, src: RectF, out: RectF): RectF? {
        val matrix = matrixToHost(view, host) ?: return null
        matrix.mapRect(out, src)
        return if (out.isFinitePositive()) out else null
    }

    private fun matrixToHost(view: View, host: ViewGroup): Matrix? {
        if (view.rootView !== host.rootView || view.windowToken !== host.windowToken) return null
        return try {
            viewMatrix.reset()
            hostMatrix.reset()
            view.transformMatrixToGlobal(viewMatrix)
            host.transformMatrixToLocal(hostMatrix)
            Matrix().also { it.setConcat(hostMatrix, viewMatrix) }
        } catch (_: Throwable) { null }
    }

    private fun bounds(rect: RectF): NativeClosingMotion.Bounds? = try {
        NativeClosingMotion.Bounds(rect.left, rect.top, rect.right, rect.bottom)
    } catch (_: IllegalArgumentException) { null }

    private fun rect(bounds: NativeClosingMotion.Bounds): RectF =
        RectF(bounds.left, bounds.top, bounds.right, bounds.bottom)

    private fun RectF.isFinitePositive(): Boolean = left.isFinite() && top.isFinite()
            && right.isFinite() && bottom.isFinite() && width() > 0f && height() > 0f


    private fun unavailable(
        reason: String = "geometry-unavailable",
        session: IconSession? = owner
    ): Boolean {
        lastPrepareFailure = reason
        val preserveOpening = openingTransition && session != null
                && session.module.control.isFinite()
                && session.module.control > captureStartControl
                && session.module.control < 1f
        val openingStart = captureStartControl
        clearFrame()
        lastPrepareFailure = reason
        if (preserveOpening) {
            openingTransition = true
            captureStartControl = openingStart
            capturePending = true
        }
        return false
    }

    private fun diagnose(session: IconSession, stage: String) {
        if (lastDiagnostic == stage) return
        lastDiagnostic = stage
        session.module.log(4, ModuleMain.TAG, "nativeTransition host=5 stage=$stage")
    }

    private fun diagnoseControlBucket(session: IconSession, control: Float) {
        val settings = session.module.sessionSettings()
        if (session.from != 5 || settings.mode() != 2
            || !NativeClosingMotion.eligible(settings.stackedShade(), settings.keepMergedShade())
        ) return
        val bucket = (control.coerceIn(0f, 1f) * 10f).toInt()
        if (bucket == lastControlBucket) return
        lastControlBucket = bucket
        val geometry = if (ready) sources.joinToString("|") { source ->
            "${source.kind}:${source.bounds}->${source.target ?: "missing"}"
        } else "unprepared"
        session.module.log(
            4, ModuleMain.TAG,
            "nativeTransition host=5 stage=progress-bucket observedControl=${control.coerceIn(0f, 1f)} " +
                    "lastFrameControl=$lastFrameControl frameProgress=$progress " +
                    "prepareCalls=$prepareCalls prepared=$preparedFrames($lastPrepareResult) failure=$lastPrepareFailure " +
                    "drawCalls=$drawCalls drawn=$drawnFrames($lastDrawResult) " +
                    "ownership=visibility start=$captureStartControl pending=$capturePending " +
                    "host=${session.host.width}x${session.host.height}/${session.host.scrollX},${session.host.scrollY} " +
                    "geometry=$geometry"
        )
        if (ready) {
            diagnoseNativeViews(session, session)
            finalSession?.let { diagnoseNativeViews(session, it) }
        }
    }

    /** Resource names and geometry only; never records network text or subscription identifiers. */
    private fun diagnoseNativeViews(fake: IconSession, sampled: IconSession) {
        try {
            val views = ArrayList<View>()
            for (index in 0 until sampled.icons.childCount) {
                val root = sampled.icons.getChildAt(index)
                if (root.javaClass.name == ModuleMain.MOBILE || root.javaClass.name == ModuleMain.WIFI) {
                    collect(root, views) { it is ImageView || it is TextView }
                }
            }
            val visible = views.filter { diagnosticAlpha(view = it) > 0f }
            val geometry = visible.take(12).joinToString("|") { view ->
                val area = viewBoundsInHost(view, fake.host, fake.host.rootView)
                val signalOverlap = area != null && sources.any {
                    it.kind == Kind.MOBILE && RectF.intersects(rect(it.bounds), area)
                }
                val wifiOverlap = area != null && sources.any {
                    it.kind == Kind.WIFI && RectF.intersects(rect(it.bounds), area)
                }
                val targetOverlap = area != null && sources.any {
                    it.kind != Kind.BATTERY && it.target?.let { target ->
                        RectF.intersects(rect(target), area)
                    } == true
                }
                val slot = nativeSlotRoot(view, sampled.host)
                "${resourceName(view) ?: view.javaClass.simpleName}:" +
                        "localAlpha=${view.alpha}:branchAlphaToHost=${diagnosticAlpha(view, sampled.host)}:" +
                        "effectiveAlpha=${diagnosticAlpha(view)}:leased=${fake.nativeClosingOverlay.ownsNativeView(view)}:" +
                        "slotLeased=${slot?.let(fake.nativeClosingOverlay::ownsNativeView) == true}:" +
                        "signalOverlap=$signalOverlap:wifiOverlap=$wifiOverlap:" +
                        "targetOverlap=$targetOverlap:bounds=$area"
            }
            val hostArea = viewBoundsInHost(sampled.host, fake.host, fake.host.rootView)
            val parent = sampled.host.parent as? ViewGroup
            val commonParent = sampled.host.parent === fake.host.parent
            fake.module.log(
                4, ModuleMain.TAG,
                "nativeTransition host=5 stage=native-views from=${sampled.from} " +
                        "fakeVisibilityLease=${sampled === fake} candidates=${views.size} visible=${visible.size} " +
                        "omitted=${(visible.size - min(12, visible.size)).coerceAtLeast(0)} " +
                        "localVisibility=${sampled.host.visibility} windowVisibility=${sampled.host.windowVisibility} " +
                        "shown=${sampled.host.isShown} hostLocalAlpha=${sampled.host.alpha} " +
                        "hostBranchAlpha=${diagnosticAlpha(sampled.host, sampled.host.parent as? View)} " +
                        "hostEffectiveAlpha=${diagnosticAlpha(sampled.host)} hostBounds=$hostArea " +
                        "commonParent=$commonParent siblingIndex=${parent?.indexOfChild(sampled.host)} " +
                        "z=${sampled.host.z} views=$geometry"
            )
        } catch (error: Throwable) {
            fake.module.log(
                4, ModuleMain.TAG,
                "nativeTransition host=5 stage=native-views-unavailable from=${sampled.from} " +
                        "error=${error.javaClass.simpleName}"
            )
        }
    }

    /** Absolute alpha through the view ancestry; unlike NativeIconVisibility.alpha this is not a ratio. */
    private fun diagnosticAlpha(view: View, stopAt: View? = null): Float {
        var current: View? = view
        var alpha = 1f
        var depth = 0
        while (current != null && depth++ < 32) {
            if (current.visibility != View.VISIBLE) return 0f
            val localAlpha = current.alpha
            if (!localAlpha.isFinite()) return Float.NaN
            alpha *= localAlpha.coerceIn(0f, 1f)
            if (current === stopAt) return alpha
            current = current.parent as? View
        }
        return if (stopAt == null) alpha else Float.NaN
    }

    private fun nativeSlotRoot(view: View, host: View): View? {
        var current: View? = view
        var depth = 0
        while (current != null && current !== host && depth++ < 32) {
            if (current.javaClass.name == ModuleMain.MOBILE || current.javaClass.name == ModuleMain.WIFI) return current
            current = current.parent as? View
        }
        return null
    }

    private fun clearFrame(preserveBatteryTransfer: Boolean = false) {
        val previousOwner = transferSession ?: if (ready) owner else null
        val refreshTransfer = ready || (transferReady && !preserveBatteryTransfer)
        if (!preserveBatteryTransfer) {
            transferReady = false
            transferSession = null
        }
        for ((view, lease) in neighbourTranslations) {
            try {
                view.translationX = lease.release(view.translationX)
            } catch (_: RuntimeException) {
                // A detached neighbour must not prevent the remaining leases being restored.
            }
        }
        neighbourTranslations.clear()
        neighbourViews.clear()
        owner?.let { it.module.drawingClips.release(it) }
        nativeVisibility.release()
        sourceViews.clear()
        nativeSlots.clear()
        textTransition.release()
        owner = null
        finalSession = null
        sources.clear()
        frameViewport = null
        frameInvalidationPending = false
        ready = false
        capturePending = false
        openingTransition = false
        openingCandidateControl = Float.NaN
        closingCandidateControl = Float.NaN
        progress = 0f
        capturedSubscriptions = emptyList()
        batteryAccessoryOffset = 0f
        sourceOffsetX = 0f
        sourceOffsetY = 0f
        if (refreshTransfer) previousOwner?.module?.refreshBatteryTransferMotion()
    }

    companion object {
        @JvmStatic internal fun componentDrawingViewport(
            viewport: NativeClosingMotion.Bounds, componentBounds: List<NativeClosingMotion.Bounds>
        ): NativeClosingMotion.Bounds = componentBounds.fold(viewport) { area, ink ->
            NativeTextTransition.drawingViewport(area, ink, ink)
        }

        private const val MOBILE_SIGNAL = "mobile_signal"
        private const val MOBILE_TECHNOLOGY_DRAWABLE = "com.miui.systemui.statusbar.views.MobileTypeDrawable"
    }
}
