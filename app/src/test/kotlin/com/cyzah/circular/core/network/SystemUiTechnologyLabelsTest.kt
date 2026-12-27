package com.cyzah.circular.core.network

import org.junit.Assert
import org.junit.Test

class SystemUiTechnologyLabelsTest {
    @Test
    fun parseKeepsFirstOccurrenceOrderAndDropsBlankEntries() {
        val raw = arrayOf(
            "", "G", "E", "3G", "H", "H+", "4G", "4G+", "", "LTE", "5G", "5G", "5G+", "5GA", "5G"
        )
        Assert.assertEquals(
            listOf("G", "E", "3G", "H", "H+", "4G", "4G+", "LTE", "5G", "5G+", "5GA"),
            SystemUiTechnologyLabels.parse(raw)
        )
    }

    @Test
    fun parseTrimsWhitespaceAndIgnoresNullEntries() {
        val raw = arrayOf<String?>(null, " 5G ", " ", "LTE", "5G", "")
        Assert.assertEquals(
            listOf("5G", "LTE"),
            SystemUiTechnologyLabels.parse(raw)
        )
    }

    @Test
    fun fallbackMatchesTheCurrentHyperOsRuntimeArray() {
        Assert.assertEquals(
            listOf("G", "E", "3G", "H", "H+", "4G", "4G+", "LTE", "5G", "5G+", "5GA"),
            SystemUiTechnologyLabels.fallback()
        )
    }
}