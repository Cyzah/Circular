package com.cyzah.circular.core.graphics;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import com.cyzah.circular.core.graphics.animation.OpeningBatteryMorph;
import com.cyzah.circular.core.graphics.geometry.RingGeometry;
import com.cyzah.circular.core.network.IconState;
import com.cyzah.circular.domain.settings.BatteryNumberPlacement;
import com.cyzah.circular.domain.settings.ContentOffsets;
import com.cyzah.circular.domain.settings.DualStyle;
import java.lang.reflect.Field;
import sun.misc.Unsafe;

/** Checks actual animation draw bounds, rather than just the final target coordinates. */
public final class DuoSignalMotionTest {
    private static final Unsafe UNSAFE = unsafe();

    public static void main(String[] args) throws Exception {
        singleDuoConnectedDotsFollowTheBatteryCircle();
        singleDuoDrawsOnlyItsOwnCompressedRow();
        singleDuoPanelMotionUsesTheSameCurvedEndpoint();
        openingRingPreservesTheInitialSignalRows();
        openingMotionKeepsDrawBoundsContinuous();
        for (boolean rtl : new boolean[] {false, true}) {
            for (float wifi : new float[] {0, 1}) {
                for (int direction : new int[] {-1, 1}) {
                    for (int frame = 0; frame <= 100; frame++) {
                        float progress = (direction > 0 ? frame : 100 - frame) / 100f;
                        Canvas canvas = render(progress, wifi, rtl);
                        for (int row = 0; row < 2; row++) {
                            for (int dot = 0; dot < 4; dot++) {
                                float[] bounds = canvas.roundRects.get(row * 4 + dot);
                                requireFiniteBounds(bounds, progress, row, dot, wifi, rtl);
                                if ((progress == 0.0f || progress == 1.0f)
                                        && (bounds[2] <= bounds[0] || bounds[3] <= bounds[1])) {
                                    throw new AssertionError("DUO endpoint dot lost its size: progress=" + progress
                                            + " row=" + row + " dot=" + dot + " wifi=" + wifi
                                            + " rtl=" + rtl);
                                }
                            }
                        }
                    }
                }
            }
        }
        System.out.println("PASS DUO keeps all eight signal elements throughout split and merge");
    }

    private static void singleDuoConnectedDotsFollowTheBatteryCircle() {
        DuoSignalRenderer renderer = new DuoSignalRenderer();
        IconState state = new IconState();
        state.simPresent = state.mobileKnown = state.inService = true;
        state.mobileLevel = 4;
        for (int slot : new int[] {0, 1}) {
            state.mobileSlot = slot;
            Canvas canvas = new Canvas();
            renderer.draw(canvas, state, -1, 1.2f, 1f, 1f, 0);
            if (canvas.roundRects.size() != 4) throw new AssertionError(
                    "Connected single DUO must retain all four signal dots");
            for (float[] bounds : canvas.roundRects) {
                float x = (bounds[0] + bounds[2]) / 2f;
                float y = (bounds[1] + bounds[3]) / 2f;
                close(50f, (float) Math.hypot(x - 60f, y - 58f),
                        "Connected single DUO dot center must lie on the battery circle");
            }
        }
    }

    private static void singleDuoDrawsOnlyItsOwnCompressedRow() {
        DuoSignalRenderer renderer = new DuoSignalRenderer();
        IconState state = new IconState();
        state.simPresent = state.mobileKnown = state.inService = true;
        state.mobileLevel = 3;
        float[] xs = {43.69f, 54.56f, 65.43f, 76.31f};
        float[] tops = {56.25f, 53.25f, 49.25f, 45.75f};
        float[] dockedXs = {33.28373f, 50.66003f, 69.33997f, 86.71627f};
        float[] dockedYs = {100.26394f, 107.11990f, 107.11990f, 100.26394f};
        for (int slot : new int[] {0, 1}) {
            state.mobileSlot = slot;
            for (float progress : new float[] {0, .25f, .5f, .75f, 1, .5f, 0}) {
                Canvas canvas = new Canvas();
                renderer.draw(canvas, state, -1, 1.2f, 1f, progress, 0);
                if (canvas.roundRects.size() != 4) throw new AssertionError("Single DUO must draw four elements in either slot");
                for (int bar = 0; bar < 4; bar++) {
                    float[] bounds = canvas.roundRects.get(bar);
                    float radius = 3.25f + (5.88f - 3.25f) * progress;
                    float x = xs[bar] + (dockedXs[bar] - xs[bar]) * progress;
                    float top = tops[bar] + (dockedYs[bar] - tops[bar]) * progress - radius;
                    float bottom = 64.25f + (dockedYs[bar] - 64.25f) * progress + radius;
                    close(x - radius, bounds[0], "Single DUO morph left");
                    close(x + radius, bounds[2], "Single DUO morph right");
                    close(top, bounds[1], "Single DUO compressed top");
                    close(bottom, bounds[3], "Single DUO compressed bottom");
                    if (canvas.roundRectAlphas.get(bar) != (bar < 3 ? 255 : 48))
                        throw new AssertionError("Single DUO must use the sole subscription strength");
                }
            }
        }
        state.inService = false;
        Canvas crossed = new Canvas();
        renderer.draw(crossed, state, -1, 1.2f, 1f, 1f, 0);
        if (crossed.pathDrawCount != 1 || crossed.roundRects.size() != 2)
            throw new AssertionError("No-service DUO must draw one cross without covered center dots");
        Canvas hidden = new Canvas();
        renderer.draw(hidden, state, -1, 1.2f, 1f, 0f, IconPainter.MASK_HIDE_SIGNALS);
        if (!hidden.roundRects.isEmpty() || hidden.pathDrawCount != 0)
            throw new AssertionError("Signal mask must hide the entire single DUO row");
    }

