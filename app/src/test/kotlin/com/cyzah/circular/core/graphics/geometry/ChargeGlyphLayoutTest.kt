package com.cyzah.circular.core.graphics.geometry

import org.junit.Assert.assertEquals
import org.junit.Test

class ChargeGlyphLayoutTest {
    @Test
    fun svgGlyphKeepsItsAspectRatioAndFollowsDigitInk() {
        val glyphHeight = 20f

        assertEquals(20f * 9.63f / 16.56f, ChargeGlyphLayout.glyphWidth(glyphHeight), 0.001f)
        assertEquals(20f + 4f + 20f * 9.63f / 16.56f, ChargeGlyphLayout.contentWidth(20f, glyphHeight), 0.001f)
        assertEquals(64f, ChargeGlyphLayout.glyphLeft(40f, 20f, glyphHeight), 0.001f)
        assertEquals(15f, ChargeGlyphLayout.glyphTop(15f, 20f, glyphHeight, 60f), 0.001f)
    }

    @Test
    fun glyphAloneCentersInTheReadoutSlotAtTheDigitReferenceHeight() {
        val glyphHeight = 20f
        val width = ChargeGlyphLayout.contentWidth(0f, glyphHeight)

        assertEquals(60f - width / 2f, ChargeGlyphLayout.groupLeft(60f, width), 0.001f)
        assertEquals(60f - width / 2f, ChargeGlyphLayout.glyphLeft(60f - width / 2f, 0f, glyphHeight), 0.001f)
        assertEquals(50f, ChargeGlyphLayout.glyphTop(0f, 0f, glyphHeight, 60f), 0.001f)
        assertEquals(0f, ChargeGlyphLayout.contentWidth(0f, 0f), 0.001f)
    }
}
