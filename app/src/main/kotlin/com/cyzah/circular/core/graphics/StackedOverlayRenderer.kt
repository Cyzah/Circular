package com.cyzah.circular.core.graphics

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.cyzah.circular.core.graphics.animation.EqualRingSignalMotion
import com.cyzah.circular.core.graphics.animation.Motion
import com.cyzah.circular.core.graphics.animation.OpeningBatteryMorph
import com.cyzah.circular.core.graphics.animation.OpeningTechnologyClearance
import com.cyzah.circular.core.graphics.animation.SignalMotionPolicy
import com.cyzah.circular.core.graphics.geometry.DuoLayout
import com.cyzah.circular.core.graphics.geometry.EqualRingGeometry
import com.cyzah.circular.core.graphics.geometry.IconGeometry
import com.cyzah.circular.core.graphics.geometry.StackedOverlayLayout
import com.cyzah.circular.core.graphics.geometry.StackedRingGeometry
import com.cyzah.circular.core.network.IconState
import com.cyzah.circular.domain.settings.AppearanceScale
import com.cyzah.circular.domain.settings.BatteryNumberPlacement
import com.cyzah.circular.domain.settings.ControlCenterAppearance
import com.cyzah.circular.domain.settings.DualStyle
import com.cyzah.circular.hook.runtime.SessionPaintPolicy
import kotlin.math.max
import kotlin.math.min

/**
 * Shared rendering for the device and settings-preview stacked signal overlays.
 * 
 * 
 * Instances own their mutable frame values and bar counters so the drawing path does not
 * allocate temporary arrays. Hook hosts and previews each create one renderer.
 */
class StackedOverlayRenderer {
    private val bars = IntArray(2)
    private val labels = arrayOfNulls<String>(2)
    private val rowLabelWidths = FloatArray(2)
    private val stackedRingLayout = FloatArray(StackedSignals.ELEMENTS * 4)
    private val labelFrames = arrayOf<LabelFrame>(LabelFrame(), LabelFrame())

    private class LabelFrame {
        @JvmField val bounds: RectF = RectF()
        @JvmField var x: Float = 0f
        @JvmField var endpointX: Float = 0f
        @JvmField var baseline: Float = 0f
        @JvmField var size: Float = 0f
        @JvmField var hostAlpha: Float = 0f
        @JvmField var endpointAlpha: Float = 0f
        @JvmField var visible: Boolean = false
    }

    private var left = 0f
    private var right = 0f
    private var centreY = 0f
    private var morph = 0f
    private var signalXProgress = 0f
    private var trinityLeft = 0f
    private var trinityTop = 0f
    private var unit = 0f
    private var capsuleUnit = 0f
    private var technologyEndpointUnit = Float.NaN
    private var endpointHorizontalScale = 1f
    private var density = 0f
    private var motionProgress = 0f
    private var duoWifiProgress = 0f
    private var capsuleRadius = 0f
    private var tint = 0
    private var signalWeightPercent = 0
    private var rtl = false
    private var fitLabels = false
    private var centreBarsWhenLabelsHidden = false
    private var dualStyle: DualStyle? = null
    private var numberPlacement: BatteryNumberPlacement? = null
    private var labelsVisible = false
    private var labelFitWidth = 0f
    private var textWidth = 0f
    private var barLeft = 0f
    private var labelLeft = 0f
    private var labelsEnabled = true
    private var targetOnly = false
    private var equalRingSignalTransfer = false
    private var equalRingSignalTrace = 0f
    private var equalRingSignalFill = 0f
    private var equalRingMorph = 0f
    private var equalRingCollapsing = false
    private val nativeTargetSignals = StackedSignals()
    private var compactEndpoint = false
    private val batteryObstacle = RectF()
    private val labelBounds = RectF()
    private val fontBounds = RectF()
    private val batteryEndpoint = RectF()
    private val endpointLabelBounds = RectF()
    private val endpointSignalBounds = RectF()
    private var openingObstacle: OpeningBatteryMorph? = null
    private val openingSolidBounds = RectF()
    private var openingContent: RingContentOutline? = null
    private var openingTechnology: TechnologyRenderer? = null
    private var openingPaint: Paint? = null

    fun clearBatteryObstacle() {
        this.batteryObstacle.setEmpty()
        this.openingObstacle = null
        this.labelFrames[0].visible = false
        this.labelFrames[1].visible = false
    }

    fun setBatteryObstacle(bounds: RectF?, endpointBounds: RectF?) {
        this.batteryObstacle.set(bounds!!)
        this.batteryEndpoint.set(endpointBounds!!)
    }

    fun setOpeningBatteryObstacle(opening: OpeningBatteryMorph?, solidBounds: RectF?) {
        this.openingObstacle = opening
        this.openingSolidBounds.set(solidBounds!!)
    }

    fun setLabelsEnabled(enabled: Boolean) {
        this.labelsEnabled = enabled
    }

    fun setTechnologyEndpointUnit(endpointUnit: Float) {
        this.technologyEndpointUnit = endpointUnit
    }

    fun setEndpointHorizontalScale(scale: Float) {
        this.endpointHorizontalScale = if (scale.isFinite() && scale > 0f) scale else 1f
    }

    fun setEqualRingSignalTransfer(active: Boolean, traceProgress: Float, fillProgress: Float) {
        this.equalRingSignalTransfer = active
        this.equalRingSignalTrace = traceProgress
        this.equalRingSignalFill = fillProgress
    }

    fun frame(
        left: Float,
        right: Float,
        centreY: Float,
        morph: Float,
        signalXProgress: Float,
        trinityLeft: Float,
        trinityTop: Float,
        unit: Float,
        capsuleUnit: Float,
        density: Float,
        motionProgress: Float,
        duoWifiProgress: Float,
        capsuleRadius: Float,
        tint: Int,
        signalWeightPercent: Int,
        rtl: Boolean,
        fitLabels: Boolean,
        centreBarsWhenLabelsHidden: Boolean,
        dualStyle: DualStyle?,
        numberPlacement: BatteryNumberPlacement?
    ) {
        this.left = left
        this.right = right
        this.centreY = centreY
        this.morph = morph
        this.signalXProgress = signalXProgress
        this.trinityLeft = trinityLeft
        this.trinityTop = trinityTop
        this.unit = unit
        this.capsuleUnit = capsuleUnit
        this.density = density
        this.motionProgress = motionProgress
        this.duoWifiProgress = duoWifiProgress
        this.capsuleRadius = capsuleRadius
        this.tint = tint
        this.signalWeightPercent = signalWeightPercent
        this.rtl = rtl
        this.fitLabels = fitLabels
        this.centreBarsWhenLabelsHidden = centreBarsWhenLabelsHidden
        this.dualStyle = dualStyle
        this.numberPlacement = numberPlacement
        this.endpointHorizontalScale = 1f
    }

