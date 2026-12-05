package com.cyzah.circular.core.graphics

import org.junit.Assert.assertEquals
import org.junit.Test

class NativeIconComponentGeometryTest {
    @Test
    fun iconUnitFitsTheAvailableWidthAndHeight() {
        assertEquals(91f / 120f, NativeIconComponentGeometry.iconUnit(1000f, 91, 150), 0.0001f)
        assertEquals(91f / 120f, NativeIconComponentGeometry.iconUnit(1000f, 150, 91), 0.0001f)
        assertEquals(80f / 120f, NativeIconComponentGeometry.iconUnit(80f, 150, 150), 0.0001f)
    }
}
