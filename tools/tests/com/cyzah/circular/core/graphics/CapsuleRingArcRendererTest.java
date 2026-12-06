package com.cyzah.circular.core.graphics;

import android.graphics.Canvas;
import com.cyzah.circular.core.graphics.geometry.RingGeometry;
import com.cyzah.circular.domain.settings.DualStyle;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import sun.misc.Unsafe;

/** Verifies native capsule arc and line segments and their progress endpoints. */
public final class CapsuleRingArcRendererTest {
    public static void main(String[] args) throws Exception {
        fullTrackUsesNativeSegmentsForTheTwoOpenRuns();
        stableCapsuleComposesTintAlphaAndOpacityOnce();
        partialFillUsesNativeSegmentsAtTheProgressBoundary();
        positionedCapsuleGeometryUsesNativeArcsAndLines();
        positionedCapsuleComposesTrackAndFillIndependently();
        positionedCapsuleCutoutsSplitTheNativeArcRuns();
        transferRendererUsesNativeSegmentsForCircularAndCapsule();
        capsuleTransferComposesEachLogicalLayerOnce();
        openingRetractionFollowsTheCapsuleContourAndIntersectsTheChargeSuffix();
        openingWrapperRetractsNativeContoursBeforeCarryingTheGapPoint();
        capsuleDrawFailureRestoresLayerAndPaintAlpha();
        System.out.println("PASS capsule native arc/line routing and partial-progress round heads");
    }

    private static void fullTrackUsesNativeSegmentsForTheTwoOpenRuns() {
        Canvas canvas = new Canvas();
        new CapsuleStyleRenderer().drawRing(
                canvas, 220f, 104f, 20f, 25f, 6f,
                0xffaabbcc, 48, 0f, 1f, 1.2f, 1f);

        require(canvas.pathDrawCount == 0, "A stable capsule track should not draw a sampled or stroked Path");
        require(canvas.arcs.size() == 2, "The capsule should use one native arc for each rounded end");
        require(canvas.lines.size() == 4, "The capsule should use four native straight segments around its openings");
        composedLayers(canvas, new int[] {48}, -3.6f, -3.6f, 223.6f, 107.6f);
        arc(canvas, 0, 0, 0, 104, 104, 90, 180, 255, 7.2f);
        arc(canvas, 1, 116, 0, 220, 104, 270, 180, 255, 7.2f);
        line(canvas, 0, 85, 104, 52, 104, 255, 7.2f);
        line(canvas, 1, 52, 0, 90, 0, 255, 7.2f);
        line(canvas, 2, 130, 0, 168, 0, 255, 7.2f);
        line(canvas, 3, 168, 104, 135, 104, 255, 7.2f);
        require(canvas.arcLayerAlphas.equals(java.util.Arrays.asList(48, 48)),
                "Both end arcs must be drawn before the single track alpha is applied");
        require(canvas.lineLayerAlphas.equals(java.util.Arrays.asList(48, 48, 48, 48)),
                "All straight track segments must share the arc composition layer");
    }

    private static void stableCapsuleComposesTintAlphaAndOpacityOnce() {
        Canvas canvas = new Canvas();
        new CapsuleStyleRenderer().drawRing(canvas, 220f, 104f, 20f, 25f, 6f,
                0x80aabbcc, 48, 0f, 1f, 1.2f, .5f);
        composedLayers(canvas, new int[] {12}, -3.6f, -3.6f, 223.6f, 107.6f);
    }

