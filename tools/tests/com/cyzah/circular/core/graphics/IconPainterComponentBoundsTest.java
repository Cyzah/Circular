package com.cyzah.circular.core.graphics;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import com.cyzah.circular.core.graphics.geometry.RingGeometry;
import com.cyzah.circular.core.network.IconState;
import com.cyzah.circular.domain.settings.ContentOffsets;
import com.cyzah.circular.domain.settings.DualStyle;
import java.lang.reflect.Field;
import sun.misc.Unsafe;

/** Verifies production native-endpoint geometry without Android rasterization. */
public final class IconPainterComponentBoundsTest {
    private static final float EPSILON = 0.025f;

    public static void main(String[] args) throws Exception {
        singleSubscriptionUsesCircularFourDotInkBounds();
        singleDuoBoundsFollowTheCurvedMorph();
        singleDuoBoundsUseIndependentBarAndDotWeights();
        singleDuoCrossBoundsUseInterpolatedDotWeight();
        dualSubscriptionsReturnIndependentModuleCardBounds();
        wifiBoundsFollowTheConfiguredGlyphAndPainterAnchor();
        technologyEndpointsMatchTheRealStaticRenderer();
        mapsIconBoundsIntoViewCoordinates();
        rejectsInvalidViewMappingInputs();
        System.out.println("IconPainter component bounds checks passed (9)");
    }

    private static void singleSubscriptionUsesCircularFourDotInkBounds() throws Exception {
        IconPainter painter = painter();
        IconState state = new IconState();
        state.simPresent = true;
        state.mobileKnown = true;
        state.inService = true;
        state.mobileLevel = 3;
        RectF bounds = new RectF();

        check(painter.signalBounds(state, 0, bounds), "single-card geometry must be available");
        rect(bounds, 27.40373f, 94.38394f, 92.59627f, 112.99990f,
                "single-card dots must expose the original arc ink extent");
    }

    private static void singleDuoBoundsFollowTheCurvedMorph() throws Exception {
        IconPainter painter = painter();
        painter.setDuoDual(true);
        IconState state = new IconState();
        state.simPresent = state.mobileKnown = state.inService = true;
        state.mobileSlot = 1;
        state.mobileLevel = 3;
        RectF bounds = new RectF();
        float[][] samples = {
                {0f, 40.44f, 42.5f, 79.56f, 67.5f},
                {.25f, 37.18093f, 55.47099f, 82.81907f, 78.87498f},
                {.5f, 33.92187f, 68.44197f, 86.07813f, 90.24995f},
                {.75f, 30.66280f, 81.41296f, 89.33720f, 101.62493f},
                {1f, 27.40373f, 94.38394f, 92.59627f, 112.99990f}
        };
        for (int step : new int[] {0, 1, 2, 3, 4, 3, 2, 1, 0}) {
            float[] sample = samples[step];
            painter.setDuoWifiProgress(sample[0]);
            check(painter.signalBounds(state, 0, bounds), "single DUO geometry must work in slot two");
            rect(bounds, sample[1], sample[2], sample[3], sample[4],
                    "DUO bounds must contain the capsule-to-circle morph in either direction");
            check(!painter.signalBounds(state, 1, new RectF()), "single DUO must not expose a second row");
        }
    }

    private static void singleDuoBoundsUseIndependentBarAndDotWeights() throws Exception {
        IconPainter painter = painter();
        painter.setDuoDual(true);
        IconState state = new IconState();
        state.simPresent = state.mobileKnown = state.inService = true;
        state.mobileLevel = 3;
        RectF bounds = new RectF();
        float[][] samples = {
                {.96f, 180f, 0f, 44.352f, 45f, 75.648f, 65f},
                {.96f, 180f, .5f, 30.54743f, 65.13197f, 89.45257f, 91.09092f},
                {.96f, 180f, 1f, 16.74286f, 85.26393f, 103.25714f, 117.18183f},
                {2.16f, 80f, 0f, 24.792f, 32.5f, 95.208f, 77.5f},
                {2.16f, 80f, .5f, 28.54158f, 65.09472f, 91.45842f, 94.78519f},
                {2.16f, 80f, 1f, 32.29117f, 97.68944f, 87.70883f, 112.07039f}
        };
        for (float[] sample : samples) {
            painter.signalWeight = sample[0];
            painter.setDuoSingleDotWeightPercent((int) sample[1]);
            painter.setDuoWifiProgress(sample[2]);
            check(painter.signalBounds(state, 0, bounds), "weighted single DUO geometry must be available");
            rect(bounds, sample[3], sample[4], sample[5], sample[6],
                    "DUO bounds must interpolate independent centered bars and circular bottom dots");
        }
        for (int dotWeightPercent : new int[] {-1, 0, 80}) {
            painter.setDuoSingleDotWeightPercent(dotWeightPercent);
            check(painter.signalBounds(state, 0, bounds), "clamped thin dots must retain bounds");
            rect(bounds, 32.29117f, 97.68944f, 87.70883f, 112.07039f,
                    "bottom dot weight must clamp to the thin limit");
        }
        for (int dotWeightPercent : new int[] {180, 181, 300}) {
            painter.setDuoSingleDotWeightPercent(dotWeightPercent);
            check(painter.signalBounds(state, 0, bounds), "clamped thick dots must retain bounds");
            rect(bounds, 16.74286f, 85.26393f, 103.25714f, 117.18183f,
                    "bottom dot weight must clamp to the thick limit");
        }
    }

