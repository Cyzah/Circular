package com.cyzah.circular.core.graphics;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import com.cyzah.circular.core.graphics.animation.OpeningBatteryMorph;
import com.cyzah.circular.core.graphics.geometry.IconGeometry;
import com.cyzah.circular.core.graphics.geometry.RingGeometry;
import com.cyzah.circular.core.graphics.geometry.StackedOverlayLayout;
import com.cyzah.circular.core.network.IconState;
import com.cyzah.circular.domain.settings.BatteryNumberPlacement;
import com.cyzah.circular.domain.settings.ContentOffsets;
import com.cyzah.circular.domain.settings.DualStyle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import sun.misc.Unsafe;

/** Runs real painter/overlay geometry on the host, without pushing files to a device. */
public final class LayeredContentGroupingTest {
    private static final float UNIT = .5f, WEIGHT = 1.2f;
    private static final Unsafe UNSAFE = unsafe();
    private interface Check { void run() throws Exception; }

    public static void main(String[] args) throws Exception {
        Check[] checks = {LayeredContentGroupingTest::openingContourKeepsClearSignalElementsAtTheirOwnPositions,
                LayeredContentGroupingTest::staticDotsShareTheBottomOffset,
                LayeredContentGroupingTest::noServiceCrossesStayWithTheirRows,
                LayeredContentGroupingTest::openingBoundsContainBothRowsAsOneBottomGroup,
                LayeredContentGroupingTest::animationTargetsUseTheSameBottomGroup,
                LayeredContentGroupingTest::layeredBatteryNumbersKeepTheNeutralHostTint,
                LayeredContentGroupingTest::groupedBatteryNumbersKeepTheNeutralHostTint,
                LayeredContentGroupingTest::capsuleBatteryNumbersKeepTheNeutralHostTint,
                LayeredContentGroupingTest::duoBatteryNumbersKeepTheNeutralHostTint,
                LayeredContentGroupingTest::technologyMaskKeepsTheBatteryReadout,
                LayeredContentGroupingTest::technologyMaskKeepsTheWifiGlyph,
                LayeredContentGroupingTest::duoTechnologyRequiresItsOwnCachedText,
                LayeredContentGroupingTest::mergedBatteryNumbersIgnoreEarlierReadoutAlignment,
                LayeredContentGroupingTest::glyphBoundsStaySeparateFromDigitBounds,
                LayeredContentGroupingTest::capsuleGlyphOnlyKeepsTheWifiGroupCentered,
                LayeredContentGroupingTest::duoReadoutRefitsAfterGlyphOrPlacementChanges,
                LayeredContentGroupingTest::chargeGlyphReadoutStaysInsideItsFittedSlot,
                LayeredContentGroupingTest::duoDoesNotReopenTheTopAfterTheNumberMovesInside,
                LayeredContentGroupingTest::duoKeepsTheShiftedReadoutOutlineAcrossTheMidpoint,
                LayeredContentGroupingTest::capsuleKeepsItsOriginalTopOpening,
                LayeredContentGroupingTest::capsuleSplitKeepsItsSixRetainedDotsVisible,
                LayeredContentGroupingTest::singleSignalsDrawTheirOriginalDotPrimitives,
                LayeredContentGroupingTest::singleCapsuleSplitStartsAtItsThreePaintedDots,
                LayeredContentGroupingTest::projectedCapsuleDotsShareTheRealIndependentAxes};
        int failures = 0;
        for (Check check : checks) {
            try { check.run(); }
            catch (Throwable error) { failures++; error.printStackTrace(System.out); }
        }
        if (failures > 0) throw new AssertionError(failures + " layered grouping checks failed");
        System.out.println("PASS layered content grouping and neutral battery readouts across four styles");
    }

    private static void layeredBatteryNumbersKeepTheNeutralHostTint() throws Exception {
        batteryNumbersKeepTheNeutralHostTint(DualStyle.LAYERED);
    }

    private static void groupedBatteryNumbersKeepTheNeutralHostTint() throws Exception {
        batteryNumbersKeepTheNeutralHostTint(DualStyle.GROUPED);
    }

    private static void capsuleBatteryNumbersKeepTheNeutralHostTint() throws Exception {
        batteryNumbersKeepTheNeutralHostTint(DualStyle.CAPSULE);
    }

    private static void duoBatteryNumbersKeepTheNeutralHostTint() throws Exception {
        batteryNumbersKeepTheNeutralHostTint(DualStyle.DUO);
    }

    private static void technologyMaskKeepsTheBatteryReadout() throws Exception {
        for (DualStyle style : new DualStyle[] {DualStyle.CAPSULE, DualStyle.DUO}) {
            IconPainter painter = technologyMaskPainter(style);
            IconState state = technologyState();
            Canvas complete = new Canvas();
            painter.drawPartMasked(complete, 0, 0, 120, state, -1, false, 7, 1);
            if (complete.textPlacements.size() != 2) {
                throw new AssertionError(style + " fixture must draw both 5G and the battery readout");
            }

            Canvas masked = new Canvas();
            painter.drawPartMasked(masked, 0, 0, 120, state, -1, false,
                    7 | IconPainter.MASK_HIDE_TECHNOLOGY, 1);
            if (masked.textPlacements.size() != 1) {
                throw new AssertionError(style + " independent technology takeover must draw only the battery readout;"
                        + " submitted text count=" + masked.textPlacements.size());
            }
            // The capsule paints its left technology slot before its right battery slot.
            int batteryIndex = style == DualStyle.CAPSULE ? 1 : 0;
            sameTextPlacement(complete, batteryIndex, masked, 0, style + " masked battery readout");
        }
    }

    private static void technologyMaskKeepsTheWifiGlyph() throws Exception {
        for (DualStyle style : new DualStyle[] {DualStyle.CAPSULE, DualStyle.DUO}) {
            for (float progress : new float[] {.5f, 1f}) {
                IconPainter painter = technologyMaskPainter(style);
                IconState state = technologyState();
                // Keep DUO's last data technology available while Wi-Fi fades in.
                painter.drawPartMasked(new Canvas(), 0, 0, 120, state, -1, false, 7, 1);
                state.wifiEnabled = state.wifiConnected = true;
                state.wifiLevel = 3;
                painter.setDuoWifiProgress(progress);

                Canvas complete = new Canvas();
                painter.drawPartMasked(complete, 0, 0, 120, state, -1, false, 7, 1);
                Canvas masked = new Canvas();
                painter.drawPartMasked(masked, 0, 0, 120, state, -1, false,
                        7 | IconPainter.MASK_HIDE_TECHNOLOGY, 1);
                String sample = style + " Wi-Fi progress=" + progress;
                if (complete.pathDrawCount != 3 || masked.pathDrawCount != 3) {
                    throw new AssertionError(sample + " independent technology takeover must retain all three Wi-Fi paths;"
                            + " complete=" + complete.pathDrawCount + " masked=" + masked.pathDrawCount);
                }
                for (int arc = 0; arc < 3; arc++) {
                    close(complete.pathCenters.get(arc)[0], masked.pathCenters.get(arc)[0], sample + " Wi-Fi path X");
                    close(complete.pathCenters.get(arc)[1], masked.pathCenters.get(arc)[1], sample + " Wi-Fi path Y");
                }
                if (masked.textPlacements.size() != 1) {
                    throw new AssertionError(sample + " must retain only the battery text after technology takeover;"
                            + " submitted text count=" + masked.textPlacements.size());
                }
                sameTextPlacement(complete, 0, masked, 0, sample + " masked battery readout");
            }
        }
    }