    /** Populate the exact status-bar signal target slots without drawing a separate stacked overlay. */
    fun prepareNativeSignalTarget(
        endpointPainter: IconPainter,
        state: IconState,
        target: StackedSignals.Target,
        trinityLeft: Float,
        trinityTop: Float,
        unit: Float,
        duoWifiProgress: Float,
        rtl: Boolean,
        signalWeightPercent: Int,
        dualStyle: DualStyle,
        numberPlacement: BatteryNumberPlacement?
    ) {
        val minimum = unit * 120f
        frame(
            left = trinityLeft,
            right = trinityLeft + minimum,
            centreY = trinityTop + minimum / 2f,
            morph = 0f,
            signalXProgress = 0f,
            trinityLeft = trinityLeft,
            trinityTop = trinityTop,
            unit = unit,
            capsuleUnit = unit,
            density = 1f,
            motionProgress = 0f,
            duoWifiProgress = duoWifiProgress,
            capsuleRadius = if (dualStyle == DualStyle.CAPSULE)
                endpointPainter.capsuleDotRadius(state) * unit
            else
                0f,
            tint = -1,
            signalWeightPercent = signalWeightPercent,
            rtl = rtl,
            fitLabels = false,
            centreBarsWhenLabelsHidden = false,
            dualStyle = dualStyle,
            numberPlacement = numberPlacement
        )
        val previousLabelsEnabled = labelsEnabled
        labelsEnabled = false
        targetOnly = true
        try {
            draw(null, endpointPainter, endpointPainter, nativeTargetSignals, target, state, null, null)
        } finally {
            targetOnly = false
            labelsEnabled = previousLabelsEnabled
        }
    }

