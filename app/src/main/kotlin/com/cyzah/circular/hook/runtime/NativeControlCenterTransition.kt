package com.cyzah.circular.hook.runtime

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.cyzah.circular.core.graphics.ControlCenterSignalGeometry
import com.cyzah.circular.core.graphics.IconPainter
import com.cyzah.circular.core.graphics.NativeIconComponentGeometry
import com.cyzah.circular.core.graphics.PainterConfigurator
import com.cyzah.circular.core.graphics.animation.NativeClosingMotion
import com.cyzah.circular.core.network.IconState
import com.cyzah.circular.core.network.SingleSubscriptionSignalState
import com.cyzah.circular.domain.settings.DisplayPolicy
import java.util.HashMap
import java.util.IdentityHashMap
import java.util.WeakHashMap
import kotlin.math.max
import kotlin.math.min

/** FAKE-only replacement pass. FINAL is only observed by SystemUI itself. */
class NativeControlCenterTransition {
    private enum class Kind { BATTERY, WIFI, MOBILE }

    private data class OpticalSample(
        val width: Int,
        val height: Int,
        val level: Int,
        val stateHash: Int,
        val tintHash: Int,
        val alpha: Int,
        val bounds: RectF
    )

    private data class Source(
        val view: View,
        val kind: Kind,
        var bounds: NativeClosingMotion.Bounds,
        val drawable: Drawable? = null,
        val drawableLevel: Int = 0,
        val drawableStateHash: Int = 0,
        var nativeAlpha: Float = 1f,
        val subscriptionId: Int = -1,
        var viewportTarget: NativeClosingMotion.Bounds? = null,
        var target: NativeClosingMotion.Bounds? = null
    )

    private val mobileState = IconState()
    private val componentPainter = IconPainter()
    private val singleSignalPainter = IconPainter()
    private val signalPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sources = ArrayList<Source>(4)
    private val leafOwners = IdentityHashMap<View, Boolean>()
    private val opticalCache = WeakHashMap<Drawable, OpticalSample>()
    private val hostMatrix = Matrix()
    private val viewMatrix = Matrix()
    private val imageRect = RectF()
    private val mappedRect = RectF()
    private val textObstacles = ArrayList<RectF>(2)
    private var frameBitmap: Bitmap? = null
    private var frameCanvas: Canvas? = null
    private val batteryToHost = Matrix()
    private var owner: IconSession? = null
    private var finalSession: IconSession? = null
    private var unit = 0f
    private var tint = 0
    private var coloured = false
    private var ready = false
    private var capturePending = false
    private var captureStartControl = 0f
    private var closingCandidateControl = Float.NaN
    private var traversing = false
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
    private var capturedDualSim = false
    private var capturedSubscriptions: List<Int> = emptyList()
    private var capturedSettingsSignature = 0
    private var lastDiagnostic = ""
    private var lastControlBucket = -1
    private var prepareCalls = 0
    private var preparedFrames = 0
    private var drawCalls = 0
    private var drawnFrames = 0
    private var clipCalls = 0
    private var clippedFrames = 0
    private var lastPrepareResult = false
    private var lastDrawResult = false
    private var lastClipResult = false
    private var suppressedLeafDraws = 0

    fun active(): Boolean = ready

    private fun route(session: IconSession): Boolean = session.nativeClosingOverlayRoute()

    fun observeControl(session: IconSession, previous: Float, current: Float) {
        if (!current.isFinite() || !previous.isFinite()) {
            clearFrame()
            return
        }
        if (current != previous) diagnoseControlBucket(session, current)
        if (current <= 0.0001f && !session.module.sessionSettings().keepMergedShade()) {
            clearFrame()
            return
        }
        if (current < previous) {
            if (!closingCandidateControl.isFinite()) closingCandidateControl = previous
            if (NativeClosingMotion.shouldCaptureStart(
                    ready, capturePending, route(session), closingCandidateControl, current
                )
            ) {
                captureStartControl = current.coerceIn(0f, 1f)
                capturePending = captureStartControl > 0f
                closingCandidateControl = Float.NaN
                if (capturePending) diagnose(session, "closing-start")
            }
        } else if (current > previous) {
            closingCandidateControl = Float.NaN
        }
    }

