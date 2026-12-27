package com.cyzah.circular.core.graphics.animation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeClosingMotionTest {
    @Test
    fun nativeClosingOverlayOwnsFakeOnlyWhenBothDisplayFeaturesAreOff() {
        assertTrue(NativeClosingMotion.eligible(replacement = false, keepMerged = false))
        assertFalse(NativeClosingMotion.eligible(replacement = true, keepMerged = false))
        assertFalse(NativeClosingMotion.eligible(replacement = false, keepMerged = true))
        assertFalse(NativeClosingMotion.eligible(replacement = true, keepMerged = true))
    }

    @Test
    fun unpreparedOrUnownedFrameMustNotCommitTheReplacementOverlay() {
        assertTrue(NativeClosingMotion.shouldRenderOverlay(prepared = true, nativeVisibilityAcquired = true))
        assertFalse(NativeClosingMotion.shouldRenderOverlay(prepared = false, nativeVisibilityAcquired = true))
        assertFalse(NativeClosingMotion.shouldRenderOverlay(prepared = true, nativeVisibilityAcquired = false))
        assertFalse(NativeClosingMotion.shouldRenderOverlay(prepared = false, nativeVisibilityAcquired = false))
    }

    @Test
    fun closingDetectionUsesThresholdAndRejectsInvalidSamples() {
        assertTrue(NativeClosingMotion.closing(previous = 0.8f, current = 0.7998f))
        assertFalse(NativeClosingMotion.closing(previous = 0.8f, current = 0.79995f))
        assertFalse(NativeClosingMotion.closing(previous = 0.4f, current = 0.6f))
        assertFalse(NativeClosingMotion.closing(previous = 0.4f, current = 0.4f))
        assertFalse(NativeClosingMotion.closing(previous = 0.0001f, current = 0f))
        assertTrue(NativeClosingMotion.closing(previous = 0.0002f, current = 0f))
        assertFalse(NativeClosingMotion.closing(previous = 2f, current = 1f))
        assertFalse(NativeClosingMotion.closing(previous = 0f, current = -1f))
        assertFalse(NativeClosingMotion.closing(previous = Float.NaN, current = 0.2f))
        assertFalse(NativeClosingMotion.closing(previous = 0.8f, current = Float.NEGATIVE_INFINITY))
    }

    @Test
    fun pendingCaptureKeepsTheFirstEligibleClosingStartUntilGeometryIsReady() {
        assertTrue(
            NativeClosingMotion.shouldCaptureStart(
                ready = false, capturePending = false, routeEligible = true,
                candidate = 0.8f, current = 0.7f
            )
        )
        assertFalse(
            NativeClosingMotion.shouldCaptureStart(
                ready = false, capturePending = true, routeEligible = true,
                candidate = 0.7f, current = 0.6f
            )
        )
        assertFalse(
            NativeClosingMotion.shouldCaptureStart(
                ready = true, capturePending = false, routeEligible = true,
                candidate = 0.8f, current = 0.7f
            )
        )
    }

    @Test
    fun progressStartsAtCaptureAndReachesOneAtClosedEndpoint() {
        assertEquals(0f, NativeClosingMotion.progress(startControl = 0.75f, current = 0.75f), 0f)
        assertEquals(1f, NativeClosingMotion.progress(startControl = 0.75f, current = 0f), 0f)
        assertEquals(0.5f, NativeClosingMotion.progress(startControl = 0.75f, current = 0.375f), EPSILON)
    }

    @Test
    fun openingCaptureAndProgressRunFromTheCollapsedEndpointToTheExpandedEndpoint() {
        assertTrue(
            NativeClosingMotion.shouldCaptureOpeningStart(
                ready = false, capturePending = false, routeEligible = true,
                previous = 0f, current = 0.01f
            )
        )
        assertFalse(
            NativeClosingMotion.shouldCaptureOpeningStart(
                ready = true, capturePending = false, routeEligible = true,
                previous = 0f, current = 0.01f
            )
        )
        assertFalse(
            NativeClosingMotion.shouldCaptureOpeningStart(
                ready = false, capturePending = true, routeEligible = true,
                previous = 0f, current = 0.01f
            )
        )
        assertFalse(
            NativeClosingMotion.shouldCaptureOpeningStart(
                ready = false, capturePending = false, routeEligible = false,
                previous = 0f, current = 0.01f
            )
        )
        assertEquals(0f, NativeClosingMotion.openingProgress(0f, 0f), 0f)
        assertEquals(0.5f, NativeClosingMotion.openingProgress(0f, 0.5f), EPSILON)
        assertEquals(1f, NativeClosingMotion.openingProgress(0f, 1f), 0f)
        assertEquals(0.25f, NativeClosingMotion.openingProgress(0f, 0.25f), EPSILON)
    }

    @Test
    fun openingCandidateSurvivesUntilTheNativeRouteBecomesReady() {
        val firstCandidate = NativeClosingMotion.openingCandidate(0f, 0.01f, Float.NaN)
        assertEquals(0f, firstCandidate, EPSILON)
        assertFalse(
            NativeClosingMotion.shouldCaptureOpeningStart(
                ready = false, capturePending = false, routeEligible = false,
                previous = firstCandidate, current = 0.01f
            )
        )

        val retainedCandidate = NativeClosingMotion.openingCandidate(0.01f, 0.2f, firstCandidate)
        assertEquals(firstCandidate, retainedCandidate, EPSILON)
        assertTrue(
            NativeClosingMotion.shouldCaptureOpeningStart(
                ready = false, capturePending = false, routeEligible = true,
                previous = retainedCandidate, current = 0.2f
            )
        )
        assertFalse(NativeClosingMotion.openingCandidate(0.2f, 0.1f, retainedCandidate).isFinite())
    }

    @Test
    fun recapturePreservesOpeningDirectionAndOriginalAnchorAfterLayoutChanges() {
        val opening = NativeClosingMotion.recaptureAnchor(
            opening = true, startControl = 0f, currentControl = 0.4f
        )
        assertEquals(NativeClosingMotion.CaptureAnchor(true, 0f), opening)
        assertEquals(0.4f, 1f - NativeClosingMotion.openingProgress(checkNotNull(opening).startControl, 0.6f), EPSILON)

        val closing = NativeClosingMotion.recaptureAnchor(
            opening = false, startControl = 0.8f, currentControl = 0.4f
        )
        assertEquals(NativeClosingMotion.CaptureAnchor(false, 0.4f), closing)
        assertEquals(0.5f, NativeClosingMotion.progress(checkNotNull(closing).startControl, 0.2f), EPSILON)
        assertEquals(
            NativeClosingMotion.CaptureAnchor(true, 0f),
            NativeClosingMotion.recaptureAnchor(true, 0f, 0f)
        )
    }

    @Test
    fun closedFakeCanRecaptureAndReverseBeforeTheWindowHandoffCompletes() {
        val closed = checkNotNull(NativeClosingMotion.recaptureAnchor(false, 0.8f, 0f))
        assertEquals(NativeClosingMotion.CaptureAnchor(true, 0f), closed)
        assertEquals(1f, 1f - NativeClosingMotion.openingProgress(closed.startControl, 0f), EPSILON)
        assertEquals(0.9f, 1f - NativeClosingMotion.openingProgress(closed.startControl, 0.1f), EPSILON)
    }

    @Test
    fun fakeKeepsItsClosedFrameUntilHiddenAndNeverTakesTheNotificationShade() {
        assertTrue(NativeClosingMotion.usesFakeFrame(0f, 0f, true))
        assertTrue(NativeClosingMotion.usesFakeFrame(0.00005f, 0f, true))
        assertTrue(NativeClosingMotion.usesFakeFrame(0.1f, 0f, true))
        assertTrue(NativeClosingMotion.usesFakeFrame(0.4f, 0.6f, true))
        assertFalse(NativeClosingMotion.usesFakeFrame(0f, 0f, false))
        assertFalse(NativeClosingMotion.usesFakeFrame(0f, 0.5f, true))
        assertFalse(NativeClosingMotion.usesFakeFrame(1f, 0f, true))
        assertFalse(NativeClosingMotion.usesFakeFrame(Float.NaN, 0f, true))
    }

    @Test
    fun progressIsClampedAndReversesWithTheCurrentControl() {
        assertEquals(0f, NativeClosingMotion.progress(startControl = 0.5f, current = 1f), 0f)
        assertEquals(1f, NativeClosingMotion.progress(startControl = 0.5f, current = -1f), 0f)
        assertEquals(0f, NativeClosingMotion.progress(startControl = Float.NaN, current = 0.2f), 0f)
        assertEquals(0f, NativeClosingMotion.progress(startControl = 0.8f, current = Float.NaN), 0f)
        assertEquals(0f, NativeClosingMotion.progress(startControl = 0f, current = 0f), 0f)
        assertEquals(0f, NativeClosingMotion.progress(startControl = -1f, current = -1f), 0f)
        assertEquals(0.5f, NativeClosingMotion.progress(startControl = 2f, current = 0.5f), EPSILON)

        val afterClosing = NativeClosingMotion.progress(startControl = 0.8f, current = 0.3f)
        val afterReversal = NativeClosingMotion.progress(startControl = 0.8f, current = 0.5f)
        assertTrue(afterReversal < afterClosing)
        assertEquals(0.625f, afterClosing, EPSILON)
        assertEquals(0.375f, afterReversal, EPSILON)
    }

    @Test
    fun mergedComponentsKeepTheirNativeOpacityUntilTheyBecomeTheMergedIcon() {
        for (nativeAlpha in listOf(0f, 0.25f, 0.64f, 1f)) {
            assertEquals(nativeAlpha, NativeClosingMotion.componentOpacity(nativeAlpha), EPSILON)
        }
        assertEquals(0f, NativeClosingMotion.componentOpacity(Float.NaN), EPSILON)
        assertEquals(0f, NativeClosingMotion.componentOpacity(Float.POSITIVE_INFINITY), EPSILON)
        assertEquals(0f, NativeClosingMotion.componentOpacity(-0.5f), EPSILON)
        assertEquals(1f, NativeClosingMotion.componentOpacity(1.5f), EPSILON)
    }

    @Test
    fun componentClipViewportMovesFromNativeBoundsToTheMergedIconFrame() {
        val source = NativeClosingMotion.Bounds(200f, 20f, 230f, 50f)
        val mergedIcon = NativeClosingMotion.Bounds(10f, 10f, 100f, 100f)

        assertEquals(source, NativeClosingMotion.componentViewport(source, mergedIcon, 0f))
        assertEquals(
            NativeClosingMotion.Bounds(105f, 15f, 165f, 75f),
            NativeClosingMotion.componentViewport(source, mergedIcon, 0.5f)
        )
        assertEquals(mergedIcon, NativeClosingMotion.componentViewport(source, mergedIcon, 1f))
        val closing = NativeClosingMotion.componentViewport(source, mergedIcon, 0.75f)
        val reversing = NativeClosingMotion.componentViewport(source, mergedIcon, 0.25f)
        assertEquals(39.6875f, closing.left, EPSILON)
        assertEquals(170.3125f, reversing.left, EPSILON)
    }

    @Test
    fun framePreservesExactEndpointsAndUsesEasedInterpolationBetweenThem() {
        val source = NativeClosingMotion.Element(
            bounds = NativeClosingMotion.Bounds(10f, 20f, 30f, 60f),
            alpha = 0.2f,
            radius = 2f
        )
        val target = NativeClosingMotion.Element(
            bounds = NativeClosingMotion.Bounds(50f, 60f, 90f, 100f),
            alpha = 1f,
            radius = 10f
        )

        assertEquals(source, NativeClosingMotion.frame(source, target, 0f))
        assertEquals(target, NativeClosingMotion.frame(source, target, 1f))

        val quarter = NativeClosingMotion.frame(source, target, 0.25f)
        assertEquals(16.25f, quarter.bounds.left, EPSILON)
        assertEquals(26.25f, quarter.bounds.top, EPSILON)
        assertEquals(39.375f, quarter.bounds.right, EPSILON)
        assertEquals(66.25f, quarter.bounds.bottom, EPSILON)
        assertEquals(0.325f, quarter.alpha, EPSILON)
        assertEquals(3.25f, quarter.radius, EPSILON)
    }

    @Test
    fun frameClampsOutOfRangeProgressAndKeepsSourceForNonFiniteProgress() {
        val source = element(left = 10f, alpha = 0.2f)
        val target = element(left = 50f, alpha = 0.8f)

        assertEquals(source, NativeClosingMotion.frame(source, target, -1f))
        assertEquals(target, NativeClosingMotion.frame(source, target, 2f))
        assertEquals(source, NativeClosingMotion.frame(source, target, Float.NaN))
        assertEquals(source, NativeClosingMotion.frame(source, target, Float.POSITIVE_INFINITY))
    }

    @Test
    fun reversingProgressRetracesMotionTowardALeftAndUpTarget() {
        val source = NativeClosingMotion.Element(NativeClosingMotion.Bounds(80f, 60f, 100f, 80f))
        val target = NativeClosingMotion.Element(NativeClosingMotion.Bounds(0f, 20f, 20f, 40f))
        val firstPass = NativeClosingMotion.frame(source, target, 0.25f)

        NativeClosingMotion.frame(source, target, 0.75f)
        val afterReversal = NativeClosingMotion.frame(source, target, 0.25f)

        assertEquals(67.5f, firstPass.bounds.left, EPSILON)
        assertEquals(53.75f, firstPass.bounds.top, EPSILON)
        assertEquals(firstPass, afterReversal)
    }

    @Test
    fun eachSimFrameUsesOnlyItsOwnSourceAndTarget() {
        val firstSource = element(left = 10f, alpha = 0.2f)
        val firstTarget = element(left = 50f, alpha = 0.8f)
        val secondSource = element(left = 100f, alpha = 1f)
        val secondTarget = element(left = 180f, alpha = 0.4f)

        val first = NativeClosingMotion.frame(firstSource, firstTarget, 0.5f)
        val second = NativeClosingMotion.frame(secondSource, secondTarget, 0.5f)
        val firstAgain = NativeClosingMotion.frame(firstSource, firstTarget, 0.5f)

        assertEquals(30f, first.bounds.left, EPSILON)
        assertEquals(140f, second.bounds.left, EPSILON)
        assertEquals(0.5f, first.alpha, EPSILON)
        assertEquals(0.7f, second.alpha, EPSILON)
        assertEquals(first, firstAgain)
    }

    @Test
    fun nativeTextMovesToItsEndpointAndCrossfadesWithoutAClosingOrOpeningJump() {
        val source = NativeClosingMotion.Bounds(170f, 12f, 190f, 26f)
        val target = NativeClosingMotion.Bounds(40f, 45f, 74f, 63f)

        val start = NativeTextTransition.frame(source, target, 0f, targetVisible = true)
        val middle = NativeTextTransition.frame(source, target, 0.5f, targetVisible = true)
        val end = NativeTextTransition.frame(source, target, 1f, targetVisible = true)
        val reverse = NativeTextTransition.frame(source, target, 0.25f, targetVisible = true)

        assertEquals(source, start.bounds)
        assertEquals(1f, start.nativeAlpha, 0f)
        assertEquals(0f, start.endpointAlpha, 0f)
        assertEquals(NativeClosingMotion.Bounds(105f, 28.5f, 132f, 44.5f), middle.bounds)
        assertEquals(0.5f, middle.nativeAlpha, EPSILON)
        assertEquals(0.5f, middle.endpointAlpha, EPSILON)
        assertEquals(target, end.bounds)
        assertEquals(0f, end.nativeAlpha, 0f)
        assertEquals(1f, end.endpointAlpha, 0f)
        assertEquals(reverse, NativeTextTransition.frame(source, target, 0.25f, targetVisible = true))
    }

    @Test
    fun nonDataTechnologyFadesOutByHalfwayThroughClosing() {
        val source = NativeClosingMotion.Bounds(170f, 12f, 190f, 26f)
        val signalRelativeTarget = NativeClosingMotion.Bounds(42f, 34f, 62f, 48f)

        for ((progress, opacity) in listOf(
            0f to 1f, 0.25f to 0.5f, 0.5f to 0f, 0.75f to 0f, 1f to 0f
        )) {
            val frame = NativeTextTransition.frame(source, signalRelativeTarget, progress, targetVisible = false)
            assertEquals("Non-data technology at closing progress $progress", opacity, frame.nativeAlpha, EPSILON)
            assertEquals(0f, frame.endpointAlpha, 0f)
        }

        val middle = NativeTextTransition.frame(source, signalRelativeTarget, 0.5f, targetVisible = false)
        assertEquals(106f, middle.bounds.left, EPSILON)
        assertEquals(signalRelativeTarget, NativeTextTransition.frame(source, signalRelativeTarget, 1f, false).bounds)
    }

    @Test
    fun dataReadoutRemainsVisibleWithAndWithoutAMergedTextEndpoint() {
        val source = NativeClosingMotion.Bounds(170f, 12f, 190f, 26f)
        val target = NativeClosingMotion.Bounds(40f, 45f, 74f, 63f)

        for (targetVisible in listOf(false, true)) {
            for (expansion in listOf(1f, 0.75f, 0.5f, 0.25f, 0f)) {
                val frame = NativeTextTransition.frame(
                    source, target, 1f - expansion, targetVisible,
                    sourceOpacity = 0.4f, endpointOpacity = 0.4f,
                    retainWithoutEndpoint = true, controlExpansion = expansion
                )
                assertEquals(0.4f, frame.nativeAlpha + frame.endpointAlpha, EPSILON)
                if (!targetVisible) assertEquals(0.4f, frame.nativeAlpha, EPSILON)
            }
        }
    }

    @Test
    fun wifiConnectedDataReadoutFadesBeforeTheMerge() {
        val source = NativeClosingMotion.Bounds(170f, 12f, 190f, 26f)
        val target = NativeClosingMotion.Bounds(42f, 34f, 62f, 48f)

        for ((expansion, opacity) in listOf(1f to 1f, 0.75f to 0.5f, 0.5f to 0f, 0f to 0f)) {
            val frame = NativeTextTransition.frame(
                source, target, 1f - expansion, targetVisible = false,
                retainWithoutEndpoint = false,
                controlExpansion = expansion
            )
            assertEquals("Wi-Fi data readout at expansion $expansion", opacity, frame.nativeAlpha, EPSILON)
            assertEquals(0f, frame.endpointAlpha, 0f)
        }
    }

    @Test
    fun nonDataTechnologyUsesActualGestureWhenGeometryIsRecaptured() {
        val source = NativeClosingMotion.Bounds(170f, 12f, 190f, 26f)
        val target = NativeClosingMotion.Bounds(40f, 45f, 74f, 63f)

        for (geometryProgress in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            for (expansion in listOf(0.5f, 0.25f, 0f)) {
                val frame = NativeTextTransition.frame(
                    source, target, geometryProgress, targetVisible = false,
                    controlExpansion = expansion
                )
                assertEquals(0f, frame.nativeAlpha, 0f)
                assertEquals(0f, frame.endpointAlpha, 0f)
            }
            val reversing = NativeTextTransition.frame(
                source, target, geometryProgress, targetVisible = false,
                sourceOpacity = 0.4f, controlExpansion = 0.75f
            )
            assertEquals(0.2f, reversing.nativeAlpha, EPSILON)
        }
    }

    @Test
    fun nonDataTechnologyFadeIsContinuousAndReversibleAcrossHalfway() {
        val source = NativeClosingMotion.Bounds(170f, 12f, 190f, 26f)
        val target = NativeClosingMotion.Bounds(40f, 45f, 74f, 63f)
        var previous = 1f
        val recorded = FloatArray(1001)
        for (sample in recorded.indices) {
            val expansion = 1f - sample / 1000f
            val frame = NativeTextTransition.frame(
                source, target, 1f - expansion, targetVisible = false, controlExpansion = expansion
            )
            assertTrue(frame.nativeAlpha in 0f..previous)
            assertTrue(previous - frame.nativeAlpha < 0.004f)
            if (sample >= 500) assertEquals(0f, frame.nativeAlpha, 0f)
            assertEquals(0f, frame.endpointAlpha, 0f)
            recorded[sample] = frame.nativeAlpha
            previous = frame.nativeAlpha
        }
        for (sample in recorded.indices.reversed()) {
            val expansion = 1f - sample / 1000f
            val frame = NativeTextTransition.frame(
                source, target, 1f - expansion, targetVisible = false, controlExpansion = expansion
            )
            assertEquals(recorded[sample], frame.nativeAlpha, 0f)
        }
    }

    @Test
    fun invalidGestureExpansionCannotMakeNonDataTechnologyVisible() {
        val source = NativeClosingMotion.Bounds(170f, 12f, 190f, 26f)
        val target = NativeClosingMotion.Bounds(40f, 45f, 74f, 63f)
        for (expansion in listOf(Float.NaN, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, -1f)) {
            val frame = NativeTextTransition.frame(
                source, target, 0f, targetVisible = false, controlExpansion = expansion
            )
            assertEquals(0f, frame.nativeAlpha, 0f)
            assertEquals(0f, frame.endpointAlpha, 0f)
        }
    }

    @Test
    fun hiddenNativeTextStillHandsOffToTheVisibleMergedReadout() {
        val source = NativeClosingMotion.Bounds(170f, 12f, 190f, 26f)
        val target = NativeClosingMotion.Bounds(40f, 45f, 74f, 63f)

        for ((progress, opacity) in listOf(0f to 0f, 0.5f to 0.35f, 1f to 0.7f, 0.5f to 0.35f)) {
            val frame = NativeTextTransition.frame(
                source, target, progress, targetVisible = true,
                sourceOpacity = 0f, endpointOpacity = 0.7f
            )
            assertEquals(0f, frame.nativeAlpha, 0f)
            assertEquals(opacity, frame.endpointAlpha, EPSILON)
        }
    }

    @Test
    fun nativeTextAndMergedTextKeepTheirOwnHostOpacity() {
        val source = NativeClosingMotion.Bounds(170f, 12f, 190f, 26f)
        val target = NativeClosingMotion.Bounds(40f, 45f, 74f, 63f)
        val frame = NativeTextTransition.frame(
            source, target, 0.5f, targetVisible = true,
            sourceOpacity = 0.4f, endpointOpacity = 0.8f
        )
        assertEquals(0.2f, frame.nativeAlpha, EPSILON)
        assertEquals(0.4f, frame.endpointAlpha, EPSILON)

        val nativeOnly = NativeTextTransition.frame(
            source, target, 0.25f, targetVisible = false,
            sourceOpacity = 0.4f, endpointOpacity = 0.8f
        )
        assertEquals(0.2f, nativeOnly.nativeAlpha, EPSILON)
        assertEquals(0f, nativeOnly.endpointAlpha, 0f)
    }

    @Test
    fun textViewportContainsTheWholePathWithoutMovingTheRealHandoffEndpoints() {
        val host = NativeClosingMotion.Bounds(0f, 0f, 200f, 32f)
        val cases = listOf(
            NativeClosingMotion.Bounds(170f, 3f, 190f, 17f) to
                    NativeClosingMotion.Bounds(40f, -18f, 74f, -2f),
            NativeClosingMotion.Bounds(170f, -12f, 190f, 8f) to
                    NativeClosingMotion.Bounds(40f, 42f, 74f, 58f)
        )
        for ((source, target) in cases) {
            val viewport = NativeTextTransition.drawingViewport(host, source, target)
            assertEquals(source, NativeTextTransition.frame(source, target, 0f, true).bounds)
            assertEquals(target, NativeTextTransition.frame(source, target, 1f, true).bounds)
            for (targetVisible in listOf(false, true)) {
                for (sample in 0..100) {
                    val progress = sample / 100f
                    val frame = NativeTextTransition.frame(source, target, progress, targetVisible)
                    assertTrue("Text left the drawing viewport at $progress: ${frame.bounds}",
                        frame.bounds.top >= viewport.top && frame.bounds.bottom <= viewport.bottom
                                && frame.bounds.left >= viewport.left && frame.bounds.right <= viewport.right)
                    // Rendering into the shifted bitmap and placing it back must preserve the host coordinates.
                    assertEquals(frame.bounds.top, (frame.bounds.top - viewport.top) + viewport.top, EPSILON)
                    assertEquals(frame.bounds.left, (frame.bounds.left - viewport.left) + viewport.left, EPSILON)
                }
            }
        }
    }

    @Test
    fun textViewportKeepsItsFullEnvelopeWhenTheGestureReverses() {
        val host = NativeClosingMotion.Bounds(0f, 0f, 200f, 32f)
        val source = NativeClosingMotion.Bounds(170f, -12f, 190f, 8f)
        val target = NativeClosingMotion.Bounds(40f, 42f, 74f, 58f)
        val viewport = NativeTextTransition.drawingViewport(host, source, target)
        val recorded = ArrayList<NativeTextTransition.Frame>()
        for (sample in 0..1000) {
            val frame = NativeTextTransition.frame(source, target, sample / 1000f, targetVisible = true)
            assertTrue(frame.bounds.top >= viewport.top && frame.bounds.bottom <= viewport.bottom)
            recorded.add(frame)
        }
        for (sample in 1000 downTo 0) {
            assertEquals(recorded[sample], NativeTextTransition.frame(source, target, sample / 1000f, true))
            assertEquals(viewport, NativeTextTransition.drawingViewport(viewport, source, target))
        }
    }

    @Test
    fun tallTextExpandsTheBitmapWithoutShrinkingItsInk() {
        val host = NativeClosingMotion.Bounds(0f, 0f, 200f, 32f)
        val ink = NativeClosingMotion.Bounds(20f, -10f, 60f, 70f)
        val viewport = NativeTextTransition.drawingViewport(host, ink, ink)
        assertEquals(-11f, viewport.top, EPSILON)
        assertEquals(71f, viewport.bottom, EPSILON)
        assertEquals(ink, NativeTextTransition.frame(ink, ink, 0.5f, true).bounds)
    }

    @Test
    fun textViewportUsesWholePixelsAndKeepsFilterPaddingAroundTheInk() {
        val host = NativeClosingMotion.Bounds(0f, 0f, 200f, 32f)
        val source = NativeClosingMotion.Bounds(-2.25f, -0.05f, 20f, 15f)
        val target = NativeClosingMotion.Bounds(190f, 23f, 205.25f, 32.05f)
        assertEquals(
            NativeClosingMotion.Bounds(-4f, -2f, 207f, 34f),
            NativeTextTransition.drawingViewport(host, source, target)
        )
        val inside = NativeClosingMotion.Bounds(170f, 3f, 190f, 17f)
        assertEquals(host, NativeTextTransition.drawingViewport(host, inside, inside))
    }

    @Test
    fun boundsRejectNonFiniteAndNonPositiveRectangles() {
        assertInvalidBounds(Float.NaN, 0f, 10f, 10f)
        assertInvalidBounds(0f, 0f, Float.POSITIVE_INFINITY, 10f)
        assertInvalidBounds(0f, 0f, 0f, 10f)
        assertInvalidBounds(0f, 10f, 10f, 0f)
        assertInvalidBounds(-Float.MAX_VALUE, 0f, Float.MAX_VALUE, 10f)
    }

    private fun assertInvalidBounds(left: Float, top: Float, right: Float, bottom: Float) {
        try {
            NativeClosingMotion.Bounds(left, top, right, bottom)
            throw AssertionError("Expected invalid bounds to be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected for malformed native geometry.
        }
    }

    private fun element(left: Float, alpha: Float): NativeClosingMotion.Element {
        return NativeClosingMotion.Element(
            NativeClosingMotion.Bounds(left, 0f, left + 10f, 20f),
            alpha = alpha
        )
    }

    companion object {
        private const val EPSILON = 0.0001f
    }
}