    private static void dualSubscriptionsReturnIndependentModuleCardBounds() throws Exception {
        IconPainter painter = painter();
        IconState state = new IconState();
        state.simPresent = true;
        state.mobileKnown = true;
        state.inService = true;
        state.mobileLevel = 2;
        state.secondarySimPresent = true;
        state.secondaryKnown = true;
        state.secondaryInService = true;
        state.secondaryLevel = 4;
        state.mobileSlot = 0;
        RectF first = new RectF();
        RectF second = new RectF();
        RectF both = new RectF();

        check(painter.signalBounds(state, 0, first), "slot-one target geometry must be available");
        check(painter.signalBounds(state, 1, second), "slot-two target geometry must be available");
        check(painter.signalBounds(state, -1, both), "combined target geometry must be available");
        rect(first, 36.66f, 82.37f, 83.34f, 98.38f,
                "slot one must map to the module's inner signal dots");
        rect(second, 27.93f, 97.55359f, 92.07f, 115.9535f,
                "slot two must map to the module's outer signal dots");
        rect(both, 27.93f, 82.37128f, 92.07f, 115.9535f,
                "full dual-SIM geometry must be the union of both cards");
    }

    private static void singleDuoCrossBoundsUseInterpolatedDotWeight() throws Exception {
        IconPainter painter = painter();
        painter.signalWeight = 2.16f;
        painter.setDuoSingleDotWeightPercent(80);
        painter.setDuoDual(true);
        IconState state = new IconState();
        state.simPresent = state.mobileKnown = true;
        RectF bounds = new RectF();
        for (float ringWeight : new float[] {.96f, 2.16f}) {
            painter.weight = ringWeight;
            painter.setDuoWifiProgress(.95f);
            check(painter.signalBounds(state, 0, bounds), "transitioning DUO cross geometry must be available");
            close(110.78807f, bounds.bottom, "Cross bounds must use the interpolated signal-to-dot stroke");
            painter.setDuoWifiProgress(1f);
            check(painter.signalBounds(state, 0, bounds), "docked DUO cross geometry must be available");
            close(113.28639f, bounds.bottom, "Docked cross bounds must use bottom-dot weight independently of the ring");
        }
    }

    private static void wifiBoundsFollowTheConfiguredGlyphAndPainterAnchor() throws Exception {
        IconPainter painter = painter();
        WifiGlyphRenderer wifi = allocate(WifiGlyphRenderer.class);
        set(wifi, "bounds", new RectF(12f, 20f, 48f, 50f));
        set(painter, "wifiGlyphs", wifi);
        IconState state = new IconState();
        state.wifiKnown = true;
        state.wifiEnabled = true;
        state.wifiConnected = true;
        state.wifiLevel = 3;
        RectF bounds = new RectF();

        check(painter.wifiBounds(state, bounds), "connected Wi-Fi geometry must be available");
        rect(bounds, 42f, 42f, 78f, 72f,
                "Wi-Fi bounds must retain drawable proportions at the configured anchor");
        state.wifiConnected = false;
        check(!painter.wifiBounds(state, bounds), "a disconnected glyph has no visible Wi-Fi bounds");
    }

