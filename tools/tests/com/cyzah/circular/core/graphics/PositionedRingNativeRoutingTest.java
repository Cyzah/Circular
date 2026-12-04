package com.cyzah.circular.core.graphics;

import android.graphics.Canvas;
import com.cyzah.circular.core.graphics.geometry.RingGeometry;
import com.cyzah.circular.core.network.IconState;
import java.lang.reflect.Field;
import sun.misc.Unsafe;

/** Verifies positioned circular and capsule rings are routed through native Canvas primitives. */
public final class PositionedRingNativeRoutingTest {
    public static void main(String[] args) throws Exception {
        IconPainter painter = (IconPainter) unsafe().allocateInstance(IconPainter.class);
        set(painter, "circularRingArcRenderer", new CircularRingArcRenderer());
        set(painter, "capsuleRingCanvasRenderer", Class.forName(
                "com.cyzah.circular.core.graphics.CapsuleRingCanvasRenderer").getConstructor().newInstance());
        set(painter, "opacity", 1f);
        IconState state = new IconState();
        state.battery = 50;

        RingGeometry circular = new RingGeometry();
        circular.setCircularOpenings(null, 10, 8, 110, 108, 12, 12, 18, 18, 9f);
        circular.setTopContentOutline(new float[] {10, 8, 110, 8, 110, 43, 10, 43});
        set(painter, "batteryRingGeometry", circular);
        Canvas circularCanvas = new Canvas();
        painter.drawPositionedRing(circularCanvas, state, 0xff55cc77, 0xffeeeeee);
        require(circularCanvas.pathDrawCount == 0, "Positioned circular drawing must route to native arcs");
        require(circularCanvas.arcs.size() == 3, "Positioned circular drawing should retain both visible runs and fill");

        RingGeometry capsule = new RingGeometry();
        capsule.setCapsuleOpenings(220, 104, 90, 130, 85, 135, 7.2f, 10, 20, 1f);
        capsule.setContentCutouts(new float[] {190, 50, 230, 95}, 0f);
        set(painter, "batteryRingGeometry", capsule);
        Canvas capsuleCanvas = new Canvas();
        painter.drawPositionedRing(capsuleCanvas, state, 0xff55cc77, 0xffeeeeee);
        require(capsuleCanvas.pathDrawCount == 0, "Positioned capsule drawing must route to native arcs and lines");
        require(!capsuleCanvas.arcs.isEmpty() && !capsuleCanvas.lines.isEmpty(),
                "Positioned capsule drawing should preserve both end arcs and straight portions");
        System.out.println("PASS positioned ring routes through native circular and capsule renderers");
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

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
