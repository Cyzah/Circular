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
import java.lang.reflect.Method;
import sun.misc.Unsafe;

/** Verifies the ordinary no-offset ring draw consumes its resolved bottom opening. */
public final class FixedBottomOpeningDrawTest {
    public static void main(String[] args) throws Exception {
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Unsafe unsafe = (Unsafe) unsafeField.get(null);
        IconPainter painter = (IconPainter) unsafe.allocateInstance(IconPainter.class);
        RingGeometry geometry = new RingGeometry();
        geometry.setCircular(null, 10, 8, 110, 108, 12, 62.3f, 9);
        set(painter, "batteryRingGeometry", geometry);
        set(painter, "ring", new RectF(10, 8, 110, 108));
        set(painter, "circularRingArcRenderer", new CircularRingArcRenderer());
        set(painter, "weight", 1.2f);
        set(painter, "opacity", 1f);

        Canvas canvas = new Canvas();
        Method draw = IconPainter.class.getMethod("drawCircularBatteryRing", Canvas.class,
                IconState.class, int.class, int.class, float.class);
        draw.invoke(painter, canvas, new IconState(), 0xff55cc77, 0xffeeeeee, 12f);

        require(canvas.arcs.size() == 2, "An ordinary no-offset ring should use two native track arcs");
        requireClose(152.3f, canvas.arcs.get(0)[4], "lower opening controls the arc start");
        requireClose(105.7f, canvas.arcs.get(0)[5], "lower opening controls the visible arc sweep");
        requireClose(105.7f, canvas.arcs.get(1)[5], "both ordinary ring arcs use the same fixed opening");
        fixedSettingReachesEveryRoundStyle(unsafe);
        duoLowerReadoutsKeepTheFixedEndpoints(unsafe);
        System.out.println("PASS fixed bottom openings across single/dual circular styles, offsets and DUO motion");
    }

    private static void fixedSettingReachesEveryRoundStyle(Unsafe unsafe) throws Exception {
        for (DualStyle style : new DualStyle[] {DualStyle.LAYERED, DualStyle.GROUPED, DualStyle.DUO}) {
            for (boolean dual : new boolean[] {true, false}) {
                for (boolean data : new boolean[] {false, true}) {
                    for (float progress : new float[] {0f, .5f, 1f}) {
                        IconPainter painter = configuredPainter(unsafe, style);
                        IconState state = new IconState();
                        state.simPresent = state.mobileKnown = state.inService = true;
                        state.secondarySimPresent = state.secondaryKnown = state.secondaryInService = dual;
                        state.mobileSlot = 0;
                        state.secondarySlot = 1;
                        state.mobileLevel = state.secondaryLevel = 4;
                        state.battery = 50;
                        state.dataEnabled = data;
                        painter.setDuoWifiProgress(progress);
                        painter.setFixedBottomOpening(false, 623);
                        painter.updateBatteryRingGeometry(state);
                        float original = painter.batteryRingGeometry.bottomHalfAngle;
                        for (int angle : new int[] {300, 623, 800}) {
                            painter.setFixedBottomOpening(true, angle);
                            for (int offset : new int[] {0, 24, -24, 48, -48}) {
                                painter.setContentOffsets(new ContentOffsets(0, 0, 0, 0, offset, -offset));
                                painter.updateBatteryRingGeometry(state);
                                RingGeometry ring = painter.batteryRingGeometry;
                                String label = style + " dual=" + dual + " data=" + data
                                        + " progress=" + progress + " angle=" + angle + " offset=" + offset;
                                requireClose(angle / 10f, ring.bottomLeftAngle, label + " left opening");
                                requireClose(angle / 10f, ring.bottomRightAngle, label + " right opening");
                                requireClose(ring.baseContourLength(), ring.length, .01f,
                                        label + " bottom content must not cut more of the fixed opening");

                                Canvas canvas = new Canvas();
                                drawBattery(painter, state, canvas, style, dual);
                                float trackSweep = 0;
                                for (float[] arc : canvas.arcs) {
                                    if (arc[7] == 48) trackSweep += Math.abs(arc[5]);
                                }
                                requireClose(360f - angle / 5f, trackSweep, .02f,
                                        label + " actual drawn track must retain the fixed opening");
                            }
                        }
                        painter.setContentOffsets(ContentOffsets.DEFAULT);
                        painter.setFixedBottomOpening(false, 623);
                        painter.updateBatteryRingGeometry(state);
                        requireClose(original, painter.batteryRingGeometry.bottomHalfAngle,
                                style + " disabling restores the automatic opening");
                    }
                }
            }
        }
    }

    private static void drawBattery(IconPainter painter, IconState state, Canvas canvas,
                                    DualStyle style, boolean dual) throws Exception {
        int mask = IconPainter.MASK_HIDE_CENTRE | IconPainter.MASK_HIDE_SIGNALS
                | IconPainter.MASK_HIDE_WIFI | IconPainter.MASK_HIDE_TECHNOLOGY;
        if (style == DualStyle.DUO && dual) {
            Field renderer = IconPainter.class.getDeclaredField("duoRenderer");
            renderer.setAccessible(true);
            ((DuoStyleRenderer) renderer.get(painter)).draw(canvas, state, 0xff55cc77, 0xffeeeeee, mask);
        } else {
            Method battery = IconPainter.class.getDeclaredMethod("battery", Canvas.class,
                    IconState.class, int.class, int.class, int.class, int.class);
            battery.setAccessible(true);
            battery.invoke(painter, canvas, state, 0xffeeeeee, 0xff55cc77, 255, mask);
        }
    }

