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
        singleDuoCompressesBarsIntoDockedDots();
        singleDuoCrossBoundsUseSignalWeight();
        dualSubscriptionsReturnIndependentModuleCardBounds();
        wifiBoundsFollowTheConfiguredGlyphAndPainterAnchor();
        mapsIconBoundsIntoViewCoordinates();
        rejectsInvalidViewMappingInputs();
        System.out.println("IconPainter component bounds checks passed (7)");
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

    private static void singleDuoCompressesBarsIntoDockedDots() throws Exception {
        IconPainter painter = painter();
        painter.setDuoDual(true);
        IconState state = new IconState();
        state.simPresent = state.mobileKnown = state.inService = true;
        state.mobileSlot = 1;
        state.mobileLevel = 3;
        RectF bounds = new RectF();
        for (float[] sample : new float[][] {{0f, 42.5f, 67.5f}, {.5f, 73.625f, 89.375f}, {1f, 104.75f, 111.25f}}) {
            painter.setDuoWifiProgress(sample[0]);
            check(painter.signalBounds(state, 0, bounds), "single DUO geometry must work in slot two");
            rect(bounds, 40.44f, sample[1], 79.56f, sample[2],
                    "DUO must compress vertically without changing signal width");
            check(!painter.signalBounds(state, 1, new RectF()), "single DUO must not expose a second row");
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

    private static void singleDuoCrossBoundsUseSignalWeight() throws Exception {
        IconPainter painter = painter();
        painter.weight = .96f;
        painter.signalWeight = 2.16f;
        painter.setDuoDual(true);
        painter.setDuoWifiProgress(1f);
        IconState state = new IconState();
        state.simPresent = state.mobileKnown = true;
        RectF bounds = new RectF();
        check(painter.signalBounds(state, 0, bounds), "single DUO cross geometry must be available");
        close(99.68f, bounds.top, "Cross top must include the independent signal stroke");
        close(116.32f, bounds.bottom, "Cross bottom must include the independent signal stroke");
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
