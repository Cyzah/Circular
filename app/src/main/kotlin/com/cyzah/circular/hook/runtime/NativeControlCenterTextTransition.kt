package com.cyzah.circular.hook.runtime

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import com.cyzah.circular.core.graphics.IconPainter
import com.cyzah.circular.core.graphics.BatteryShapeRenderer
import com.cyzah.circular.core.graphics.ClosingBatteryReadout
import com.cyzah.circular.core.graphics.TechnologyEndpointGeometry
import com.cyzah.circular.core.graphics.technologyEndpoint
import com.cyzah.circular.core.graphics.animation.NativeClosingMotion
import com.cyzah.circular.core.graphics.animation.NativeTextTransition
import com.cyzah.circular.core.graphics.geometry.NativeIconPixelBounds
import com.cyzah.circular.core.graphics.geometry.BatteryShapeGeometry
import com.cyzah.circular.core.network.IconState
import com.cyzah.circular.domain.settings.BatteryNumberPlacement
import kotlin.math.roundToInt

internal enum class NativeTransitionTextKind { TECHNOLOGY }

internal data class NativeSignalTextTarget(
    val subscriptionId: Int,
    val source: NativeClosingMotion.Bounds,
    val target: NativeClosingMotion.Bounds
)

/** Captures native text ink and hands it to the painter's real merged endpoint. */
internal class NativeControlCenterTextTransition {
    private data class Source(
        val view: View,
        val kind: NativeTransitionTextKind,
        val subscriptionId: Int,
        val bitmap: Bitmap,
        val bitmapCanvas: Canvas,
        val pixels: IntArray,
        val drawable: android.graphics.drawable.Drawable?,
        val localInk: RectF,
        val endpoint: TechnologyEndpointGeometry,
        var bounds: NativeClosingMotion.Bounds,
        var target: NativeClosingMotion.Bounds,
        var nativeAlpha: Float,
        var endpointVisible: Boolean = false,
        var endpointText: String? = null,
        var inkPixels: Rect = Rect()
    )

    private val sources = ArrayList<Source>(3)
    private val inkBounds = FloatArray(4)
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val targetTransform = Matrix()
    private val targetRect = RectF()
    private val frameRect = RectF()
    private val batteryReadout = ClosingBatteryReadout()
    private val batteryBounds = RectF()
    private var batteryOpacity = 0f

