package com.cyzah.circular.domain.settings

import com.cyzah.circular.domain.settings.SettingsRowSerializerTest
import com.cyzah.circular.domain.settings.SettingsRowSerializerTest.CursorValues
import java.util.HashMap
import org.junit.Assert
import org.junit.Test

class SettingsRowSerializerTest {
    @Test
    fun fixedBottomOpeningSettingsRoundTripThroughProviderAndSnapshot() {
        val preferences = distinctPreferences()
        preferences[SettingsSchema.FIXED_BOTTOM_OPENING] = true
        preferences[SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS] = 623

        val wire = CursorValues(SettingsRowSerializer.create(MapValues(preferences))!!)
        val snapshot = SettingsSnapshot.from(wire)

        Assert.assertTrue(wire.getBoolean(SettingsSchema.FIXED_BOTTOM_OPENING, false))
        Assert.assertEquals(623, wire.getInt(SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS, -1))
        Assert.assertTrue(snapshot.fixedBottomOpening())
        Assert.assertEquals(623, snapshot.fixedBottomOpeningAngleTenths())
    }

    @Test
    fun absentPreferencesKeepProviderDefaultsAndCompatibilityColumns() {
        Assert.assertArrayEquals(
            arrayOf<Any>(
                0, 24, 1, 120, 1, 1, "", 20, 0, 100, 120, 130, 0, 100,
                -0xff6000, -0xd9da, -0x5b00, -0xd07f13, 130, 0, 100, 100,
                120, 100, 100, 100, 0, 1, 0, 0, 0, "", 2, "", 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, "default", 0, 0, 0, 100, 100, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 14, 15, 0, 0
            ), SettingsRowSerializer.create(MapValues(HashMap<String?, Any?>()))
        )
    }

    @Test
    fun distinctPreferencesProduceTheLegacyCompatibleWireRow() {
        val row = SettingsRowSerializer.create(MapValues(distinctPreferences()))!!

        // Literal wire contract catches swaps of same-type columns and legacy conversion drift.
        Assert.assertArrayEquals(
            arrayOf<Any>(
                2, 23, 0, 138, 0, 0, "request-37", 31, 1, 85, 114, 137, 0, 105,
                -0xddccbc, -0xaa9989, -0x776656, -0x443323, 180, 1, 145, 125,
                162, 115, 95, 135, 1, 0, 1, 0, 0, "LTE=4G;5G=5G+", 1,
                "v1|27|100|95|110|95|110|1|100|140|0", 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, "default", 1, 0, 0, 165, 150, 0, 0, 0, 0, 1,
                0, 0, 0, 0, 14, 15, 0, 0
            ), row
        )
    }

    @Test
    fun equalRingFlagsRoundTripThroughProviderAndSnapshot() {
        val preferences = distinctPreferences()
        preferences[SettingsSchema.GROUPED_DOTS] = false
        preferences[SettingsSchema.CAPSULE_DUAL] = false
        preferences[SettingsSchema.DUO_DUAL] = false
        preferences[SettingsSchema.EQUAL_RING_DUAL] = true
        preferences[SettingsSchema.EQUAL_RING_DATA_ONLY] = true
        preferences[SettingsSchema.EQUAL_RING_VERTICAL] = true
        preferences[SettingsSchema.EQUAL_RING_DATA_CARD_END] = true
        preferences[SettingsSchema.EQUAL_RING_SINGLE_GAP] = 20
        preferences[SettingsSchema.EQUAL_RING_DUAL_GAP] = 22
        val wire = CursorValues(SettingsRowSerializer.create(MapValues(preferences))!!)
        val snapshot = SettingsSnapshot.from(wire)

        Assert.assertTrue(wire.getBoolean(SettingsSchema.EQUAL_RING_DUAL, false))
        Assert.assertTrue(wire.getBoolean(SettingsSchema.EQUAL_RING_DATA_ONLY, false))
        Assert.assertTrue(wire.getBoolean(SettingsSchema.EQUAL_RING_VERTICAL, false))
        Assert.assertTrue(wire.getBoolean(SettingsSchema.EQUAL_RING_DATA_CARD_END, false))
        Assert.assertEquals(DualStyle.EQUAL_RING, snapshot.dualStyle())
        Assert.assertTrue(snapshot.equalRingDual())
        Assert.assertTrue(snapshot.equalRingDataOnly())
        Assert.assertTrue(snapshot.equalRingVertical())
        Assert.assertTrue(snapshot.equalRingDataCardEnd())
        Assert.assertEquals(20, snapshot.equalRingSingleGap())
        Assert.assertEquals(22, snapshot.equalRingDualGap())
        Assert.assertTrue(snapshot.dataOnly())
    }