    private static void close(float expected, float actual, String label) {
        if (Math.abs(expected - actual) > .001f) throw new AssertionError(label
                + " expected=" + expected + " actual=" + actual);
    }

    private static void singleDuoPanelMotionUsesTheSameCurvedEndpoint() throws Exception {
        IconState state = new IconState();
        state.simPresent = state.mobileKnown = state.inService = true;
        state.mobileLevel = 4;
        for (boolean rtl : new boolean[] {false, true}) {
            for (int barWeight : new int[] {80, 180}) {
                for (int dotWeight : new int[] {80, 180}) {
                    for (float wifi : new float[] {0f, .5f, 1f}) {
                        Canvas local = new Canvas();
                        new DuoSignalRenderer().draw(local, state, -1, barWeight * .012f, 1f, wifi, 0, dotWeight * .012f);
                        Canvas previous = null;
                        for (int frame = 0; frame <= 200; frame++) {
                            float progress = (frame <= 100 ? frame : 200 - frame) / 100f;
                            Canvas canvas = render(progress, wifi, rtl, false, true, barWeight, dotWeight);
                            for (int bar = 0; bar < 4; bar++) {
                                float[] actual = canvas.roundRects.get(bar);
                                requireFiniteBounds(actual, progress, 0, bar, wifi, rtl);
                                if (progress == 0f) {
                                    float[] expected = local.roundRects.get(bar);
                                    close(20f + expected[0] * .5f, actual[0], "Panel endpoint left");
                                    close(30f + expected[1] * .5f, actual[1], "Panel endpoint top");
                                    close(20f + expected[2] * .5f, actual[2], "Panel endpoint right");
                                    close(30f + expected[3] * .5f, actual[3], "Panel endpoint bottom");
                                }
                                if (previous != null) {
                                    float[] before = previous.roundRects.get(bar);
                                    for (int edge = 0; edge < 4; edge++) {
                                        if (Math.abs(actual[edge] - before[edge]) > 6f) throw new AssertionError(
                                                "Single DUO panel edge jumped during split/merge/reversal");
                                    }
                                }
                            }
                            previous = canvas;
                        }
                    }
                }
            }
        }
    }

    private static void openingRingPreservesTheInitialSignalRows() throws Exception {
        for (boolean rtl : new boolean[] {false, true}) {
            for (float wifi : new float[] {0, 1}) {
                for (float progress : new float[] {0, .001f, .01f}) {
                    Canvas unobstructed = render(progress, wifi, rtl);
                    Canvas opening = render(progress, wifi, rtl, true);
                    for (int element = 0; element < 8; element++) {
                        float[] expected = unobstructed.roundRects.get(element);
                        float[] actual = opening.roundRects.get(element);
                        for (int edge = 0; edge < 4; edge++) {
                            if (!(Math.abs(expected[edge] - actual[edge]) <= .001f)) {
                                throw new AssertionError("Hollow opening ring displaced an interior DUO dot:"
                                        + " progress=" + progress + " wifi=" + wifi + " rtl=" + rtl
                                        + " element=" + element + " edge=" + edge
                                        + " expected=" + expected[edge] + " actual=" + actual[edge]);
                            }
                        }
                    }
                }
            }
        }
    }