    fun capture(
        view: View,
        kind: NativeTransitionTextKind,
        subscriptionId: Int,
        host: ViewGroup,
        alpha: Float,
        mapBounds: (View, RectF) -> NativeClosingMotion.Bounds?
    ): Boolean {
        if (view.width <= 0 || view.height <= 0 || view.width > 512 || view.height > 512
            || view.rootView !== host.rootView || view.windowToken !== host.windowToken
            || !alpha.isFinite() || alpha <= 0f
        ) return false
        val drawable = (view as? ImageView)?.drawable
        if (view is ImageView && drawable == null) return false
        val bitmap = try { Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888) }
        catch (_: Throwable) { return false }
        val bitmapCanvas = Canvas(bitmap)
        val pixels = IntArray(view.width * view.height)
        return try {
            bitmapCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            view.draw(bitmapCanvas)
            bitmap.getPixels(pixels, 0, view.width, 0, 0, view.width, view.height)
            if (!NativeIconPixelBounds.findAlphaBounds(view.width, view.height, pixels, 8, inkBounds)) {
                bitmap.recycle()
                return false
            }
            val localInk = RectF(inkBounds[0], inkBounds[1], inkBounds[2], inkBounds[3])
            val sourceBounds = mapBounds(view, localInk) ?: run {
                bitmap.recycle()
                return false
            }
            sources.add(
                Source(
                    view, kind, subscriptionId, bitmap, bitmapCanvas, pixels, drawable,
                    localInk, TechnologyEndpointGeometry(), sourceBounds, sourceBounds, alpha,
                    inkPixels = Rect(
                        inkBounds[0].toInt(), inkBounds[1].toInt(),
                        inkBounds[2].toInt(), inkBounds[3].toInt()
                    )
                )
            )
            true
        } catch (_: Throwable) {
            bitmap.recycle()
            false
        }
    }

    fun refresh(
        host: ViewGroup,
        alpha: (View, ViewGroup) -> Float,
        mapBounds: (View, RectF) -> NativeClosingMotion.Bounds?
    ): Boolean {
        for (source in sources) {
            if (source.view.rootView !== host.rootView || source.view.windowToken !== host.windowToken
                || source.view.width != source.bitmap.width || source.view.height != source.bitmap.height
                || source.view is ImageView && source.view.drawable !== source.drawable
            ) return false
            val nativeAlpha = alpha(source.view, host)
            if (!nativeAlpha.isFinite()) return false
            if (nativeAlpha <= 0f) {
                source.nativeAlpha = 0f
                continue
            }
            try {
                source.bitmapCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                source.view.draw(source.bitmapCanvas)
                source.bitmap.getPixels(
                    source.pixels, 0, source.bitmap.width, 0, 0,
                    source.bitmap.width, source.bitmap.height
                )
                if (!NativeIconPixelBounds.findAlphaBounds(
                        source.bitmap.width, source.bitmap.height, source.pixels, 8, inkBounds
                    )
                ) {
                    source.nativeAlpha = 0f
                    continue
                }
                source.inkPixels.set(
                    inkBounds[0].toInt(), inkBounds[1].toInt(),
                    inkBounds[2].toInt(), inkBounds[3].toInt()
                )
                source.localInk.set(inkBounds[0], inkBounds[1], inkBounds[2], inkBounds[3])
                source.bounds = mapBounds(source.view, source.localInk) ?: return false
                source.nativeAlpha = nativeAlpha
            } catch (_: Throwable) { return false }
        }
        return true
    }

    fun updateTargets(
        state: IconState,
        painter: IconPainter,
        endpointToHost: Matrix,
        signalTargets: List<NativeSignalTextTarget>,
        batteryRenderer: BatteryShapeRenderer,
        batterySource: NativeClosingMotion.Bounds,
        placement: BatteryNumberPlacement,
        expansion: Float,
        batteryOpacity: Float
    ): Boolean {
        batteryReadout.reset()
        this.batteryOpacity = batteryOpacity
        if (painter.showPercent && state.battery >= 0) {
            batteryBounds.set(batterySource.left, batterySource.top, batterySource.right, batterySource.bottom)
            if (!batteryReadout.prepareProjected(
                    painter, painter, batteryRenderer, state, state.battery, placement,
                    batteryBounds, expansion, endpointToHost
                )
            ) return false
        }
        for (source in sources) {
            source.endpointVisible = false
            source.endpointText = null
            when (source.kind) {
                NativeTransitionTextKind.TECHNOLOGY -> {
                    val label = if (source.subscriptionId == state.subId) state.centreTechnology() else ""
                    if (label.isNotEmpty() && painter.technologyEndpoint(state, label, source.endpoint)) {
                        endpointToHost.mapRect(targetRect, source.endpoint.bounds)
                        source.target = finiteBounds(targetRect) ?: return false
                        source.endpointText = label
                        source.endpointVisible = true
                    } else {
                        val signal = signalTargets.firstOrNull { it.subscriptionId == source.subscriptionId }
                        source.target = signal?.let { signalRelativeTarget(source.bounds, it) } ?: source.bounds
                    }
                }
            }
        }
        return true
    }

    fun hasBatteryNumberTarget(): Boolean = batteryReadout.valid()

    fun batteryDrawingViewport(viewport: NativeClosingMotion.Bounds): NativeClosingMotion.Bounds {
        batteryReadout.bounds(batteryBounds)
        if (batteryBounds.isEmpty) return viewport
        val readout = finiteBounds(batteryBounds) ?: return viewport
        return NativeTextTransition.drawingViewport(viewport, readout, readout)
    }

    /** Isolate inside cutouts from neighbouring icons and retain painted ink while opening. */
    fun drawBattery(
        canvas: Canvas, painter: IconPainter, renderer: BatteryShapeRenderer, state: IconState,
        geometry: BatteryShapeGeometry, placement: BatteryNumberPlacement,
        batteryTint: Int, tint: Int, alpha: Float, opening: Boolean
    ) {
        val cutout = batteryReadout.cutout()
        val cutoutShare = if (opening) geometry.batteryContentAlpha else 1f
        val layer = if (cutout) canvas.saveLayer(null, null) else -1
        try {
            renderer.draw(
                canvas, painter, state, geometry,
                if (batteryReadout.valid()) BatteryNumberPlacement.HIDDEN else placement,
                state.battery, batteryTint, tint, alpha
            )
            // Erase the battery layer independently of its native host opacity.
            batteryReadout.drawSource(canvas, tint, if (cutout) cutoutShare else batteryOpacity, cutout)
        } finally {
            if (layer >= 0) canvas.restoreToCount(layer)
        }
        if (cutout && opening) batteryReadout.drawSource(canvas, tint,
            batteryOpacity * (1f - cutoutShare), false)
    }

    fun drawingViewport(
        width: Int, height: Int, retained: NativeClosingMotion.Bounds?
    ): NativeClosingMotion.Bounds {
        var viewport = NativeClosingMotion.Bounds(0f, 0f, width.toFloat(), height.toFloat())
        if (retained != null) viewport = NativeClosingMotion.signalComponentViewport(viewport, retained)
        for (source in sources) {
            viewport = NativeTextTransition.drawingViewport(viewport, source.bounds, source.target)
        }
        return batteryDrawingViewport(viewport)
    }

    fun draw(
        canvas: Canvas,
        progress: Float,
        endpointToHost: Matrix,
        painter: IconPainter,
        state: IconState,
        tint: Int,
        coloured: Boolean,
        endpointOpacity: Float,
        controlExpansion: Float
    ) {
        for (source in sources) {
            val frame = NativeTextTransition.frame(
                source.bounds, source.target, progress, source.endpointVisible,
                source.nativeAlpha, endpointOpacity,
                retainWithoutEndpoint = source.subscriptionId >= 0
                        && source.subscriptionId == state.subId
                        && !state.showWifi(),
                controlExpansion = controlExpansion
            )
            frameRect.set(frame.bounds.left, frame.bounds.top, frame.bounds.right, frame.bounds.bottom)
            bitmapPaint.alpha = (255f * frame.nativeAlpha).roundToInt().coerceIn(0, 255)
            if (bitmapPaint.alpha > 0 && !source.inkPixels.isEmpty) {
                canvas.drawBitmap(source.bitmap, source.inkPixels, frameRect, bitmapPaint)
            }
            if (frame.endpointAlpha <= 0f || !source.endpointVisible) continue
            targetRect.set(source.target.left, source.target.top, source.target.right, source.target.bottom)
            if (targetRect.isEmpty || frameRect.isEmpty
                || !targetTransform.setRectToRect(targetRect, frameRect, Matrix.ScaleToFit.FILL)
            ) continue
            val save = canvas.save()
            try {
                canvas.concat(targetTransform)
                canvas.concat(endpointToHost)
                when (source.kind) {
                    NativeTransitionTextKind.TECHNOLOGY -> {
                        val label = source.endpointText ?: continue
                        val endpoint = source.endpoint
                        val width = painter.measureTechnology(label, endpoint.textSize, endpoint.compact)
                        painter.drawTechnology(
                            canvas, label, endpoint.centreX - width / 2f, endpoint.baseline,
                            endpoint.textSize, frame.endpointAlpha, tint, endpoint.compact
                        )
                    }
                }
            } finally { canvas.restoreToCount(save) }
        }
        batteryReadout.drawTarget(canvas, state, tint, coloured, batteryOpacity)
    }

    fun release() {
        for (source in sources) if (!source.bitmap.isRecycled) source.bitmap.recycle()
        sources.clear()
        batteryReadout.reset()
    }

    private fun signalRelativeTarget(
        text: NativeClosingMotion.Bounds,
        signal: NativeSignalTextTarget
    ): NativeClosingMotion.Bounds? {
        val sourceWidth = signal.source.right - signal.source.left
        val sourceHeight = signal.source.bottom - signal.source.top
        if (sourceWidth <= 0f || sourceHeight <= 0f) return null
        val offsetX = (text.left - signal.source.left) / sourceWidth
        val offsetY = (text.top - signal.source.top) / sourceHeight
        val left = signal.target.left + offsetX * (signal.target.right - signal.target.left)
        val top = signal.target.top + offsetY * (signal.target.bottom - signal.target.top)
        return try {
            NativeClosingMotion.Bounds(
                left, top, left + text.right - text.left, top + text.bottom - text.top
            )
        } catch (_: IllegalArgumentException) { null }
    }

    private fun finiteBounds(rect: RectF): NativeClosingMotion.Bounds? = try {
        NativeClosingMotion.Bounds(rect.left, rect.top, rect.right, rect.bottom)
    } catch (_: IllegalArgumentException) { null }
}
