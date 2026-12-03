package com.cyzah.circular.hook.runtime;

import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;
import java.lang.reflect.Field;
import java.util.IdentityHashMap;

/** Real public pre-draw adapter, with two independently committed native layouts. */
public final class ControlCenterRowReservationTest {
    private static final float OLD_NEIGHBOUR = 100f, OLD_ROW = 123f;
    public static void main(String[] args) throws Exception {
        String[] names = {"stable primary captures", "pending primary host retains endpoints",
                "pending primary battery retains endpoints", "same-progress commit recaptures",
                "unavailable primary retains endpoints", "pending closing frame records direction"};
        int failures = 0;
        for (int index = 0; index < names.length; index++) {
            try {
                switch (index) {
                    case 0 -> stablePrimaryCaptures();
                    case 1 -> pendingPrimaryRetains(true);
                    case 2 -> pendingPrimaryRetains(false);
                    case 3 -> sameProgressCommitRecaptures();
                    case 4 -> unavailablePrimaryRetains();
                    case 5 -> pendingClosingFrameRecordsDirection();
                    default -> throw new AssertionError(index);
                }
                System.out.println("PASS " + names[index]);
            } catch (AssertionError failure) {
                failures++;
                System.out.println("FAIL " + names[index] + ": " + failure.getMessage());
            }
        }
        if (failures != 0) throw new AssertionError(failures + " row reservation checks failed");
        System.out.println("Control-center committed-row capture checks passed (6)");
    }
    private static void stablePrimaryCaptures() throws Exception {
        Fixture f = new Fixture(); f.preDraw();
        equal(600f, f.target.expandedNeighbourBoundary, "committed copied-row left");
        equal(750f, f.target.expandedRowBoundary, "committed source right minus row width");
    }
    private static void pendingPrimaryRetains(boolean hostPending) throws Exception {
        Fixture f = new Fixture();
        if (hostPending) f.sourceHost.layoutRequested = true; else f.sourceBattery.layoutRequested = true;
        f.preDraw(); f.oldEndpoints();
    }
    private static void sameProgressCommitRecaptures() throws Exception {
        Fixture f = new Fixture();
        f.sourceHost.layoutRequested = true; f.sourceBattery.layoutRequested = true; f.preDraw();
        // Native alignment changes the screen-space right edge too, not just the width.
        f.sourceBattery.screenX = 650; f.sourceBattery.width = 150;
        f.sourceHost.layoutRequested = false; f.sourceBattery.layoutRequested = false; f.preDraw();
        equal(600f, f.target.expandedNeighbourBoundary, "committed copied-row left");
        equal(650f, f.target.expandedRowBoundary, "same-progress source commit");
    }
    private static void unavailablePrimaryRetains() throws Exception {
        Fixture missing = new Fixture(); missing.module.batteries.remove(missing.sourceBattery);
        missing.preDraw(); missing.oldEndpoints();
        Fixture invalid = new Fixture(); invalid.source.controlCenterRow.invalidate();
        invalid.preDraw(); invalid.oldEndpoints();
    }
    private static void pendingClosingFrameRecordsDirection() throws Exception {
        Fixture f = new Fixture();
        f.sourceHost.layoutRequested = true; f.module.control = 0.97f;
        f.target.expandedNeighbourCapture.sample(0.98f, 0.98f, true);
        f.preDraw();
        if (!f.target.expandedNeighbourCapture.closing()) throw new AssertionError("Pending frame lost closing direction");
        f.sourceHost.layoutRequested = false; f.preDraw();
        f.oldEndpoints();
    }
    private static final class Fixture {
        final ModuleMain module = allocate(ModuleMain.class);
        final IconSession target = allocate(IconSession.class), source = allocate(IconSession.class);
        final View targetBattery = new View(null), sourceBattery = new View(null);
        final ViewGroup targetHost = new ViewGroup(null), sourceHost = new ViewGroup(null);
        Fixture() throws Exception {
            Configuration configuration = new Configuration();
            TestResources resources = allocate(TestResources.class); resources.configuration = configuration;
            resources.metrics = allocate(DisplayMetrics.class); resources.metrics.density = 1f;
            View root = new View(null); configure(root, 0, 1000, 2000, resources, root);
            configure(targetBattery, 600, 400, 48, resources, root);
            configure(sourceBattery, 700, 200, 48, resources, root);
            configure(targetHost, 600, 400, 48, resources, root);
            configure(sourceHost, 700, 200, 48, resources, root);
            SessionSettings settings = SessionSettings.defaults(), control = settings.controlCenter();
            set(module, "sessionSettings", settings); set(module, "controlCenterSettings", control);
            set(module, "batteries", new IdentityHashMap<View, IconSession>());
            set(module, "stackedShade", true); module.mode = 2; module.control = 0.98f;
            PanelMotionController motion = allocate(PanelMotionController.class);
            set(motion, "module", module); set(module, "motion", motion);
            session(target, 5, targetBattery, targetHost); session(source, 6, sourceBattery, sourceHost);
            target.hasBatteryWidthMeasureSpec = true; target.stockHeight = 48;
            target.batteryWidthMeasureSpec = View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST);
            target.expandedNeighbourBoundary = OLD_NEIGHBOUR; target.expandedRowBoundary = OLD_ROW;
            target.expandedNeighbourSettings = control; target.expandedNeighbourConfiguration = configuration.hashCode();
            target.expandedNeighbourRootWidth = root.width; target.expandedNeighbourRootHeight = root.height;
            target.expandedNeighbourCapture.sample(0.94f, 0.94f, true);
            ControlCenterRowCoordinator row = new ControlCenterRowCoordinator(input -> {
                input.reset(); input.setBounds(150f, 1000f);
                input.set(ControlCenterRowComponent.BATTERY, true, 150f, 0f, 0f, 0f, 0f); return true;
            });
            if (!row.updateStable(1L, 0L, false)) throw new AssertionError("Invalid row fixture");
            set(source, "controlCenterRow", row);
        }
        private void session(IconSession session, int from, View battery, ViewGroup host) throws Exception {
            set(session, "module", module); set(session, "battery", battery);
            set(session, "host", host); set(session, "from", from);
            set(session, "transitionRowOrigin", new int[2]); set(session, "nativeRowMotion", new NativeRowMotion());
            set(session, "expandedNeighbourCapture", new ExpandedNeighbourCapture());
            set(session, "widthPreDrawGuard", new WidthPreDrawGuard());
            // The public pre-draw adapter captures before its existing inactive-renderer early return.
            session.draw = false; module.batteries.put(battery, session);
        }
        void preDraw() {
            if (!ControlCenterRowReservation.readyAfterAlignment(target)) throw new AssertionError("Pre-draw cancelled");
        }
        void oldEndpoints() {
            equal(OLD_NEIGHBOUR, target.expandedNeighbourBoundary, "uncommitted copied-row endpoint");
            equal(OLD_ROW, target.expandedRowBoundary, "uncommitted primary-row endpoint");
        }
    }
    public static final class TestResources extends Resources {
        Configuration configuration; DisplayMetrics metrics;
        TestResources() { super(null, null, null); }
        @Override public Configuration getConfiguration() { return configuration; }
        @Override public DisplayMetrics getDisplayMetrics() { return metrics; }
    }
    private static void configure(View view, int left, int width, int height, Resources resources, View root) {
        view.screenX = left; view.width = width; view.height = height;
        view.attached = true; view.resources = resources; view.root = root;
    }
    private static void equal(float expected, float actual, String label) {
        if (!Float.isFinite(actual) || Math.abs(expected - actual) > 0.0001f)
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
    }
    private static <T> T allocate(Class<T> type) {
        try {
            Class<?> unsafeType = Class.forName("sun.misc.Unsafe");
            Field field = unsafeType.getDeclaredField("theUnsafe"); field.setAccessible(true);
            Object unsafe = field.get(null);
            return type.cast(unsafeType.getMethod("allocateInstance", Class.class).invoke(unsafe, type));
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target, value);
    }
}
