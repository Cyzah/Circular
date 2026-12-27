package com.cyzah.circular.domain.settings

import org.junit.Assert
import org.junit.Test

class TechnologyEditLayoutTest {
    @Test
    fun columnsAdaptToAvailableWidth() {
        Assert.assertEquals(1, TechnologyEditLayout.columns(0f))
        Assert.assertEquals(1, TechnologyEditLayout.columns(Float.NaN))
        Assert.assertEquals(1, TechnologyEditLayout.columns(112f))
        Assert.assertEquals(2, TechnologyEditLayout.columns(336f))
        Assert.assertEquals(3, TechnologyEditLayout.columns(361f))
        Assert.assertEquals(5, TechnologyEditLayout.columns(616f))
    }
}