    private static void technologyEndpointsMatchTheRealStaticRenderer() throws Exception {
        for (DualStyle style : DualStyle.values()) {
            for (boolean dual : new boolean[] {false, true}) {
                for (boolean swapped : new boolean[] {false, true}) {
                    for (float unit : new float[] {.5f, 1.25f}) {
                        IconPainter painter = technologyPainter(style);
                        painter.setSwapContents(swapped);
                        painter.setContentOffsets(new ContentOffsets(9, -7, -5, 11, 13, -9));
                        painter.setContentPixelUnit(unit);
                        IconState state = new IconState();
                        state.simPresent = state.mobileKnown = state.inService = state.wifiKnown = true;
                        state.secondarySimPresent = state.secondaryKnown = state.secondaryInService = dual;
                        state.mobileSlot = 0;
                        state.secondarySlot = 1;
                        state.mobileTechnology = "5GA";
                        TechnologyEndpointGeometry endpoint = new TechnologyEndpointGeometry();
                        String label = style + " dual=" + dual + " swapped=" + swapped + " unit=" + unit;
                        check(TechnologyEndpointGeometryKt.technologyEndpoint(painter, state, "5GA", endpoint),
                                label + " must expose a technology endpoint before the first draw");

                        boolean capsule = style == DualStyle.CAPSULE;
                        boolean duo = style == DualStyle.DUO;
                        boolean compact = dual && !capsule;
                        int halfX = duo ? 13 : !capsule && swapped ? 9 : -5;
                        int halfY = duo ? -9 : !capsule && swapped ? -7 : 11;
                        // These anchors use the fixture's ascent=-.8*size, descent=.2*size.
                        // With no battery digits the capsule is 202.8 wide, at scale .5,
                        // with origin (10.6, 34); its unscaled technology size is 41.6.
                        float size = capsule ? 20.8f : duo ? 34f : swapped ? 23.4f : 36f;
                        float baseline = capsule ? 66.24f : duo ? 112f : swapped ? 27.5f
                                : (dual ? style == DualStyle.GROUPED ? 58f : 55f : 57f) + 10.8f;
                        close((capsule ? 61.3f : 60f) + halfX * .5f / unit, endpoint.centreX,
                                label + " X must apply its slot's half-physical-pixel offset once");
                        close(baseline + halfY * .5f / unit, endpoint.baseline,
                                label + " baseline must include the correct slot offset");
                        close(size, endpoint.textSize, label + " must retain the static renderer's fitted size");
                        check(endpoint.compact == compact, label + " must retain the static compact-5GA mode");

                        // 5GA advances are .5+.4+.3 times size when compact, and 1+.375 otherwise.
                        float width = size * (compact ? 1.2f : 1.375f);
                        float left = endpoint.centreX - width / 2f;
                        float rightInk = left + (compact ? .9f * size + (int) (.3f * size)
                                : size + (int) (.375f * size));
                        rect(endpoint.bounds, left - 1f, endpoint.baseline - (int) size - 1f,
                                rightInk + 1f, endpoint.baseline + 1f,
                                label + " must expose the submitted glyph ink including its one-unit pad");

                        Canvas actual = new Canvas();
                        int mask = (capsule || duo ? 1 : 2)
                                | IconPainter.MASK_HIDE_BATTERY_RING | IconPainter.MASK_HIDE_BATTERY
                                | IconPainter.MASK_HIDE_WIFI | IconPainter.MASK_HIDE_SIGNALS;
                        painter.drawPartMasked(actual, 0, 0, 120 * unit, state, -1, false, mask, 1);
                        Canvas projected = new Canvas();
                        painter.drawTechnology(projected, "5GA", left, endpoint.baseline, endpoint.textSize,
                                1, -1, endpoint.compact);
                        int pieces = compact ? 3 : 2;
                        check(actual.textPlacements.size() == pieces && projected.textPlacements.size() == pieces,
                                label + " must submit the same base and suffix pieces");
                        for (int piece = 0; piece < pieces; piece++) {
                            float[] source = actual.textPlacements.get(piece);
                            float[] target = projected.textPlacements.get(piece);
                            // Canvas records local submissions; explicitly project the capsule frame.
                            float sourceX = capsule ? 10.6f + (source[0] + actual.lastTranslateX) * .5f
                                    : duo ? source[0] : source[0] + actual.lastTranslateX;
                            float sourceY = capsule ? 34f + (source[1] + actual.lastTranslateY) * .5f
                                    : duo ? source[1] : source[1] + actual.lastTranslateY;
                            close(sourceX, target[0], label + " piece=" + piece + " static/projected X");
                            close(sourceY, target[1], label + " piece=" + piece + " static/projected baseline");
                            close(source[2] * (capsule ? .5f : 1f), target[2],
                                    label + " piece=" + piece + " static/projected advance");
                            close(source[3], target[3], label + " piece=" + piece + " text alignment");
                        }
                    }
                }
            }
        }
    }