    private static void partialFillUsesNativeSegmentsAtTheProgressBoundary() {
        Canvas canvas = new Canvas();
        new CapsuleStyleRenderer().drawRing(
                canvas, 220f, 104f, 20f, 25f, 6f,
                0xff33cc77, 255, 0f, .49f, 1.2f, 1f);

        require(canvas.pathDrawCount == 0, "Partial capsule progress should stay on native Canvas primitives");
        require(canvas.alphaLayers.isEmpty(), "Opaque progress should draw directly without an alpha layer");
        require(canvas.arcs.size() == 1 && canvas.lines.size() == 2,
                "49% should cover the lower-left straight, left cap, and part of the upper-left straight");
        arc(canvas, 0, 0, 0, 104, 104, 90, 180, 255, 7.2f);
        line(canvas, 0, 85, 104, 52, 104, 255, 7.2f);
        float fullLength = (2f * 33f) + (2f * (float) (Math.PI * 52f)) + (2f * 38f);
        float upperProgress = (fullLength * .49f) - 33f - ((float) (Math.PI * 52f));
        float expectedEndX = 52f + (38f * (upperProgress / 38f));
        line(canvas, 1, 52, 0, expectedEndX, 0, 255, 7.2f);
    }

    private static void positionedCapsuleGeometryUsesNativeArcsAndLines() throws Exception {
        RingGeometry geometry = new RingGeometry();
        geometry.setCapsuleOpenings(220, 104, 90, 130, 85, 135, 7.2f, 10, 20, 1f);
        Canvas canvas = new Canvas();
        Class<?> type = Class.forName("com.cyzah.circular.core.graphics.CapsuleRingCanvasRenderer");
        Object renderer = type.getConstructor().newInstance();
        type.getMethod("drawPositioned", Canvas.class, RingGeometry.class,
                int.class, int.class, int.class, float.class)
                .invoke(renderer, canvas, geometry, 0, 0xffeeeeee, 0xff55cc77, 1f);

        require(canvas.pathDrawCount == 0, "Positioned capsule tracks should not stroke sampled Paths");
        require(canvas.arcs.size() == 2, "Positioned capsule ends should use native half-circle arcs");
        require(canvas.lines.size() == 4, "Positioned capsule open runs should use native straight segments");
    }

    private static void positionedCapsuleCutoutsSplitTheNativeArcRuns() throws Exception {
        RingGeometry geometry = new RingGeometry();
        geometry.setCapsuleOpenings(220, 104, 90, 130, 85, 135, 7.2f, 10, 20, 1f);
        geometry.setContentCutouts(new float[] {190, 50, 230, 95}, 0f);
        Canvas canvas = new Canvas();
        Class<?> type = Class.forName("com.cyzah.circular.core.graphics.CapsuleRingCanvasRenderer");
        Object renderer = type.getConstructor().newInstance();
        type.getMethod("drawPositioned", Canvas.class, RingGeometry.class,
                int.class, int.class, int.class, float.class)
                .invoke(renderer, canvas, geometry, 55, 0xffeeeeee, 0xff55cc77, 1f);

        require(canvas.pathDrawCount == 0, "Offset capsule content cutouts should not restore a Path-stroked ring");
        require(canvas.arcs.size() > 2, "A cutout across the end cap must split its native arc runs");
        require(canvas.lines.size() >= 4, "Straight capsule portions must remain native lines around cutouts");
    }

    private static void positionedCapsuleComposesTrackAndFillIndependently() throws Exception {
        RingGeometry geometry = new RingGeometry();
        geometry.setCapsuleOpenings(220, 104, 90, 130, 85, 135, 7.2f, 10, 20, 1.5f);
        Canvas canvas = new Canvas();
        Class<?> type = Class.forName("com.cyzah.circular.core.graphics.CapsuleRingCanvasRenderer");
        Object renderer = type.getConstructor().newInstance();
        type.getMethod("drawPositioned", Canvas.class, RingGeometry.class,
                int.class, int.class, int.class, float.class)
                .invoke(renderer, canvas, geometry, 50, 0xffeeeeee, 0x8055cc77, .5f);

        composedLayers(canvas, new int[] {24, 64}, 6.4f, 16.4f, 343.6f, 179.6f);
        require(canvas.arcLayerAlphas.contains(24) && canvas.arcLayerAlphas.contains(64),
                "The positioned track and charge fill need their own effective opacity");
    }