    fun draw(
        canvas: Canvas?,
        painter: IconPainter,
        endpointPainter: IconPainter,
        stacked: StackedSignals,
        target: StackedSignals.Target,
        state: IconState,
        firstLabel: String?,
        secondLabel: String?
    ) {
        if (java.lang.Float.isNaN(left) || java.lang.Float.isNaN(right)) {
            return
        }
        val dual = state.dualSim()
        val dataOnly = dual && state.dataOnlyDual && (dualStyle == DualStyle.GROUPED
                || dualStyle == DualStyle.CAPSULE || dualStyle == DualStyle.DUO
                || dualStyle == DualStyle.EQUAL_RING || dualStyle == DualStyle.STACKED_RING)
        this.compactEndpoint = dual && !dataOnly && dualStyle != DualStyle.CAPSULE
        if (dualStyle == DualStyle.EQUAL_RING) {
            val delta = this.morph - this.equalRingMorph
            if (delta < -0.00001f) {
                this.equalRingCollapsing = true
            } else if (delta > 0.00001f) {
                this.equalRingCollapsing = false
            }
            this.equalRingMorph = this.morph
        }
        val signalMotion = SignalMotionPolicy.signalProgress(morph)
        val signalXMotion =
            SignalMotionPolicy.signalProgress(signalXProgress)
        labels[0] = if (this.labelsEnabled) firstLabel else null
        labels[1] = if (this.labelsEnabled) secondLabel else null
        stacked.setTechnology(true)
        stacked.setRows(if (dual) 2 else 1)
        bars[0] = if (dual) state.card1Bars() else state.singleBars()
        bars[1] = if (dual) state.card2Bars() else 0
        val dataCardRow = if (state.mobileIsSlot0()) 0 else 1
        val lateFadeRow = if (dataOnly) 1 - dataCardRow else -1

        val capsuleWifi = dualStyle == DualStyle.CAPSULE && state.showWifi()
        val centreRow = if (!this.labelsEnabled
            || (state.centreTechnology().isEmpty() && !capsuleWifi)
        )
            -1
        else
            (if (dual) (if (state.mobileIsSlot0()) 0 else 1) else 0)
        if (centreRow >= 0 && labels[centreRow] == null) {
            labels[centreRow] = StackedSignals.Companion.clip(state.centreTechnology())
        }

        val rowSize: Float = StackedSignals.Companion.labelSize(
            if (dual) painter.technologyScalePercent()
            else ControlCenterAppearance.SINGLE_TECHNOLOGY_SCALE
        ) * density
        val statusBarTechnology =
            StackedTechnologyStyle.usesStatusBarEndpoint(dualStyle)
        val centrePainter: IconPainter? = if (statusBarTechnology) endpointPainter else painter
        val technologyUnit = if (statusBarTechnology
            && java.lang.Float.isFinite(technologyEndpointUnit)
            && technologyEndpointUnit > 0.0f
        ) technologyEndpointUnit else unit
        this.textWidth = textWidth(painter, rowSize)
        var textWidth = this.textWidth
        var labelsVisible = textWidth > 0.0f
        this.labelFitWidth = StackedOverlayLayout.labelFitWidth(left, right)
        if (fitLabels
            && labelsVisible
            && StackedOverlayLayout.allowsLabelFitFallback(
                numberPlacement
            )
        ) {
            labelsVisible = StackedOverlayLayout.fitsLabels(
                this.labelFitWidth,
                textWidth,
                density,
                numberPlacement,
                singleRow = !dual
            )
            if (!labelsVisible) {
                textWidth = 0.0f
            }
        }
        this.labelsVisible = labelsVisible
        this.textWidth = textWidth
        this.barLeft = StackedOverlayLayout.barLeft(
            rtl,
            left,
            right,
            density,
            textWidth > 0.0f,
            centreBarsWhenLabelsHidden,
            numberPlacement
        )
        if (!dual) {
            this.barLeft = StackedSignals.Companion.singleRowBarLeft(
                left, right, density, rtl, textWidth, centreBarsWhenLabelsHidden
            )
        }
        this.labelLeft = StackedOverlayLayout.labelLeft(
            rtl,
            this.barLeft,
            textWidth,
            density
        )

        val signalWeight = AppearanceScale.ringWeight(signalWeightPercent)
        val radius = IconGeometry.dotRadius(signalWeightPercent) * unit
        target.width.fill(0.0f)
        target.height.fill(0.0f)
        target.lateFadeRow = lateFadeRow
        target.lateFadeAlpha = if (dataOnly) Motion.ease(Motion.clamp(morph)) else 0f
        // Capsule rows keep three real dots; only their duplicated fourth slot merges away.
        target.preserveRetainedDots = dualStyle == DualStyle.CAPSULE
        val secondaryAlpha = IconGeometry.innerDotAlpha(signalMotion)
        val span = 4.0f / 3.0f
        target.centreRow = -1
        target.centreSize = rowSize
        target.centreX = (trinityLeft
                + ((IconGeometry.centreX() + endpointPainter.contentX(
            endpointPainter.technologyContentSlot(state)
        )) * technologyUnit))
        if (dualStyle == DualStyle.CAPSULE) {
            target.centreX = (trinityLeft
                    + (endpointPainter.capsuleTextX(state) * capsuleUnit))
            target.centreY = (trinityTop
                    + (endpointPainter.capsuleTextBaseline(state)
                    * capsuleUnit))
        } else if (dualStyle == DualStyle.DUO) {
            target.centreY = trinityTop + ((DuoLayout.technologyBaseline()
                    + endpointPainter.contentY(2)) * technologyUnit)
        } else {
            target.centreY = (trinityTop
                    + (centrePainter!!.centreBaseline(state) * technologyUnit))
        }
        if (dualStyle == DualStyle.STACKED_RING) {
            fillStackedRingTargets(
                endpointPainter, state, target, dual, dataOnly, dataCardRow, technologyUnit
            )
        } else if (dualStyle == DualStyle.EQUAL_RING) {
            val ringCx = trinityLeft + endpointPainter.ring.centerX() * unit
            val ringCy = trinityTop + endpointPainter.ring.centerY() * unit
            val radiusPx = EqualRingGeometry.SIGNAL_RADIUS * unit
            val strokePx = EqualRingGeometry.signalStroke(endpointPainter.signalWeight) * unit
            val seedRadius = strokePx / 2.0f
            val vertical = endpointPainter.equalRingVertical
            val dataCardEnd = endpointPainter.equalRingDataCardEnd
            target.mergeFade.fill(false)
            if (!dual) {
                val level = EqualRingGeometry.litCount(state.singleBars())
                val centers = EqualRingGeometry.segmentCenters(false, false)
                for (i in 0..<StackedSignals.BARS) {
                    val angle = centers[i]
                    target.x[i] = ringCx + EqualRingGeometry.pointX(0.0f, radiusPx, angle)
                    target.y[i] = ringCy + EqualRingGeometry.pointY(0.0f, radiusPx, angle)
                    target.radius[i] = seedRadius
                    target.alpha[i] = if (i < level) 1.0f else EqualRingGeometry.UNLIT_ALPHA
                }
                for (i in StackedSignals.BARS..<StackedSignals.ELEMENTS) {
                    target.x[i] = ringCx
                    target.y[i] = ringCy
                    target.radius[i] = seedRadius
                    target.alpha[i] = 0.0f
                }
            } else if (dataOnly) {
                val level = EqualRingGeometry.litCount(state.singleBars())
                val centers = EqualRingGeometry.segmentCenters(false, false)
                for (i in 0..<StackedSignals.BARS) {
                    val element = dataCardRow * StackedSignals.BARS + i
                    val angle = centers[i]
                    target.x[element] = ringCx + EqualRingGeometry.pointX(0.0f, radiusPx, angle)
                    target.y[element] = ringCy + EqualRingGeometry.pointY(0.0f, radiusPx, angle)
                    target.radius[element] = seedRadius
                    target.alpha[element] = if (i < level) 1.0f else EqualRingGeometry.UNLIT_ALPHA
                }
                val fadeStart = lateFadeRow * StackedSignals.BARS
                for (i in 0..<StackedSignals.BARS) {
                    val element = fadeStart + i
                    target.x[element] = ringCx
                    target.y[element] = ringCy
                    target.radius[element] = seedRadius
                    target.alpha[element] = 0.0f
                }
            } else {
                val primaryLevel = EqualRingGeometry.litCount(state.card1Bars())
                val secondaryLevel = EqualRingGeometry.litCount(state.card2Bars())
                val cardOneEnd = EqualRingGeometry.endSideForRow(0, dataCardRow, dataCardEnd)
                val primaryLitAlpha = if (dataCardRow == 0) 1.0f else EqualRingGeometry.SECONDARY_LIT_ALPHA
                val secondaryLitAlpha = if (dataCardRow == 1) 1.0f else EqualRingGeometry.SECONDARY_LIT_ALPHA
                val primary = EqualRingGeometry.segmentCenters(true, cardOneEnd, vertical)
                for (i in 0..<StackedSignals.BARS) {
                    val angle = primary[i]
                    target.x[i] = ringCx + EqualRingGeometry.pointX(0.0f, radiusPx, angle)
                    target.y[i] = ringCy + EqualRingGeometry.pointY(0.0f, radiusPx, angle)
                    target.radius[i] = seedRadius
                    target.alpha[i] = if (i < primaryLevel) primaryLitAlpha else EqualRingGeometry.UNLIT_ALPHA
                }
                val secondary = EqualRingGeometry.segmentCenters(true, !cardOneEnd, vertical)
                for (i in 0..<StackedSignals.BARS) {
                    val element = StackedSignals.BARS + i
                    val angle = secondary[i]
                    target.x[element] = ringCx + EqualRingGeometry.pointX(0.0f, radiusPx, angle)
                    target.y[element] = ringCy + EqualRingGeometry.pointY(0.0f, radiusPx, angle)
                    target.radius[element] = seedRadius
                    target.alpha[element] = if (i < secondaryLevel) {
                        secondaryLitAlpha
                    } else {
                        EqualRingGeometry.UNLIT_ALPHA
                    }
                }
            }
            target.preserveRetainedDots = false
            target.centreRow = -1
            target.centreSize = rowSize
            target.centreX = trinityLeft + endpointPainter.ring.centerX() * technologyUnit
            target.centreY = trinityTop + endpointPainter.centreBaseline(state) * technologyUnit
        } else if (dualStyle == DualStyle.DUO) {
            target.centreRow = if (!this.labelsEnabled
                || (state.centreTechnology().isEmpty() && !capsuleWifi)
            ) -1 else (if (dual) dataCardRow else 0)
            val cardOneOk = state.card1Present() && state.card1Known()
                    && state.card1InService() && !state.airplane
            val cardTwoOk = state.card2Present() && state.card2Known()
                    && state.card2InService() && !state.airplane
            val singleAvailable = state.simPresent && state.mobileKnown
                    && state.inService && !state.airplane
            for (element in 0..<(if (dual) StackedSignals.ELEMENTS else StackedSignals.BARS)) {
                val row: Int = element / StackedSignals.Companion.BARS
                val slot: Int = element % StackedSignals.Companion.BARS
                val fadeRow = dataOnly && row == lateFadeRow
                if (dual && !fadeRow) {
                    if (dataOnly) {
                        val dotWeight = endpointPainter.duoSingleDotWeight
                        val top = DuoLayout.singleSignalTop(slot, duoWifiProgress, signalWeight, dotWeight)
                        val bottom = DuoLayout.singleSignalBottom(slot, duoWifiProgress, signalWeight, dotWeight)
                        val width = DuoLayout.singleSignalWidth(duoWifiProgress, signalWeight, dotWeight)
                        target.x[element] = trinityLeft + DuoLayout.singleSignalX(slot, duoWifiProgress, signalWeight, dotWeight) * unit
                        target.y[element] = trinityTop + (top + bottom) / 2f * unit
                        target.radius[element] = width / 2f * unit
                        target.width[element] = width * unit
                        target.height[element] = (bottom - top + width) * unit
                    } else {
                        target.x[element] = trinityLeft + (DuoLayout.dotX(slot, signalWeight) * unit)
                        target.y[element] = trinityTop + DuoLayout.dotY(row, duoWifiProgress, signalWeight) * unit
                        target.radius[element] = radius
                    }
                } else if (dual) {
                    target.x[element] = trinityLeft + (60f * unit)
                    target.y[element] = trinityTop + (60f * unit)
                    target.radius[element] = radius
                } else {
                    val dotWeight = endpointPainter.duoSingleDotWeight
                    val top = DuoLayout.singleSignalTop(slot, duoWifiProgress, signalWeight, dotWeight)
                    val bottom = DuoLayout.singleSignalBottom(slot, duoWifiProgress, signalWeight, dotWeight)
                    val width = DuoLayout.singleSignalWidth(duoWifiProgress, signalWeight, dotWeight)
                    target.x[element] = trinityLeft + DuoLayout.singleSignalX(slot, duoWifiProgress, signalWeight, dotWeight) * unit
                    target.y[element] = trinityTop + (top + bottom) / 2f * unit
                    target.radius[element] = width / 2f * unit
                    target.width[element] = width * unit
                    target.height[element] = (bottom - top + width) * unit
                }
                target.alpha[element] = if (fadeRow) 0.0f else DuoLayout.dotAlpha(
                    if (!dual || dataOnly) singleAvailable
                    else if (row == 0) cardOneOk else cardTwoOk,
                    bars[row],
                    slot
                ) / 255.0f
                target.mergeFade[element] = false
            }
        } else if (dualStyle == DualStyle.CAPSULE) {
            val capsuleRows = if (dual) StackedSignals.Companion.ROWS else 1
            for (element in 0..<StackedSignals.Companion.ELEMENTS) {
                val row: Int = element / StackedSignals.Companion.BARS
                val slot: Int = element % StackedSignals.Companion.BARS
                val fadeRow = dataOnly && row == lateFadeRow
                if (row >= capsuleRows) {
                    target.x[element] = trinityLeft
                    target.y[element] = trinityTop
                    target.radius[element] = capsuleRadius
                    target.alpha[element] = 0.0f
                    target.mergeFade[element] = false
                    continue
                }
                val retainedSlot = min(slot, IconPainter.Companion.CAPSULE_DOTS - 1)
                val dot = if (rtl) IconPainter.Companion.CAPSULE_DOTS - 1 - retainedSlot else retainedSlot
                val capsuleRow = if (dataOnly) 1 else if (dual) row else 1
                target.x[element] = (trinityLeft
                        + (endpointPainter.capsuleDotX(state, capsuleRow, dot)
                        * capsuleUnit))
                target.y[element] = (trinityTop
                        + (endpointPainter.capsuleDotY(state, capsuleRow)
                        * capsuleUnit))
                target.radius[element] = capsuleRadius
                val rowBars = if (dual) bars[row] else state.singleBars()
                val fill = Motion.clamp((rowBars - (dot * span)) / span)
                target.alpha[element] = if (fadeRow) 0.0f else
                    (((48.0f + (fill * 207.0f)) / 255.0f)
                        * (if (!dual || dataOnly || row == 0) 1.0f else secondaryAlpha))
                target.mergeFade[element] = !fadeRow && slot == StackedSignals.Companion.BARS - 1
            }
        } else if (dual && dualStyle == DualStyle.GROUPED) {
            val groupSecondary =
                IconGeometry.groupedSecondaryAlpha(signalMotion)
            for (element in 0..<StackedSignals.Companion.ELEMENTS) {
                val row: Int = element / StackedSignals.Companion.BARS
                val slot: Int = element % StackedSignals.Companion.BARS
                if (dataOnly) {
                    target.x[element] = (trinityLeft
                            + (IconGeometry.singleDotX(slot, signalWeight) * unit))
                    target.y[element] = (trinityTop
                            + (IconGeometry.singleDotY(slot, signalWeight) * unit))
                    target.radius[element] = radius
                    target.alpha[element] = if (row == dataCardRow)
                        (if (bars[row] > slot) 1.0f else 0.188f) else 0.0f
                    target.mergeFade[element] = false
                    continue
                }
                val dot = (row * 2) + (if (slot < 2) 0 else 1)
                target.x[element] = (trinityLeft
                        + (IconGeometry.groupedDotX(
                    dot,
                    signalXMotion,
                    signalWeight
                ) * unit))
                target.y[element] = (trinityTop
                        + (IconGeometry.groupedDotY(dot, signalWeight) * unit))
                target.radius[element] = radius
                val fill = Motion.clamp(
                    (bars[row] - IconGeometry.groupedDotRank(dot)) / 2.0f
                )
                target.alpha[element] = (((48.0f + (fill * 207.0f)) / 255.0f)
                        * (if (row == 0) 1.0f else groupSecondary))
                target.mergeFade[element] = slot == 1 || slot == 3
            }
        } else if (dual) {
            for (dot in 0..3) {
                target.x[dot + 4] = (trinityLeft
                        + (IconGeometry.outerDotX(dot, signalWeight) * unit))
                target.y[dot + 4] = (trinityTop
                        + (IconGeometry.outerDotY(dot, signalWeight) * unit))
                target.radius[dot + 4] = radius
                target.alpha[dot + 4] = if (bars[1] > dot) 1.0f else 0.188f
                target.mergeFade[dot + 4] = false

                val inner = min(dot, 2)
                target.x[dot] = (trinityLeft
                        + (IconGeometry.innerDotX(
                    inner,
                    signalXMotion,
                    signalWeight
                ) * unit))
                target.y[dot] = (trinityTop
                        + (IconGeometry.innerDotY(
                    inner, signalMotion, signalWeight
                ) * unit))
                target.radius[dot] = radius
                val fill = Motion.clamp((bars[0] - (inner * span)) / span)
                target.alpha[dot] = (((48.0f + (fill * 207.0f)) / 255.0f)
                        * secondaryAlpha)
                target.mergeFade[dot] = dot == 3
            }
        } else {
            for (dot in 0..3) {
                target.x[dot] = trinityLeft + IconGeometry.singleDotX(dot, signalWeight) * unit
                target.y[dot] = trinityTop + IconGeometry.singleDotY(dot, signalWeight) * unit
                target.radius[dot] = radius
                target.alpha[dot] = if (bars[0] > dot) 1.0f else 0.188f
                target.mergeFade[dot] = false
                target.mergeFade[dot + 4] = false
            }
        }

        var element = 0
        while (dual && element < StackedSignals.Companion.ELEMENTS
                && dualStyle != DualStyle.EQUAL_RING
                && dualStyle != DualStyle.STACKED_RING
        ) {
            val row: Int = element / StackedSignals.Companion.BARS
            val slot: Int = element % StackedSignals.Companion.BARS
            val targetUnit = if (dualStyle == DualStyle.CAPSULE)
                capsuleUnit
            else
                unit
            target.x[element] =
                (trinityLeft
                        + (SessionPaintPolicy.controlCenterSignalTargetX(
                    dualStyle,
                    (target.x[element] - trinityLeft) / targetUnit,
                    row,
                    slot,
                    signalXMotion,
                    signalWeight
                ) * targetUnit))
            element++
        }
        if (dualStyle != DualStyle.CAPSULE && dualStyle != DualStyle.EQUAL_RING
            && dualStyle != DualStyle.STACKED_RING
        ) {
            for (element in 0..<(if (dual) StackedSignals.Companion.ELEMENTS else StackedSignals.Companion.BARS)) {
                var dx = endpointPainter.contentX(2)
                var dy = endpointPainter.contentY(2)
                if (dualStyle == DualStyle.DUO) {
                    dx = Motion.mix(endpointPainter.contentX(1), endpointPainter.contentX(2), duoWifiProgress)
                    dy = Motion.mix(endpointPainter.contentY(1), endpointPainter.contentY(2), duoWifiProgress)
                }
                target.x[element] += dx * unit
                target.y[element] += dy * unit
            }
        }
        SignalMotionPolicy.updateRowAnchors(
            target,
            if (dual) StackedSignals.Companion.ROWS else 1
        )
        updateNativeCrossTargets(
            endpointPainter, state, target, dual, signalMotion, signalXMotion
        )
        if (targetOnly) return
        projectEndpointHorizontally(target, if (dual) StackedSignals.ROWS else 1)

        if (centreRow >= 0) {
            target.centreRow = centreRow
            target.centreSize = if (dualStyle == DualStyle.CAPSULE)
                endpointPainter.capsuleTextSize(state) * capsuleUnit
            else
                StackedTechnologyStyle.targetSize(
                    dualStyle,
                    (if (dualStyle == DualStyle.DUO)
                        endpointPainter.duoTechnologyTextSize(state)
                    else
                        centrePainter!!.centreTextSize()) * technologyUnit,
                    painter.centreTextSize() * unit
                )
        }
        if (textWidth > 0.0f) {
            drawLabels(
                canvas,
                painter,
                endpointPainter,
                stacked,
                target,
                rowSize,
                capsuleWifi,
                this.barLeft,
                state.showWifi(),
                dual
            )
        }
        target.hasBatteryObstacle = !this.batteryObstacle.isEmpty()
        // DUO's upper row crosses the battery bounds, so its side route must ease in and out.
        target.smoothBatteryAvoidance = dualStyle == DualStyle.DUO
        // Every opening contour is hollow, regardless of signal style or SIM count.
        target.openingBattery =
            if (this.openingObstacle?.valid == true) this.openingObstacle else null
        target.solidBatteryLeft = this.openingSolidBounds.left
        target.solidBatteryTop = this.openingSolidBounds.top
        target.solidBatteryRight = this.openingSolidBounds.right
        target.solidBatteryBottom = this.openingSolidBounds.bottom
        target.batteryLeft = this.batteryObstacle.left
        target.batteryTop = this.batteryObstacle.top
        target.batteryRight = this.batteryObstacle.right
        target.batteryBottom = this.batteryObstacle.bottom
        target.batteryAnchorX = this.batteryEndpoint.centerX()
        if (dualStyle == DualStyle.EQUAL_RING) {
            val hScale = if (this.endpointHorizontalScale.isFinite() && this.endpointHorizontalScale > 0f) this.endpointHorizontalScale else 1f
            val ringCx = trinityLeft + endpointPainter.ring.centerX() * unit * hScale
            val ringCy = trinityTop + endpointPainter.ring.centerY() * unit
            val radiusPx = EqualRingGeometry.SIGNAL_RADIUS * unit
            val strokePx = EqualRingGeometry.signalStroke(endpointPainter.signalWeight) * unit
            val ringRenderer = endpointPainter.equalRingRenderer
            val arcHalfSpan = if (dual && !dataOnly) {
                EqualRingGeometry.halfSpan(true, ringRenderer.dualSignalGap())
            } else {
                EqualRingGeometry.halfSpan(false, ringRenderer.singleSignalGap())
            }
            if (this.equalRingSignalTransfer) {
                ringRenderer.drawSignalTransfer(
                    canvas!!,
                    endpointPainter,
                    state,
                    tint,
                    ringCx,
                    ringCy,
                    radiusPx,
                    strokePx,
                    this.equalRingSignalTrace,
                    this.equalRingSignalFill,
                    hScale
                )
            } else {
                val arcExtent = if (this.equalRingCollapsing) 0f else EqualRingSignalMotion.arcExtent(signalMotion)
                stacked.drawEqualRingElements(
                    canvas!!,
                    this.barLeft,
                    centreY,
                    density,
                    signalMotion,
                    arcExtent,
                    signalXMotion,
                    tint,
                    bars,
                    rtl,
                    target,
                    ringCx,
                    ringCy,
                    radiusPx,
                    strokePx,
                    arcHalfSpan,
                    hScale,
                    dual,
                    dataOnly,
                    dataCardRow,
                    endpointPainter.equalRingVertical,
                    endpointPainter.equalRingDataCardEnd
                )
            }
        } else {
            stacked.drawElements(
                canvas!!,
                this.barLeft,
                centreY,
                density,
                signalMotion,
                signalXMotion,
                tint,
                bars,
                rtl,
                target
            )
        }
    }