    private static void duoTechnologyRequiresItsOwnCachedText() throws Exception {
        IconPainter cold = technologyMaskPainter(DualStyle.DUO);
        IconPainter warm = technologyMaskPainter(DualStyle.DUO);
        IconState state = technologyState();
        if (!cold.hasDuoTechnology(state)) {
            throw new AssertionError("A cold DUO painter must accept available live technology");
        }
        warm.drawPartMasked(new Canvas(), 0, 0, 120, state, -1, false, 7, 1);
        state.wifiEnabled = state.wifiConnected = true;
        state.wifiLevel = 3;
        if (!state.centreTechnology().isEmpty() || cold.hasDuoTechnology(state) || !warm.hasDuoTechnology(state)) {
            throw new AssertionError("DUO handoff must distinguish each painter's own cache without warming it");
        }
        cold.setDuoWifiProgress(.5f);
        warm.setDuoWifiProgress(.5f);
        Canvas coldCanvas = new Canvas();
        Canvas warmCanvas = new Canvas();
        int onlyTechnology = 7 | IconPainter.MASK_HIDE_BATTERY_RING | IconPainter.MASK_HIDE_BATTERY
                | IconPainter.MASK_HIDE_WIFI | IconPainter.MASK_HIDE_SIGNALS;
        cold.drawPartMasked(coldCanvas, 0, 0, 120, state, -1, false, onlyTechnology, 1);
        warm.drawPartMasked(warmCanvas, 0, 0, 120, state, -1, false, onlyTechnology, 1);
        if (!coldCanvas.textPlacements.isEmpty() || warmCanvas.textPlacements.size() != 1) {
            throw new AssertionError("Only the prewarmed DUO painter can paint fading technology after Wi-Fi connects");
        }
    }

    private static IconPainter technologyMaskPainter(DualStyle style) throws Exception {
        IconPainter painter = numberPainter(style);
        set(painter, "suffixPaint", new Paint());
        set(painter, "circularRingArcRenderer", new CircularRingArcRenderer());
        // Use simple retained paths: this regression checks draw ownership, not Wi-Fi geometry.
        WifiGlyphRenderer wifi = (WifiGlyphRenderer) UNSAFE.allocateInstance(WifiGlyphRenderer.class);
        Path[] paths = new Path[3];
        for (int arc = 0; arc < paths.length; arc++) {
            paths[arc] = new Path();
            paths[arc].moveTo(40 + arc * 4, 40 + arc * 4);
            paths[arc].lineTo(60, 57);
        }
        set(wifi, "weighted", paths);
        set(wifi, "fillPaint", new Paint());
        set(wifi, "bounds", new RectF(40, 40, 80, 74));
        set(painter, "wifiGlyphs", wifi);
        painter.wifiScale = 1f;
        return painter;
    }

    private static IconState technologyState() {
        IconState state = state();
        state.battery = 88;
        state.wifiKnown = true;
        state.mobileTechnology = "5G";
        return state;
    }

    private static void sameTextPlacement(Canvas expected, int expectedIndex, Canvas actual, int actualIndex,
            String label) {
        float[] before = expected.textPlacements.get(expectedIndex);
        float[] after = actual.textPlacements.get(actualIndex);
        for (int component = 0; component < before.length; component++) {
            close(before[component], after[component], label + " component=" + component);
        }
        if (!expected.textColors.get(expectedIndex).equals(actual.textColors.get(actualIndex))
                || !expected.textAlphas.get(expectedIndex).equals(actual.textAlphas.get(actualIndex))) {
            throw new AssertionError(label + " must retain the battery color and opacity");
        }
    }

    private static void mergedBatteryNumbersIgnoreEarlierReadoutAlignment() throws Exception {
        for (DualStyle style : new DualStyle[] {DualStyle.LAYERED, DualStyle.GROUPED, DualStyle.DUO}) {
            for (boolean swapped : new boolean[] {false, true}) {
                IconPainter painter = numberPainter(style);
                painter.setSwapContents(swapped);
                // The prior control-center inside readout used this shared paint in CENTER mode.
                painter.textPaint.setTextAlign(Paint.Align.CENTER);
                for (int battery : new int[] {8, 88, 100, 88}) {
                    IconState state = state();
                    state.battery = battery;
                    Canvas canvas = new Canvas();
                    int mask = 1 | IconPainter.MASK_HIDE_CENTRE | IconPainter.MASK_HIDE_SIGNALS
                            | IconPainter.MASK_HIDE_WIFI | IconPainter.MASK_HIDE_TECHNOLOGY
                            | IconPainter.MASK_HIDE_BATTERY_RING;
                    painter.drawPartMasked(canvas, 0, 0, 120, state, -1, false, mask, 1);
                    if (canvas.textPlacements.size() != 1) {
                        throw new AssertionError("Expected one merged battery readout for " + style);
                    }
                    float[] submitted = canvas.textPlacements.get(0);
                    float centre = submitted[0] + submitted[2] / 2f;
                    if (submitted[3] == Paint.Align.CENTER.ordinal()) centre -= submitted[2] / 2f;
                    if (submitted[3] == Paint.Align.RIGHT.ordinal()) centre -= submitted[2];
                    close(60f, centre, "Merged battery readout center after inside-number animation: "
                            + style + " swap=" + swapped + " battery=" + battery);
                    if (painter.textPaint.getTextAlign() != Paint.Align.CENTER) {
                        throw new AssertionError("A merged draw must preserve its caller's paint alignment");
                    }
                }
            }
        }
    }

    private static void glyphBoundsStaySeparateFromDigitBounds() throws Exception {
        for (DualStyle style : new DualStyle[] {DualStyle.CAPSULE, DualStyle.DUO}) {
            IconPainter painter = numberPainter(style);
            painter.setShowChargeGlyph(true);
            IconState state = state();
            state.battery = 88;
            state.charging = true;

            RectF digits = new RectF();
            RectF readout = new RectF();
            painter.batteryDigitsBounds(state, digits);
            painter.batteryReadoutBounds(state, readout);
            if (digits.isEmpty() || readout.isEmpty() || readout.width() <= digits.width()) {
                throw new AssertionError(style + " must return digits-only bounds separately from the charge glyph: digits="
                        + digits.width() + " readout=" + readout.width());
            }

            painter.setShowPercent(false);
            painter.batteryDigitsBounds(state, digits);
            painter.batteryReadoutBounds(state, readout);
            if (!digits.isEmpty() || readout.isEmpty()) {
                throw new AssertionError(style + " glyph-only readout must have no digits bounds");
            }
        }
    }

