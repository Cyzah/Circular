package com.cyzah.circular.hook.runtime

import android.graphics.Bitmap

/** Compares owned software frames without hardware readback or per-frame allocation. */
internal class NativeFramePixels {
    private var publishedRow = IntArray(0)
    private var candidateRow = IntArray(0)

    fun same(published: Bitmap?, candidate: Bitmap): Boolean {
        if (published == null || published.width != candidate.width || published.height != candidate.height) return false
        val width = candidate.width
        if (publishedRow.size != width) {
            publishedRow = IntArray(width)
            candidateRow = IntArray(width)
        }
        for (y in 0 until candidate.height) {
            published.getPixels(publishedRow, 0, width, 0, y, width, 1)
            candidate.getPixels(candidateRow, 0, width, 0, y, width, 1)
            if (!publishedRow.contentEquals(candidateRow)) return false
        }
        return true
    }
}