    fun prepare(session: IconSession): Boolean {
        prepareCalls++
        lastPrepareResult = false
        if (!route(session)) {
            clearFrame()
            return false
        }
        if (!ready && !capturePending) return false
        val finalTarget = resolveFinalSession(session) ?: run {
            diagnose(session, "final-target-unavailable")
            clearFrame()
            return false
        }
        if (ready && (finalSession !== finalTarget || !sameCapture(session, finalTarget))) {
            clearFrame()
            val control = session.module.control
            if (!control.isFinite() || control <= 0.0001f) return false
            captureStartControl = control
            capturePending = true
        }
        val transitionPending = capturePending || ready
        val prepared = try {
            if (ready) prepareCurrentFrame(session, finalTarget)
            else prepareFrame(session, finalTarget)
        } catch (_: Throwable) {
            unavailable()
        }
        lastPrepareResult = prepared
        if (prepared) preparedFrames++
        if (transitionPending) diagnose(session, if (prepared) "active-final-read-only" else "native-fallback")
        return prepared
    }

    private fun prepareCurrentFrame(session: IconSession, finalTarget: IconSession): Boolean {
        configurePainters(session, finalTarget.battery)
        val control = session.module.control
        if (!control.isFinite()) return unavailable()
        lastFrameControl = control
        progress = NativeClosingMotion.progress(captureStartControl, control)
        for (source in sources) {
            if (!updateNativeSource(source, session)) return unavailable()
        }
        if (!captureTechnologyObstacles(session)) return unavailable()
        if (!updateTargets(session, finalTarget)) return unavailable()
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
        configurePainters(session, finalTarget.battery)

        val hostRoot = session.host.rootView
        val batteryBounds = viewBoundsInHost(session.battery, session.host, hostRoot) ?: return unavailable()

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
                        leafOwners[signal] = true
                    }
                }
                ModuleMain.WIFI -> {
                    if (!session.wanted(root)) continue
                    session.module.signals[root] = session
                    val image = findImage(root) { it.drawable != null }
                    wifiSource = image?.let { imageSource(it, session.host, Kind.WIFI) }
                    if (session.module.state.showWifi() && wifiSource != null && image != null) {
                        leafOwners[image] = true
                    }
                }
            }
        }
        if (mobileSources.size != subscriptions.distinct().size) return unavailable()
        if (session.module.state.showWifi() && wifiSource == null) return unavailable()
        if (session.module.state.showWifi() && wifiSource != null) sources.add(wifiSource)
        for (subId in subscriptions) mobileSources[subId]?.let(sources::add)

        val batteryAlpha = NativeIconVisibility.branchAlpha(session.battery, session.host)
        if (!batteryAlpha.isFinite() || batteryAlpha <= 0f) return unavailable()
        sources.add(
            0, Source(
                session.battery, Kind.BATTERY, bounds(batteryBounds) ?: return unavailable(),
                nativeAlpha = batteryAlpha
            )
        )
        if (!captureTechnologyObstacles(session)) return unavailable()
        if (!session.module.control.isFinite()) return unavailable()
        capturedHostWidth = session.host.width
        capturedHostHeight = session.host.height
        capturedBatteryWidth = session.battery.width
        capturedBatteryHeight = session.battery.height
        capturedFinalBatteryWidth = finalTarget.battery.width
        capturedFinalBatteryHeight = finalTarget.battery.height
        capturedChildCount = session.icons.childCount
        capturedShowWifi = session.module.state.showWifi()
        capturedDualSim = dual
        capturedSubscriptions = subscriptions
        capturedSettingsSignature = settingsSignature(session)
        if (capturedHostWidth <= 0 || capturedHostHeight <= 0) return unavailable()
        capturePending = false
        closingCandidateControl = Float.NaN
        ready = true
        return prepareCurrentFrame(session, finalTarget)
    }

    fun beginTraversal() { traversing = true }

    fun endTraversal() { traversing = false }

    fun suppressesChild(parent: ViewGroup, child: View): Boolean {
        val suppress = ready && traversing && owner?.from == 5 && leafOwners.containsKey(child)
                && parent.rootView === owner?.host?.rootView
                && parent.windowToken === owner?.host?.windowToken
        if (suppress) suppressedLeafDraws++
        return suppress
    }

    fun suppressesBattery(view: View): Boolean = ready && traversing && owner?.battery === view

    /** Preflight Canvas clipping before the overlay bitmap is committed to the host. */
    fun canClipNativeSources(canvas: Canvas): Boolean {
        if (!ready) return false
        return try {
            val save = canvas.save()
            try {
                for (source in sources) {
                    val sourceRect = rect(source.bounds)
                    if (!sourceRect.isFinitePositive()) return false
                    canvas.clipOutRect(sourceRect)
                }
                true
            } finally {
                canvas.restoreToCount(save)
            }
        } catch (_: Throwable) {
            false
        }
    }

    /** Excludes native source pixels at the FAKE host pass, including cached child RenderNodes. */
    fun clipNativeSources(canvas: Canvas): Boolean {
        clipCalls++
        lastClipResult = false
        if (!ready || !traversing) return false
        val clipped = try {
            if (sources.any { !rect(it.bounds).isFinitePositive() }) return false
            for (source in sources) {
                val rect = rect(source.bounds)
                canvas.clipOutRect(rect)
            }
            true
        } catch (_: Throwable) {
            false
        }
        lastClipResult = clipped
        if (clipped) clippedFrames++
        return clipped
    }

    private fun updateNativeSource(source: Source, session: IconSession): Boolean {
        if (source.kind == Kind.BATTERY) {
            val sourceBounds = viewBoundsInHost(source.view, session.host, session.host.rootView) ?: return false
            val alpha = NativeIconVisibility.branchAlpha(source.view, session.host)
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

    fun draw(canvas: Canvas): Boolean {
        drawCalls++
        lastDrawResult = false
        if (!ready) return false
        val bitmap = frameBitmap ?: return false
        val drawn = try {
            canvas.drawBitmap(bitmap, 0f, 0f, null)
            true
        } catch (_: Throwable) {
            false
        }
        lastDrawResult = drawn
        if (drawn) drawnFrames++
        return drawn
    }

    private fun configurePainters(session: IconSession, finalBattery: View) {
        val settings = session.module.controlCenterSettings()
        PainterConfigurator.apply(componentPainter, settings.appearance(), session.module.currentDuoWifiProgress())
        PainterConfigurator.apply(singleSignalPainter, settings.appearance(), session.module.currentDuoWifiProgress())
        componentPainter.setStatusFont(session.module.statusFont)
        componentPainter.setMotion(0f)
        val text = session.module.batteryText?.get(finalBattery) as? TextView
        tint = text?.currentTextColor ?: -1
        coloured = settings.coloured()
        val requested = session.dp(settings.size()).toFloat()
        unit = min(requested, finalBattery.height.toFloat()) / 120f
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
            || session.module.state.dualSim() != capturedDualSim
            || subscriptions(session) != capturedSubscriptions
            || settingsSignature(session) != capturedSettingsSignature
        ) return false

        for (source in sources) {
            if (source.view.rootView !== session.host.rootView
                || source.view.windowToken !== session.host.windowToken
            ) return false
            if (source.kind == Kind.BATTERY) continue
            val root = nativeSignalRoot(source.view) ?: return false
            try {
                if (!session.wanted(root)) return false
            } catch (_: Throwable) {
                return false
            }
            val image = source.view as? ImageView ?: continue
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
        val settings = session.module.controlCenterSettings()
        return listOf(
            settings.mode(), settings.size(), settings.batterySize(), settings.weight(),
            settings.wifiWeight(), settings.technologyWeight(), settings.wifiScale(),
            settings.technologyScale(), settings.percentScale(), settings.percentWeight(),
            settings.dualStyle(), settings.swapContents(), settings.groupedDots(),
            settings.capsuleDual(), settings.duoDual(), settings.coloured(),
            settings.showPercent(), settings.batteryNumberPlacement(), settings.contentOffsets()
        ).hashCode()
    }

    private fun updateTargets(session: IconSession, finalTarget: IconSession): Boolean {
        val targetBattery = finalTarget.battery
        val minimum = unit * 120f
        if (!unit.isFinite() || unit <= 0f || minimum <= 0f) return false
        val insetLeft = (targetBattery.width - minimum) / 2f
        val insetTop = (targetBattery.height - minimum) / 2f
        batteryToHost.set(matrixToHost(targetBattery, session.host) ?: return false)
        val iconTarget = RectF(insetLeft, insetTop, insetLeft + minimum, insetTop + minimum)
        mapFromView(targetBattery, session.host, iconTarget, mappedRect) ?: return false
        val targetIcon = bounds(mappedRect) ?: return false
        val sourceSignals = sources.filter { it.kind == Kind.MOBILE }
        for (source in sources) {
            source.viewportTarget = targetIcon
            when (source.kind) {
                Kind.BATTERY -> source.target = targetIcon
                Kind.WIFI -> {
                    if (!session.module.state.showWifi()
                        || !componentPainter.wifiBounds(session.module.state, imageRect)
                        || !NativeIconComponentGeometry.mapToViewBounds(imageRect, unit, insetLeft, insetTop, imageRect)
                    ) return false
                    mapFromView(targetBattery, session.host, imageRect, mappedRect) ?: return false
                    source.target = bounds(mappedRect) ?: return false
                }
                Kind.MOBILE -> {
                    val cardIndex = sourceSignals.indexOf(source)
                    if (cardIndex !in capturedSubscriptions.indices
                        || !componentPainter.signalBounds(session.module.state, cardIndex, imageRect)
                        || !NativeIconComponentGeometry.mapToViewBounds(imageRect, unit, insetLeft, insetTop, imageRect)
                    ) return false
                    mapFromView(targetBattery, session.host, imageRect, mappedRect) ?: return false
                    source.target = bounds(mappedRect) ?: return false
                }
            }
        }
        return true
    }

    private fun renderBitmap(): Boolean {
        val session = owner ?: return unavailable()
        val width = session.host.width
        val height = session.host.height
        if (width <= 0 || height <= 0) return unavailable()
        return try {
            if (frameBitmap?.width != width || frameBitmap?.height != height) {
                frameBitmap?.recycle()
                frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                frameCanvas = Canvas(checkNotNull(frameBitmap))
            }
            val offscreen = checkNotNull(frameCanvas)
            val save = offscreen.save()
            try {
                offscreen.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                for (obstacle in textObstacles) offscreen.clipOutRect(obstacle)
                renderFrame(offscreen)
            } finally {
                offscreen.restoreToCount(save)
            }
            true
        } catch (_: Throwable) { unavailable() }
    }

    private fun renderFrame(canvas: Canvas) {
        val session = owner ?: return
        val p = progress
        val targetAlpha = p

        for (source in sources) {
            val target = source.target ?: continue
            val viewportTarget = source.viewportTarget ?: continue
            val sourceAlpha = NativeClosingMotion.sourceOpacity(source.nativeAlpha, p)
            val frame = NativeClosingMotion.frame(
                NativeClosingMotion.Element(source.bounds, sourceAlpha),
                NativeClosingMotion.Element(target, sourceAlpha),
                p
            )
            val rect = rect(frame.bounds)
            val sourceFrameAlpha = frame.alpha
            val clip = rect(NativeClosingMotion.componentViewport(source.bounds, viewportTarget, p))
            val save = canvas.save()
            try {
                canvas.clipRect(clip)
                when (source.kind) {
                    Kind.BATTERY -> drawPartInBounds(canvas, rect, session.module.state, 0, sourceFrameAlpha)
                    Kind.WIFI -> drawWifiInBounds(canvas, rect, session.module.state, sourceFrameAlpha)
                    Kind.MOBILE -> {
                        if (SingleSubscriptionSignalState.project(
                                session.module.state, source.subscriptionId, mobileState
                            )
                        ) drawSignalInBounds(canvas, rect, mobileState, sourceFrameAlpha)
                    }
                }
            } finally {
                canvas.restoreToCount(save)
            }
        }

        val battery = finalSession?.battery ?: return
        val minimum = unit * 120f
        val left = (battery.width - minimum) / 2f
        val top = (battery.height - minimum) / 2f
        val save = canvas.save()
        try {
            canvas.concat(batteryToHost)
            canvas.clipRect(left, top, left + minimum, top + minimum)
            componentPainter.drawPartMasked(
                canvas, left, top, minimum, session.module.state, tint, coloured,
                7 or IconPainter.Companion.MASK_HIDE_TECHNOLOGY,
                targetAlpha
            )
        } catch (error: Throwable) {
            throw error
        } finally {
            canvas.restoreToCount(save)
        }
    }

    private fun drawPartInBounds(canvas: Canvas, target: RectF, state: IconState, part: Int, alpha: Float) {
        val side = min(target.width(), target.height())
        if (side <= 0f || alpha <= 0f) return
        val save = canvas.save()
        try {
            canvas.translate(target.centerX(), target.centerY())
            canvas.scale(side / 120f, side / 120f)
            componentPainter.drawPartMasked(
                canvas, -60f, -60f, 120f, state, tint, coloured, 1 shl part, alpha
            )
        } finally { canvas.restoreToCount(save) }
    }

    private fun drawSignalInBounds(canvas: Canvas, target: RectF, state: IconState, alpha: Float) {
        if (target.width() <= 0f || target.height() <= 0f || alpha <= 0f) return
        val save = canvas.save()
        try {
            canvas.translate(target.left, target.top)
            canvas.scale(
                target.width() / ControlCenterSignalGeometry.WIDTH,
                target.height() / ControlCenterSignalGeometry.HEIGHT
            )
            signalPaint.color = tint
            signalPaint.style = Paint.Style.FILL
            val activeBars = state.singleBars()
            val strokeHalf = ControlCenterSignalGeometry.STROKE_WIDTH / 2f
            val cross = state.showMobileCross()
            val crossX = ControlCenterSignalGeometry.WIDTH / 2f
            val crossY = ControlCenterSignalGeometry.HEIGHT / 2f
            for (bar in 0..3) {
                val left = ControlCenterSignalGeometry.barCenterX(bar) - strokeHalf
                val top = ControlCenterSignalGeometry.barTop(bar)
                val right = left + ControlCenterSignalGeometry.STROKE_WIDTH
                val bottom = top + ControlCenterSignalGeometry.barHeight(bar)
                if (!ControlCenterSignalGeometry.shouldDrawBar(
                        bar, cross, singleSignalPainter.weight
                    )
                ) continue
                signalPaint.alpha = DisplayPolicy.paintAlpha(
                    tint, if (bar < activeBars) 255 else 64, alpha
                )
                canvas.drawRoundRect(left, top, right, bottom, strokeHalf, strokeHalf, signalPaint)
            }
            if (cross) {
                singleSignalPainter.opacity = alpha
                singleSignalPainter.drawSignalCross(
                    canvas,
                    tint,
                    crossX,
                    crossY
                )
            }
        } finally { canvas.restoreToCount(save) }
    }

    private fun drawWifiInBounds(canvas: Canvas, target: RectF, state: IconState, alpha: Float) {
        if (target.width() <= 0f || target.height() <= 0f || alpha <= 0f) return
        val painter = componentPainter
        if (!painter.wifiBounds(state, imageRect)) return
        val glyph = painter.wifiGlyphs.bounds()
        if (glyph.width() <= 0f || glyph.height() <= 0f) return
        val save = canvas.save()
        try {
            canvas.translate(target.left, target.top)
            canvas.scale(target.width() / imageRect.width(), target.height() / imageRect.height())
            canvas.translate(-imageRect.left, -imageRect.top)
            painter.drawWifiOnly(
                canvas, state, tint,
                imageRect.centerX(), imageRect.centerY(), imageRect.width() / glyph.width(), alpha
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
        if (drawable.alpha <= 0 || image.visibility != View.VISIBLE || image.alpha <= 0f) return null
        val nativeAlpha = NativeIconVisibility.branchAlpha(image, host) * (drawable.alpha / 255f)
        if (!nativeAlpha.isFinite() || nativeAlpha <= 0f) return null
        val optical = opticalBounds(image, drawable) ?: return null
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

    private fun opticalBounds(image: ImageView, drawable: Drawable): RectF? {
        val state = drawable.constantState ?: return null
        val width = drawable.bounds.width()
        val height = drawable.bounds.height()
        if (width <= 0 || height <= 0 || width > 512 || height > 512) return null
        val stateHash = drawable.state.contentHashCode()
        val tintHash = image.imageTintList?.hashCode() ?: 0
        opticalCache[drawable]?.let { sample ->
            if (sample.width == width && sample.height == height && sample.level == drawable.level
                && sample.stateHash == stateHash && sample.tintHash == tintHash
                && sample.alpha == drawable.alpha
            ) return RectF(sample.bounds)
        }
        val scale = min(4, max(1, 512 / max(width, height)))
        val bitmap = try {
            Bitmap.createBitmap(width * scale, height * scale, Bitmap.Config.ARGB_8888)
        } catch (_: Throwable) { return null }
        try {
            val clone = state.newDrawable(image.resources).mutate()
            clone.bounds = android.graphics.Rect(0, 0, bitmap.width, bitmap.height)
            clone.state = drawable.state
            clone.level = drawable.level
            clone.alpha = drawable.alpha
            clone.colorFilter = drawable.colorFilter
            clone.setTintList(image.imageTintList)
            val sampleCanvas = Canvas(bitmap)
            clone.draw(sampleCanvas)
            val pixel = IntArray(bitmap.width)
            var left = bitmap.width
            var top = bitmap.height
            var right = -1
            var bottom = -1
            for (y in 0 until bitmap.height) {
                bitmap.getPixels(pixel, 0, bitmap.width, 0, y, bitmap.width, 1)
                for (x in pixel.indices) {
                    if ((pixel[x] ushr 24) > 8) {
                        left = min(left, x); top = min(top, y)
                        right = max(right, x); bottom = max(bottom, y)
                    }
                }
            }
            if (right < left || bottom < top) return null
            val bounds = RectF(
                left / scale.toFloat(), top / scale.toFloat(),
                (right + 1) / scale.toFloat(), (bottom + 1) / scale.toFloat()
            )
            if (opticalCache.size >= 16) opticalCache.clear()
            opticalCache[drawable] = OpticalSample(
                width, height, drawable.level, stateHash, tintHash, drawable.alpha, RectF(bounds)
            )
            return bounds
        } catch (_: Throwable) {
            return null
        } finally { bitmap.recycle() }
    }

    private fun captureTechnologyObstacles(session: IconSession): Boolean {
        textObstacles.clear()
        val host = session.host
        for (index in 0 until session.icons.childCount) {
            val mobile = session.icons.getChildAt(index)
            if (mobile.javaClass.name != ModuleMain.MOBILE) continue
            val labels = ArrayList<View>()
            collect(mobile, labels) { it is TextView }
            for (label in labels) {
                val textView = label as TextView
                if (textView.visibility != View.VISIBLE || textView.alpha <= 0f || textView.text.isNullOrEmpty()) continue
                val layout = textView.layout ?: return false
                imageRect.setEmpty()
                for (line in 0 until layout.lineCount) {
                    imageRect.union(
                        layout.getLineLeft(line), layout.getLineTop(line).toFloat(),
                        layout.getLineRight(line), layout.getLineBottom(line).toFloat()
                    )
                }
                if (imageRect.isEmpty) continue
                imageRect.offset(textView.totalPaddingLeft.toFloat(), textView.totalPaddingTop.toFloat())
                val matrix = matrixToHost(textView, host) ?: return false
                matrix.mapRect(mappedRect, imageRect)
                if (!mappedRect.isFinitePositive()) return false
                textObstacles.add(RectF(mappedRect))
            }
        }
        return true
    }

    private fun findImage(root: View, predicate: (ImageView) -> Boolean): ImageView? {
        if (root is ImageView && predicate(root)) return root
        if (root is ViewGroup) for (index in 0 until root.childCount) {
            findImage(root.getChildAt(index), predicate)?.let { return it }
        }
        return null
    }

    private fun nativeSignalRoot(view: View): View? {
        var ancestor = view.parent as? View
        var depth = 0
        while (ancestor != null && depth++ < 12) {
            if (ancestor.javaClass.name == ModuleMain.MOBILE || ancestor.javaClass.name == ModuleMain.WIFI) {
                return ancestor
            }
            ancestor = ancestor.parent as? View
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

    private fun unavailable(): Boolean { clearFrame(); return false }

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
                    "prepareCalls=$prepareCalls prepared=$preparedFrames($lastPrepareResult) " +
                    "drawCalls=$drawCalls drawn=$drawnFrames($lastDrawResult) " +
                    "clipCalls=$clipCalls clipped=$clippedFrames($lastClipResult) " +
                    "suppressedLeafDrawsTotal=$suppressedLeafDraws start=$captureStartControl pending=$capturePending " +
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
                val signalClipOverlap = area != null && sources.any {
                    it.kind == Kind.MOBILE && RectF.intersects(rect(it.bounds), area)
                }
                val wifiClipOverlap = area != null && sources.any {
                    it.kind == Kind.WIFI && RectF.intersects(rect(it.bounds), area)
                }
                val targetOverlap = area != null && sources.any {
                    it.kind != Kind.BATTERY && it.target?.let { target ->
                        RectF.intersects(rect(target), area)
                    } == true
                }
                "${resourceName(view) ?: view.javaClass.simpleName}:" +
                        "localAlpha=${view.alpha}:branchAlphaToHost=${diagnosticAlpha(view, sampled.host)}:" +
                        "effectiveAlpha=${diagnosticAlpha(view)}:selected=${leafOwners.containsKey(view)}:" +
                        "fakeMaskApplied=${sampled === fake}:signalClipOverlap=$signalClipOverlap:" +
                        "wifiClipOverlap=$wifiClipOverlap:targetOverlap=$targetOverlap:bounds=$area"
            }
            val hostArea = viewBoundsInHost(sampled.host, fake.host, fake.host.rootView)
            val parent = sampled.host.parent as? ViewGroup
            val commonParent = sampled.host.parent === fake.host.parent
            fake.module.log(
                4, ModuleMain.TAG,
                "nativeTransition host=5 stage=native-views from=${sampled.from} " +
                        "fakeMaskApplied=${sampled === fake} candidates=${views.size} visible=${visible.size} " +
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

    private fun clearFrame() {
        owner = null
        finalSession = null
        sources.clear()
        leafOwners.clear()
        textObstacles.clear()
        ready = false
        capturePending = false
        closingCandidateControl = Float.NaN
        traversing = false
        progress = 0f
        capturedSubscriptions = emptyList()
    }

    companion object {
        private const val MOBILE_SIGNAL = "mobile_signal"
    }
}