    private static void capsuleGlyphOnlyKeepsTheWifiGroupCentered() throws Exception {
        IconPainter painter = numberPainter(DualStyle.CAPSULE);
        painter.setCapsuleCentred(true);
        painter.setShowPercent(false);
        painter.setShowChargeGlyph(true);
        painter.wifiScale = 1f;
        IconState state = state();
        state.battery = 88;
        state.charging = true;
        state.wifiKnown = state.wifiEnabled = state.wifiConnected = true;
        RectF readout = new RectF();
        painter.batteryReadoutBounds(state, readout);
        CapsuleStyleRenderer renderer = (CapsuleStyleRenderer) field(painter, "capsuleRenderer");
        float wifiLeft = renderer.textX(painter, state) - 20.8f * renderer.scale(painter);
        close(60f, (wifiLeft + readout.right) / 2f, "Capsule Wi-Fi and glyph-only group center");
    }

    private static void duoReadoutRefitsAfterGlyphOrPlacementChanges() throws Exception {
        for (int change = 0; change < 3; change++) {
            for (boolean before : new boolean[] {false, true}) {
                IconPainter warmed = numberPainter(DualStyle.DUO);
                warmed.setBatteryText(160);
                warmed.setShowChargeGlyph(change != 0 || before);
                warmed.setSwapContents(change == 2 && before);
                IconState state = state();
                state.battery = 100;
                state.charging = change != 1 || before;
                RectF actual = new RectF();
                warmed.batteryReadoutBounds(state, actual);

                if (change == 0) warmed.setShowChargeGlyph(!before);
                if (change == 1) state.charging = !before;
                if (change == 2) warmed.setSwapContents(!before);
                warmed.batteryReadoutBounds(state, actual);

                IconPainter fresh = numberPainter(DualStyle.DUO);
                fresh.setBatteryText(160);
                fresh.setShowChargeGlyph(change != 0 || !before);
                fresh.setSwapContents(change == 2 && !before);
                RectF expected = new RectF();
                fresh.batteryReadoutBounds(state, expected);
                close(expected.width(), actual.width(), "DUO refitted readout width after change " + change);
                close(expected.height(), actual.height(), "DUO refitted readout height after change " + change);
            }
        }
    }

    private static void chargeGlyphReadoutStaysInsideItsFittedSlot() throws Exception {
        for (DualStyle style : new DualStyle[] {DualStyle.LAYERED, DualStyle.GROUPED, DualStyle.DUO}) {
            for (boolean swapped : new boolean[] {false, true}) {
                IconPainter painter = numberPainter(style);
                painter.setBatteryText(160);
                painter.setShowChargeGlyph(true);
                painter.setSwapContents(swapped);
                IconState state = state();
                state.battery = 100;
                state.charging = true;
                RectF readout = new RectF();
                painter.batteryReadoutBounds(state, readout);
                float slotWidth = swapped ? 92f : 82f;
                if (readout.width() > slotWidth + .001f) {
                    throw new AssertionError(style + " charging readout exceeds its fitted slot: width="
                            + readout.width() + " slot=" + slotWidth);
                }
            }
        }
    }

    private static void duoDoesNotReopenTheTopAfterTheNumberMovesInside() throws Exception {
        IconPainter painter = numberPainter(DualStyle.DUO);
        DuoStyleRenderer renderer = (DuoStyleRenderer) field(painter, "duoRenderer");
        Method prepare = DuoStyleRenderer.class.getDeclaredMethod("prepareRingGeometry",
                IconState.class, float.class, float.class, float.class, float.class);
        prepare.setAccessible(true);
        for (float below : new float[] {.5f, .5001f, .75f, 1f}) {
            prepare.invoke(renderer, state(), 0f, 20f, 1f - below, below);
            if (painter.batteryRingGeometry.topHalfAngle != 0f) {
                throw new AssertionError("DUO must keep the top closed after its number enters the ring: below="
                        + below + " gap=" + painter.batteryRingGeometry.topHalfAngle);
            }
        }
    }

    /** Checks submitted ink primitives, not font rasterization in the host fixtures. */
    private static void duoKeepsTheShiftedReadoutOutlineAcrossTheMidpoint() throws Exception {
        IconPainter painter = numberPainter(DualStyle.DUO);
        painter.textPaint.setTextSize(24);
        painter.numberBounds.set(0, -24, 24, 0);
        IconState state = state();
        state.battery = 88;
        Object renderer = field(painter, "duoRenderer");
        Method outline = DuoStyleRenderer.class.getDeclaredMethod("topContentOutline",
                IconState.class, float.class, float.class);
        outline.setAccessible(true);
        // below progress, vertical half-pixel offset, drawn baseline, submitted outlines
        float[][] cases = {{.4999f, -40, 29.9912f, 1}, {.5f, -40, 30f, 1},
                {.5001f, -40, 30.0088f, 1}, {.75f, 0, 92f, 0}, {1f, 0, 114f, 0},
                {.75f, -48, 44f, 1}, {1f, -48, 66f, 1}};
        for (float[] sample : cases) {
            int offset = (int) sample[1];
            painter.setContentOffsets(new ContentOffsets(0, offset, 0, 0, 0, offset));
            outline.invoke(renderer, state, 24f, sample[0]);
            java.util.List<?> parts = submittedParts(painter);
            if (parts.size() != (int) sample[3]) {
                throw new AssertionError("DUO must retain the ink outline while shifted digits reach the upper half; below="
                        + sample[0] + " offset=" + offset + " expected parts=" + (int) sample[3]
                        + " submitted parts=" + parts.size());
            }
            if (parts.isEmpty()) continue;
            Object part = parts.get(0);
            java.util.List<?> key = (java.util.List<?>) field(part, "key");
            if (!Integer.valueOf(0).equals(key.get(0)) || !"88".equals(key.get(1))) {
                throw new AssertionError("DUO must submit its actual battery digits");
            }
            close(48, (Float) field(part, "x"), "Shifted DUO digit left");
            close(sample[2], (Float) field(part, "y"), "Shifted DUO digit baseline");
        }
    }

    private static void capsuleKeepsItsOriginalTopOpening() throws Exception {
        for (boolean dualSim : new boolean[] {false, true}) {
        for (float weight : new float[] {.96f, 1.2f, 2.16f}) {
            for (boolean cross : new boolean[] {false, true}) {
                IconPainter painter = numberPainter(DualStyle.CAPSULE);
                set(painter, "weight", weight);
                set(painter, "capsuleAspect", 1.2f);
                set(painter, "contentCutoutBounds", new float[16]);
                set(painter, "originalContentBounds", new float[16]);
                painter.setContentOffsets(new ContentOffsets(4, 7, 0, 0, 0, 0));
                IconState state = state();
                state.secondarySimPresent = dualSim;
                state.battery = 88;
                state.inService = !cross;
                painter.batteryRingGeometry.setCircular(DualStyle.LAYERED, 10, 8, 110, 108, 25, 55, 9);
                painter.batteryRingGeometry.setTopContentOutline(new float[] {35, -10, 85, -10, 85, 34, 35, 34});
                CapsuleStyleRenderer renderer = (CapsuleStyleRenderer) field(painter, "capsuleRenderer");
                renderer.updateRingGeometry(painter, state);
                Object frame = field(renderer, "frame");
                float centreX = (Float) field(frame, "centreX");
                float topX = (Float) field(frame, "topX");
                float halfTop = (Float) field(frame, "halfTop");
                close(centreX + topX - halfTop, painter.batteryRingGeometry.topLeftX, "Capsule original top-left port");
                close(centreX + topX + halfTop, painter.batteryRingGeometry.topRightX, "Capsule original top-right port");
                if (!submittedParts(painter).isEmpty() || painter.batteryRingGeometry.hasTopContentOutline()) {
                    throw new AssertionError("Capsule must retain its original top opening without glyph-shaped clipping");
                }
            }
        }
        }
    }