    private fun fillStackedRingTargets(
        endpointPainter: IconPainter,
        state: IconState,
        target: StackedSignals.Target,
        dual: Boolean,
        dataOnly: Boolean,
        dataCardRow: Int,
        technologyUnit: Float
    ) {
        val layoutDual = dual && !dataOnly
        val ringCx = trinityLeft + endpointPainter.ring.centerX() * unit
        val ringCy = trinityTop + endpointPainter.ring.centerY() * unit
        StackedSignals.ringBarLayout(
            layoutDual,
            StackedRingGeometry.BAR_SCALE * endpointPainter.signalWeight,
            stackedRingLayout
        )
        val blockCx = ringCx + (StackedRingGeometry.signalOffsetX(layoutDual) + endpointPainter.contentX(2)) * unit
        val blockCy = ringCy + (StackedRingGeometry.signalOffsetY(layoutDual) + endpointPainter.contentY(2)) * unit
        val primaryLevel = if (layoutDual) {
            state.card1Bars()
        } else if (dual && dataOnly) {
            if (dataCardRow == 0) state.card1Bars() else state.card2Bars()
        } else {
            state.singleBars()
        }
        val secondaryLevel = if (layoutDual) state.card2Bars() else 0
        val singleDataRow = if (dual && dataOnly) dataCardRow else 0
        for (element in 0 until StackedSignals.ELEMENTS) {
            target.mergeFade[element] = false
            val row = element / StackedSignals.BARS
            val index = element % StackedSignals.BARS
            val active = if (layoutDual) {
                true
            } else {
                row == singleDataRow
            }
            if (!active) {
                target.x[element] = blockCx
                target.y[element] = blockCy
                target.width[element] = 0f
                target.height[element] = 0f
                target.radius[element] = 0f
                target.alpha[element] = 0f
                continue
            }
            val layoutIndex = if (layoutDual) element else index
            val base = layoutIndex * 4
            val width = stackedRingLayout[base + 2] * unit
            val height = stackedRingLayout[base + 3] * unit
            target.x[element] = blockCx + stackedRingLayout[base] * unit
            target.y[element] = blockCy + stackedRingLayout[base + 1] * unit
            target.width[element] = width
            target.height[element] = height
            target.radius[element] = min(width, height) / 2f
            val level = if (layoutDual) {
                if (row == 0) primaryLevel else secondaryLevel
            } else {
                primaryLevel
            }
            target.alpha[element] = if (index < level) 1.0f else StackedRingGeometry.UNLIT_ALPHA
        }
        target.preserveRetainedDots = false
        target.centreRow = -1
        target.centreX = trinityLeft + (endpointPainter.ring.centerX() + endpointPainter.contentX(1)) * technologyUnit
        target.centreY = trinityTop + endpointPainter.centreBaseline(state) * technologyUnit
    }

