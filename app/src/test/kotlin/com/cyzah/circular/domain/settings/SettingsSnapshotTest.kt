package com.cyzah.circular.domain.settings

import java.util.HashMap
import org.junit.Assert
import org.junit.Test

class SettingsSnapshotTest {
    @Test
    fun fontSelectionDefaultsSafelyAndInvalidatesAppearanceWhenReplaced() {
        val values = HashMap<String?, Any?>()
        val original = SettingsSnapshot.from(MapValues(values))
        Assert.assertEquals(StatusFontSelection.DEFAULT, original.statusFont())
        values["status_font_source"] = "custom:../../settings"
        Assert.assertTrue(original.sameAppearanceAs(SettingsSnapshot.from(MapValues(values))))
        values["status_font_source"] = "system"
        val system = SettingsSnapshot.from(MapValues(values))
        Assert.assertEquals(StatusFontSelection.SYSTEM, system.statusFont())
        Assert.assertFalse(original.sameAppearanceAs(system))
        values["status_font_source"] = "custom:${"a".repeat(32)}"
        val custom = SettingsSnapshot.from(MapValues(values))
        Assert.assertEquals(StatusFontMode.CUSTOM, custom.statusFont().mode)
        Assert.assertEquals(values["status_font_source"], custom.statusFont().encode())
        values["status_font_source"] = "custom:${"b".repeat(32)}"
        Assert.assertFalse(custom.sameAppearanceAs(SettingsSnapshot.from(MapValues(values))))
    }

    @Test
    fun defaultsAreClampedAndStable() {
        val snapshot: SettingsSnapshot = SettingsSnapshot.Companion.from(MapValues(HashMap<String?, Any?>()))

        Assert.assertEquals(0, snapshot.mode().toLong())
        Assert.assertEquals(24, snapshot.size().toLong())
        Assert.assertEquals(26, snapshot.batterySize().toLong())
        Assert.assertEquals(100, snapshot.weight().toLong())
        Assert.assertEquals(100, snapshot.signalWeight().toLong())
        Assert.assertEquals(100, snapshot.duoSingleDotWeight().toLong())
        Assert.assertTrue(snapshot.coloured())
        Assert.assertFalse(snapshot.showPercent())
        Assert.assertFalse(snapshot.showChargeGlyph())
        Assert.assertFalse(snapshot.equalRingDual())
        Assert.assertFalse(snapshot.equalRingDataOnly())
        Assert.assertFalse(snapshot.equalRingVertical())
        Assert.assertFalse(snapshot.equalRingDataCardEnd())
        Assert.assertEquals(14, snapshot.equalRingSingleGap())
        Assert.assertEquals(15, snapshot.equalRingDualGap())
        Assert.assertEquals(
            BatteryNumberPlacement.OUTSIDE,
            snapshot.batteryNumberPlacement()
        )
    }

    @Test
    fun chargeGlyphPreferenceDefaultsOffAndInvalidatesAppearanceWhenEnabled() {
        val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        val disabled = SettingsSnapshot.from(MapValues(values))
        values["show_charge_glyph"] = true
        val enabled = SettingsSnapshot.from(MapValues(values))

        Assert.assertTrue(enabled.showChargeGlyph())
        Assert.assertFalse(disabled.sameAppearanceAs(enabled))
    }

    @Test
    fun fixedBottomOpeningDefaultsOffAtZeroAndNormalizesCustomAngles() {
        val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        values[SettingsSchema.WEIGHT_V2] = 100
        val defaults = SettingsSnapshot.from(MapValues(values))
        Assert.assertFalse(defaults.fixedBottomOpening())
        Assert.assertEquals(0, defaults.fixedBottomOpeningAngleTenths())

        values[SettingsSchema.FIXED_BOTTOM_OPENING] = true
        values[SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS] = 623
        val custom = SettingsSnapshot.from(MapValues(values))
        Assert.assertTrue(custom.fixedBottomOpening())
        Assert.assertEquals(623, custom.fixedBottomOpeningAngleTenths())
        Assert.assertFalse(defaults.sameAppearanceAs(custom))

        values[SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS] = 900
        Assert.assertEquals(
            800,
            SettingsSnapshot.from(MapValues(values)).fixedBottomOpeningAngleTenths()
        )
    }

