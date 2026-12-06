package com.cyzah.circular.core.graphics;

import android.graphics.RectF;
import com.cyzah.circular.core.network.IconState;
import com.cyzah.circular.domain.settings.ContentOffsets;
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
        mapsIconBoundsIntoViewCoordinates();
        rejectsInvalidViewMappingInputs();
        System.out.println("IconPainter component bounds checks passed (8)");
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