    private static void capsuleTransferComposesEachLogicalLayerOnce() throws Exception {
        RingGeometry geometry = new RingGeometry();
        geometry.setCapsuleOpenings(220, 104, 90, 130, 85, 135, 7.2f, 0f, 0f, 1f);
        Canvas canvas = new Canvas();
        Class<?> type = Class.forName("com.cyzah.circular.core.graphics.CapsuleRingCanvasRenderer");
        Object renderer = type.getConstructor().newInstance();
        type.getMethod("drawTransfer", Canvas.class, RingGeometry.class,
                int.class, int.class, boolean.class, float.class, float.class,
                int.class, float.class, boolean.class, float.class, float.class)
                .invoke(renderer, canvas, geometry, 0x80eeeeee, 96, true, .6f, .25f,
                        0x4055cc77, .5f, false, .75f, .5f);

        composedLayers(canvas, new int[] {24, 6, 32}, -3.6f, -3.6f, 223.6f, 107.6f);
        require(canvas.arcLayerAlphas.containsAll(java.util.Arrays.asList(24, 6, 32)),
                "Track, transient trace and fill must preserve their separate alpha values");
    }

    private static void openingRetractionFollowsTheCapsuleContourAndIntersectsTheChargeSuffix() throws Exception {
        RingGeometry geometry = new RingGeometry();
        geometry.setCapsuleOpenings(220, 104, 90, 130, 85, 135, 7.2f, 0f, 0f, 1f);
        float fullLength = 2f * 33f + 2f * (float) (Math.PI * 52f) + 2f * 38f;
        float erasedRightSweep = (fullLength * .25f - 33f) / 52f * 180f / (float) Math.PI;

        Canvas beforeCharge = new Canvas();
        drawRetractingTransfer(beforeCharge, geometry, .5f, .25f);
        require(beforeCharge.pathDrawCount == 0 && beforeCharge.circles.isEmpty(),
                "Opening retraction must use the real capsule arcs and lines without a moving trace");
        require(beforeCharge.arcs.size() == 3 && beforeCharge.lines.size() == 5,
                "The lower-right line and the beginning of its cap must be erased first");
        composedLayers(beforeCharge, new int[] {48}, -3.6f, -3.6f, 223.6f, 107.6f);
        arc(beforeCharge, 0, 116, 0, 220, 104, 270, 180 - erasedRightSweep, 255, 7.2f);
        arc(beforeCharge, 1, 0, 0, 104, 104, 90, 180, 255, 7.2f);
        arc(beforeCharge, 2, 0, 0, 104, 104, 90, 180, 255, 7.2f);
        line(beforeCharge, 0, 168, 0, 130, 0, 255, 7.2f);
        line(beforeCharge, 1, 90, 0, 52, 0, 255, 7.2f);
        line(beforeCharge, 2, 52, 104, 85, 104, 255, 7.2f);
        line(beforeCharge, 3, 90, 0, 52, 0, 255, 7.2f);
        line(beforeCharge, 4, 52, 104, 85, 104, 255, 7.2f);

        Canvas throughCharge = new Canvas();
        drawRetractingTransfer(throughCharge, geometry, .5f, .75f);
        require(throughCharge.arcs.size() == 2 && throughCharge.lines.size() == 2,
                "Once retraction reaches charge, track and charge must share the same suffix");
        composedLayers(throughCharge, new int[] {48}, -3.6f, -3.6f, 223.6f, 107.6f);
        arc(throughCharge, 0, 0, 0, 104, 104, 90, erasedRightSweep, 255, 7.2f);
        arc(throughCharge, 1, 0, 0, 104, 104, 90, erasedRightSweep, 255, 7.2f);
        line(throughCharge, 0, 52, 104, 85, 104, 255, 7.2f);
        line(throughCharge, 1, 52, 104, 85, 104, 255, 7.2f);

        Canvas erased = new Canvas();
        drawRetractingTransfer(erased, geometry, .5f, 1f);
        require(erased.arcs.isEmpty() && erased.lines.isEmpty() && erased.circles.isEmpty()
                        && erased.pathDrawCount == 0 && erased.alphaLayers.isEmpty(),
                "Complete retraction must leave no capsule track or charged stroke behind");
    }

