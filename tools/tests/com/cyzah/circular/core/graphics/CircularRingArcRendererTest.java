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
        outlinedBatteryProgressStopsBeforeTheClippedArc();
        outlinedBatteryProgressSkipsTheClippedArcLength();
        fullBatteryProgressReachesTheEndOfTheVisibleTrack();
        cachedHiddenIntervalsFollowOutlineAndOvalChanges();
        positionedCircularGeometryWithoutCutoutsUsesItsOpenRuns();
        positionedCircularGeometryWithClosedOpeningsUsesFullNativeArc();
        closedCircularTransferDrawsFullTrackTraceAndFill();
        openingRetractionErasesCounterClockwiseAndIntersectsTheChargeSuffix();
        openingRetractionUsesVisibleLengthAroundContentCutouts();
        positionedOutlineTerminalsContinueBehindTheirClip();
        outlineExtensionsDoNotChangeVisibleProgressOrTransferHeads();
        ordinaryCutoutTerminalsKeepTheirRoundHeads();
        positionedCircularGeometryUsesNativeArcsForVisibleRuns();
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

    private static void outlinedBatteryProgressStopsBeforeTheClippedArc() throws Exception {
        RingGeometry geometry = circularGeometry();
        geometry.setTopContentOutline(new float[] {10, 8, 110, 8, 110, 43, 10, 43});
        Canvas canvas = new Canvas();
        draw(canvas, geometry, 12, 18, 25, 0xffeeeeee, 0xff55cc77, 1.2f, 1f);

        require(canvas.arcs.size() == 2, "Sub-cutout progress should use one native battery arc");
        arc(canvas, 0, 108, 324, 48, 9f);
        arc(canvas, 1, 108, 44.728806f, 255, 9f);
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

    private static void outlinedBatteryProgressSkipsTheClippedArcLength() throws Exception {
        RingGeometry geometry = circularGeometry();
        geometry.setTopContentOutline(new float[] {10, 8, 110, 8, 110, 43, 10, 43});
        Canvas canvas = new Canvas();
        draw(canvas, geometry, 12, 18, 80, 0xffeeeeee, 0xff55cc77, 1.2f, 1f);

        require(canvas.arcs.size() == 2,
                "Charge progress crossing the text cutout should remain one native battery arc");
        arc(canvas, 0, 108, 324, 48, 9f);
        arc(canvas, 1, 108, 288.21695f, 255, 9f);
        require(canvas.events.indexOf("clipOutPath") < canvas.events.indexOf("drawArc"),
                "The content clearance must hide the skipped sweep while preserving one native arc");
    }

    private static void fullBatteryProgressReachesTheEndOfTheVisibleTrack() throws Exception {
        RingGeometry geometry = circularGeometry();
        geometry.setTopContentOutline(new float[] {10, 8, 110, 8, 110, 43, 10, 43});
        Canvas canvas = new Canvas();
        draw(canvas, geometry, 12, 18, 100, 0xffeeeeee, 0xff55cc77, 1.2f, 1f);

        require(canvas.arcs.size() == 2, "Full charge should remain one native battery arc");
        arc(canvas, 0, 108, 324, 48, 9f);
        arc(canvas, 1, 108, 324, 255, 9f);
    }

    private static void cachedHiddenIntervalsFollowOutlineAndOvalChanges() throws Exception {
        RingGeometry geometry = circularGeometry();
        Object renderer = newRenderer();
        geometry.setTopContentOutline(new float[] {48, 10, 72, 10, 76, 20, 69, 31, 50, 29, 44, 18});
        Canvas noIntersection = new Canvas();
        draw(renderer, noIntersection, geometry, new RectF(10, 8, 110, 108), 50);
        arc(noIntersection, 1, 108, 162, 255, 9f);

        geometry.setTopContentOutline(new float[] {10, 8, 110, 8, 110, 43, 10, 43});
        Canvas updatedOutline = new Canvas();
        draw(renderer, updatedOutline, geometry, new RectF(10, 8, 110, 108), 50);
        arc(updatedOutline, 1, 108, 89.45761f, 255, 9f);

        Canvas updatedOval = new Canvas();
        draw(renderer, updatedOval, geometry, new RectF(10, 8, 110, 128), 50);
        float hiddenStartOffset = (float) (72.0 + Math.toDegrees(Math.asin(25.0 / 60.0)));
        arc(updatedOval, 1, 108, hiddenStartOffset, 255, 9f);
    }

    private static void positionedCircularGeometryUsesNativeArcsForVisibleRuns() throws Exception {
        RingGeometry geometry = circularGeometry();
        geometry.setTopContentOutline(new float[] {10, 8, 110, 8, 110, 43, 10, 43});
        Canvas canvas = new Canvas();
        Object renderer = newRenderer();
        Method method = renderer.getClass().getMethod("drawPositioned", Canvas.class, RingGeometry.class,
                int.class, int.class, int.class, float.class);
        method.invoke(renderer, canvas, geometry, 50, 0xffeeeeee, 0xff55cc77, 1f);

        require(canvas.pathDrawCount == 0, "Positioned circular rings should keep the outline on native arcs");
        require(canvas.clipPaths.size() == 1, "Text contour must still clip the native arcs");
        require(canvas.arcs.size() == 3, "Two visible track runs and the visible battery suffix must use native arcs");
        arc(canvas, 0, 270, 162, 48, 9f);
        arc(canvas, 1, 108, 162, 48, 9f);
        arc(canvas, 2, 108, 162, 255, 9f);
    }

    private static void positionedOutlineTerminalsContinueBehindTheirClip() throws Exception {
        RingGeometry geometry = circularGeometry();
        geometry.setTopContentOutline(new float[] {10, 8, 110, 8, 110, 43, 10, 43});
        Canvas canvas = new Canvas();
        new CircularRingArcRenderer().drawPositioned(canvas, geometry, 0, 0xffeeeeee, 0xff55cc77, 1f);

        require(canvas.clipPaths.size() == 1, "Extended terminal strokes must retain the exact outline clip");
        require(canvas.pathDrawCount == 0 && canvas.arcs.size() == 2,
                "Both outline terminals must remain native arcs");
        arc(canvas, 0, 270, 162, 48, 9f);
        arc(canvas, 1, 108, 162, 48, 9f);
    }

    private static void outlineExtensionsDoNotChangeVisibleProgressOrTransferHeads() throws Exception {
        RingGeometry geometry = circularGeometry();
        geometry.setTopContentOutline(new float[] {10, 8, 110, 8, 110, 43, 10, 43});
        CircularRingArcRenderer renderer = new CircularRingArcRenderer();
        Canvas quarterFill = new Canvas();
        renderer.drawPositioned(quarterFill, geometry, 25, 0xffeeeeee, 0xff55cc77, 1f);
        arc(quarterFill, 2, 108, 44.728806f, 255, 9f);

        Canvas partialTrace = new Canvas();
        renderer.drawTransfer(partialTrace, geometry, 0xffeeeeee, 48, false,
                1f, .25f, 0xff55cc77, 0f, true, .25f, 1f);
        require(partialTrace.arcs.size() == 1, "A moving trace must retain one round progress head");
        arc(partialTrace, 0, 27.271194f, 44.728806f, 48, 9f);
        require(partialTrace.circles.size() == 1, "The transfer head must follow the visible contour");
        float[] head = partialTrace.circles.get(0);
        requireClose(60f + 50f * (float) Math.cos(Math.toRadians(27.271194f)), head[0],
                "Transfer head x must use visible progress, excluding the hidden extension");
        requireClose(58f + 50f * (float) Math.sin(Math.toRadians(27.271194f)), head[1],
                "Transfer head y must use visible progress, excluding the hidden extension");

        Canvas outlineTrace = new Canvas();
        renderer.drawTransfer(outlineTrace, geometry, 0xffeeeeee, 48, false,
                1f, 1f, 0xff55cc77, 0f, false, 0f, 1f);
        arc(outlineTrace, 0, 270, 162, 48, 9f);
        arc(outlineTrace, 1, 108, 162, 48, 9f);
    }

    private static void ordinaryCutoutTerminalsKeepTheirRoundHeads() {
        RingGeometry geometry = circularGeometry();
        geometry.setTopContentOutline(new float[] {10, 8, 110, 8, 110, 43, 10, 43});
        CircularRingArcRenderer renderer = new CircularRingArcRenderer();
        renderer.drawPositioned(new Canvas(), geometry, 0, 0xffeeeeee, 0xff55cc77, 1f);

        geometry.setContentCutouts(new float[] {0, 40, 25, 80}, 0f);
        Canvas canvas = new Canvas();
        renderer.drawPositioned(canvas, geometry, 0, 0xffeeeeee, 0xff55cc77, 1f);
        require(canvas.arcs.size() == 2, "An ordinary cutout must leave the two remaining native runs");
        arc(canvas, 0, 270, 162, 48, 9f);
        arc(canvas, 1, 108, 45.89612f, 48, 9f);
    }

    private static void positionedCircularGeometryWithoutCutoutsUsesItsOpenRuns() throws Exception {
        RingGeometry geometry = circularGeometry();
        Canvas canvas = new Canvas();
        Object renderer = newRenderer();
        Method method = renderer.getClass().getMethod("drawPositioned", Canvas.class, RingGeometry.class,
                int.class, int.class, int.class, float.class);
        method.invoke(renderer, canvas, geometry, 0, 0xffeeeeee, 0xff55cc77, 1f);

        require(canvas.arcs.size() == 2, "A positioned open ring must preserve its two native arc runs");
        arc(canvas, 0, 282, 150, 48, 9f);
        arc(canvas, 1, 108, 150, 48, 9f);
    }

    private static void positionedCircularGeometryWithClosedOpeningsUsesFullNativeArc() throws Exception {
        RingGeometry geometry = new RingGeometry();
        geometry.setCircularOpenings(DualStyle.DUO, 10, 8, 110, 108,
                0, 0, 0, 0, 9f);
        Object renderer = newRenderer();
        Method method = renderer.getClass().getMethod("drawPositioned", Canvas.class, RingGeometry.class,
                int.class, int.class, int.class, float.class);
        for (int battery : new int[] {0, 50, 100}) {
            Canvas canvas = new Canvas();
            method.invoke(renderer, canvas, geometry, battery, 0xffeeeeee, 0xff55cc77, 1f);
            require(canvas.arcs.size() == (battery == 0 ? 1 : 2),
                    "A closed 360-degree contour must retain its track and nonzero fill");
            arc(canvas, 0, 90, 360, 48, 9f);
            if (battery == 50) arc(canvas, 1, 90, 180, 255, 9f);
            if (battery == 100) arc(canvas, 1, 90, 360, 255, 9f);
        }
    }

    private static void closedCircularTransferDrawsFullTrackTraceAndFill() throws Exception {
        RingGeometry geometry = new RingGeometry();
        geometry.setCircularOpenings(DualStyle.DUO, 10, 8, 110, 108,
                0, 0, 0, 0, 9f);
        Canvas canvas = new Canvas();
        Object renderer = newRenderer();
        Method method = renderer.getClass().getMethod("drawTransfer", Canvas.class, RingGeometry.class,
                int.class, int.class, boolean.class, float.class, float.class,
                int.class, float.class, boolean.class, float.class, float.class);
        Object handled = method.invoke(renderer, canvas, geometry, 0xffeeeeee, 48, true,
                .5f, 1f, 0xff55cc77, 1f, false, 0f, 1f);

        require(Boolean.TRUE.equals(handled), "A valid closed circle must use the native transfer renderer");
        require(canvas.arcs.size() == 3, "Full transfer track, trace and fill must each draw a complete arc");
        arc(canvas, 0, 90, 360, 48, 9f);
        arc(canvas, 1, 90, 360, 24, 9f);
        arc(canvas, 2, 90, 360, 255, 9f);
    }

    private static void openingRetractionErasesCounterClockwiseAndIntersectsTheChargeSuffix() throws Exception {
        RingGeometry geometry = new RingGeometry();
        geometry.setCircularOpenings(DualStyle.DUO, 0, 0, 100, 100,
                0, 0, 60, 60, 6f);

        Canvas beforeCharge = new Canvas();
        drawRetractingTransfer(beforeCharge, geometry, .5f, .375f);
        require(beforeCharge.pathDrawCount == 0 && beforeCharge.lines.isEmpty(),
                "Opening retraction must retain native circular arcs");
        require(beforeCharge.arcs.size() == 2, "Retraction must draw just the remaining track and charge");
        // The source contour runs from 30 to -210 degrees counter-clockwise. Its first 90
        // degrees are erased, leaving -60 to -210; Canvas draws that suffix in reverse.
        arc(beforeCharge, 0, 150, 150, 48, 6f);
        arc(beforeCharge, 1, 150, 120, 255, 6f);

        Canvas throughCharge = new Canvas();
        drawRetractingTransfer(throughCharge, geometry, .5f, .75f);
        require(throughCharge.arcs.size() == 2, "The charge must retract with its remaining track");
        arc(throughCharge, 0, 150, 60, 48, 6f);
        arc(throughCharge, 1, 150, 60, 255, 6f);

        Canvas erased = new Canvas();
        drawRetractingTransfer(erased, geometry, .5f, 1f);
        require(erased.arcs.isEmpty() && erased.lines.isEmpty() && erased.circles.isEmpty()
                        && erased.pathDrawCount == 0,
                "Complete retraction must leave no track or charged stroke behind");
    }

    private static void openingRetractionUsesVisibleLengthAroundContentCutouts() throws Exception {
        RingGeometry geometry = new RingGeometry();
        geometry.setCircularOpenings(DualStyle.DUO, 0, 0, 100, 100,
                0, 0, 60, 60, 6f);
        geometry.setContentCutouts(new float[] {0, 30, 15, 70}, 0f);
        Canvas full = new Canvas();
        drawRetractingTransfer(full, geometry, 0f, 0f);
        require(full.arcs.size() == 2, "The left content cutout must split the native contour");
        float visibleSweep = full.arcs.get(0)[5] + full.arcs.get(1)[5];

        Canvas partial = new Canvas();
        drawRetractingTransfer(partial, geometry, 0f, .375f);
        require(partial.pathDrawCount == 0 && partial.arcs.size() == 2,
                "Retraction must preserve the cutout's two native visible runs");
        arc(partial, 0, full.arcs.get(0)[4],
                full.arcs.get(0)[5] - visibleSweep * .375f, 48, 6f);
        arc(partial, 1, full.arcs.get(1)[4], full.arcs.get(1)[5], 48, 6f);
    }

    private static void drawRetractingTransfer(Canvas canvas, RingGeometry geometry,
                                                float fillProgress, float retraction) throws Exception {
        Object renderer = newRenderer();
        Method method = renderer.getClass().getMethod("drawTransfer", Canvas.class, RingGeometry.class,
                int.class, int.class, boolean.class, float.class, float.class,
                int.class, float.class, boolean.class, float.class, float.class, float.class);
        Object handled = method.invoke(renderer, canvas, geometry, 0xffeeeeee, 48, true,
                0f, 0f, 0xff55cc77, fillProgress, false, 0f, 1f, retraction);
        require(Boolean.TRUE.equals(handled), "A valid retracting circle must use the native renderer");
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
        draw(newRenderer(), canvas, geometry, new RectF(10, 8, 110, 108), topHalfAngle,
                bottomHalfAngle, battery, trackTint, batteryTint, weight, opacity);
    }

    private static Object newRenderer() throws Exception {
        Class<?> type = Class.forName(RENDERER);
        Constructor<?> constructor = type.getConstructor();
        return constructor.newInstance();
    }

    private static void draw(Object renderer, Canvas canvas, RingGeometry geometry, RectF ring,
                             int battery) throws Exception {
        draw(renderer, canvas, geometry, ring, 12, 18, battery,
                0xffeeeeee, 0xff55cc77, 1.2f, 1f);
    }

    private static void draw(Object renderer, Canvas canvas, RingGeometry geometry, RectF ring,
                             float topHalfAngle, float bottomHalfAngle, int battery,
                             int trackTint, int batteryTint, float weight, float opacity) throws Exception {
        Class<?> type = Class.forName(RENDERER);
        Method method = type.getMethod("draw", Canvas.class, RingGeometry.class, RectF.class,
                float.class, float.class, int.class, int.class, int.class, float.class, float.class);
        method.invoke(renderer, canvas, geometry, ring,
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