    @Test
    fun customFontSelectionSurvivesProviderAndStartupCacheRoundTrips() {
        val preferences = distinctPreferences()
        val selection = "custom:${"a".repeat(32)}"
        preferences["status_font_source"] = selection
        val wire = CursorValues(SettingsRowSerializer.create(MapValues(preferences))!!)
        val cache = com.cyzah.circular.data.settings.StartupAppearanceCodec
        val record = cache.appearance(wire, 1, true)

        Assert.assertEquals(selection, SettingsSnapshot.from(wire).statusFont().encode())
        Assert.assertEquals(selection, SettingsSnapshot.from(
            requireNotNull(cache.restoreAppearance(record, 1))
        ).statusFont().encode())
        Assert.assertEquals(150, SettingsSnapshot.from(
            requireNotNull(cache.restoreAppearance(record, 1))
        ).duoSingleDotWeight())
    }

    @Test
    fun serializedPreferencesRoundTripIntoTheRuntimeSnapshot() {
        val snapshot: SettingsSnapshot = SettingsSnapshot.Companion.from(
            CursorValues(
                SettingsRowSerializer.create(MapValues(distinctPreferences()))!!
            )
        )

        Assert.assertEquals(2, snapshot.mode().toLong())
        Assert.assertEquals(23, snapshot.size().toLong())
        Assert.assertEquals(27, snapshot.batterySize().toLong())
        Assert.assertFalse(snapshot.coloured())
        Assert.assertEquals(115, snapshot.weight().toLong())
        Assert.assertEquals(165, snapshot.signalWeight().toLong())
        Assert.assertEquals(150, snapshot.duoSingleDotWeight().toLong())
        Assert.assertEquals(125, snapshot.wifiWeight().toLong())
        Assert.assertEquals(135, snapshot.technologyWeight().toLong())
        Assert.assertEquals(85, snapshot.wifiScale().toLong())
        Assert.assertEquals(95, snapshot.technologyScale().toLong())
        Assert.assertEquals(105, snapshot.percentScale().toLong())
        Assert.assertEquals(145, snapshot.percentWeight().toLong())
        Assert.assertTrue(snapshot.swapContents())
        Assert.assertTrue(snapshot.keepMergedShade())
        Assert.assertFalse(snapshot.stackedShade())
        Assert.assertEquals(DualStyle.GROUPED, snapshot.dualStyle())
        Assert.assertTrue(snapshot.groupedDots())
        Assert.assertFalse(snapshot.duoDual())
        Assert.assertFalse(snapshot.capsuleDual())
        Assert.assertFalse(snapshot.dataOnly())
        Assert.assertFalse(snapshot.dataOnlyFor(DualStyle.GROUPED))
        Assert.assertFalse(snapshot.dataOnlyFor(DualStyle.CAPSULE))
        Assert.assertTrue(snapshot.dataOnlyFor(DualStyle.DUO))
        Assert.assertFalse(snapshot.dataOnlyFor(DualStyle.EQUAL_RING))
        Assert.assertFalse(snapshot.dataOnlyFor(DualStyle.LAYERED))
        Assert.assertEquals(-0xddccbc, snapshot.chargeColor().toLong())
        Assert.assertEquals(-0xaa9989, snapshot.lowColor().toLong())
        Assert.assertEquals(-0x776656, snapshot.saverColor().toLong())
        Assert.assertEquals(-0x443323, snapshot.performanceColor().toLong())
        Assert.assertEquals(31, snapshot.lowBatteryThreshold().toLong())
        Assert.assertTrue(snapshot.showPercent())
        Assert.assertTrue(snapshot.showChargeGlyph())
        Assert.assertFalse(snapshot.lockscreen())
        Assert.assertFalse(snapshot.aod())
        Assert.assertEquals("request-37", snapshot.diagnosticRequest())
        Assert.assertEquals("LTE=4G;5G=5G+", snapshot.technologyText())
        Assert.assertEquals(BatteryNumberPlacement.INSIDE, snapshot.batteryNumberPlacement())
    }

