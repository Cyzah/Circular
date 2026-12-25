package com.cyzah.circular.core.graphics;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import com.cyzah.circular.core.graphics.geometry.ContourLengths;

/** Real renderer contract: native strokes, retained clipping, disconnected charge progress and cleanup. */
public final class ContentClippedStrokeTest {
    private static final float[] MASK = {15, 0, 45, 0, 45, 20, 15, 20};
    private static final float[] EMPTY = new float[0];
    public static void main(String[] args) {
        nativeStrokeKeepsTheMaskWithoutPathBooleans();
        disconnectedChargeStillUsesGlobalProgress();
        softwareAndExtendedContoursKeepTheNativeStrokeRoute();
        failedHardwareDrawRestoresTheCanvas();
        System.out.println("PASS native clipped strokes, charge ranges, extended contours and Canvas cleanup (4)");
    }
    private static final class Fixture {
        final ContentClippedStroke stroke = new ContentClippedStroke();
        final Path source = new Path();
        final PathMeasure measure = new PathMeasure();
        final ContourLengths contours = new ContourLengths();
        final Paint paint = new Paint();
        final Canvas canvas = new Canvas();
        Fixture() {
            source.moveTo(10, 10); source.lineTo(50, 10); contours.add(40);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(4); paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND); paint.setColor(0xff123456); paint.setAlpha(123);
            stroke.update(MASK, EMPTY, EMPTY); canvas.hardwareAccelerated = true;
        }
        void draw(float from, float to) { stroke.draw(canvas, source, measure, contours, paint, from, to); }
    }
    private static void nativeStrokeKeepsTheMaskWithoutPathBooleans() {
        Fixture f = new Fixture(); int operations = Path.operations, fills = Paint.fillPathCalls;
        f.draw(0, 1);
        require(f.canvas.pathDrawCount == 1 && f.canvas.pathStyles.get(0) == Paint.Style.STROKE,
                "Hardware output must submit the original stroke instead of a generated fill");
        require(f.canvas.clipPaths.size() == 1 && f.canvas.clipPaths.get(0).closed, "Native stroke must retain the content silhouette");
        require(Path.operations == operations && Paint.fillPathCalls == fills, "Hardware output must avoid CPU path expansion and booleans");
        require(f.canvas.getSaveCount() == 1 && f.paint.getAlpha() == 123 && f.paint.getColor() == 0xff123456,
                "Clipping must preserve the Canvas scope and caller paint");
    }
    private static void disconnectedChargeStillUsesGlobalProgress() {
        Fixture f = new Fixture(); f.source.moveTo(100, 10); f.source.lineTo(120, 10); f.contours.add(20);
        f.draw(.5f, 1);
        require(f.canvas.pathDrawCount == 2, "Last half of 60px must contain 10px from the first contour and 20px from the second");
        require(Math.abs(f.canvas.pathCenters.get(0)[0] - 45) < .001f && Math.abs(f.canvas.pathCenters.get(1)[0] - 110) < .001f,
                "Disconnected charge progress must not restart at each contour");
        require(f.canvas.clipPaths.size() == 1 && f.canvas.getSaveCount() == 1, "All charge contours must share one restored clip scope");
    }
    private static void softwareAndExtendedContoursKeepTheNativeStrokeRoute() {
        for (boolean hardware : new boolean[] {false, true}) {
            Fixture f = new Fixture(); f.canvas.hardwareAccelerated = hardware;
            if (hardware) f.stroke.update(MASK, new float[] {50, 10, 55, 10}, EMPTY);
            int operations = Path.operations; f.draw(0, 1);
            require(f.canvas.pathStyles.get(0) == Paint.Style.STROKE && Path.operations == operations,
                    "Software and extended ends must keep the clipped native stroke without path booleans");
            require(f.canvas.clipPaths.size() == 1 && f.canvas.getSaveCount() == 1,
                    "Native stroke clipping must restore its canvas scope");
        }
    }
    private static void failedHardwareDrawRestoresTheCanvas() {
        Fixture f = new Fixture(); f.canvas.throwOnDrawPath = true; boolean failed = false;
        try { f.draw(0, 1); } catch (IllegalStateException expected) { failed = true; }
        require(failed && f.canvas.getSaveCount() == 1, "A failed native stroke must restore its clip scope");
    }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
