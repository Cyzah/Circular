package com.cyzah.circular.domain.settings

import com.cyzah.circular.core.graphics.BatteryHeader
import com.cyzah.circular.domain.settings.StyleSettingsTest.MemoryStore
import java.util.HashMap
import org.junit.Assert
import org.junit.Assert.*
import org.junit.Test

class StyleSettingsTest {
    @Test
    fun unvisitedStylesStartWithZeroContentOffsetsAndDisabledZeroOpening() {
        for (source in DualStyle.entries) for (target in DualStyle.entries) {
            if (source == target) continue
            val store = MemoryStore()
            store.values[SettingsSchema.GROUPED_DOTS] = source == DualStyle.GROUPED
            store.values[SettingsSchema.CAPSULE_DUAL] = source == DualStyle.CAPSULE
            store.values[SettingsSchema.DUO_DUAL] = source == DualStyle.DUO
            store.values[SettingsSchema.EQUAL_RING_DUAL] = source == DualStyle.EQUAL_RING
            store.values[SettingsSchema.STACKED_RING_DUAL] = source == DualStyle.STACKED_RING
            store.values[SettingsSchema.TOP_CONTENT_OFFSET_X_HALF_PX] = 13
            store.values[SettingsSchema.BOTTOM_CONTENT_OFFSET_Y_HALF_PX] = -7
            store.values[SettingsSchema.FIXED_BOTTOM_OPENING] = true
            store.values[SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS] = 623

            Assert.assertTrue(StyleSettings(store).select(target, true))

            val actual = SettingsSnapshot.from(store)
            Assert.assertEquals("$source -> $target", ContentOffsets.DEFAULT, actual.contentOffsets())
            Assert.assertFalse("$source -> $target", actual.fixedBottomOpening())
            Assert.assertEquals("$source -> $target", 0, actual.fixedBottomOpeningAngleTenths())
        }
    }

    @Test
    fun eachStyleRestoresTheWholeContentPositionPageAfterRestart() {
        val store = MemoryStore()
        for ((index, style) in DualStyle.entries.withIndex()) {
            StyleSettings(store).select(style, true)
            store.values[SettingsSchema.TOP_CONTENT_OFFSET_X_HALF_PX] = index + 1
            store.values[SettingsSchema.BOTTOM_CONTENT_OFFSET_Y_HALF_PX] = -index - 1
            store.values[SettingsSchema.FIXED_BOTTOM_OPENING] = index % 2 == 0
            store.values[SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS] = 100 + index
        }
        for ((index, style) in DualStyle.entries.withIndex()) {
            StyleSettings(store).select(style, true)
            val actual = SettingsSnapshot.from(store)
            Assert.assertEquals(style.name, index + 1, actual.contentOffsets().topX)
            Assert.assertEquals(style.name, -index - 1, actual.contentOffsets().bottomY)
            Assert.assertEquals(style.name, index % 2 == 0, actual.fixedBottomOpening())
            Assert.assertEquals(style.name, 100 + index, actual.fixedBottomOpeningAngleTenths())
        }
    }

    @Test
    fun oldArchivesDoNotInheritAnotherStylesFixedOpening() {
        val store = MemoryStore()
        store.values[SettingsSchema.FIXED_BOTTOM_OPENING] = true
        store.values[SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS] = 623
        store.values["style_profile_grouped"] =
            "v4|24|100|100|100|100|100|0|100|100|0|1|2|3|4|5|6|125"

        Assert.assertTrue(StyleSettings(store).select(DualStyle.GROUPED, true))

        val actual = SettingsSnapshot.from(store)
        Assert.assertEquals(ContentOffsets(1, 2, 3, 4, 5, 6), actual.contentOffsets())
        Assert.assertEquals(125, actual.signalWeight())
        Assert.assertFalse(actual.fixedBottomOpening())
        Assert.assertEquals(0, actual.fixedBottomOpeningAngleTenths())
    }