    private static void openingMotionKeepsDrawBoundsContinuous() throws Exception {
        for (boolean rtl : new boolean[] {false, true}) {
            for (float wifi : new float[] {0, 1}) {
                for (int direction : new int[] {-1, 1}) {
                    Canvas previous = null;
                    for (int frame = 0; frame <= 5000; frame++) {
                        float progress = (direction > 0 ? frame : 5000 - frame) / 5000f;
                        Canvas current = render(progress, wifi, rtl, true);
                        for (int element = 0; element < 8; element++) {
                            float[] bounds = current.roundRects.get(element);
                            requireFiniteBounds(bounds, progress, element / 4, element % 4, wifi, rtl);
                            if (previous == null) continue;
                            float[] before = previous.roundRects.get(element);
                            if (bounds[2] <= bounds[0] || bounds[3] <= bounds[1]
                                    || before[2] <= before[0] || before[3] <= before[1]) continue;
                            float deltaX = Math.abs((bounds[0] + bounds[2] - before[0] - before[2]) / 2);
                            if (!(deltaX <= 1.0f)) {
                                throw new AssertionError("Opening ring caused a DUO signal jump:"
                                        + " progress=" + progress + " wifi=" + wifi + " rtl=" + rtl
                                        + " element=" + element + " deltaX=" + deltaX);
                            }
                        }
                        previous = current;
                    }
                }
            }
        }
    }

    private static void requireFiniteBounds(
            float[] bounds,
            float progress,
            int row,
            int dot,
            float wifi,
            boolean rtl) {
        for (float value : bounds) {
            if (!Float.isFinite(value)) {
                throw new AssertionError("DUO dot has non-finite bounds: progress=" + progress
                        + " row=" + row + " dot=" + dot + " wifi=" + wifi
                        + " rtl=" + rtl);
            }
        }
        if (bounds[2] < bounds[0] || bounds[3] < bounds[1]) {
            throw new AssertionError("DUO dot bounds reversed: progress=" + progress
                    + " row=" + row + " dot=" + dot + " wifi=" + wifi
                    + " rtl=" + rtl);
        }
    }

    private static Canvas render(float progress, float wifi, boolean rtl) throws Exception {
        return render(progress, wifi, rtl, false);
    }

    private static Canvas render(float progress, float wifi, boolean rtl, boolean opening) throws Exception {
        return render(progress, wifi, rtl, opening, false, 100, 100);
    }

    private static Canvas render(float progress, float wifi, boolean rtl, boolean opening,
            boolean single, int barWeight, int dotWeight) throws Exception {
        IconPainter painter = (IconPainter) UNSAFE.allocateInstance(IconPainter.class);
        RingContentOutline topContent = (RingContentOutline) UNSAFE.allocateInstance(RingContentOutline.class);
        set(topContent, "parts", new java.util.ArrayList<>());
        set(topContent, "cachedCount", -1);
        set(painter, "topContent", topContent);
        set(painter, "duoRenderer", UNSAFE.allocateInstance(DuoStyleRenderer.class));
        set(painter, "networkPaint", new Paint());
        set(painter, "textMetrics", new Paint.FontMetrics());
        set(painter, "technologyPercent", 100);
        painter.setContentOffsets(ContentOffsets.DEFAULT);
        painter.setSignalWeightPercent(barWeight);
        painter.setDuoSingleDotWeightPercent(dotWeight);
        StackedSignals signals = (StackedSignals) UNSAFE.allocateInstance(StackedSignals.class);
        set(signals, "barPaint", new Paint());
        set(signals, "rect", new RectF());
        StackedOverlayRenderer overlay = new StackedOverlayRenderer();
        overlay.setLabelsEnabled(false);
        overlay.frame(100, 220, 75, progress, progress, 20, 30, .5f, .5f, 1,
                progress, wifi, 0, -1, barWeight, rtl, false, true,
                DualStyle.DUO, BatteryNumberPlacement.INSIDE);
        if (opening) {
            RingGeometry ring = new RingGeometry();
            ring.setCircular(DualStyle.DUO, 10, 8, 110, 108, 18, 55, 9);
            OpeningBatteryMorph battery = new OpeningBatteryMorph();
            battery.update(ring, 20, 30, .5f, .5f, 110, 61, 42, 20, progress);
            if (!battery.valid) throw new AssertionError("Invalid opening ring fixture");
            float endpointX = 20 + ring.startX * .5f;
            float endpointY = 30 + ring.startY * .5f;
            overlay.setBatteryObstacle(new RectF(battery.left, battery.top, battery.right, battery.bottom),
                    new RectF(endpointX - 2.25f, endpointY - 2.25f, endpointX + 2.25f, endpointY + 2.25f));
            overlay.setOpeningBatteryObstacle(battery, new RectF(110, 61, 152, 81));
        }
        IconState state = new IconState();
        state.simPresent = true;
        state.secondarySimPresent = !single;
        state.mobileKnown = state.secondaryKnown = true;
        state.inService = state.secondaryInService = true;
        state.mobileLevel = state.secondaryLevel = 4;
        state.mobileSlot = 0;
        state.secondarySlot = 1;
        Canvas canvas = new Canvas();
        overlay.draw(canvas, painter, painter, signals, new StackedSignals.Target(), state, null, null);
        if (canvas.roundRects.size() != (single ? 4 : 8)) throw new AssertionError("Wrong DUO signal element count");
        return canvas;
    }

    private static void set(Object owner, String name, Object value) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(owner, value);
    }

    private static Unsafe unsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }
}
