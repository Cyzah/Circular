package com.cyzah.circular.domain.settings

import com.cyzah.circular.domain.settings.AppearanceProjectionOracle
import org.junit.Assert
import org.junit.Assert.*
import org.junit.Test

class AppearanceSettingsTest {
    @Test
    fun fixedBottomOpeningSettingsReachMergedAndExpandedAppearances() {
        val snapshot = SettingsSnapshot.from(object : SettingsValues {
            override fun contains(key: String?) = key == SettingsSchema.FIXED_BOTTOM_OPENING ||
                key == SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS
            override fun getInt(key: String?, fallback: Int) =
                if (key == SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS) 623 else fallback
            override fun getBoolean(key: String?, fallback: Boolean) =
                if (key == SettingsSchema.FIXED_BOTTOM_OPENING) true else fallback
            override fun getString(key: String?, fallback: String?) = fallback
        })
        val appearance = AppearanceSettings.from(snapshot)

        for (projected in listOf(appearance, appearance.controlCenter())) {
            Assert.assertTrue(projected.fixedBottomOpening())
            Assert.assertEquals(623, projected.fixedBottomOpeningAngleTenths())
        }
    }

    @Test
    @Throws(Exception::class)
    fun sharedProjectionMatchesPreExtractionOracleAcrossStylesAndAliases() {
        for (style in DualStyle.entries) for (keep in booleanArrayOf(false, true)) for (legacy in booleanArrayOf(
            false,
            true
        )) for (placement in 0..2) {
            val normal: AppearanceSettings = AppearanceSettings.Companion.from(
                AppearanceProjectionOracle.snapshot(style, keep, legacy, placement)
            )
            AppearanceProjectionOracle.assertProjection(normal, style, false, keep, legacy, placement)
            AppearanceProjectionOracle.assertProjection(
                normal.controlCenterAppearance(), style,
                true, keep, legacy, placement
            )
            if (keep) Assert.assertSame(normal, normal.controlCenterAppearance())
        }
    }
}
