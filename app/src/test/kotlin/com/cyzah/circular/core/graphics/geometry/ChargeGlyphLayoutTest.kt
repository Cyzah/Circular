package com.cyzah.circular.core.graphics.geometry

import org.junit.Assert.assertEquals
import org.junit.Test

class ChargeGlyphLayoutTest {
    @Test
    fun svgGlyphUsesNinetyPercentOfDigitInkAndStaysVerticallyCentered() {
        val digitInkHeight = 20f
        val glyphHeight = ChargeGlyphLayout.glyphHeight(digitInkHeight)

        assertEquals(18f, glyphHeight, 0.001f)
        assertEquals(18f * 9.17f / 14.75f, ChargeGlyphLayout.glyphWidth(glyphHeight), 0.001f)
        assertEquals(20f + 4f + 18f * 9.17f / 14.75f, ChargeGlyphLayout.contentWidth(20f, glyphHeight), 0.001f)
        assertEquals(64f, ChargeGlyphLayout.glyphLeft(40f, 20f, glyphHeight), 0.001f)
        assertEquals(16f, ChargeGlyphLayout.glyphTop(15f, digitInkHeight, glyphHeight, 60f), 0.001f)
    }

    @Test
    fun glyphAloneUsesNinetyPercentOfItsDigitReferenceHeight() {
        val glyphHeight = ChargeGlyphLayout.glyphHeight(20f)
        val width = ChargeGlyphLayout.contentWidth(0f, glyphHeight)

        assertEquals(60f - width / 2f, ChargeGlyphLayout.groupLeft(60f, width), 0.001f)
        assertEquals(60f - width / 2f, ChargeGlyphLayout.glyphLeft(60f - width / 2f, 0f, glyphHeight), 0.001f)
        assertEquals(51f, ChargeGlyphLayout.glyphTop(0f, 0f, glyphHeight, 60f), 0.001f)
        assertEquals(0f, ChargeGlyphLayout.contentWidth(0f, 0f), 0.001f)
    }
}