    private static void singleSignalsDrawTheirOriginalDotPrimitives() throws Exception {
        for (DualStyle style : new DualStyle[] {DualStyle.LAYERED, DualStyle.CAPSULE}) {
            for (int slot : new int[] {0, 1}) {
                for (boolean wifi : new boolean[] {false, true}) {
                    for (boolean noService : new boolean[] {false, true}) {
                        for (int offset : new int[] {0, 8}) {
                            IconPainter painter = singleSignalPainter(style, offset);
                            IconState state = state();
                            state.secondarySimPresent = false;
                            state.mobileSlot = slot;
                            state.secondarySlot = 1 - slot;
                            state.inService = !noService;
                            state.wifiKnown = true;
                            state.wifiEnabled = state.wifiConnected = wifi;
                            Canvas canvas = new Canvas();
                            int mask = (style == DualStyle.CAPSULE ? 1 : 4)
                                    | IconPainter.MASK_HIDE_CENTRE | IconPainter.MASK_HIDE_WIFI
                                    | IconPainter.MASK_HIDE_BATTERY | IconPainter.MASK_HIDE_BATTERY_RING;
                            painter.drawPartMasked(canvas, 0, 0, 120 * UNIT, state, -1, false, mask, 1);
                            String sample = style + " slot=" + slot + " wifi=" + wifi
                                    + " noService=" + noService + " offset=" + offset;
                            int dotCount = style == DualStyle.CAPSULE ? 3 : 4;
                            int visibleCount = noService ? 2 : dotCount;
                            if (canvas.circles.size() != visibleCount || !canvas.roundRects.isEmpty()) {
                                throw new AssertionError("Single signal must submit its original circles: " + sample
                                        + " circles=" + canvas.circles.size()
                                        + " bars=" + canvas.roundRects.size());
                            }
                            for (int index = 0; index < visibleCount; index++) {
                                int dot = noService && index == 1 ? dotCount - 1 : index;
                                float[] circle = canvas.circles.get(index);
                                // The host Canvas records local primitives before its ignored transforms.
                                float x = style == DualStyle.CAPSULE ? 78.6864f + dot * 22.7136f
                                        : IconGeometry.singleDotX(dot, WEIGHT);
                                float y = style == DualStyle.CAPSULE ? 104f
                                        : IconGeometry.singleDotY(dot, WEIGHT);
                                close(x + offset, circle[0], "Single dot X: " + sample + " dot=" + dot);
                                close(y - offset, circle[1], "Single dot Y: " + sample + " dot=" + dot);
                                close(style == DualStyle.CAPSULE ? 5.1168f : 5.88f, circle[2],
                                        "Single dot radius: " + sample);
                            }
                            if (canvas.pathCenters.size() != (noService ? 1 : 0)) {
                                throw new AssertionError("Only the unique SIM's no-service cross may be drawn: " + sample);
                            }
                            if (noService) {
                                close((style == DualStyle.CAPSULE ? 101.4f : 60f) + offset,
                                        canvas.pathCenters.get(0)[0], "Single cross X: " + sample);
                                close((style == DualStyle.CAPSULE ? 104f : IconGeometry.singleDotY(1, WEIGHT)) - offset,
                                        canvas.pathCenters.get(0)[1], "Single cross Y: " + sample);
                            }
                        }
                    }
                }
            }
        }
    }

    private static void singleCapsuleSplitStartsAtItsThreePaintedDots() throws Exception {
        for (int slot : new int[] {0, 1}) {
            for (boolean wifi : new boolean[] {false, true}) {
                for (boolean noService : new boolean[] {false, true}) {
                    for (int offset : new int[] {0, 8}) {
                        for (boolean rtl : new boolean[] {false, true}) {
                            IconPainter painter = singleSignalPainter(DualStyle.CAPSULE, offset);
                            IconState state = state();
                            state.secondarySimPresent = false;
                            state.mobileSlot = slot;
                            state.secondarySlot = 1 - slot;
                            state.mobileLevel = 3;
                            state.inService = !noService;
                            state.wifiKnown = true;
                            state.wifiEnabled = state.wifiConnected = wifi;
                            StackedSignals signals = (StackedSignals) UNSAFE.allocateInstance(StackedSignals.class);
                            set(signals, "barPaint", new Paint());
                            set(signals, "rect", new RectF());
                            StackedSignals.Target target = new StackedSignals.Target();
                            StackedOverlayRenderer overlay = new StackedOverlayRenderer();
                            overlay.setLabelsEnabled(false);
                            overlay.frame(100, 220, 75, 0, 0, 20, 30, UNIT, UNIT, 1,
                                    0, 0, 2.5584f, -1, 100, rtl, false, true,
                                    DualStyle.CAPSULE, BatteryNumberPlacement.INSIDE);
                            Canvas canvas = new Canvas();
                            overlay.draw(canvas, painter, painter, signals, target, state, null, null);
                            String sample = "slot=" + slot + " wifi=" + wifi + " noService=" + noService
                                    + " offset=" + offset + " rtl=" + rtl;
                            if (canvas.roundRects.size() != 4 || !target.preserveRetainedDots) {
                                throw new AssertionError("Single capsule must retain three dots and one merging slot: " + sample);
                            }
                            for (int element = 0; element < 4; element++) {
                                int dot = Math.min(2, element);
                                if (rtl) dot = 2 - dot;
                                close(20 + (37.2864f + dot * 22.7136f + offset) * UNIT,
                                        target.x[element], "Single capsule endpoint X: " + sample);
                                close(30 + (112f - offset) * UNIT, target.y[element],
                                        "Single capsule endpoint Y: " + sample);
                                close(2.5584f, target.radius[element], "Single capsule endpoint radius: " + sample);
                                close(0, target.width[element], "Single capsule target must use circular width: " + sample);
                                close(0, target.height[element], "Single capsule target must use circular height: " + sample);
                                if (target.mergeFade[element] != (element == 3)) {
                                    throw new AssertionError("Only the duplicated fourth capsule slot may merge: " + sample);
                                }
                                if (element == 3) {
                                    close(target.x[2], target.x[3], "Single capsule duplicated endpoint X: " + sample);
                                    close(0, canvas.roundRectAlphas.get(3), "Single capsule duplicated slot alpha: " + sample);
                                } else {
                                    float[] bounds = canvas.roundRects.get(element);
                                    close(target.x[element], (bounds[0] + bounds[2]) / 2,
                                            "Single capsule painted endpoint X: " + sample);
                                    close(target.y[element], (bounds[1] + bounds[3]) / 2,
                                            "Single capsule painted endpoint Y: " + sample);
                                    close(5.1168f, bounds[2] - bounds[0], "Single capsule endpoint diameter: " + sample);
                                    close(5.1168f, bounds[3] - bounds[1], "Single capsule endpoint height: " + sample);
                                    close(noService ? 48 : (dot == 2 ? 100 : 255), canvas.roundRectAlphas.get(element),
                                            "Single capsule fractional signal fill: " + sample);
                                }
                            }
                            close(20 + (60f + offset) * UNIT, target.rowCrossX[0],
                                    "Single capsule cross must anchor to the static middle dot X: " + sample);
                            close(30 + (112f - offset) * UNIT, target.rowCrossY[0],
                                    "Single capsule cross must anchor to the static middle dot Y: " + sample);
                        }
                    }
                }
            }
        }
    }

