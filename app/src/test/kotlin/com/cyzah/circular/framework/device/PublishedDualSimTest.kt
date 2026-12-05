package com.cyzah.circular.framework.device

import org.junit.Assert.assertEquals
import org.junit.Test

class PublishedDualSimTest {
    @Test
    fun unknownValueDoesNotBecomeSingleOrDual() {
        assertEquals(null, PublishedDualSim.decode(PublishedDualSim.UNKNOWN))
    }

    @Test
    fun publishedValuesRoundTrip() {
        assertEquals(false, PublishedDualSim.decode(PublishedDualSim.encode(false)))
        assertEquals(true, PublishedDualSim.decode(PublishedDualSim.encode(true)))
    }

    @Test
    fun invalidValuesAreUnknown() {
        assertEquals(null, PublishedDualSim.decode(2))
    }
}