    @Test
    fun legacyOnlyPercentSettingsAndWifiFallbackRetainProviderConversions() {
        val preferences: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        preferences.put("weight", 144)
        preferences.put("percent_scale", 117)
        preferences.put("percent_weight", 143)

        val wire = CursorValues(SettingsRowSerializer.create(MapValues(preferences))!!)
        val snapshot: SettingsSnapshot = SettingsSnapshot.Companion.from(wire)

        Assert.assertEquals(100, snapshot.weight().toLong())
        Assert.assertEquals(144, snapshot.wifiWeight().toLong())
        Assert.assertEquals(100, snapshot.technologyScale().toLong())
        Assert.assertEquals(100, snapshot.technologyWeight().toLong())
        Assert.assertEquals(90, snapshot.percentScale().toLong())
        Assert.assertEquals(110, snapshot.percentWeight().toLong())
        Assert.assertEquals(117, wire.getInt("percent_scale", -1).toLong())
        Assert.assertEquals(143, wire.getInt("percent_weight", -1).toLong())
        Assert.assertEquals(0, wire.getInt("percent_weight_link", -1).toLong())
    }

    @Test
    fun rawFlagsAndDiagnosticTokenRemainWireValuesBeforeSnapshotNormalization() {
        val preferences: MutableMap<String?, Any?> = distinctPreferences()
        preferences.put("duo_dual", true)
        preferences.put("capsule_dual", true)
        val token = String(CharArray(129)).replace('\u0000', 'x')
        preferences.put("diagnostic_request", token)
        val wire = CursorValues(SettingsRowSerializer.create(MapValues(preferences))!!)

        Assert.assertTrue(wire.getBoolean("dual_dots_grouped", false))
        Assert.assertTrue(wire.getBoolean("duo_dual", false))
        Assert.assertTrue(wire.getBoolean("capsule_dual", false))
        Assert.assertEquals(token, wire.getString("diagnostic_request", ""))
        val snapshot: SettingsSnapshot = SettingsSnapshot.Companion.from(wire)
        Assert.assertEquals(DualStyle.DUO, snapshot.dualStyle())
        Assert.assertEquals(23, snapshot.batterySize().toLong())
        Assert.assertEquals("", snapshot.diagnosticRequest())
    }