    private static IconPainter singleSignalPainter(DualStyle style, int offset) throws Exception {
        IconPainter painter = numberPainter(style);
        painter.setShowPercent(false);
        painter.setCapsuleCentred(true);
        painter.setContentOffsets(new ContentOffsets(0, 0, 0, 0, offset, -offset));
        set(painter, "contentCutoutBounds", new float[16]);
        set(painter, "originalContentBounds", new float[16]);
        WifiGlyphRenderer wifi = (WifiGlyphRenderer) UNSAFE.allocateInstance(WifiGlyphRenderer.class);
        set(wifi, "bounds", new RectF(35, 40, 85, 75));
        set(painter, "wifiGlyphs", wifi);
        painter.wifiScale = 1f;
        return painter;
    }

    private static void projectedCapsuleDotsShareTheRealIndependentAxes() throws Exception {
        final float originX = 17.25f, originY = -8.75f, unitY = .8f;
        for (boolean rtl : new boolean[] {false, true}) {
            for (float unitX : new float[] {.625f, 1.28f}) {
                IconPainter painter = numberPainter(DualStyle.CAPSULE);
                painter.setContentOffsets(new ContentOffsets(14, -10, 12, -14, -8, 18));
                IconState state = state();
                state.battery = 88;
                StackedSignals signals = (StackedSignals) UNSAFE.allocateInstance(StackedSignals.class);
                set(signals, "barPaint", new Paint());
                set(signals, "rect", new RectF());
                StackedOverlayRenderer overlay = new StackedOverlayRenderer();
                overlay.setLabelsEnabled(false);
                StackedSignals.Target target = new StackedSignals.Target();
                float radius = painter.capsuleDotRadius(state);
                if (radius < 4 || painter.capsuleDotX(state, 0, 2) - painter.capsuleDotX(state, 0, 0) < 30
                        || painter.capsuleDotY(state, 1) - painter.capsuleDotY(state, 0) < 80) {
                    throw new AssertionError("Fixture must use a full-size capsule with distinct signal rows");
                }
                for (float progress : new float[] {0, 1, 0}) {
                    overlay.frame(100, 220, 75, progress, progress, originX, originY, unitY, unitY, 1,
                            progress, 0, radius * unitY, -1, 100, rtl, false, true,
                            DualStyle.CAPSULE, BatteryNumberPlacement.INSIDE);
                    overlay.setEndpointHorizontalScale(unitX / unitY);
                    Canvas canvas = new Canvas();
                    overlay.draw(canvas, painter, painter, signals, target, state, null, null);
                    for (int row = 0; row < 2; row++) {
                        for (int dot = 0; dot < 3; dot++) {
                            int endpointDot = rtl ? 2 - dot : dot;
                            float[] bounds = canvas.roundRects.get(row * 4 + dot);
                            if (progress == 0) {
                                close(originX + painter.capsuleDotX(state, row, endpointDot) * unitX,
                                        (bounds[0] + bounds[2]) / 2, "Projected capsule endpoint dot X");
                                close(originY + painter.capsuleDotY(state, row) * unitY,
                                        (bounds[1] + bounds[3]) / 2, "Projected capsule endpoint dot Y");
                                close(2 * radius * unitX, bounds[2] - bounds[0], "Projected capsule dot width");
                                close(2 * radius * unitY, bounds[3] - bounds[1], "Projected capsule dot height");
                            }
                        }
                        close(originX + painter.capsuleDotX(state, row, 1) * unitX,
                                target.rowCrossX[row], "Projected capsule cross anchor X");
                    }
                    close(originX + painter.capsuleTextX(state) * unitX,
                            target.centreX, "Projected capsule label anchor X");
                    overlay.frame(100, 220, 75, progress, progress, originX, originY, unitY, unitY, 1,
                            progress, 0, radius * unitY, -1, 100, rtl, false, true,
                            DualStyle.CAPSULE, BatteryNumberPlacement.INSIDE);
                    Canvas ordinary = new Canvas();
                    overlay.draw(ordinary, painter, painter, signals, target, state, null, null);
                    for (int row = 0; row < 2; row++) {
                        for (int dot = 0; dot < 3; dot++) {
                            float[] bounds = ordinary.roundRects.get(row * 4 + dot);
                            int endpointDot = rtl ? 2 - dot : dot;
                            if (progress == 0) {
                                close(originX + painter.capsuleDotX(state, row, endpointDot) * unitY,
                                        (bounds[0] + bounds[2]) / 2, "Next frame restores ordinary endpoint X scale");
                            } else {
                                for (int edge = 0; edge < 4; edge++) close(bounds[edge],
                                        canvas.roundRects.get(row * 4 + dot)[edge], "Expanded bars keep their native bounds");
                            }
                        }
                    }
                }
                overlay.prepareNativeSignalTarget(painter, state, target, originX, originY, unitY,
                        0, rtl, 100, DualStyle.CAPSULE, BatteryNumberPlacement.INSIDE);
                close(originX + painter.capsuleDotX(state, 0, rtl ? 2 : 0) * unitY, target.x[0],
                        "Native target must retain its canonical scale before its own matrix mapping");
            }
        }
    }

