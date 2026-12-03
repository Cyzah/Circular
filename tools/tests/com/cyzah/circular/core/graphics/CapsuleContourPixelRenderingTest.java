package com.cyzah.circular.core.graphics;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Numeric Android Bitmap checks for the capsule single-path contour; never writes image files. */
public final class CapsuleContourPixelRenderingTest {
    private static final int BITMAP_WIDTH = 280;
    private static final int BITMAP_HEIGHT = 128;
    private static final int RING_LEFT = 20;
    private static final int RING_TOP = 12;
    private static final float RING_WIDTH = 220f;
    private static final float RING_HEIGHT = 104f;
    private static final float HALF_TOP = 20f;
    private static final float HALF_BOTTOM = 25f;
    private static final float STROKE_WIDTH = 6f;
    private static final float WEIGHT = 1.2f;
    private static final int TINT = 0xffaabbcc;

    public static void main(String[] args) {
        compare("translucent-full-track", 48, 1f);
        compare("opaque-head-on-left-arc", 255, .25f);
        compare("opaque-head-on-upper-straight", 255, .49f);
        System.out.println("PASS capsule Android Bitmap contour comparison completed");
    }

    private static void compare(String label, int alpha, float progress) {
        Bitmap actual = Bitmap.createBitmap(BITMAP_WIDTH, BITMAP_HEIGHT, Bitmap.Config.ARGB_8888);
        Bitmap reference = Bitmap.createBitmap(BITMAP_WIDTH, BITMAP_HEIGHT, Bitmap.Config.ARGB_8888);
        try {
            Canvas actualCanvas = new Canvas(actual);
            actualCanvas.translate(RING_LEFT, RING_TOP);
            new CapsuleStyleRenderer().drawRing(
                    actualCanvas, RING_WIDTH, RING_HEIGHT, HALF_TOP, HALF_BOTTOM,
                    STROKE_WIDTH, TINT, alpha, 0f, progress, WEIGHT, 1f);
            drawReference(reference, alpha, progress);
            int changedPixels = 0;
            int maxAlphaDelta = 0;
            int maxDarker = 0;
            int maxBrighter = 0;
            int maxX = -1;
            int maxY = -1;
            int expectedAtMax = 0;
            int observedAtMax = 0;
            for (int y = RING_TOP - 6; y < RING_TOP + RING_HEIGHT + 6; y++) {
                for (int x = RING_LEFT - 6; x < RING_LEFT + RING_WIDTH + 6; x++) {
                    int expected = Color.alpha(reference.getPixel(x, y));
                    int observed = Color.alpha(actual.getPixel(x, y));
                    int delta = Math.abs(expected - observed);
                    if (delta != 0) changedPixels++;
                    if (delta > maxAlphaDelta) {
                        maxX = x;
                        maxY = y;
                        expectedAtMax = expected;
                        observedAtMax = observed;
                    }
                    maxAlphaDelta = Math.max(maxAlphaDelta, delta);
                    maxDarker = Math.max(maxDarker, expected - observed);
                    maxBrighter = Math.max(maxBrighter, observed - expected);
                }
            }
            System.out.println("PIXEL " + label + " progress=" + progress
                    + " changed=" + changedPixels + " maxAlphaDelta=" + maxAlphaDelta
                    + " maxDarker=" + maxDarker + " maxBrighter=" + maxBrighter
                    + " maxAt=" + maxX + "," + maxY + " expected=" + expectedAtMax
                    + " observed=" + observedAtMax);
            require(maxAlphaDelta == 0,
                    label + " must exactly match the single-path reference; max alpha delta=" + maxAlphaDelta);
        } finally {
            actual.recycle();
            reference.recycle();
        }
    }

    private static void drawReference(Bitmap bitmap, int alpha, float progress) {
        Canvas canvas = new Canvas(bitmap);
        canvas.translate(RING_LEFT, RING_TOP);
        float radius = RING_HEIGHT / 2f;
        float top = (RING_WIDTH / 2f) - HALF_TOP - radius;
        float bottom = (RING_WIDTH / 2f) - HALF_BOTTOM - radius;
        float arc = (float) (Math.PI * radius);
        float circumference = (2f * bottom) + (2f * arc) + (2f * top);
        float start = 0f;
        float end = circumference * progress;
        Path path = new Path();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(TINT);
        paint.setAlpha(alpha);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(STROKE_WIDTH * WEIGHT);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);

        float accumulated = 0f;
        int previousRun = -1;
        for (int segment = 0; segment <= 5; segment++) {
            float length = segment == 0 || segment == 5 ? bottom
                    : segment == 1 || segment == 4 ? arc : top;
            float segmentStart = accumulated;
            float segmentEnd = accumulated + length;
            accumulated = segmentEnd;
            if (segmentEnd <= start || segmentStart >= end || length <= 0f) continue;
            float localStart = Math.max(0f, (start - segmentStart) / length);
            float localEnd = Math.min(1f, (end - segmentStart) / length);
            if (localEnd <= localStart) continue;
            int run = segment <= 2 ? 0 : 1;
            appendReference(path, segment, localStart, localEnd, run != previousRun,
                    radius, top, bottom);
            previousRun = run;
        }
        canvas.drawPath(path, paint);
    }

    private static void appendReference(Path path, int segment, float from, float to,
                                        boolean move, float radius, float top, float bottom) {
        if (segment == 1 || segment == 4) {
            RectF oval = segment == 1
                    ? new RectF(0f, 0f, 2f * radius, 2f * radius)
                    : new RectF(RING_WIDTH - (2f * radius), 0f, RING_WIDTH, 2f * radius);
            float start = (segment == 1 ? 90f : 270f) + (180f * from);
            path.arcTo(oval, start, 180f * (to - from), move);
            return;
        }
        float x1;
        float x2;
        float y;
        if (segment == 0) {
            x1 = (RING_WIDTH / 2f) - HALF_BOTTOM;
            x2 = radius;
            y = RING_HEIGHT;
        } else if (segment == 5) {
            x1 = RING_WIDTH - radius;
            x2 = (RING_WIDTH / 2f) + HALF_BOTTOM;
            y = RING_HEIGHT;
        } else if (segment == 2) {
            x1 = radius;
            x2 = (RING_WIDTH / 2f) - HALF_TOP;
            y = 0f;
        } else {
            x1 = (RING_WIDTH / 2f) + HALF_TOP;
            x2 = RING_WIDTH - radius;
            y = 0f;
        }
        float startX = x1 + ((x2 - x1) * from);
        float endX = x1 + ((x2 - x1) * to);
        if (move) path.moveTo(startX, y); else path.lineTo(startX, y);
        path.lineTo(endX, y);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