    @Test
    fun invalidNumericValuesUsePolicyBounds() {
        val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        values.put("size", 999)
        values.put("weight_v2", 1)
        values.put("duo_single_dot_weight", 1)
        values.put("wifi_scale", -10)

        val snapshot: SettingsSnapshot = SettingsSnapshot.Companion.from(MapValues(values))

        Assert.assertEquals(34, snapshot.size().toLong())
        Assert.assertEquals(80, snapshot.weight().toLong())
        Assert.assertEquals(80, snapshot.duoSingleDotWeight().toLong())
        Assert.assertEquals(50, snapshot.wifiScale().toLong())
    }

    @Test
    fun signalWeightDefaultsToTheRingForOldSettingsAndThenVariesIndependently() {
        val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        values[SettingsSchema.WEIGHT_V2] = 145
        val legacy = SettingsSnapshot.from(MapValues(values))
        Assert.assertEquals(145, legacy.signalWeight().toLong())
        Assert.assertEquals(100, legacy.duoSingleDotWeight())

        values[SettingsSchema.SIGNAL_WEIGHT_V2] = 85
        val independent = SettingsSnapshot.from(MapValues(values))
        Assert.assertEquals(145, independent.weight().toLong())
        Assert.assertEquals(85, independent.signalWeight().toLong())
        Assert.assertEquals(100, independent.duoSingleDotWeight())
        Assert.assertFalse(legacy.sameAppearanceAs(independent))

        values[SettingsSchema.DUO_SINGLE_DOT_WEIGHT] = 155
        val bottomDots = SettingsSnapshot.from(MapValues(values))
        Assert.assertEquals(155, bottomDots.duoSingleDotWeight())
        Assert.assertEquals(85, bottomDots.signalWeight())
        Assert.assertEquals(145, bottomDots.weight())
        Assert.assertFalse(independent.sameAppearanceAs(bottomDots))

        values[SettingsSchema.SIGNAL_WEIGHT_V2] = 999
        Assert.assertEquals(180, SettingsSnapshot.from(MapValues(values)).signalWeight().toLong())
    }

    @Test
    fun legacyWeightMigratesWhenV2IsAbsent() {
        val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        values.put("weight", 100)

        val snapshot: SettingsSnapshot = SettingsSnapshot.Companion.from(MapValues(values))

        Assert.assertEquals(AppearanceScale.weightFromLegacy(100).toLong(), snapshot.weight().toLong())
    }

    @Test
    fun singleDualStyleFlagIsSelected() {
        val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        values.put("dual_dots_grouped", true)
        values.put("capsule_dual", true)
        values.put("duo_dual", true)

        val snapshot: SettingsSnapshot = SettingsSnapshot.Companion.from(MapValues(values))

        Assert.assertEquals(DualStyle.DUO, snapshot.dualStyle())
        Assert.assertFalse(snapshot.groupedDots())
        Assert.assertFalse(snapshot.capsuleDual())
        Assert.assertTrue(snapshot.duoDual())
    }

    @Test
    fun equalRingFlagWinsOverOtherStyleFlagsAndHasIndependentDataOnlyMemory() {
        val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        values["dual_dots_grouped"] = true
        values["capsule_dual"] = true
        values["duo_dual"] = true
        values[SettingsSchema.EQUAL_RING_DUAL] = true
        values[SettingsSchema.EQUAL_RING_DATA_ONLY] = true
        val equalRing = SettingsSnapshot.from(MapValues(values))

        Assert.assertEquals(DualStyle.EQUAL_RING, equalRing.dualStyle())
        Assert.assertTrue(equalRing.equalRingDual())
        Assert.assertFalse(equalRing.groupedDots())
        Assert.assertFalse(equalRing.capsuleDual())
        Assert.assertFalse(equalRing.duoDual())
        Assert.assertTrue(equalRing.dataOnly())
        Assert.assertFalse(equalRing.dataOnlyFor(DualStyle.DUO))

        values[SettingsSchema.EQUAL_RING_DATA_ONLY] = false
        val dual = SettingsSnapshot.from(MapValues(values))
        Assert.assertFalse(dual.dataOnly())
        Assert.assertFalse(equalRing.sameAppearanceAs(dual))

        values[SettingsSchema.EQUAL_RING_VERTICAL] = true
        val vertical = SettingsSnapshot.from(MapValues(values))
        Assert.assertTrue(vertical.equalRingVertical())
        Assert.assertFalse(dual.sameAppearanceAs(vertical))

        values[SettingsSchema.EQUAL_RING_DATA_CARD_END] = true
        val dataCardEnd = SettingsSnapshot.from(MapValues(values))
        Assert.assertTrue(dataCardEnd.equalRingDataCardEnd())
        Assert.assertFalse(vertical.sameAppearanceAs(dataCardEnd))

        values[SettingsSchema.EQUAL_RING_SINGLE_GAP] = 20
        val singleGap = SettingsSnapshot.from(MapValues(values))
        Assert.assertEquals(20, singleGap.equalRingSingleGap())
        Assert.assertFalse(dataCardEnd.sameAppearanceAs(singleGap))
        values[SettingsSchema.EQUAL_RING_DUAL_GAP] = 22
        val dualGap = SettingsSnapshot.from(MapValues(values))
        Assert.assertEquals(22, dualGap.equalRingDualGap())
        Assert.assertFalse(singleGap.sameAppearanceAs(dualGap))
    }

