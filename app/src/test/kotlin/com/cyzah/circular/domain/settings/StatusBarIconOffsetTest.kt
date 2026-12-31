package com.cyzah.circular.domain.settings

import java.util.HashMap
import org.junit.Assert
import org.junit.Test

class StatusBarIconOffsetTest {
    @Test
    fun offsetsClampAndConvertHalfSteps() {
        val defaults = StatusBarIconOffset.DEFAULT
        Assert.assertEquals(0, defaults.xHalfPx)
        Assert.assertEquals(0, defaults.yHalfPx)
        Assert.assertEquals(0f, defaults.xPx(), 0f)
        Assert.assertEquals(0f, defaults.yPx(), 0f)

        val clamped = StatusBarIconOffset(Int.MIN_VALUE, Int.MAX_VALUE)
        Assert.assertEquals(StatusBarIconOffset.MIN_HALF_STEPS, clamped.xHalfPx)
        Assert.assertEquals(StatusBarIconOffset.MAX_HALF_STEPS, clamped.yHalfPx)
        Assert.assertEquals(-24f, clamped.xPx(), 0f)
        Assert.assertEquals(24f, clamped.yPx(), 0f)
        Assert.assertEquals(-0.5f, StatusBarIconOffset(-1, 1).xPx(), 0f)
        Assert.assertEquals(0.5f, StatusBarIconOffset(-1, 1).yPx(), 0f)
        Assert.assertEquals(StatusBarIconOffset(-1, 1), StatusBarIconOffset(-1, 1))
        Assert.assertEquals(StatusBarIconOffset(-1, 1).hashCode(), StatusBarIconOffset(-1, 1).hashCode())
    }

    @Test
    fun reservedWidthDeltaKeepsTheLeftGapWithoutOverlap() {
        // LTR: shifting left grows the reserve; shifting away never shrinks it.
        Assert.assertEquals(1, StatusBarIconOffset.reservedWidthDelta(-1, false))
        Assert.assertEquals(1, StatusBarIconOffset.reservedWidthDelta(-2, false))
        Assert.assertEquals(2, StatusBarIconOffset.reservedWidthDelta(-3, false))
        Assert.assertEquals(24, StatusBarIconOffset.reservedWidthDelta(-48, false))
        Assert.assertEquals(0, StatusBarIconOffset.reservedWidthDelta(0, false))
        Assert.assertEquals(0, StatusBarIconOffset.reservedWidthDelta(1, false))
        Assert.assertEquals(0, StatusBarIconOffset.reservedWidthDelta(2, false))
        Assert.assertEquals(0, StatusBarIconOffset.reservedWidthDelta(3, false))
        Assert.assertEquals(0, StatusBarIconOffset.reservedWidthDelta(48, false))
        // RTL mirrors the reserve to the right edge with ceil rounding for positive shifts.
        Assert.assertEquals(0, StatusBarIconOffset.reservedWidthDelta(0, true))
        Assert.assertEquals(1, StatusBarIconOffset.reservedWidthDelta(1, true))
        Assert.assertEquals(1, StatusBarIconOffset.reservedWidthDelta(2, true))
        Assert.assertEquals(2, StatusBarIconOffset.reservedWidthDelta(3, true))
        Assert.assertEquals(24, StatusBarIconOffset.reservedWidthDelta(48, true))
        Assert.assertEquals(0, StatusBarIconOffset.reservedWidthDelta(-1, true))
        Assert.assertEquals(0, StatusBarIconOffset.reservedWidthDelta(-2, true))
        Assert.assertEquals(0, StatusBarIconOffset.reservedWidthDelta(-48, true))
    }

    @Test
    fun snapshotReadsClampsAndInvalidatesAppearanceOnlyForItsOwnValues() {
        val values = HashMap<String?, Any?>()
        val empty = SettingsSnapshot.from(MapValues(values))
        Assert.assertEquals(StatusBarIconOffset.DEFAULT, empty.statusBarIconOffset())
        values[SettingsSchema.STATUS_BAR_ICON_OFFSET_X_HALF_PX] = 99
        values[SettingsSchema.STATUS_BAR_ICON_OFFSET_Y_HALF_PX] = -99
        val clamped = SettingsSnapshot.from(MapValues(values))
        Assert.assertEquals(StatusBarIconOffset(48, -48), clamped.statusBarIconOffset())
        Assert.assertFalse(empty.sameAppearanceAs(clamped))
        val same = SettingsSnapshot.from(MapValues(values))
        Assert.assertTrue(clamped.sameAppearanceAs(same))
        values[SettingsSchema.STATUS_BAR_ICON_OFFSET_X_HALF_PX] = 12
        Assert.assertFalse(same.sameAppearanceAs(SettingsSnapshot.from(MapValues(values))))
    }

    @Test
    fun expandedProfileDropsTheStatusBarOffset() {
        val values = HashMap<String?, Any?>()
        values[SettingsSchema.STATUS_BAR_ICON_OFFSET_X_HALF_PX] = 18
        values[SettingsSchema.STATUS_BAR_ICON_OFFSET_Y_HALF_PX] = -9
        val appearance = AppearanceSettings.from(SettingsSnapshot.from(MapValues(values)))
        Assert.assertEquals(StatusBarIconOffset(18, -9), appearance.statusBarIconOffset())
        Assert.assertEquals(StatusBarIconOffset.DEFAULT, appearance.controlCenter().statusBarIconOffset())
    }

    private class MapValues(private val map: Map<String?, Any?>) : SettingsValues {
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun getInt(key: String?, fallback: Int): Int = (map[key] as? Int) ?: fallback
        override fun getBoolean(key: String?, fallback: Boolean): Boolean = (map[key] as? Boolean) ?: fallback
        override fun getString(key: String?, fallback: String?): String? = (map[key] as? String) ?: fallback
    }
}
