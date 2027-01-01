package com.cyzah.circular.domain.settings

import org.junit.Assert
import org.junit.Test

class DualStyleAvailabilityTest {
    @Test
    fun singleSimAllowsDefaultRingSingleCapsuleAndDuo() {
        Assert.assertTrue(DualStyleAvailability.allows(DualStyle.LAYERED, false))
        Assert.assertFalse(DualStyleAvailability.allows(DualStyle.GROUPED, false))
        Assert.assertTrue(DualStyleAvailability.allows(DualStyle.CAPSULE, false))
        Assert.assertTrue(DualStyleAvailability.allows(DualStyle.DUO, false))
        Assert.assertTrue(DualStyleAvailability.allows(DualStyle.EQUAL_RING, false))
    }

    @Test
    fun restoredSingleSimKeepsDuoAndFallsBackOnlyForGrouped() {
        Assert.assertTrue(
            DualStyleAvailability.fallback(DualStyle.CAPSULE, false)
                    == DualStyle.CAPSULE
        )
        Assert.assertTrue(
            DualStyleAvailability.fallback(DualStyle.DUO, false)
                    == DualStyle.DUO
        )
        Assert.assertTrue(
            DualStyleAvailability.fallback(DualStyle.GROUPED, false)
                    == DualStyle.LAYERED
        )
        Assert.assertTrue(
            DualStyleAvailability.fallback(DualStyle.DUO, true)
                    == DualStyle.DUO
        )
        Assert.assertEquals(DualStyle.EQUAL_RING, DualStyleAvailability.fallback(DualStyle.EQUAL_RING, false))
        Assert.assertEquals(DualStyle.EQUAL_RING, DualStyleAvailability.fallback(DualStyle.EQUAL_RING, true))
    }

    @Test
    fun singleSimDisablesOnlyGroupedChoice() {
        val enabled = DualStyleAvailability.enabledOptions(false)

        Assert.assertTrue(enabled[DualStyle.LAYERED.ordinal])
        Assert.assertFalse(enabled[DualStyle.GROUPED.ordinal])
        Assert.assertTrue(enabled[DualStyle.CAPSULE.ordinal])
        Assert.assertTrue(enabled[DualStyle.DUO.ordinal])
        Assert.assertTrue(enabled[DualStyle.EQUAL_RING.ordinal])
    }
}
