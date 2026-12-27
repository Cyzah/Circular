package com.cyzah.circular.domain.settings

import com.cyzah.circular.core.graphics.TechnologyText
import org.junit.Assert
import org.junit.Test

class TechnologyTextMappingTest {
    private val labels = listOf("G", "E", "3G", "H", "H+", "4G", "4G+", "LTE", "5G", "5G+", "5GA")

    @Test
    fun restoreMigratesOnlyMatchingRulesAndIgnoresWildcardAndUnknownKeys() {
        val restored = TechnologyTextMapping.restore(
            "5g=Five;LTE=4G;*=fallback;2G=old;H+=",
            labels
        )
        Assert.assertEquals(mapOf("LTE" to "4G", "5G" to "Five"), restored)
    }

    @Test
    fun restoreKeepsTheFirstMatchingRuleLikeTechnologyTextApply() {
        val restored = TechnologyTextMapping.restore("5G=first;5G=second", labels)
        Assert.assertEquals("first", restored["5G"])
    }

    @Test
    fun serializeDropsLegacyRulesAndEmptyEdits() {
        val spec = TechnologyTextMapping.serialize(
            labels,
            mapOf("5G" to "5G+", "4G" to "  ", "LTE" to "4G", "2G" to "legacy", "*" to "fallback")
        )
        Assert.assertEquals("LTE=4G;5G=5G+", spec)
        val parsed = TechnologyText.parse(spec)
        Assert.assertEquals("4G", parsed.apply("LTE"))
        Assert.assertEquals("5G+", parsed.apply("5G"))
        Assert.assertEquals("G", parsed.apply("G"))
    }

    @Test
    fun serializeRoundTripsCustomTextContainingSeparatorsEqualsAndBackslash() {
        val custom = "A;B,C，D；E=F\nG\\H"
        val spec = TechnologyTextMapping.serialize(labels, mapOf("5G" to custom))
        Assert.assertFalse(spec.contains('\n'))
        val parsed = TechnologyText.parse(spec)
        Assert.assertEquals(custom, parsed.apply("5G"))
        Assert.assertEquals("LTE", parsed.apply("LTE"))
    }
}