    private static void drawRetractingTransfer(Canvas canvas, RingGeometry geometry,
                                                float fillProgress, float retraction) throws Exception {
        Class<?> type = Class.forName("com.cyzah.circular.core.graphics.CapsuleRingCanvasRenderer");
        Object renderer = type.getConstructor().newInstance();
        Method method = type.getMethod("drawTransfer", Canvas.class, RingGeometry.class,
                int.class, int.class, boolean.class, float.class, float.class,
                int.class, float.class, boolean.class, float.class, float.class, float.class);
        Object handled = method.invoke(renderer, canvas, geometry, 0xffeeeeee, 48, true,
                0f, 0f, 0xff55cc77, fillProgress, false, 0f, 1f, retraction);
        require(Boolean.TRUE.equals(handled), "A valid retracting capsule must use the native renderer");
    }

    private static void capsuleDrawFailureRestoresLayerAndPaintAlpha() throws Exception {
        Canvas stable = new Canvas();
        stable.throwOnDrawArc = true;
        try {
            new CapsuleStyleRenderer().drawRing(stable, 220f, 104f, 20f, 25f, 6f,
                    0xffaabbcc, 48, 0f, 1f, 1.2f, 1f);
            throw new AssertionError("Injected stable capsule drawing failure must escape");
        } catch (IllegalStateException expected) {
            require(stable.getSaveCount() == 1, "Failed stable capsule must restore its alpha layer");
            require(stable.lastArcPaint.getAlpha() == 48,
                    "Failed stable capsule must restore the paint's effective alpha");
        }

        RingGeometry geometry = new RingGeometry();
        geometry.setCapsuleOpenings(220, 104, 90, 130, 85, 135, 7.2f, 0f, 0f, 1f);
        Canvas positioned = new Canvas();
        positioned.throwOnDrawArc = true;
        Class<?> type = Class.forName("com.cyzah.circular.core.graphics.CapsuleRingCanvasRenderer");
        Object renderer = type.getConstructor().newInstance();
        try {
            type.getMethod("drawPositioned", Canvas.class, RingGeometry.class,
                    int.class, int.class, int.class, float.class)
                    .invoke(renderer, positioned, geometry, 50, 0xffeeeeee, 0x8055cc77, .5f);
            throw new AssertionError("Injected positioned capsule drawing failure must escape");
        } catch (InvocationTargetException expected) {
            require(expected.getCause() instanceof IllegalStateException,
                    "The original drawing failure must remain observable");
            require(positioned.getSaveCount() == 1, "Failed positioned capsule must restore its alpha layer");
            require(positioned.lastArcPaint.getAlpha() == 24,
                    "Failed positioned capsule must restore the paint's effective alpha");
        }
    }

    private static void composedLayers(Canvas canvas, int[] alphas,
                                       float left, float top, float right, float bottom) {
        require(canvas.alphaLayers.size() == alphas.length,
                "Each translucent logical stroke must compose its overlapping native segments once");
        for (int i = 0; i < alphas.length; i++) {
            float[] layer = canvas.alphaLayers.get(i);
            requireClose(alphas[i], layer[4], "Logical stroke effective alpha");
            require(layer[0] <= left + .001f && layer[1] <= top + .001f
                            && layer[2] >= right - .001f && layer[3] >= bottom - .001f,
                    "The alpha layer must contain the entire translated/scaled stroke, including round caps");
            require(layer[0] >= left - 20 && layer[1] >= top - 20
                            && layer[2] <= right + 20 && layer[3] <= bottom + 20,
                    "The alpha layer must be bounded to the ring, avoiding an unbounded offscreen surface");
        }
        for (float[] arc : canvas.arcs) require(arc[7] == 255, "Overlapping arc segments must be opaque inside the layer");
        for (float[] line : canvas.lines) require(line[4] == 255, "Overlapping line segments must be opaque inside the layer");
        require(canvas.getSaveCount() == 1, "Logical stroke alpha layers must restore the caller's Canvas state");
    }