    private static void capsuleSplitKeepsItsSixRetainedDotsVisible() throws Exception {
        for (boolean rtl : new boolean[] {false, true}) {
            IconPainter painter = numberPainter(DualStyle.CAPSULE);
            IconState state = state();
            state.battery = 88;
            float radius = painter.capsuleDotRadius(state) * UNIT;
            state.mobileLevel = 2;
            state.secondaryLevel = 3;
            StackedSignals signals = (StackedSignals) UNSAFE.allocateInstance(StackedSignals.class);
            set(signals, "barPaint", new Paint());
            set(signals, "rect", new RectF());
            StackedOverlayRenderer overlay = new StackedOverlayRenderer();
            overlay.setLabelsEnabled(false);
            StackedSignals.Target target = new StackedSignals.Target();
            for (int frame = 0; frame <= 100; frame++) {
                float progress = frame / 100f;
                float horizontal = StackedOverlayLayout.signalXProgress(progress, BatteryNumberPlacement.INSIDE);
                overlay.frame(100, 220, 75, progress, horizontal, 20, 30, UNIT, UNIT, 1,
                        progress, 0, radius, -1, 100, rtl, false, true,
                        DualStyle.CAPSULE, BatteryNumberPlacement.INSIDE);
                Canvas canvas = new Canvas();
                overlay.draw(canvas, painter, painter, signals, target, state, null, null);
                if (frame == 1) {
                    ((CapsuleStyleRenderer) field(painter, "capsuleRenderer")).updateRingGeometry(painter, state);
                    OpeningBatteryMorph opening = new OpeningBatteryMorph();
                    opening.update(painter.batteryRingGeometry, 20, 30, UNIT, UNIT, 110, 61, 42, 20, progress);
                    if (!opening.valid) throw new AssertionError("Invalid capsule opening fixture");
                    overlay.setBatteryObstacle(new RectF(opening.left, opening.top, opening.right, opening.bottom),
                            new RectF(18, 28, 22, 32));
                    overlay.setOpeningBatteryObstacle(opening, new RectF(110, 61, 152, 81));
                    Canvas routed = new Canvas();
                    overlay.draw(routed, painter, painter, signals, target, state, null, null);
                    overlay.clearBatteryObstacle();
                    for (int row = 0; row < 2; row++) {
                        for (int dot = 0; dot < 3; dot++) {
                            float[] expected = canvas.roundRects.get(row * 4 + dot);
                            float[] actual = routed.roundRects.get(row * 4 + dot);
                            for (int edge = 0; edge < 4; edge++) {
                                close(expected[edge], actual[edge], "Capsule opening displaced an initial dot");
                            }
                        }
                    }
                }
                for (int row = 0; row < 2; row++) {
                    if (progress == 0 && canvas.roundRectAlphas.get(row * 4 + 3) != 0) {
                        throw new AssertionError("Capsule duplicated fourth dot must stay hidden");
                    }
                    for (int dot = 0; dot < 3; dot++) {
                        float[] bounds = canvas.roundRects.get(row * 4 + dot);
                        if (progress == 0) {
                            int endpointDot = rtl ? 2 - dot : dot;
                            close(20 + painter.capsuleDotX(state, row, endpointDot) * UNIT,
                                    (bounds[0] + bounds[2]) / 2, "Capsule initial dot X");
                            close(30 + painter.capsuleDotY(state, row) * UNIT,
                                    (bounds[1] + bounds[3]) / 2, "Capsule initial dot Y");
                            close(radius * 2, bounds[2] - bounds[0], "Capsule initial dot diameter");
                            int bars = row == 0 ? state.card1Bars() : state.card2Bars();
                            close(CapsuleStyleRenderer.dotFill(bars, endpointDot),
                                    canvas.roundRectAlphas.get(row * 4 + dot), "Capsule initial dot alpha");
                        }
                        float minimumWidth = Math.min(radius * 2, 2.6f * 13 / 12);
                        if (bounds[2] - bounds[0] < minimumWidth - .001f
                                || bounds[3] <= bounds[1]) {
                            throw new AssertionError("Capsule retained dot shrank away: progress=" + progress
                                    + " row=" + row + " dot=" + dot + " rtl=" + rtl);
                        }
                        if (dot > 0) {
                            float[] before = canvas.roundRects.get(row * 4 + dot - 1);
                            if (Math.abs((bounds[0] + bounds[2] - before[0] - before[2]) / 2) < 1f) {
                                throw new AssertionError("Capsule retained dots merged at progress=" + progress
                                        + " row=" + row + " dot=" + dot + " rtl=" + rtl);
                            }
                        }
                    }
                }
            }
        }
    }

    /** An empty ring interior is not a solid obstacle during either direction of an opening gesture. */
    private static void openingContourKeepsClearSignalElementsAtTheirOwnPositions() throws Exception {
        int checked = 0;
        for (DualStyle style : new DualStyle[] {
                DualStyle.LAYERED, DualStyle.GROUPED, DualStyle.DUO, DualStyle.CAPSULE}) {
            for (boolean dual : new boolean[] {true, false}) {
                for (boolean rtl : new boolean[] {false, true}) {
                    IconPainter painter = numberPainter(style);
                    painter.setShowPercent(false);
                    set(painter, "contentCutoutBounds", new float[16]);
                    set(painter, "originalContentBounds", new float[16]);
                    IconState state = state();
                    state.battery = 88;
                    state.secondarySimPresent = dual;
                    painter.updateBatteryRingGeometry(state);
                    RingGeometry ring = painter.batteryRingGeometry;
                    if (!ring.valid()) throw new AssertionError("Invalid real ring fixture for " + style);
                    StackedSignals signals = (StackedSignals) UNSAFE.allocateInstance(StackedSignals.class);
                    set(signals, "barPaint", new Paint());
                    set(signals, "rect", new RectF());
                    StackedOverlayRenderer overlay = new StackedOverlayRenderer();
                    overlay.setLabelsEnabled(false);
                    StackedSignals.Target target = new StackedSignals.Target();
                    OpeningBatteryMorph opening = new OpeningBatteryMorph();
                    for (float progress : new float[] {.01f, .02f, .05f, .02f, .01f, .001f, 0}) {
                        String sample = style + " dual=" + dual + " rtl=" + rtl + " progress=" + progress;
                        float horizontal = StackedOverlayLayout.signalXProgress(progress, BatteryNumberPlacement.INSIDE);
                        overlay.frame(100, 220, 75, progress, horizontal, 20, 30, UNIT, UNIT, 1,
                                progress, 0, 0, -1, 100, rtl, false, true,
                                style, BatteryNumberPlacement.INSIDE);
                        overlay.clearBatteryObstacle();
                        Canvas baseline = new Canvas();
                        overlay.draw(baseline, painter, painter, signals, target, state, null, null);
                        opening.update(ring, 20, 30, UNIT, UNIT, 110, 61, 42, 20, progress);
                        if (!opening.valid || opening.bodyAlpha != 0) {
                            throw new AssertionError("Expected an unfilled opening contour: " + sample);
                        }
                        float endpointX = 20 + ring.startX * UNIT;
                        float endpointY = 30 + ring.startY * UNIT;
                        overlay.setBatteryObstacle(new RectF(opening.left, opening.top, opening.right, opening.bottom),
                                new RectF(endpointX - 2.25f, endpointY - 2.25f, endpointX + 2.25f, endpointY + 2.25f));
                        overlay.setOpeningBatteryObstacle(opening, new RectF(110, 61, 152, 81));
                        Canvas routed = new Canvas();
                        overlay.draw(routed, painter, painter, signals, target, state, null, null);
                        int expectedCount = dual ? 8 : 4;
                        if (baseline.roundRects.size() != expectedCount || routed.roundRects.size() != expectedCount) {
                            throw new AssertionError("Signal element count changed at " + sample);
                        }
                        for (int element = 0; element < expectedCount; element++) {
                            float[] expected = baseline.roundRects.get(element);
                            if (baseline.roundRectAlphas.get(element) == 0 || expected[0] >= expected[2]
                                    || expected[1] >= expected[3] || touchesOpeningStroke(expected, opening)) continue;
                            float[] actual = routed.roundRects.get(element);
                            for (int edge = 0; edge < 4; edge++) {
                                close(expected[edge], actual[edge], "Hollow opening moved a clear signal element: "
                                        + sample + " element=" + element + " edge=" + edge);
                            }
                            checked++;
                        }
                    }
                    overlay.clearBatteryObstacle();
                    Canvas clearedReference = new Canvas();
                    overlay.draw(clearedReference, painter, painter, signals, target, state, null, null);
                    overlay.setBatteryObstacle(new RectF(opening.left, opening.top, opening.right, opening.bottom),
                            new RectF(18, 28, 22, 32));
                    Canvas solidFallback = new Canvas();
                    overlay.draw(solidFallback, painter, painter, signals, target, state, null, null);
                    opening.valid = false;
                    overlay.setOpeningBatteryObstacle(opening, new RectF(110, 61, 152, 81));
                    Canvas invalidOpening = new Canvas();
                    overlay.draw(invalidOpening, painter, painter, signals, target, state, null, null);
                    sameSignalBounds(solidFallback, invalidOpening,
                            "Invalid opening must preserve the solid-obstacle fallback for " + style);
                    opening.valid = true;
                    overlay.setOpeningBatteryObstacle(opening, new RectF(110, 61, 152, 81));
                    overlay.draw(new Canvas(), painter, painter, signals, target, state, null, null);
                    overlay.clearBatteryObstacle();
                    Canvas afterClear = new Canvas();
                    overlay.draw(afterClear, painter, painter, signals, target, state, null, null);
                    sameSignalBounds(clearedReference, afterClear,
                            "Clearing obstacles must not retain a prior opening contour for " + style);
                }
            }
        }
        if (checked < 100) throw new AssertionError("Opening contour fixture did not exercise enough clear signal elements");
    }