    private static void duoLowerReadoutsKeepTheFixedEndpoints(Unsafe unsafe) throws Exception {
        IconPainter painter = configuredPainter(unsafe, DualStyle.DUO);
        painter.setShowPercent(true);
        painter.setFixedBottomOpening(true, 623);
        IconState state = new IconState();
        state.simPresent = state.secondarySimPresent = true;
        state.mobileKnown = state.secondaryKnown = true;
        state.inService = state.secondaryInService = true;
        state.mobileSlot = 0;
        state.secondarySlot = 1;
        state.mobileLevel = state.secondaryLevel = 4;
        state.mobileTechnology = "5G";
        state.battery = 88;
        state.wifiKnown = state.wifiEnabled = true;
        for (boolean data : new boolean[] {false, true}) {
            for (boolean connected : new boolean[] {false, true}) {
                state.dataEnabled = data;
                state.wifiConnected = connected;
                for (float progress : new float[] {0f, .25f, .5f, .75f, 1f}) {
                    painter.setDuoWifiProgress(progress);
                    for (int offset : new int[] {0, 24, -24, 48, -48}) {
                        painter.setContentOffsets(new ContentOffsets(0, 0, 0, 0, offset, -offset));
                        Canvas canvas = new Canvas();
                        drawBattery(painter, state, canvas, DualStyle.DUO, true);
                        RingGeometry ring = painter.batteryRingGeometry;
                        String label = "DUO readout data=" + data + " wifi=" + connected
                                + " progress=" + progress + " offset=" + offset;
                        requireClose(62.3f, ring.bottomLeftAngle, label + " left angle");
                        requireClose(62.3f, ring.bottomRightAngle, label + " right angle");
                        requireClose(ring.rawPointX(0f), ring.startX, label + " lower-right X");
                        requireClose(ring.rawPointY(0f), ring.startY, label + " lower-right Y");
                        requireClose(ring.rawPointX(ring.baseContourLength()), ring.endX, label + " lower-left X");
                        requireClose(ring.rawPointY(ring.baseContourLength()), ring.endY, label + " lower-left Y");
                        require(!canvas.textColors.isEmpty(), label + " must actually draw the battery readout");
                    }
                }
            }
        }
    }

    private static IconPainter configuredPainter(Unsafe unsafe, DualStyle style) throws Exception {
        // Only replace Android native objects. All settings, geometry and draw decisions remain production code.
        IconPainter painter = (IconPainter) unsafe.allocateInstance(IconPainter.class);
        RingContentOutline outline = (RingContentOutline) unsafe.allocateInstance(RingContentOutline.class);
        set(outline, "parts", new java.util.ArrayList<>());
        set(outline, "cachedCount", -1);
        set(painter, "topContent", outline);
        set(painter, "textPaint", new StatusNumberPaint());
        set(painter, "networkPaint", new Paint());
        set(painter, "suffixPaint", new Paint());
        set(painter, "textMetrics", new Paint.FontMetrics());
        set(painter, "numberBounds", new Rect());
        set(painter, "networkTextBounds", new Rect());
        set(painter, "batteryReadoutInk", new Rect());
        for (String name : new String[] {"openingContentBounds", "topOpeningBounds", "bottomOpeningBounds", "centerOpeningBounds"}) {
            set(painter, name, new RectF());
        }
        WifiGlyphRenderer wifi = (WifiGlyphRenderer) unsafe.allocateInstance(WifiGlyphRenderer.class);
        set(wifi, "bounds", new RectF(35, 40, 85, 75));
        set(painter, "wifiGlyphs", wifi);
        set(painter, "contentCutoutBounds", new float[16]);
        set(painter, "originalContentBounds", new float[16]);
        set(painter, "ring", new RectF(10, 8, 110, 108));
        set(painter, "contentOpeningReference", new RingGeometry());
        set(painter, "batteryRingGeometry", new RingGeometry());
        set(painter, "circularRingArcRenderer", new CircularRingArcRenderer());
        set(painter, "technologyRenderer", new TechnologyRenderer());
        set(painter, "duoRenderer", new DuoStyleRenderer(painter, new DuoSignalRenderer()));
        painter.weight = 1.2f;
        painter.opacity = painter.wifiScale = 1f;
        painter.technologyPercent = painter.percentScale = 100;
        painter.setContentOffsets(ContentOffsets.DEFAULT);
        painter.setContentPixelUnit(1f);
        painter.setGroupedDots(style == DualStyle.GROUPED);
        painter.setDuoDual(style == DualStyle.DUO);
        return painter;
    }

    private static void set(Object owner, String name, Object value) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(owner, value);
    }

    private static void requireClose(float expected, float actual, String label) {
        requireClose(expected, actual, .001f, label);
    }

    private static void requireClose(float expected, float actual, float tolerance, String label) {
        if (!(Math.abs(expected - actual) <= tolerance)) {
            throw new AssertionError(label + "; expected=" + expected + " actual=" + actual);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