    private static void transferRendererUsesNativeSegmentsForCircularAndCapsule() throws Exception {
        Class<?> type = Class.forName("com.cyzah.circular.core.graphics.BatteryTransferRingRenderer");
        Object renderer = unsafe().allocateInstance(type);
        set(renderer, "paint", new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG));
        set(renderer, "circularRings", new CircularRingArcRenderer());
        set(renderer, "capsuleRings", Class.forName("com.cyzah.circular.core.graphics.CapsuleRingCanvasRenderer")
                .getConstructor().newInstance());
        Method drawLayers = type.getDeclaredMethod("drawLayers", Canvas.class, RingGeometry.class,
                int.class, int.class, int.class, float.class, float.class, float.class,
                boolean.class, float.class, float.class, float.class, boolean.class, float.class, float.class,
                float.class);
        drawLayers.setAccessible(true);

        RingGeometry circular = new RingGeometry();
        circular.setCircularOpenings(DualStyle.DUO, 10, 8, 110, 108,
                12, 12, 18, 18, 9f);
        Canvas circularCanvas = new Canvas();
        drawLayers.invoke(renderer, circularCanvas, circular, 80, 0xffeeeeee, 0xff55cc77,
                0f, 0f, 1f, true, .25f, .4f, .5f, true, .75f, 1f, 0f);
        require(circularCanvas.pathDrawCount == 0, "Circular transfer layers should use native arcs");
        require(circularCanvas.arcs.size() >= 4, "Circular transfer should draw track, trace, and fill arc runs");
        require(circularCanvas.circles.size() == 1, "Circular transfer head should use the same visible arc map");

