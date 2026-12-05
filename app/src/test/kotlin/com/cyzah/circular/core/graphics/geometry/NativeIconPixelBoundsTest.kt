package com.cyzah.circular.core.graphics.geometry

import org.junit.Assert
import org.junit.Test

class NativeIconPixelBoundsTest {
    @Test
    fun alphaBoundsExcludeTransparentViewPaddingAndLowAlphaNoise() {
        val pixels = IntArray(8 * 6)
        pixels[2 * 8 + 3] = 0x08000000
        pixels[2 * 8 + 4] = 0x20000000
        pixels[3 * 8 + 5] = 0xFF000000.toInt()
        pixels[4 * 8 + 4] = 0x40000000
        val bounds = FloatArray(4)

        Assert.assertTrue(NativeIconPixelBounds.findAlphaBounds(8, 6, pixels, 8, bounds))

        Assert.assertArrayEquals(floatArrayOf(4f, 2f, 6f, 5f), bounds, 0f)
    }

    @Test
    fun alphaBoundsRejectEmptyOrMalformedSamples() {
        Assert.assertFalse(NativeIconPixelBounds.findAlphaBounds(4, 4, IntArray(16), 8, FloatArray(4)))
        Assert.assertFalse(NativeIconPixelBounds.findAlphaBounds(4, 4, IntArray(15), 8, FloatArray(4)))
        Assert.assertFalse(NativeIconPixelBounds.findAlphaBounds(4, 4, IntArray(16), 8, FloatArray(3)))
    }
}