    private fun projectEndpointHorizontally(target: StackedSignals.Target, rows: Int) {
        val scale = this.endpointHorizontalScale
        if (scale == 1f) return
        for (element in 0 until rows * StackedSignals.BARS) {
            target.x[element] = trinityLeft + (target.x[element] - trinityLeft) * scale
            val diameter = target.radius[element] * 2f
            val width = if (target.width[element] > 0f) target.width[element] else diameter
            val height = if (target.height[element] > 0f) target.height[element] else diameter
            target.width[element] = width * scale
            target.height[element] = height
            target.radius[element] = min(target.width[element], height) / 2f
        }
        for (row in 0 until rows) {
            target.rowAnchorX[row] = trinityLeft + (target.rowAnchorX[row] - trinityLeft) * scale
            target.rowCrossX[row] = trinityLeft + (target.rowCrossX[row] - trinityLeft) * scale
        }
        target.centreX = trinityLeft + (target.centreX - trinityLeft) * scale
    }

    private fun updateNativeCrossTargets(
        endpointPainter: IconPainter,
        state: IconState,
        target: StackedSignals.Target,
        dual: Boolean,
        signalMotion: Float,
        signalXMotion: Float
    ) {
        target.rowCrossX.fill(0f)
        target.rowCrossY.fill(0f)
        target.rowCrossWeight.fill(0f)
        val rows = if (dual) StackedSignals.Companion.ROWS else 1
        val signalWeight = AppearanceScale.ringWeight(signalWeightPercent)
        val contentX = endpointPainter.contentX(2)
        val contentY = endpointPainter.contentY(2)
        val dataOnly = dual && state.dataOnlyDual && (dualStyle == DualStyle.GROUPED
                || dualStyle == DualStyle.CAPSULE || dualStyle == DualStyle.DUO
                || dualStyle == DualStyle.EQUAL_RING || dualStyle == DualStyle.STACKED_RING)
        val dataCardRow = if (state.mobileIsSlot0()) 0 else 1
        if (dualStyle == DualStyle.STACKED_RING) {
            val layoutDual = dual && !dataOnly
            val ringCx = trinityLeft + endpointPainter.ring.centerX() * unit
            val ringCy = trinityTop + endpointPainter.ring.centerY() * unit
            StackedSignals.ringBarLayout(
                layoutDual,
                StackedRingGeometry.BAR_SCALE * endpointPainter.signalWeight,
                stackedRingLayout
            )
            val blockCx = ringCx + (StackedRingGeometry.signalOffsetX(layoutDual) + contentX) * unit
            val blockCy = ringCy + (StackedRingGeometry.signalOffsetY(layoutDual) + contentY) * unit
            if (layoutDual) {
                for (row in 0..1) {
                    var top = Float.POSITIVE_INFINITY
                    var bottom = Float.NEGATIVE_INFINITY
                    for (i in 0..<StackedSignals.BARS) {
                        val base = (row * StackedSignals.BARS + i) * 4
                        val y = blockCy + stackedRingLayout[base + 1] * unit
                        val half = stackedRingLayout[base + 3] * unit / 2f
                        top = min(top, y - half)
                        bottom = max(bottom, y + half)
                    }
                    target.rowCrossX[row] = blockCx
                    target.rowCrossY[row] = (top + bottom) / 2f
                    target.rowCrossWeight[row] = endpointPainter.signalWeight * unit
                }
            } else {
                val row = if (dual && dataOnly) dataCardRow else 0
                target.rowCrossX[row] = blockCx
                target.rowCrossY[row] = blockCy
                target.rowCrossWeight[row] = endpointPainter.signalWeight * unit
            }
            return
        }
        if (dualStyle == DualStyle.EQUAL_RING) {
            val ringCx = trinityLeft + endpointPainter.ring.centerX() * unit
            val ringCy = trinityTop + endpointPainter.ring.centerY() * unit
            val radius = EqualRingGeometry.SIGNAL_RADIUS * unit
            val vertical = endpointPainter.equalRingVertical
            val dataCardEnd = endpointPainter.equalRingDataCardEnd
            val crossDual = dual && !dataOnly
            for (row in 0 until rows) {
                if (dataOnly && row != dataCardRow) {
                    target.rowCrossX[row] = 0f
                    target.rowCrossY[row] = 0f
                    target.rowCrossWeight[row] = 0f
                    continue
                }
                val endSide = EqualRingGeometry.endSideForRow(row, dataCardRow, dataCardEnd)
                val angle = EqualRingGeometry.crossAngle(crossDual, vertical, endSide)
                target.rowCrossX[row] = ringCx + EqualRingGeometry.pointX(0f, radius, angle)
                target.rowCrossY[row] = ringCy + EqualRingGeometry.pointY(0f, radius, angle)
                target.rowCrossWeight[row] = endpointPainter.signalWeight * unit
            }
            return
        }
        for (row in 0 until rows) {
            if (dataOnly && row != dataCardRow) {
                target.rowCrossX[row] = 0f
                target.rowCrossY[row] = 0f
                target.rowCrossWeight[row] = 0f
                continue
            }
            val cross = when {
                dataOnly && dualStyle == DualStyle.DUO -> {
                    val offsetX = Motion.mix(endpointPainter.contentX(1), contentX, duoWifiProgress)
                    val offsetY = Motion.mix(endpointPainter.contentY(1), contentY, duoWifiProgress)
                    val y = DuoLayout.singleSignalCrossY(duoWifiProgress, endpointPainter.duoSingleDotWeight)
                    (trinityLeft + (60f + offsetX) * unit) to (trinityTop + (y + offsetY) * unit)
                }
                dataOnly && dualStyle == DualStyle.GROUPED ->
                    (trinityLeft + (60f + contentX) * unit) to
                            (trinityTop + (IconGeometry.singleDotY(1, signalWeight) + contentY) * unit)
                dataOnly && dualStyle == DualStyle.CAPSULE ->
                    (trinityLeft + endpointPainter.capsuleDotX(state, 1, 1) * capsuleUnit) to
                            (trinityTop + endpointPainter.capsuleDotY(state, 1) * capsuleUnit)
                dual && dualStyle == DualStyle.DUO -> {
                    val offsetX = Motion.mix(endpointPainter.contentX(1), contentX, duoWifiProgress)
                    val offsetY = Motion.mix(endpointPainter.contentY(1), contentY, duoWifiProgress)
                    (trinityLeft + (60f + offsetX) * unit) to
                            (trinityTop + (DuoLayout.dotY(row, duoWifiProgress, signalWeight) + offsetY) * unit)
                }
                dualStyle == DualStyle.DUO -> {
                    val offsetX = Motion.mix(endpointPainter.contentX(1), contentX, duoWifiProgress)
                    val offsetY = Motion.mix(endpointPainter.contentY(1), contentY, duoWifiProgress)
                    val y = DuoLayout.singleSignalCrossY(duoWifiProgress, endpointPainter.duoSingleDotWeight)
                    (trinityLeft + (60f + offsetX) * unit) to (trinityTop + (y + offsetY) * unit)
                }
                dual && dualStyle == DualStyle.GROUPED -> {
                    val firstDot = row * 2
                    val x = (IconGeometry.groupedDotX(firstDot, signalXMotion, signalWeight)
                            + IconGeometry.groupedDotX(firstDot + 1, signalXMotion, signalWeight)) / 2f
                    val y = (IconGeometry.groupedDotY(0, signalWeight)
                            + IconGeometry.groupedDotY(1, signalWeight)) / 2f
                    (trinityLeft + (x + contentX) * unit) to (trinityTop + (y + contentY) * unit)
                }
                dual && dualStyle == DualStyle.CAPSULE ->
                    (trinityLeft + endpointPainter.capsuleDotX(state, row, 1) * capsuleUnit) to
                            (trinityTop + endpointPainter.capsuleDotY(state, row) * capsuleUnit)
                dual && row == 0 ->
                    (trinityLeft + (IconGeometry.innerDotX(1, signalXMotion, signalWeight) + contentX) * unit) to
                            (trinityTop + (IconGeometry.innerDotY(1, signalMotion, signalWeight) + contentY) * unit)
                dual ->
                    (trinityLeft + (IconGeometry.outerDotX(1, signalWeight) + contentX) * unit) to
                            (trinityTop + (IconGeometry.outerDotY(1, signalWeight) + contentY) * unit)
                dualStyle == DualStyle.CAPSULE ->
                    (trinityLeft + endpointPainter.capsuleDotX(state, 1, 1) * capsuleUnit) to
                            (trinityTop + endpointPainter.capsuleDotY(state, 1) * capsuleUnit)
                else ->
                    (trinityLeft + (60f + contentX) * unit) to
                            (trinityTop + (IconGeometry.singleDotY(1, signalWeight) + contentY) * unit)
            }
            target.rowCrossX[row] = cross.first
            target.rowCrossY[row] = cross.second
            target.rowCrossWeight[row] = (if ((!dual || dataOnly) && dualStyle == DualStyle.DUO)
                DuoLayout.singleSignalCrossWeight(duoWifiProgress, endpointPainter.signalWeight, endpointPainter.duoSingleDotWeight)
            else endpointPainter.signalWeight) * unit
        }
    }

