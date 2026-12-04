package com.cyzah.circular.core.graphics;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Native capsule coverage and alpha checks on Android Bitmap; never writes image files. */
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
    private static final float LENGTH = 142f + 104f * (float) Math.PI;
    private static final int[][] FULL_CORES = {
            {52, 0}, {168, 0}, {52, 104}, {168, 104}, {0, 52}, {220, 52}
    };
    private static final int[][] OPENINGS = {{110, 0}, {110, 104}};

    public static void main(String[] args) {
        compare("translucent-full-track", TINT, 48, 1f, 1f, 48, FULL_CORES, OPENINGS);
        compare("tint-alpha-and-opacity", 0x80aabbcc, 48, .5f, 1f, 12, FULL_CORES, OPENINGS);
        compare("opaque-head-on-left-arc", TINT, 255, 1f, .25f, 255,
                new int[][] {{85, 104}, {52, 104}, {0, 52}}, OPENINGS);
        compare("opaque-head-on-upper-straight", TINT, 255, 1f, .49f, 255,
                new int[][] {{52, 104}, {52, 0}, {80, 0}}, OPENINGS);
        compare("zero-opacity", TINT, 48, 0f, 1f, 0, new int[0][], OPENINGS);
        for (int delta : new int[] {-1, 0, 1}) {
            compare("head-near-bottom-join-" + delta, TINT, 48, .5f,
                    (33f + delta) / LENGTH, 24,
                    new int[][] {{85, 104}, {52, 104}}, new int[][] {{44, 104}, {110, 104}});
            compare("head-near-top-join-" + delta, TINT, 48, .5f,
                    (33f + 52f * (float) Math.PI + delta) / LENGTH, 24,
                    new int[][] {{52, 104}, {51, 0}}, new int[][] {{60, 0}, {110, 0}});
        }
        nativeHeadMatchesPrimitive(true);
        nativeHeadMatchesPrimitive(false);
        System.out.println("PASS capsule Android Bitmap alpha, joins, openings and native progress heads");
    }

    private static void compare(String label, int tint, int alpha, float opacity, float progress,
                                int expectedAlpha, int[][] cores, int[][] emptyPoints) {
        Bitmap actual = Bitmap.createBitmap(BITMAP_WIDTH, BITMAP_HEIGHT, Bitmap.Config.ARGB_8888);
        Bitmap reference = Bitmap.createBitmap(BITMAP_WIDTH, BITMAP_HEIGHT, Bitmap.Config.ARGB_8888);
        try {
            Canvas actualCanvas = new Canvas(actual);
            actualCanvas.translate(RING_LEFT, RING_TOP);
            new CapsuleStyleRenderer().drawRing(
                    actualCanvas, RING_WIDTH, RING_HEIGHT, HALF_TOP, HALF_BOTTOM,
                    STROKE_WIDTH, tint, alpha, 0f, progress, WEIGHT, opacity);
            drawReference(reference, expectedAlpha, progress);
            int changedPixels = 0;
            int maxAlphaDelta = 0;
            int maxDarker = 0;
            int maxBrighter = 0;
            int maxX = -1;
            int maxY = -1;
            int expectedAtMax = 0;
            int observedAtMax = 0;
            for (int y = 0; y < BITMAP_HEIGHT; y++) {
                for (int x = 0; x < BITMAP_WIDTH; x++) {
                    int expected = Color.alpha(reference.getPixel(x, y));
                    int observed = Color.alpha(actual.getPixel(x, y));
                    require(observed <= expectedAlpha, label + " overlaps transparent segments at "
                            + x + "," + y + "; alpha=" + observed + " limit=" + expectedAlpha);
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
            // Path differences remain diagnostic: native arc coverage is intentionally different.
            for (int[] point : cores) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int observed = Color.alpha(actual.getPixel(
                                RING_LEFT + point[0] + dx, RING_TOP + point[1] + dy));
                        require(observed == expectedAlpha, label + " has a gap or alpha change in the stroke core at "
                                + (point[0] + dx) + "," + (point[1] + dy)
                                + "; expected=" + expectedAlpha + " observed=" + observed);
                    }
                }
            }
            for (int[] point : emptyPoints) {
                require(Color.alpha(actual.getPixel(RING_LEFT + point[0], RING_TOP + point[1])) == 0,
                        label + " paints beyond its progress head or across an opening");
            }
        } finally {
            actual.recycle();
            reference.recycle();
        }
    }

    private static void nativeHeadMatchesPrimitive(boolean curved) {
        Bitmap actual = Bitmap.createBitmap(BITMAP_WIDTH, BITMAP_HEIGHT, Bitmap.Config.ARGB_8888);
        Bitmap reference = Bitmap.createBitmap(BITMAP_WIDTH, BITMAP_HEIGHT, Bitmap.Config.ARGB_8888);
        try {
            float progress = curved ? .25f : .49f;
            Canvas actualCanvas = new Canvas(actual);
            actualCanvas.translate(RING_LEFT, RING_TOP);
            new CapsuleStyleRenderer().drawRing(actualCanvas, RING_WIDTH, RING_HEIGHT,
                    HALF_TOP, HALF_BOTTOM, STROKE_WIDTH, TINT, 255, 0f, progress, WEIGHT, 1f);
            Canvas referenceCanvas = new Canvas(reference);
            referenceCanvas.translate(RING_LEFT, RING_TOP);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(TINT);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(STROKE_WIDTH * WEIGHT);
            paint.setStrokeCap(Paint.Cap.ROUND);
            int left;
            int top;
            int right;
            int bottom;
            if (curved) {
                // At 25%, the first 33 units are straight and the head lies on the left arc.
                float sweep = (float) Math.toDegrees((LENGTH * progress - 33f) / 52f);
                referenceCanvas.drawArc(new RectF(0f, 0f, 104f, 104f), 90f, sweep, false, paint);
                left = -6; top = 42; right = 8; bottom = 58;
            } else {
                // At 49%, the first straight and half-circle are complete; the head is on top.
                float headX = 52f + LENGTH * progress - 33f - 52f * (float) Math.PI;
                referenceCanvas.drawLine(52f, 0f, headX, 0f, paint);
                left = 76; top = -6; right = 94; bottom = 6;
            }
            int coveredPixels = 0;
            for (int y = top; y <= bottom; y++) {
                for (int x = left; x <= right; x++) {
                    int expected = Color.alpha(reference.getPixel(RING_LEFT + x, RING_TOP + y));
                    int observed = Color.alpha(actual.getPixel(RING_LEFT + x, RING_TOP + y));
                    require(observed == expected, "Native " + (curved ? "arc" : "line")
                            + " progress head changed coverage at " + x + "," + y
                            + "; expected=" + expected + " observed=" + observed);
                    if (observed > 0) coveredPixels++;
                }
            }
            require(coveredPixels > 0, "The native progress-head comparison must include rendered pixels");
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