        RingGeometry capsule = new RingGeometry();
        capsule.setCapsuleOpenings(220, 104, 90, 130, 85, 135, 7.2f, 0f, 0f, 1f);
        Canvas capsuleCanvas = new Canvas();
        drawLayers.invoke(renderer, capsuleCanvas, capsule, 80, 0xffeeeeee, 0xff55cc77,
                0f, 0f, 1f, true, .25f, .4f, .5f, true, .75f, 1f, 0f);
        require(capsuleCanvas.pathDrawCount == 0, "Capsule transfer layers should use native arcs and lines");
        require(capsuleCanvas.arcs.size() > 2 && capsuleCanvas.lines.size() > 4,
                "Capsule transfer should split progress across its curved and straight segments");
        require(capsuleCanvas.circles.size() == 1, "Capsule transfer head should use the shared segment map");
    }

    private static void openingWrapperRetractsNativeContoursBeforeCarryingTheGapPoint() throws Exception {
        Class<?> type = Class.forName("com.cyzah.circular.core.graphics.BatteryTransferRingRenderer");
        Object renderer = unsafe().allocateInstance(type);
        set(renderer, "paint", new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG));
        set(renderer, "circularRings", new CircularRingArcRenderer());
        set(renderer, "capsuleRings", Class.forName("com.cyzah.circular.core.graphics.CapsuleRingCanvasRenderer")
                .getConstructor().newInstance());
        set(renderer, "opening", Class.forName(
                "com.cyzah.circular.core.graphics.animation.NativeBatteryShapeMotion$OpeningRingFrame")
                .getConstructor().newInstance());
        Method drawOpening = type.getMethod("drawOpening", Canvas.class, RingGeometry.class,
                int.class, int.class, int.class, float.class, float.class);

        RingGeometry circular = new RingGeometry();
        circular.setCircularOpenings(DualStyle.DUO, 10, 10, 110, 110,
                0, 0, 60, 60, 6f);
        Canvas retracting = new Canvas();
        drawOpening.invoke(renderer, retracting, circular, 50, 0xffeeeeee, 0xff55cc77, .25f, 1f);
        require(retracting.pathDrawCount == 0 && retracting.lines.isEmpty()
                        && retracting.circles.isEmpty() && retracting.arcs.size() == 2,
                "The opening wrapper must use native remaining arcs before carrying a point");
        arc(retracting, 0, 10, 10, 110, 110, 150, 150, 48, 6f);
        arc(retracting, 1, 10, 10, 110, 110, 150, 120, 255, 6f);
        require(retracting.getSaveCount() == 1, "Opening arc rendering must restore the caller's Canvas state");

        Canvas circleGap = new Canvas();
        drawOpening.invoke(renderer, circleGap, circular, 50, 0xffeeeeee, 0xff55cc77, 5f / 6f, 1f);
        openingPoint(circleGap, 60f, 110f);
        Canvas circleEnd = new Canvas();
        drawOpening.invoke(renderer, circleEnd, circular, 50, 0xffeeeeee, 0xff55cc77, 1f, 1f);
        openingPoint(circleEnd, 103.30127f, 85f);

        RingGeometry capsule = new RingGeometry();
        capsule.setCapsule(180, 80, 20, 30, 6f, -30f, 20f, 1f);
        Canvas capsuleGap = new Canvas();
        drawOpening.invoke(renderer, capsuleGap, capsule, 50, 0xffeeeeee, 0xff55cc77, .9270654f, 1f);
        openingPoint(capsuleGap, 60f, 100f);
        Canvas capsuleEnd = new Canvas();
        drawOpening.invoke(renderer, capsuleEnd, capsule, 50, 0xffeeeeee, 0xff55cc77, 1f, 1f);
        openingPoint(capsuleEnd, 90f, 100f);
    }

    private static void openingPoint(Canvas canvas, float x, float y) {
        require(canvas.pathDrawCount == 0 && canvas.arcs.isEmpty() && canvas.lines.isEmpty()
                        && canvas.circles.size() == 1,
                "Gap travel must draw exactly one point without a second ring");
        float[] point = canvas.circles.get(0);
        requireClose(x, point[0], "Opening point x");
        requireClose(y, point[1], "Opening point y");
        requireClose(3f, point[2], "Opening point radius");
        require(canvas.getSaveCount() == 1, "Opening point rendering must restore the caller's Canvas state");
    }

    private static Unsafe unsafe() throws Exception {
        Field field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (Unsafe) field.get(null);
    }

    private static void set(Object owner, String name, Object value) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(owner, value);
    }

    private static void arc(Canvas canvas, int index, float left, float top, float right, float bottom,
                            float start, float sweep, int alpha, float width) {
        float[] arc = canvas.arcs.get(index);
        requireClose(left, arc[0], "arc left");
        requireClose(top, arc[1], "arc top");
        requireClose(right, arc[2], "arc right");
        requireClose(bottom, arc[3], "arc bottom");
        requireClose(start, arc[4], "arc start");
        requireClose(sweep, arc[5], "arc sweep");
        require(arc[6] == 0, "Arc must not draw a centre wedge");
        require(arc[7] == alpha, "Arc alpha");
        requireClose(width, arc[8], "arc stroke width");
        require(arc[9] == android.graphics.Paint.Cap.ROUND.ordinal(), "Arc cap must stay round");
    }

    private static void line(Canvas canvas, int index, float x1, float y1, float x2, float y2,
                             int alpha, float width) {
        float[] line = canvas.lines.get(index);
        requireClose(x1, line[0], "line start x");
        requireClose(y1, line[1], "line start y");
        requireClose(x2, line[2], "line end x");
        requireClose(y2, line[3], "line end y");
        require(line[4] == alpha, "Line alpha");
        requireClose(width, line[5], "line stroke width");
        require(line[6] == android.graphics.Paint.Cap.ROUND.ordinal(), "Line cap must stay round");
    }

    private static void requireClose(float expected, float actual, String label) {
        require(Math.abs(expected - actual) < .001f,
                label + "; expected=" + expected + " actual=" + actual);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
