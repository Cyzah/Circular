package com.cyzah.circular.core.graphics;

import android.graphics.Canvas;
import android.graphics.RectF;
import com.cyzah.circular.core.graphics.geometry.RingGeometry;
import com.cyzah.circular.domain.settings.DualStyle;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/** Verifies native circular arcs and top-content clipping without screen capture. */
public final class CircularRingArcRendererTest {
    private static final String RENDERER = "com.cyzah.circular.core.graphics.CircularRingArcRenderer";

    public static void main(String[] args) throws Exception {
        ordinaryRingUsesTwoNativeArcsAndPreservesItsOpenings();
        outlinedRingClipsOnlyTheTopAndClosesTheLegacyGap();
        zeroBatteryDrawsOnlyItsTrack();
        clipFailureRestoresCanvasState();
        System.out.println("PASS circular ring arc routing, top outline clipping, and battery-head sweep");
    }

    private static void ordinaryRingUsesTwoNativeArcsAndPreservesItsOpenings() throws Exception {
        RingGeometry geometry = circularGeometry();
        Canvas canvas = new Canvas();
        draw(canvas, geometry, 12, 18, 50, 0xffeeeeee, 0xff55cc77, 1.2f, 1f);

        require(canvas.clipPaths.isEmpty(), "An ordinary ring must not install a top-content clip");
        require(canvas.arcs.size() == 3, "Track and half-charge suffix should be native arc draws");
        arc(canvas, 0, 108, 150, 48, 9f);
        arc(canvas, 1, 282, 150, 48, 9f);
        arc(canvas, 2, 108, 150, 255, 9f);
        require(canvas.arcs.get(0)[6] == 0f, "Arc must not draw a center wedge");
    }

    private static void outlinedRingClipsOnlyTheTopAndClosesTheLegacyGap() throws Exception {
        RingGeometry geometry = circularGeometry();
        float[] outline = new float[] {48, 10, 72, 10, 76, 20, 69, 31, 50, 29, 44, 18};
        geometry.setTopContentOutline(outline);
        Canvas canvas = new Canvas();
        draw(canvas, geometry, 12, 18, 50, 0xffeeeeee, 0xff55cc77, 1.2f, 1f);

        require(canvas.clipPaths.size() == 1, "The stored text clearance envelope must clip the circular arcs");
        require(canvas.clipPaths.get(0).closed, "Top outline clip must be a closed Path");
        require(canvas.clipPaths.get(0).points.size() == outline.length / 2,
                "Clip Path must retain every point of the cached envelope");
        for (int i = 0; i < outline.length / 2; i++) {
            requireClose(outline[i * 2], canvas.clipPaths.get(0).points.get(i)[0], "outline x");
            requireClose(outline[i * 2 + 1], canvas.clipPaths.get(0).points.get(i)[1], "outline y");
        }
        require(canvas.arcs.size() == 2,
                "A battery outline replaces the coarse top angular gap with a clipped full top arc");
        arc(canvas, 0, 108, 324, 48, 9f);
        arc(canvas, 1, 108, 162, 255, 9f);
        require(canvas.events.indexOf("clipOutPath") < canvas.events.indexOf("drawArc"),
                "Clip must be installed before either ring paint");
        require(canvas.events.get(canvas.events.size() - 1).equals("restore"),
                "The clip must be restored after the ring paints");
    }

    private static void zeroBatteryDrawsOnlyItsTrack() throws Exception {
        RingGeometry geometry = circularGeometry();
        geometry.setTopContentOutline(new float[] {49, 10, 71, 10, 71, 28, 49, 28});
        Canvas canvas = new Canvas();
        draw(canvas, geometry, 12, 18, 0, 0xffeeeeee, 0xff55cc77, 1.2f, 1f);

        require(canvas.arcs.size() == 1, "Zero battery must not draw a charged suffix");
        arc(canvas, 0, 108, 324, 48, 9f);
        require(canvas.arcs.get(0)[10] == 0xff55cc77,
                "At zero battery the status track must use the battery tint");
    }

    private static void clipFailureRestoresCanvasState() throws Exception {
        RingGeometry geometry = circularGeometry();
        geometry.setTopContentOutline(new float[] {49, 10, 71, 10, 71, 28, 49, 28});
        Canvas canvas = new Canvas();
        canvas.throwOnClipOutPath = true;
        try {
            draw(canvas, geometry, 12, 18, 50, 0xffeeeeee, 0xff55cc77, 1f, 1f);
            throw new AssertionError("Injected clip failure should escape the renderer");
        } catch (InvocationTargetException error) {
            require(error.getCause() instanceof IllegalStateException,
                    "Renderer should propagate the original clip failure");
        }
        require(canvas.events.equals(java.util.Arrays.asList("save", "clipOutPath", "restore")),
                "Canvas save must be restored even when installing the content clip fails");
    }

    private static RingGeometry circularGeometry() {
        RingGeometry geometry = new RingGeometry();
        geometry.setCircularOpenings(DualStyle.DUO, 10, 8, 110, 108,
                12, 12, 18, 18, 9f);
        return geometry;
    }

    private static void draw(Canvas canvas, RingGeometry geometry,
                             float topHalfAngle, float bottomHalfAngle, int battery,
                             int trackTint, int batteryTint, float weight, float opacity) throws Exception {
        Class<?> type = Class.forName(RENDERER);
        Constructor<?> constructor = type.getConstructor();
        Object renderer = constructor.newInstance();
        Method method = type.getMethod("draw", Canvas.class, RingGeometry.class, RectF.class,
                float.class, float.class, int.class, int.class, int.class, float.class, float.class);
        method.invoke(renderer, canvas, geometry, new RectF(10, 8, 110, 108),
                topHalfAngle, bottomHalfAngle, battery, trackTint, batteryTint, weight, opacity);
    }

    private static void arc(Canvas canvas, int index, float start, float sweep, int alpha, float width) {
        float[] arc = canvas.arcs.get(index);
        requireClose(start, arc[4], "arc start");
        requireClose(sweep, arc[5], "arc sweep");
        require(arc[7] == alpha, "arc alpha");
        requireClose(width, arc[8], "arc width");
        require(arc[9] == android.graphics.Paint.Cap.ROUND.ordinal(), "arc head must stay round");
    }

    private static void requireClose(float expected, float actual, String label) {
        require(Math.abs(expected - actual) < .001f,
                label + "; expected=" + expected + " actual=" + actual);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