    @Test
    fun unavailableSimSavesLatestGroupedAppearanceAndRestoresLayered() {
        for (style in arrayOf<DualStyle>(DualStyle.GROUPED)) {
            val store = MemoryStore()
            val settings = StyleSettings(store)
            store.values.put("size", 21)
            store.values.put("weight_v2", 125)
            store.values.put("wifi_scale", 105)
            val layered = settings.currentProfile()
            Assert.assertTrue(settings.select(style, true))
            store.values.put("size", 28)
            store.values.put("weight_v2", 165)
            store.values.put("wifi_scale", 135)
            store.values.put("percent_weight_v2", 150)
            val edited = settings.currentProfile()

            val writes = store.writes
            Assert.assertTrue(settings.ensureAvailable(false))
            Assert.assertEquals((writes + 1).toLong(), store.writes.toLong())
            Assert.assertEquals(DualStyle.LAYERED, settings.selected())
            Assert.assertTrue(layered.sameAs(settings.currentProfile()))
            Assert.assertTrue(
                edited.sameAs(
                    StyleProfile.Companion.decode(
                        store.getString(
                            StyleSettings.Companion.profileKey(style), ""
                        )
                    )
                )
            )

            Assert.assertFalse(settings.select(style, false))
            Assert.assertEquals((writes + 1).toLong(), store.writes.toLong())
            Assert.assertTrue(settings.select(style, true))
            Assert.assertTrue(edited.sameAs(settings.currentProfile()))
            Assert.assertTrue(settings.select(DualStyle.LAYERED, true))
            Assert.assertTrue(layered.sameAs(settings.currentProfile()))
        }
    }

    @Test
    fun singleSimCanSelectCapsuleAndDuoProfilesWithoutDuoSwap() {
        val store = MemoryStore()
        val settings = StyleSettings(store)

        Assert.assertTrue(settings.select(DualStyle.CAPSULE, false))
        Assert.assertEquals(DualStyle.CAPSULE, settings.selected())
        Assert.assertEquals(22, settings.currentProfile().size.toLong())
        store.values[SettingsSchema.SWAP_CONTENTS] = true
        Assert.assertTrue(settings.select(DualStyle.DUO, false))
        Assert.assertEquals(DualStyle.DUO, settings.selected())
        Assert.assertEquals(26, settings.currentProfile().size.toLong())
        Assert.assertFalse(settings.currentProfile().swapContents)
        Assert.assertFalse(DualStyle.DUO.allowsSwapContents())
        val writes = store.writes
        Assert.assertFalse(settings.ensureAvailable(false))
        Assert.assertEquals(writes, store.writes)
        Assert.assertEquals(DualStyle.DUO, settings.selected())
    }

    @Test
    fun missingOrMalformedArchivesKeepExistingDefaultsAndSourceFallback() {
        val store = MemoryStore()
        val settings = StyleSettings(store)
        Assert.assertTrue(settings.select(DualStyle.CAPSULE, true))
        Assert.assertTrue(StyleProfile.Companion.defaults(DualStyle.CAPSULE)!!.sameAs(settings.currentProfile()))
        store.values.put("style_profile_duo", "bad archive")
        Assert.assertTrue(settings.select(DualStyle.DUO, true))
        val duo: StyleProfile? = StyleProfile.Companion.defaults(DualStyle.DUO)
        Assert.assertTrue(duo!!.sameAs(settings.currentProfile()))
        Assert.assertTrue(settings.select(DualStyle.GROUPED, true))
        Assert.assertTrue(duo.sameAs(settings.currentProfile()))
        Assert.assertFalse(settings.select(DualStyle.GROUPED, true))
    }

    @Test
    fun transitionNormalizesOnlySizeAndDuoSwapAndWritesLegacyAliases() {
        val store = MemoryStore()
        val settings = StyleSettings(store)
        val archived = StyleProfile(
            60, 135, 120, 110, 115, 130,
            true, 80, 145, true
        )
        store.values.put("style_profile_duo", archived.encode())
        Assert.assertTrue(settings.select(DualStyle.DUO, true))
        val actual = settings.currentProfile()
        Assert.assertEquals(34, actual.size.toLong())
        Assert.assertFalse(actual.swapContents)
        Assert.assertEquals(135, actual.weight.toLong())
        Assert.assertEquals(115, actual.technologyScale.toLong())
        Assert.assertEquals(AppearanceScale.weightToLegacy(135).toLong(), store.getInt("weight", -1).toLong())
        Assert.assertEquals(AppearanceScale.sizeToLegacy(115).toLong(), store.getInt("technology_scale", -1).toLong())
        Assert.assertEquals(
            AppearanceScale.weightToLegacy(130).toLong(),
            store.getInt("technology_weight", -1).toLong()
        )
        Assert.assertEquals(BatteryHeader.weightToLegacy(145).toLong(), store.getInt("percent_weight", -1).toLong())
        Assert.assertEquals(1, store.writes.toLong())
    }