    private static IconPainter technologyPainter(DualStyle style) throws Exception {
        IconPainter painter = painter();
        set(painter, "p", new Paint());
        set(painter, "networkPaint", new Paint());
        set(painter, "suffixPaint", new Paint());
        set(painter, "textPaint", new StatusNumberPaint());
        set(painter, "textMetrics", new Paint.FontMetrics());
        set(painter, "networkTextBounds", new Rect());
        set(painter, "numberBounds", new Rect());
        set(painter, "batteryReadoutInk", new Rect());
        set(painter, "technologyRenderer", new TechnologyRenderer());
        set(painter, "capsuleRenderer", new CapsuleStyleRenderer());
        set(painter, "duoRenderer", new DuoStyleRenderer(painter, new DuoSignalRenderer()));
        set(painter, "ring", new RectF(10, 8, 110, 108));
        set(painter, "contentOpeningReference", new RingGeometry());
        set(painter, "batteryRingGeometry", new RingGeometry());
        set(painter, "contentCutoutBounds", new float[16]);
        set(painter, "originalContentBounds", new float[16]);
        RingContentOutline topContent = allocate(RingContentOutline.class);
        set(topContent, "parts", new java.util.ArrayList<>());
        set(topContent, "cachedCount", -1);
        set(painter, "topContent", topContent);
        for (String name : new String[] {"openingContentBounds", "topOpeningBounds",
                "bottomOpeningBounds", "centerOpeningBounds"}) {
            set(painter, name, new RectF());
        }
        painter.technologyPercent = painter.technologyWeightPercent = painter.percentScale = 100;
        painter.capsuleAspect = .845f;
        painter.setShowPercent(false);
        painter.setGroupedDots(style == DualStyle.GROUPED);
        painter.setCapsuleDual(style == DualStyle.CAPSULE);
        painter.setDuoDual(style == DualStyle.DUO);
        return painter;
    }

    private static void mapsIconBoundsIntoViewCoordinates() {
        RectF source = new RectF(12.25f, 9.5f, 84.75f, 99.25f);
        RectF mapped = new RectF();
        check(NativeIconComponentGeometry.INSTANCE.mapToViewBounds(source, 1f, 0f, 0f, mapped),
                "zero-inset identity mapping must be available");
        rect(mapped, 12.25f, 9.5f, 84.75f, 99.25f,
                "zero insets must preserve the painter's visible bounds");

        source.set(3.5f, 5f, 14f, 22f);
        check(NativeIconComponentGeometry.INSTANCE.mapToViewBounds(source, 2f, 8f, 12f, mapped),
                "scaled mapping with view insets must be available");
        rect(mapped, 15f, 22f, 36f, 56f,
                "view mapping must scale painter bounds then add left/top insets");
    }

    private static void rejectsInvalidViewMappingInputs() {
        RectF source = new RectF(2f, 3f, 8f, 10f);
        RectF mapped = new RectF(1f, 1f, 2f, 2f);
        check(!NativeIconComponentGeometry.INSTANCE.mapToViewBounds(source, 0f, 0f, 0f, mapped),
                "zero scale must be rejected");
        check(mapped.isEmpty(), "rejected mappings must clear output bounds");
        check(!NativeIconComponentGeometry.INSTANCE.mapToViewBounds(source, 1f, -1f, 0f, mapped),
                "negative left inset must be rejected");
        check(!NativeIconComponentGeometry.INSTANCE.mapToViewBounds(
                        new RectF(Float.NaN, 3f, 8f, 10f), 1f, 0f, 0f, mapped),
                "non-finite source bounds must be rejected");
        check(!NativeIconComponentGeometry.INSTANCE.mapToViewBounds(
                        new RectF(2f, 3f, 2f, 10f), 1f, 0f, 0f, mapped),
                "empty source bounds must be rejected");
        check(mapped.isEmpty(), "invalid source bounds must leave output empty");
    }

    private static IconPainter painter() throws Exception {
        IconPainter painter = allocate(IconPainter.class);
        painter.weight = 1.2f;
        painter.signalWeight = 1.2f;
        painter.setDuoSingleDotWeightPercent(100);
        painter.wifiScale = 1f;
        set(painter, "contentOffsets", ContentOffsets.DEFAULT);
        set(painter, "contentPixelUnit", 1f);
        set(painter, "duoRenderer", allocate(DuoStyleRenderer.class));
        set(painter, "wifiGlyphs", allocate(WifiGlyphRenderer.class));
        return painter;
    }

    private static void rect(RectF actual, float left, float top, float right, float bottom, String message) {
        close(left, actual.left, message + " left");
        close(top, actual.top, message + " top");
        close(right, actual.right, message + " right");
        close(bottom, actual.bottom, message + " bottom");
    }

    private static void close(float expected, float actual, String message) {
        if (!(Math.abs(expected - actual) <= EPSILON)) {
            throw new AssertionError(message + "; expected=" + expected + " actual=" + actual);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Field field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Unsafe unsafe = (Unsafe) field.get(null);
        return type.cast(unsafe.allocateInstance(type));
    }

    private static void set(Object owner, String name, Object value) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(owner, value);
    }
}