    @Test
    fun invalidPreferencesAreClampedAtTheWireBoundary() {
        val preferences: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        preferences.put("mode", -1)
        preferences.put("size", 1000)
        preferences.put("weight_v2", 1)
        preferences.put("duo_single_dot_weight", 1000)
        preferences.put("wifi_weight", 1000)
        preferences.put("wifi_scale", -1)
        preferences.put("technology_scale_v2", 1000)
        preferences.put("technology_weight_v2", 1)
        preferences.put("percent_scale_v2", 1000)
        preferences.put("percent_weight_v2", -1)
        preferences.put("low_battery_threshold", 0)
        preferences.put("battery_number_placement", 42)
        preferences.put(SettingsSchema.EQUAL_RING_SINGLE_GAP, 0)
        preferences.put(SettingsSchema.EQUAL_RING_DUAL_GAP, 100)
        val wire = CursorValues(SettingsRowSerializer.create(MapValues(preferences))!!)

        Assert.assertEquals(0, wire.getInt("mode", -1).toLong())
        Assert.assertEquals(34, wire.getInt("size", -1).toLong())
        Assert.assertEquals(80, wire.getInt("weight_v2", -1).toLong())
        Assert.assertEquals(80, wire.getInt(SettingsSchema.SIGNAL_WEIGHT_V2, -1).toLong())
        Assert.assertEquals(180, wire.getInt("duo_single_dot_weight", -1).toLong())
        Assert.assertEquals(180, wire.getInt("wifi_weight", -1).toLong())
        Assert.assertEquals(50, wire.getInt("wifi_scale", -1).toLong())
        Assert.assertEquals(150, wire.getInt("technology_scale_v2", -1).toLong())
        Assert.assertEquals(80, wire.getInt("technology_weight_v2", -1).toLong())
        Assert.assertEquals(160, wire.getInt("percent_scale_v2", -1).toLong())
        Assert.assertEquals(50, wire.getInt("percent_weight_v2", -1).toLong())
        Assert.assertEquals(1, wire.getInt("low_battery_threshold", -1).toLong())
        Assert.assertEquals(2, wire.getInt("battery_number_placement", -1).toLong())
        Assert.assertEquals(8, wire.getInt(SettingsSchema.EQUAL_RING_SINGLE_GAP, -1).toLong())
        Assert.assertEquals(30, wire.getInt(SettingsSchema.EQUAL_RING_DUAL_GAP, -1).toLong())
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

    /** Models the cursor boundary: booleans arrive as integers, not preference booleans.  */
    private class CursorValues(row: Array<Any?>) : SettingsValues {
        private val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()

        init {
            for (i in SettingsSchema.CURSOR_COLUMNS.indices) {
                values.put(SettingsSchema.CURSOR_COLUMNS[i], row[i])
            }
        }

        override fun contains(key: String?): Boolean {
            return values.containsKey(key)
        }

        override fun getInt(key: String?, fallback: Int): Int {
            val value = values.get(key)
            return if (value == null) fallback else value as Int
        }

        override fun getBoolean(key: String?, fallback: Boolean): Boolean {
            val value = values.get(key)
            return if (value == null) fallback else value as Int != 0
        }

        override fun getString(key: String?, fallback: String?): String? {
            val value = values.get(key)
            return if (value == null) fallback else value as String
        }
    }

    companion object {
        private fun distinctPreferences(): MutableMap<String?, Any?> {
            val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
            values.put("mode", 1)
            values.put("size", 23)
            values.put("colour", false)
            values.put("weight", 171)
            values.put("weight_v2", 115)
            values.put("signal_weight_v2", 165)
            values.put("duo_single_dot_weight", 150)
            values.put("wifi_weight", 125)
            values.put("technology_weight", 177)
            values.put("technology_weight_v2", 135)
            values.put("wifi_scale", 85)
            values.put("technology_scale", 149)
            values.put("technology_scale_v2", 95)
            values.put("percent_scale", 70)
            values.put("percent_scale_v2", 105)
            values.put("percent_weight", 55)
            values.put("percent_weight_v2", 145)
            values.put("swap_contents", true)
            values.put("keep_merged_shade", true)
            values.put("stacked_shade", false)
            values.put("dual_dots_grouped", true)
            values.put("duo_dual", false)
            values.put("capsule_dual", false)
            values.put("charge_color", 0x11223344)
            values.put("low_color", 0x22556677)
            values.put("saver_color", 0x338899AA)
            values.put("performance_color", 0x44BBCCDD)
            values.put("low_battery_threshold", 31)
            values.put("show_percent", true)
            values.put("show_charge_glyph", true)
            values.put("lockscreen", false)
            values.put("aod", false)
            values.put("diagnostic_request", "request-37")
            values.put("technology_text", " LTE=4G;5G=5G+ ")
            values.put("battery_number_placement", 1)
            values.put("style_profile_duo", "v1|27|100|95|110|95|110|1|100|140|0")
            values.put("duo_data_only", true)
            return values
        }
    }
}