    private static void sameSignalBounds(Canvas expected, Canvas actual, String label) {
        if (expected.roundRects.size() != actual.roundRects.size()) throw new AssertionError(label + "; element count");
        for (int element = 0; element < expected.roundRects.size(); element++) {
            for (int edge = 0; edge < 4; edge++) {
                close(expected.roundRects.get(element)[edge], actual.roundRects.get(element)[edge],
                        label + " element=" + element + " edge=" + edge);
            }
        }
    }

    /** Conservative intersection oracle: only assert stationary points outside every stroked segment box. */
    private static boolean touchesOpeningStroke(float[] bounds, OpeningBatteryMorph opening) {
        float radius = opening.strokeWidth / 2f + .001f;
        for (int point = 1; point < opening.points.length / 2; point++) {
            if (opening.contourStarts[point]) continue;
            int at = point * 2;
            float left = Math.min(opening.points[at - 2], opening.points[at]) - radius;
            float right = Math.max(opening.points[at - 2], opening.points[at]) + radius;
            float top = Math.min(opening.points[at - 1], opening.points[at + 1]) - radius;
            float bottom = Math.max(opening.points[at - 1], opening.points[at + 1]) + radius;
            if (bounds[2] > left && bounds[0] < right && bounds[3] > top && bounds[1] < bottom) return true;
        }
        return false;
    }

    private static java.util.List<?> submittedParts(IconPainter painter) throws Exception {
        Object outline = field(painter, "topContent");
        java.util.List<?> parts = (java.util.List<?>) field(outline, "parts");
        return parts.subList(0, (Integer) field(outline, "count"));
    }

    private static void batteryNumbersKeepTheNeutralHostTint(DualStyle style) throws Exception {
        for (int plain : new int[] {0xffffffff, 0xff000000}) {
            for (float opacity : new float[] {1, .5f}) {
                for (int condition = 0; condition < 4; condition++) {
                    IconPainter painter = numberPainter(style);
                    IconState state = state();
                    state.battery = condition == 0 ? 5 : 88;
                    state.charging = condition == 1;
                    state.powerSave = condition == 2;
                    state.performanceMode = condition == 3;
                    Canvas canvas = new Canvas();
                    int mask = 1 | IconPainter.MASK_HIDE_CENTRE | IconPainter.MASK_HIDE_SIGNALS
                            | IconPainter.MASK_HIDE_WIFI | IconPainter.MASK_HIDE_TECHNOLOGY
                            | IconPainter.MASK_HIDE_BATTERY_RING;
                    painter.drawPartMasked(canvas, 0, 0, 120, state, plain, true, mask, opacity);
                    int expectedColor = plain == 0xff000000 ? 0xcc000000 : 0xffffffff;
                    int expectedAlpha = Math.round((plain == 0xff000000 ? 204 : 255) * opacity);
                    if (canvas.textColors.size() != 1 || canvas.textColors.get(0) != expectedColor
                            || canvas.textAlphas.get(0) != expectedAlpha) {
                        throw new AssertionError(style + " battery number inherited a state/ring color: condition="
                                + condition + " plain=" + Integer.toHexString(plain) + " opacity=" + opacity
                                + " colors=" + canvas.textColors + " alpha=" + canvas.textAlphas);
                    }
                }
            }
        }
    }

    private static IconPainter numberPainter(DualStyle style) throws Exception {
        IconPainter painter = painter(ContentOffsets.DEFAULT);
        set(painter, "capsuleRenderer", new CapsuleStyleRenderer());
        set(painter, "duoRenderer", new DuoStyleRenderer(painter, new DuoSignalRenderer()));
        set(painter, "technologyRenderer", new TechnologyRenderer());
        set(painter, "networkTextBounds", new Rect());
        set(painter, "ring", new RectF(10, 8, 110, 108));
        set(painter, "contentOpeningReference", new RingGeometry());
        set(painter, "batteryRingGeometry", new RingGeometry());
        set(painter, "capsuleAspect", 2.7f);
        painter.setLowBatteryThreshold(20);
        painter.setStatusColors(0xff19cdaa, 0xffff2626, 0xffffa500, 0xff2f80ed);
        painter.setShowPercent(true);
        painter.setGroupedDots(style == DualStyle.GROUPED);
        painter.setCapsuleDual(style == DualStyle.CAPSULE);
        painter.setDuoDual(style == DualStyle.DUO);
        return painter;
    }