    fun diagnosticRowLeft(): Float {
        return left
    }

    fun diagnosticRowRight(): Float {
        return right
    }

    fun diagnosticLabelFitWidth(): Float {
        return labelFitWidth
    }

    fun diagnosticTextWidth(): Float {
        return textWidth
    }

    fun diagnosticBarLeft(): Float {
        return barLeft
    }

    fun diagnosticLabelLeft(): Float {
        return labelLeft
    }

    fun diagnosticLabelsVisible(): Boolean {
        return labelsVisible
    }

    private fun textWidth(painter: IconPainter, rowSize: Float): Float {
        var width = 0.0f
        for (row in labels.indices) {
            rowLabelWidths[row] = if (labels[row] == null)
                0.0f
            else
                painter.measureTechnology(labels[row], rowSize)
            width = max(width, rowLabelWidths[row])
        }
        return width
    }

    private fun drawLabels(
        canvas: Canvas?,
        painter: IconPainter,
        endpointPainter: IconPainter,
        stacked: StackedSignals,
        target: StackedSignals.Target,
        rowSize: Float,
        capsuleWifi: Boolean,
        barLeft: Float,
        wifiVisible: Boolean,
        dual: Boolean
    ) {
        val opening = this.openingObstacle != null
        val textMorph = if (opening)
            OpeningTechnologyClearance.textProgress(morph)
        else
            StackedOverlayLayout.technologyProgress(morph)
        val textXProgress = StackedOverlayLayout.technologyXProgress(morph)
        val fontMorph = if (opening) OpeningTechnologyClearance.fontProgress(morph) else textMorph
        val blendFonts =
            (endpointPainter.technologyWeightPercent != painter.technologyWeightPercent || this.compactEndpoint || opening)
                    && fontMorph < 1.0f
        for (row in labels.indices) {
            val labelFrame = this.labelFrames[row]
            labelFrame.visible = false
            labelFrame.bounds.setEmpty()
            val label = labels[row]
            if (label == null) {
                continue
            }
            val alpha = SessionPaintPolicy.stackedTechnologyAlpha(
                textMorph,
                row == target.centreRow,
                capsuleWifi,
                wifiVisible
            ) * (if (row == target.lateFadeRow) target.lateFadeAlpha else 1f)
            if (alpha <= 0.0f) {
                continue
            }
            val rowX = if (!dual) {
                StackedSignals.Companion.singleRowLabelLeft(
                    barLeft, density, rtl, rowLabelWidths[row]
                )
            } else {
                StackedOverlayLayout.labelLeft(rtl, barLeft, rowLabelWidths[row], density)
            }
            val rowCentreOffset = if (!dual)
                StackedSignals.Companion.singleRowLabelCentreOffset(rowSize, density)
            else
                stacked.rowLabelCenter(row) * density
            val rowY = (centreY
                    + rowCentreOffset
                    + painter.technologyOffset(label, rowSize))
            val size = if (textMorph == 1.0f)
                rowSize
            else
                Motion.mix(target.centreSize, rowSize, textMorph)
            var y = Motion.mix(target.centreY, rowY, textMorph)
            val endpointAlpha = if (blendFonts)
                StackedTechnologyStyle.endpointAlpha(alpha, fontMorph)
            else
                0.0f
            val hostAlpha = if (blendFonts)
                StackedTechnologyStyle.hostAlpha(alpha, fontMorph)
            else
                alpha
            var endpointX = 0.0f
            var x = 0.0f
            this.labelBounds.setEmpty()
            if (blendFonts) {
                val endpointWidth = endpointPainter.measureTechnology(label, size, this.compactEndpoint)
                endpointX = Motion.mix(
                    target.centreX - (endpointWidth / 2.0f),
                    rowX,
                    textXProgress
                )
                endpointX = openingLabelX(endpointX, endpointWidth, target.centreX)
                if (endpointAlpha > 0.0f && !this.batteryObstacle.isEmpty()) {
                    endpointPainter.technologyBounds(label, size, this.compactEndpoint, this.fontBounds)
                    this.fontBounds.offset(endpointX, y)
                    this.labelBounds.union(this.fontBounds)
                }
            }
            if (hostAlpha > 0.0f) {
                val labelWidth = if (size == rowSize)
                    rowLabelWidths[row]
                else
                    painter.measureTechnology(label, size)
                x = Motion.mix(
                    target.centreX - (labelWidth / 2.0f),
                    rowX, textXProgress
                )
                x = openingLabelX(x, labelWidth, target.centreX)
                if (!this.batteryObstacle.isEmpty()) {
                    painter.technologyBounds(label, size, this.fontBounds)
                    this.fontBounds.offset(x, y)
                    this.labelBounds.union(this.fontBounds)
                }
            }
            if (!this.labelBounds.isEmpty() && !this.batteryObstacle.isEmpty()) {
                var above = row == 0
                if (row == target.centreRow) {
                    val targetPainter = if (StackedTechnologyStyle.usesStatusBarEndpoint(dualStyle)
                        || dualStyle == DualStyle.CAPSULE
                    ) endpointPainter else painter
                    targetPainter.technologyBounds(label, target.centreSize, this.compactEndpoint, this.fontBounds)
                    above = target.centreY + this.fontBounds.centerY() <= this.batteryEndpoint.centerY()
                }
                var endpointHorizontalGap = Float.NaN
                var endpointVerticalGap = Float.NaN
                if (row == target.centreRow) {
                    endpointBounds(painter, endpointPainter, label, target)
                    endpointHorizontalGap = max(
                        this.batteryEndpoint.left - this.endpointLabelBounds.right,
                        this.endpointLabelBounds.left - this.batteryEndpoint.right
                    )
                    endpointVerticalGap = if (above)
                        this.batteryEndpoint.top - this.endpointLabelBounds.bottom
                    else
                        this.endpointLabelBounds.top - this.batteryEndpoint.bottom
                }
                val shift = if (this.openingObstacle != null)
                    openingLabelShift(above)
                else
                    TechnologyAvoidance.motionBaselineShift(
                        this.labelBounds.left, this.labelBounds.top,
                        this.labelBounds.right, this.labelBounds.bottom,
                        this.batteryObstacle.left, this.batteryObstacle.top,
                        this.batteryObstacle.right, this.batteryObstacle.bottom,
                        density, max(this.labelBounds.height(), 4.0f * density), above,
                        endpointHorizontalGap, endpointVerticalGap, morph
                    )
                y += shift
                this.labelBounds.offset(0.0f, shift)
            }
            labelFrame.visible = true
            labelFrame.bounds.set(this.labelBounds)
            labelFrame.x = x
            labelFrame.endpointX = endpointX
            labelFrame.baseline = y
            labelFrame.size = size
            labelFrame.hostAlpha = hostAlpha
            labelFrame.endpointAlpha = endpointAlpha
        }
        separateLabelRows(target.centreRow)
        val openingFrame = this.openingObstacle
        if (openingFrame != null && !openingFrame.capsule && dualStyle != DualStyle.DUO
            && endpointPainter.swapContents && !wifiVisible
        ) {
            val content = openingContent ?: RingContentOutline().also { openingContent = it }
            content.begin()
            val row = target.centreRow
            if (row in labels.indices) {
                val labelFrame = labelFrames[row]
                val label = labels[row]
                if (labelFrame.visible && label != null) {
                    if (labelFrame.endpointAlpha > 0f) appendOpeningLabel(
                        endpointPainter, label, labelFrame.endpointX, labelFrame.baseline,
                        labelFrame.size, compactEndpoint
                    )
                    if (labelFrame.hostAlpha > 0f) appendOpeningLabel(
                        painter, label, labelFrame.x, labelFrame.baseline, labelFrame.size, false
                    )
                }
            }
            val clearanceUnit = if (technologyEndpointUnit.isFinite() && technologyEndpointUnit > 0f)
                technologyEndpointUnit else unit
            openingFrame.setMovingTopContentOutline(content.finish(RingContentOutline.TOP_CLEARANCE * clearanceUnit))
        }
        for (row in labels.indices) {
            val labelFrame = this.labelFrames[row]
            if (!labelFrame.visible) {
                continue
            }
            if (labelFrame.endpointAlpha > 0.0f) {
                endpointPainter.drawTechnology(
                    canvas, labels[row], labelFrame.endpointX,
                    labelFrame.baseline, labelFrame.size, labelFrame.endpointAlpha, tint, this.compactEndpoint
                )
            }
            if (labelFrame.hostAlpha > 0.0f) {
                painter.drawTechnology(
                    canvas, labels[row], labelFrame.x,
                    labelFrame.baseline, labelFrame.size, labelFrame.hostAlpha, tint
                )
            }
        }
    }