    @Test
    fun batteryNumberPlacementDefaultsAndClamps() {
        val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        values.put("battery_number_placement", 1)

        Assert.assertEquals(
            BatteryNumberPlacement.INSIDE,
            SettingsSnapshot.Companion.from(MapValues(values))
                .batteryNumberPlacement()
        )

        values.put("battery_number_placement", -40)
        Assert.assertEquals(
            BatteryNumberPlacement.OUTSIDE,
            SettingsSnapshot.Companion.from(MapValues(values))
                .batteryNumberPlacement()
        )
    }

    @Test
    fun batteryRenderingUsesDuoSizeWhenCapsuleIsActive() {
        val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        values.put("size", 22)
        values.put(
            "style_profile_duo",
            "v1|27|100|95|110|95|110|1|100|140|0"
        )

        val snapshot: SettingsSnapshot = SettingsSnapshot.Companion.from(MapValues(values))

        Assert.assertEquals(22, snapshot.size().toLong())
        Assert.assertEquals(27, snapshot.batterySize().toLong())
    }

    @Test
    fun activeDuoUsesItsCurrentSizeEvenBeforeTheProfileIsSaved() {
        val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        values.put("duo_dual", true)
        values.put("size", 29)
        values.put(
            "style_profile_duo",
            "v1|27|100|95|110|95|110|1|100|140|0"
        )

        val snapshot: SettingsSnapshot = SettingsSnapshot.Companion.from(MapValues(values))

        Assert.assertEquals(29, snapshot.size().toLong())
        Assert.assertEquals(29, snapshot.batterySize().toLong())
    }

    @Test
    fun dataOnlySignalDisplayIsRememberedPerDualStyleAndInvalidatesAppearance() {
        val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        values[SettingsSchema.GROUPED_DOTS] = true
        values[SettingsSchema.CAPSULE_DATA_ONLY] = true
        values[SettingsSchema.DUO_DATA_ONLY] = true
        val grouped = SettingsSnapshot.from(MapValues(values))

        Assert.assertEquals(DualStyle.GROUPED, grouped.dualStyle())
        Assert.assertFalse("Grouped style only has its own data-only flag", grouped.dataOnly())
        Assert.assertTrue(grouped.dataOnlyFor(DualStyle.CAPSULE))
        Assert.assertTrue(grouped.dataOnlyFor(DualStyle.DUO))
        Assert.assertFalse(grouped.dataOnlyFor(DualStyle.LAYERED))

        values[SettingsSchema.CAPSULE_DUAL] = true
        values.remove(SettingsSchema.GROUPED_DOTS)
        val capsule = SettingsSnapshot.from(MapValues(values))
        Assert.assertEquals(DualStyle.CAPSULE, capsule.dualStyle())
        Assert.assertTrue(capsule.dataOnly())

        values[SettingsSchema.CAPSULE_DATA_ONLY] = false
        val dual = SettingsSnapshot.from(MapValues(values))
        Assert.assertFalse(dual.dataOnly())
        Assert.assertTrue("Other styles keep their own remembered choice", dual.dataOnlyFor(DualStyle.DUO))
        Assert.assertFalse(capsule.sameAppearanceAs(dual))
    }

    private class MapValues(private val values: MutableMap<String?, Any?>) : SettingsValues {
        override fun contains(key: String?): Boolean {
            return values.containsKey(key)
        }

        override fun getInt(key: String?, fallback: Int): Int {
            val value = values.get(key)
            return if (value is Int) value else fallback
        }

        override fun getBoolean(key: String?, fallback: Boolean): Boolean {
            val value = values.get(key)
            return if (value is Boolean) value else fallback
        }

        override fun getString(key: String?, fallback: String?): String? {
            val value = values.get(key)
            return if (value is String) value else fallback
        }
    }
}