    @Test
    fun sourceProfileUsesExistingProviderConversionRules() {
        val store = MemoryStore()
        store.values.put("weight", 125)
        store.values.put("percent_scale", 140)
        store.values.put("percent_weight", 120)
        val actual = StyleSettings(store).currentProfile()
        Assert.assertEquals(100, actual.weight.toLong())
        Assert.assertEquals(125, actual.wifiWeight.toLong())
        Assert.assertEquals(100, actual.technologyScale.toLong())
        Assert.assertEquals(100, actual.technologyWeight.toLong())
        Assert.assertEquals(BatteryHeader.fromLegacy(140).toLong(), actual.percentScale.toLong())
        Assert.assertEquals(BatteryHeader.weightFromLegacy(120).toLong(), actual.percentWeight.toLong())
    }

    @Test
    fun profilesArchiveIndependentSignalWeightAndMigrateOldSharedValues() {
        val legacy = StyleProfile.decode("v3|27|135|120|110|110|110|0|80|145|0|0|0|0|0|0|0")!!
        Assert.assertEquals(135, legacy.signalWeight.toLong())
        Assert.assertEquals(100, legacy.duoSingleDotWeight)
        val previous = StyleProfile.decode("v5|27|135|120|110|110|110|0|80|145|0|0|0|0|0|0|0|85|1|623")!!
        Assert.assertEquals(85, previous.signalWeight)
        Assert.assertTrue(previous.fixedBottomOpening)
        Assert.assertEquals(623, previous.fixedBottomOpeningAngleTenths)
        Assert.assertEquals(100, previous.duoSingleDotWeight)

        val profile = StyleProfile(
            27, 135, 120, 110, 110, 110, false, 80, 145, false,
            ContentOffsets.DEFAULT, 85, duoSingleDotWeight = 150
        )
        val restored = StyleProfile.decode(profile.encode())!!
        Assert.assertTrue(profile.sameAs(restored))
        Assert.assertEquals(85, restored.signalWeight.toLong())
        Assert.assertEquals(150, restored.duoSingleDotWeight)
    }

    @Test
    fun styleSwitchesSaveAndRestoreSignalWeight() {
        val store = MemoryStore()
        val settings = StyleSettings(store)
        Assert.assertTrue(settings.select(DualStyle.DUO, true))
        store.values[SettingsSchema.SIGNAL_WEIGHT_V2] = 155
        store.values[SettingsSchema.DUO_SINGLE_DOT_WEIGHT] = 85
        Assert.assertTrue(settings.select(DualStyle.LAYERED, true))
        Assert.assertTrue(settings.select(DualStyle.DUO, true))

        Assert.assertEquals(155, settings.currentProfile().signalWeight.toLong())
        Assert.assertEquals(85, settings.currentProfile().duoSingleDotWeight)
    }

    @Test
    fun initializationRepairsCurrentConstraintsWithoutOverwritingArchives() {
        for (dualSim in booleanArrayOf(false, true)) {
            val store = MemoryStore()
            store.values.put("duo_dual", true)
            store.values.put("size", 12)
            store.values.put("swap_contents", true)
            store.values.put("style_profile_duo", "untouched")
            val settings = StyleSettings(store)
            Assert.assertTrue(settings.initialize(dualSim))
            Assert.assertEquals(DualStyle.DUO, settings.selected())
            Assert.assertEquals(18, store.getInt("size", 0).toLong())
            Assert.assertFalse(store.getBoolean("swap_contents", true))
            Assert.assertEquals("untouched", store.getString("style_profile_duo", ""))
            Assert.assertFalse(settings.initialize(dualSim))
        }
    }

    class MemoryStore : StyleSettings.Store {
        @JvmField val values: MutableMap<String?, Any?> = HashMap<String?, Any?>()
        @JvmField var writes: Int = 0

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

        override fun edit(): StyleSettings.Editor {
            return object : StyleSettings.Editor {
                private val pending: MutableMap<String?, Any?> = HashMap<String?, Any?>()
                override fun putInt(key: String?, value: Int): StyleSettings.Editor {
                    pending.put(key, value)
                    return this
                }

                override fun putBoolean(key: String?, value: Boolean): StyleSettings.Editor {
                    pending.put(key, value)
                    return this
                }

                override fun putString(key: String?, value: String?): StyleSettings.Editor {
                    pending.put(key, value)
                    return this
                }

                override fun apply() {
                    values.putAll(pending)
                    writes++
                }
            }
        }
    }
}