    private fun appendOpeningLabel(
        painter: IconPainter, label: String, left: Float, baseline: Float, size: Float, compact: Boolean
    ) {
        val width = painter.measureTechnology(label, size, compact)
        val content = openingContent ?: return
        val technology = openingTechnology ?: TechnologyRenderer().also { openingTechnology = it }
        val paint = openingPaint ?: Paint().also { openingPaint = it }
        paint.set(painter.networkPaint)
        paint.textSize = size
        technology.appendOutline(
            content, label, left + width / 2f, baseline, paint, paint,
            painter.technologyWeightPercent, compact
        )
    }

    private fun separateLabelRows(centreRow: Int) {
        if (this.batteryObstacle.isEmpty()
            || !this.labelFrames[0].visible || !this.labelFrames[1].visible
        ) {
            return
        }
        val primaryRow = if (centreRow == 1) 1 else 0
        val secondaryRow = 1 - primaryRow
        val primary = this.labelFrames[primaryRow]
        val secondary = this.labelFrames[secondaryRow]
        if (primary.bounds.isEmpty() || secondary.bounds.isEmpty()
            || primary.bounds.right <= secondary.bounds.left || secondary.bounds.right <= primary.bounds.left
        ) {
            return
        }
        val shift = TechnologyAvoidance.secondaryShift(
            primary.bounds.top, primary.bounds.bottom,
            secondary.bounds.top, secondary.bounds.bottom, density, secondaryRow == 0
        )
        secondary.baseline += shift
        secondary.bounds.offset(0.0f, shift)
    }

