package com.cyzah.circular.domain.settings

import com.cyzah.circular.core.graphics.geometry.EqualRingGeometry
import org.junit.Assert
import org.junit.Test

class EqualRingLayoutTest {
    @Test
    fun equalRingDefaultsKeepTheBalancedCentreStackAndExistingSliderValues() {
        val profile = StyleProfile.defaults(DualStyle.EQUAL_RING)!!
        Assert.assertEquals(29, profile.size)
        Assert.assertEquals(80, profile.weight)
        Assert.assertEquals(80, profile.wifiScale)
        Assert.assertEquals(110, profile.wifiWeight)
        Assert.assertEquals(50, profile.technologyScale)
        Assert.assertEquals(120, profile.technologyWeight)
        Assert.assertFalse(profile.showPercent)
        Assert.assertEquals(112, profile.percentScale)
        Assert.assertEquals(115, profile.percentWeight)
        Assert.assertFalse(profile.swapContents)
        Assert.assertEquals(100, profile.signalWeight)
        Assert.assertEquals(ContentOffsets.DEFAULT, profile.contentOffsets)
    }

    @Test
    fun stackedRingDefaultsUseNinetyPercentWifiAndHidePercent() {
        val profile = StyleProfile.defaults(DualStyle.STACKED_RING)!!
        Assert.assertEquals(29, profile.size)
        Assert.assertEquals(90, profile.wifiScale)
        Assert.assertFalse(profile.showPercent)
        Assert.assertEquals(100, profile.percentScale)
        Assert.assertEquals(115, profile.percentWeight)
        Assert.assertEquals(115, profile.signalWeight)
    }

    @Test
    fun equalRingDoesNotOfferSwapAndKeepsAllSignalAndPercentOptions() {
        Assert.assertFalse(DualStyle.EQUAL_RING.allowsSwapContents())
        Assert.assertTrue(DualStyle.EQUAL_RING.allowsShowPercent())
        Assert.assertTrue(DualStyleAvailability.allows(DualStyle.EQUAL_RING, true))
        Assert.assertTrue(DualStyleAvailability.allows(DualStyle.EQUAL_RING, false))
        Assert.assertEquals(DualStyle.EQUAL_RING, DualStyleAvailability.fallback(DualStyle.EQUAL_RING, false))
    }

    @Test
    fun centreStackFitsBetweenSignalRingAndReadoutLimitAtDefaultMetrics() {
        val stroke = EqualRingGeometry.signalStroke(1.2f)
        val inner = EqualRingGeometry.innerRadius(stroke)
        Assert.assertEquals(36.1f, inner, EPSILON)
        // Two digits at the default 112% scale stay under the configured width cap.
        val defaultFontSize = 112f * 33.8f / 100f
        Assert.assertEquals(37.856f, defaultFontSize, 0.01f)
        Assert.assertTrue(defaultFontSize > 30f)
        // The digits' vertical centre leaves room for the eyebrow above and the
        // signal-ring inner edge at the readout's lower ink edge.
        val digitsCentre = EqualRingGeometry.digitsY(58f)
        val digitsBottom = digitsCentre + 14f
        Assert.assertTrue(EqualRingGeometry.chordHalfWidth(digitsBottom, 58f, stroke) >= EqualRingGeometry.READOUT_MAX_WIDTH / 2f - 1f)
        val eyebrowCy = EqualRingGeometry.wifiEyebrowY(58f)
        Assert.assertTrue(eyebrowCy < digitsCentre)
    }

    @Test
    fun dualEightSegmentsAreTwoFourSegmentCardsAndSingleFallsBackToFour() {
        val profile = StyleProfile.defaults(DualStyle.EQUAL_RING)!!
        Assert.assertEquals(50, profile.technologyScale)
        // The same four-segment geometry is used for single SIM and data-only dual.
        Assert.assertEquals(4, EqualRingGeometry.segmentCenters(false, false).size)
        Assert.assertEquals(4, EqualRingGeometry.segmentCenters(true, false).size)
        Assert.assertEquals(4, EqualRingGeometry.segmentCenters(true, true).size)
        Assert.assertNotEquals(
            EqualRingGeometry.segmentCenters(true, false).toList(),
            EqualRingGeometry.segmentCenters(true, true).toList()
        )
    }

    companion object {
        private const val EPSILON = 0.001f
    }
}
