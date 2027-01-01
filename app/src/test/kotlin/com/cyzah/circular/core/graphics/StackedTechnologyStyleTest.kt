package com.cyzah.circular.core.graphics

import com.cyzah.circular.core.graphics.StackedTechnologyStyleTest
import com.cyzah.circular.domain.settings.AppearanceScale
import com.cyzah.circular.domain.settings.DualStyle
import com.cyzah.circular.domain.settings.SettingsSnapshot
import com.cyzah.circular.domain.settings.SettingsValues
import com.cyzah.circular.hook.runtime.SessionSettings
import org.junit.Assert
import org.junit.Test

class StackedTechnologyStyleTest {
    @Test
    fun expandedLabelUsesTheUsersScaleInDrawingAndMeasurement() {
        Assert.assertEquals(3.5f, StackedSignals.Companion.labelSize(50), .0001f)
        Assert.assertEquals(7f, StackedSignals.Companion.labelSize(100), .0001f)
        Assert.assertEquals(10.5f, StackedSignals.Companion.labelSize(150), .0001f)
        Assert.assertEquals(6.3f, StackedSignals.Companion.labelSize(90), .0001f)
    }

    @Test
    fun singleCardControlCenterUsesAnElevenAndAHalfDpSignalRow() {
        Assert.assertEquals(11.5f, StackedSignals.Companion.singleRowHeight(), EPSILON)
        Assert.assertEquals(5.2014f, StackedSignals.Companion.singleRowBarHeight(0), EPSILON)
        Assert.assertEquals(7.0456f, StackedSignals.Companion.singleRowBarHeight(1), EPSILON)
        Assert.assertEquals(9.2345f, StackedSignals.Companion.singleRowBarHeight(2), EPSILON)
        Assert.assertEquals(11.5f, StackedSignals.Companion.singleRowBarHeight(3), EPSILON)
        Assert.assertEquals(5.75f, StackedSignals.Companion.sourceVisualBottomOffset(1, 1.0f), EPSILON)
    }

    @Test
    fun singleTechnologyLabelIsCentredAboveTheShortestBarInBothDirections() {
        val textWidth = 12.0f
        val left = 20.0f
        val right = 80.0f
        for (rtl in booleanArrayOf(false, true)) {
            val barLeft = StackedSignals.Companion.singleRowBarLeft(
                left, right, 1.0f, rtl, textWidth
            )
            val barCentre = StackedSignals.Companion.singleRowShortestBarCentreX(
                barLeft, 1.0f, rtl
            )
            val labelLeft = StackedSignals.Companion.singleRowLabelLeft(
                barLeft, 1.0f, rtl, textWidth
            )
            val expectedCentre = if (rtl) right - textWidth / 2.0f else left + textWidth / 2.0f
            Assert.assertEquals(expectedCentre, barCentre, EPSILON)
            Assert.assertEquals(barCentre, labelLeft + textWidth / 2.0f, EPSILON)
        }
        Assert.assertEquals(
            -4.1014f,
            StackedSignals.Companion.singleRowLabelCentreOffset(6.3f, 1.0f),
            EPSILON
        )
    }

    @Test
    fun mergedTextUsesOnlyTheStatusBarFontAndExpandedTextOnlyTheHostFont() {
        Assert.assertEquals(0.8f, StackedTechnologyStyle.endpointAlpha(0.8f, 0.0f), EPSILON)
        Assert.assertEquals(0.0f, StackedTechnologyStyle.hostAlpha(0.8f, 0.0f), EPSILON)
        Assert.assertEquals(0.0f, StackedTechnologyStyle.endpointAlpha(0.8f, 1.0f), EPSILON)
        Assert.assertEquals(0.8f, StackedTechnologyStyle.hostAlpha(0.8f, 1.0f), EPSILON)
    }

    @Test
    fun fontTransitionTransfersCoverageBetweenTheTwoCachedPainters() {
        Assert.assertEquals(0.6f, StackedTechnologyStyle.endpointAlpha(0.8f, 0.25f), EPSILON)
        Assert.assertEquals(0.2f, StackedTechnologyStyle.hostAlpha(0.8f, 0.25f), EPSILON)
        for (sample in 0..100) {
            val expansion = sample / 100.0f
            Assert.assertEquals(
                0.8f,
                StackedTechnologyStyle.endpointAlpha(0.8f, expansion)
                        + StackedTechnologyStyle.hostAlpha(0.8f, expansion),
                EPSILON
            )
        }
    }

    @Test
    fun groupedAndLayeredClosingSizeMatchesTheStatusBarAtDefaultSettings() {
        val source: SessionSettings = SessionSettings.Companion.defaults()
        val host = source.controlCenter()
        for (style in arrayOf<DualStyle>(DualStyle.GROUPED, DualStyle.LAYERED)) {
            Assert.assertEquals(
                "Merged text must match the status-bar painter for " + style,
                7.2f,
                StackedTechnologyStyle.targetSize(
                    style,
                    AppearanceScale.technologyTextSize(source.technologyScale()) * 0.2f,
                    AppearanceScale.technologyTextSize(host.technologyScale()) * 0.2f
                ),
                EPSILON
            )
        }
    }

    @Test
    fun groupedAndLayeredClosingSizeTracksTheConfiguredStatusBarScale() {
        val source: SessionSettings = SessionSettings.Companion.from(
            SettingsSnapshot.Companion.from(object : SettingsValues {
                override fun contains(key: String?): Boolean {
                    return "technology_scale_v2" == key
                }

                override fun getInt(key: String?, fallback: Int): Int {
                    return if (contains(key)) 150 else fallback
                }

                override fun getBoolean(key: String?, fallback: Boolean): Boolean {
                    return fallback
                }

                override fun getString(key: String?, fallback: String?): String? {
                    return fallback
                }
            }), false
        )
        val host = source.controlCenter()
        for (style in arrayOf<DualStyle>(DualStyle.GROUPED, DualStyle.LAYERED)) {
            Assert.assertEquals(
                10.8f,
                StackedTechnologyStyle.targetSize(
                    style,
                    AppearanceScale.technologyTextSize(source.technologyScale()) * 0.2f,
                    AppearanceScale.technologyTextSize(host.technologyScale()) * 0.2f
                ),
                EPSILON
            )
        }
    }

    @Test
    fun capsuleKeepsItsSeparatelyMeasuredTextSizing() {
        Assert.assertEquals(
            6.84f,
            StackedTechnologyStyle.targetSize(DualStyle.CAPSULE, 10.8f, 6.84f),
            EPSILON
        )
    }

    @Test
    fun duoUsesTheFittedStatusReadoutAtTheCollapsedEndpoint() {
        Assert.assertEquals(
            10.8f,
            StackedTechnologyStyle.targetSize(DualStyle.DUO, 10.8f, 6.84f),
            EPSILON
        )
    }

    @Test
    fun equalRingStartsFromTheStatusBarEyebrowSize() {
        Assert.assertTrue(StackedTechnologyStyle.usesStatusBarEndpoint(DualStyle.EQUAL_RING))
        Assert.assertEquals(
            4.5f,
            StackedTechnologyStyle.targetSize(DualStyle.EQUAL_RING, 4.5f, 8.9f),
            EPSILON
        )
    }

    companion object {
        private const val EPSILON = 0.0001f
    }
}