    private static void noServiceCrossesStayWithTheirRows() throws Exception {
        IconPainter painter = painter(new ContentOffsets(0, 0, 12, -10, -7, 9));
        IconState state = state();
        state.inService = state.secondaryInService = false;
        Canvas canvas = new Canvas();
        painter.drawPartMasked(canvas, 0, 0, 120 * UNIT, state, -1, false, 4, 1);
        if (canvas.pathCenters.size() != 2) throw new AssertionError("Expected both no-service crosses");
        close(60 - 7, canvas.pathCenters.get(0)[0], "Upper-row no-service cross X");
        close(IconGeometry.innerDotY(1, 0, WEIGHT) + 9, canvas.pathCenters.get(0)[1], "Upper-row no-service cross Y");
        close(60 - 7, canvas.pathCenters.get(1)[0], "Lower-row no-service cross X");
        close(IconGeometry.outerDotY(1, WEIGHT) + 9, canvas.pathCenters.get(1)[1], "Lower-row no-service cross Y");
    }

    private static void staticDotsShareTheBottomOffset() throws Exception {
        for (int bottom : new int[] {0, 1, -1, 48, -48}) {
            IconPainter painter = painter(new ContentOffsets(0, 0, 12, -10, bottom, -bottom));
            Canvas canvas = new Canvas();
            painter.drawPartMasked(canvas, 0, 0, 120 * UNIT, state(), -1, false, 4, 1);
            if (canvas.circles.size() != 7) throw new AssertionError("Expected both rows of seven dots");
            for (int index = 0; index < 7; index++) {
                boolean inner = index >= 4;
                int dot = inner ? index - 4 : index;
                float x = inner ? IconGeometry.innerDotX(dot, 0, WEIGHT) : IconGeometry.outerDotX(dot, WEIGHT);
                float y = inner ? IconGeometry.innerDotY(dot, 0, WEIGHT) : IconGeometry.outerDotY(dot, WEIGHT);
                close(x + bottom, canvas.circles.get(index)[0], "Static layered X index " + index);
                close(y - bottom, canvas.circles.get(index)[1], "Static layered Y index " + index);
            }
        }
    }

    private static void openingBoundsContainBothRowsAsOneBottomGroup() throws Exception {
        for (int bottom : new int[] {0, 1, -1, 48, -48}) {
            IconPainter painter = painter(new ContentOffsets(0, 0, 12, -10, bottom, -bottom));
            Method method = IconPainter.class.getDeclaredMethod("flatOpeningBounds", IconState.class);
            method.setAccessible(true);
            method.invoke(painter, state());
            RectF actual = (RectF) field(painter, "bottomOpeningBounds");
            RectF center = (RectF) field(painter, "centerOpeningBounds");
            RectF expected = new RectF();
            float radius = 4.9f * WEIGHT;
            for (int index = 0; index < 7; index++) {
                boolean inner = index >= 4;
                int dot = inner ? index - 4 : index;
                float x = (inner ? IconGeometry.innerDotX(dot, 0, WEIGHT) : IconGeometry.outerDotX(dot, WEIGHT)) + bottom;
                float y = (inner ? IconGeometry.innerDotY(dot, 0, WEIGHT) : IconGeometry.outerDotY(dot, WEIGHT)) - bottom;
                expected.union(x - radius, y - radius, x + radius, y + radius);
            }
            close(expected.left, actual.left, "Bottom group bounds left");
            close(expected.top, actual.top, "Bottom group must include the upper three dots");
            close(expected.right, actual.right, "Bottom group bounds right");
            close(expected.bottom, actual.bottom, "Bottom group bounds bottom");
            if (!center.isEmpty()) throw new AssertionError("Signal dots must not occupy center content bounds");
        }
    }

    private static void animationTargetsUseTheSameBottomGroup() throws Exception {
        for (int bottom : new int[] {0, 1, -1, 48, -48}) {
            IconPainter endpoint = painter(new ContentOffsets(0, 0, 12, -10, bottom, -bottom));
            IconPainter host = painter(ContentOffsets.DEFAULT);
            StackedSignals signals = (StackedSignals) UNSAFE.allocateInstance(StackedSignals.class);
            set(signals, "barPaint", new Paint());
            set(signals, "rect", new RectF());
            StackedSignals.Target target = new StackedSignals.Target();
            StackedOverlayRenderer overlay = new StackedOverlayRenderer();
            overlay.setLabelsEnabled(false);
            overlay.frame(100, 220, 75, 0, 0, 20, 30, UNIT, UNIT, 1, 0, 0, 0,
                    -1, 100, false, false, true, DualStyle.LAYERED, BatteryNumberPlacement.INSIDE);
            overlay.draw(new Canvas(), host, endpoint, signals, target, state(), null, null);
            for (int element = 0; element < StackedSignals.ELEMENTS; element++) {
                boolean inner = element < 4;
                int dot = inner ? Math.min(2, element) : element - 4;
                float x = inner ? IconGeometry.innerDotX(dot, 0, WEIGHT) : IconGeometry.outerDotX(dot, WEIGHT);
                float y = inner ? IconGeometry.innerDotY(dot, 0, WEIGHT) : IconGeometry.outerDotY(dot, WEIGHT);
                close(20 + (x + bottom) * UNIT, target.x[element], "Animation layered X element " + element);
                close(30 + (y - bottom) * UNIT, target.y[element], "Animation layered Y element " + element);
            }
        }
    }

    private static IconPainter painter(ContentOffsets offsets) throws Exception {
        IconPainter painter = (IconPainter) UNSAFE.allocateInstance(IconPainter.class);
        RingContentOutline topContent = (RingContentOutline) UNSAFE.allocateInstance(RingContentOutline.class);
        set(topContent, "parts", new java.util.ArrayList<>());
        set(topContent, "cachedCount", -1);
        set(painter, "topContent", topContent);
        set(painter, "duoRenderer", UNSAFE.allocateInstance(DuoStyleRenderer.class));
        set(painter, "p", new Paint());
        set(painter, "duoSignals", new DuoSignalRenderer());
        set(painter, "networkPaint", new Paint());
        set(painter, "textPaint", new StatusNumberPaint());
        set(painter, "textMetrics", new Paint.FontMetrics());
        set(painter, "numberBounds", new Rect());
        set(painter, "batteryReadoutInk", new Rect());
        for (String name : new String[] {"openingContentBounds", "topOpeningBounds", "bottomOpeningBounds", "centerOpeningBounds"}) {
            set(painter, name, new RectF());
        }
        set(painter, "weight", WEIGHT);
        set(painter, "signalWeight", WEIGHT);
        set(painter, "technologyPercent", 100);
        set(painter, "percentScale", 100);
        painter.setContentOffsets(offsets);
        painter.setContentPixelUnit(UNIT);
        return painter;
    }

    private static IconState state() {
        IconState state = new IconState();
        state.simPresent = state.secondarySimPresent = true;
        state.mobileKnown = state.secondaryKnown = true;
        state.inService = state.secondaryInService = true;
        state.mobileLevel = state.secondaryLevel = 4;
        state.mobileSlot = 0; state.secondarySlot = 1;
        return state;
    }

    private static Object field(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static void set(Object object, String name, Object value) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }

    private static Unsafe unsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void close(float expected, float actual, String label) {
        if (!(Math.abs(expected - actual) <= .0001f)) {
            throw new AssertionError(label + "; expected=" + expected + " actual=" + actual);
        }
    }
}