    private fun openingLabelShift(above: Boolean): Float {
        return OpeningTechnologyClearance.shift(
            labelBounds.left, labelBounds.top, labelBounds.right, labelBounds.bottom,
            batteryObstacle.left, batteryObstacle.top, batteryObstacle.right, batteryObstacle.bottom,
            openingSolidBounds.left, openingSolidBounds.top,
            openingSolidBounds.right, openingSolidBounds.bottom,
            morph, density, max(labelBounds.height(), 4.0f * density), above
        )
    }

    private fun openingLabelX(rowPathX: Float, width: Float, endpointCentre: Float): Float {
        if (this.openingObstacle == null) {
            return rowPathX
        }
        // Sample the already projected points, so copied and primary hosts use
        // the very same gap on screen. Capsule text starts in its original slot.
        val gapCentre = this.openingObstacle!!.gapAnchor[0]
        val slotOffset = ((endpointCentre - gapCentre)
                * (1.0f - Motion.ease(morph / OpeningTechnologyClearance.EXIT_START)))
        return Motion.mix(
            gapCentre + slotOffset - width / 2.0f, rowPathX,
            OpeningTechnologyClearance.horizontalJoin(morph)
        )
    }

    private fun endpointBounds(
        painter: IconPainter, endpointPainter: IconPainter,
        label: String?, target: StackedSignals.Target
    ) {
        painter.technologyBounds(label, target.centreSize, this.endpointLabelBounds)
        this.endpointLabelBounds.offset(
            target.centreX
                    - painter.measureTechnology(label, target.centreSize) / 2.0f, target.centreY
        )
        if (painter.technologyWeightPercent != endpointPainter.technologyWeightPercent
            || this.compactEndpoint
        ) {
            // Both fonts coexist until the handoff. Include the fading font in
            // endpoint clearance too so its last visible frame cannot jump.
            endpointPainter.technologyBounds(label, target.centreSize, this.compactEndpoint, this.fontBounds)
            this.fontBounds.offset(
                target.centreX
                        - endpointPainter.measureTechnology(label, target.centreSize, this.compactEndpoint) / 2.0f,
                target.centreY
            )
            this.endpointLabelBounds.union(this.fontBounds)
        }
    }
}
