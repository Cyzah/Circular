package com.cyzah.circular.hook.runtime;

import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;
import com.cyzah.circular.hook.platform.SystemUiHookBootstrap;
import com.cyzah.circular.core.network.IconState;
import com.cyzah.circular.core.graphics.animation.MotionHandoff;
import com.cyzah.circular.core.graphics.animation.NativeRowMotionPolicy;
import com.cyzah.circular.domain.settings.SettingsSnapshot;
import com.cyzah.circular.domain.settings.SettingsValues;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.IdentityHashMap;
import io.github.libxposed.api.XposedInterface;

/** Real public pre-draw adapter, with two independently committed native layouts. */
public final class ControlCenterRowReservationTest {
    private static final float OLD_NEIGHBOUR = 100f, OLD_ROW = 123f;
    public static void main(String[] args) throws Throwable {
        String[] names = {"stable primary captures", "pending primary host retains endpoints",
                "pending primary battery retains endpoints", "same-progress commit recaptures",
                "unavailable primary retains endpoints", "pending closing frame records direction",
                "native fallback reserves battery width", "native charging width changes remeasure",
                "native fallback keeps closed width", "custom row keeps its component width",
                "native fallback leaves control-center row geometry to SystemUI",
                "unresponsive width stops requesting frames", "committed width renews correction budget",
                "held opening leaves packed native properties unchanged",
                "fixed expansion width only redraws", "subpixel expansion width only redraws",
                "changed expansion width still relayouts", "solved primary width only redraws"};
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
                    case 6 -> nativeFallbackReservesBatteryWidth();
                    case 7 -> nativeChargingWidthChangesRemeasure();
                    case 8 -> nativeFallbackKeepsClosedWidth();
                    case 9 -> customRowKeepsItsComponentWidth();
                    case 10 -> nativeFallbackLeavesRowGeometryToSystemUI();
                    case 11 -> unresponsiveWidthStopsRequestingFrames();
                    case 12 -> committedWidthRenewsCorrectionBudget();
                    case 13 -> heldOpeningLeavesPackedNativePropertiesUnchanged();
                    case 14 -> fixedExpansionWidthOnlyRedraws();
                    case 15 -> subpixelExpansionWidthOnlyRedraws();
                    case 16 -> changedExpansionWidthStillRelayouts();
                    case 17 -> solvedPrimaryWidthOnlyRedraws();
                    default -> throw new AssertionError(index);
                }
                System.out.println("PASS " + names[index]);
            } catch (AssertionError failure) {
                failures++;
                System.out.println("FAIL " + names[index] + ": " + failure.getMessage());
            }
        }
        if (failures != 0) throw new AssertionError(failures + " row reservation checks failed");
        System.out.println("Control-center row capture and native measurement checks passed (" + names.length + ")");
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
    private static void nativeFallbackReservesBatteryWidth() throws Throwable {
        for (int from : new int[] {5, 6}) {
            Fixture f = new Fixture();
            set(f.target, "from", from);
            equal(150f, f.measureBattery(80, 1f, false), "native row uses all 80px of battery plus 70px of slots");
            equal(80f, f.target.stockWidth, "native measurement captured before reserving row");
            equal(155f, f.measureBattery(80, .5f, false), "native row width follows the partial expansion");
        }
    }
    private static void nativeChargingWidthChangesRemeasure() throws Throwable {
        Fixture f = new Fixture();
        equal(150f, f.measureBattery(80, 1f, false), "normal native width");
        equal(182f, f.measureBattery(112, 1f, false), "charging native width must reserve its extra 32px");
        equal(150f, f.measureBattery(80, 1f, false), "unplugging must release the extra native width");
    }
    private static void nativeFallbackKeepsClosedWidth() throws Throwable {
        Fixture f = new Fixture();
        equal(160f, f.measureBattery(112, 0f, false), "closed merged icon retains its configured width");
        set(f.module, "keepMergedShade", true);
        equal(160f, f.measureBattery(112, 0f, false), "keep-merged mode retains its configured width");
    }
    private static void customRowKeepsItsComponentWidth() throws Throwable {
        Fixture f = new Fixture();
        f.module.batteries.remove(f.sourceBattery);
        f.module.batteries.remove(f.targetBattery);
        f.module.batteries.put(f.targetBattery, f.target);
        equal(f.module.controlCenterSettings().size() + 70f, f.measureBattery(112, 1f, true),
                "custom replacement keeps the configured component base");
    }
    private static void nativeFallbackLeavesRowGeometryToSystemUI() throws Throwable {
        Fixture f = new Fixture();
        SettingsValues values = new SettingsValues() {
            public boolean contains(String key) { return "mode".equals(key); }
            public int getInt(String key, int fallback) { return "mode".equals(key) ? 2 : fallback; }
            public boolean getBoolean(String key, boolean fallback) {
                return "stacked_shade".equals(key) ? false : fallback;
            }
            public String getString(String key, String fallback) { return fallback; }
        };
        set(f.module, "sessionSettings", SessionSettings.from(SettingsSnapshot.from(values), true));
        set(f.module, "stackedShade", false);
        f.module.state.battery = 50; f.module.state.wifiKnown = true;
        f.module.state.mobileKnown = true; f.module.state.simPresent = true;
        f.module.state.inService = true; f.module.state.mobileLevel = 3;
        f.module.control = .57f;
        equal(154f, f.measureBattery(80, .57f, false), "native fallback keeps SystemUI's measured width");
    }
    private static void unresponsiveWidthStopsRequestingFrames() throws Exception {
        Fixture f = new Fixture();
        f.module.control = 1f;
        f.target.draw = f.target.merge = true;
        f.targetBattery.width = 100;
        for (int frame = 0; frame < 12; frame++) {
            f.commitLayout();
            f.preDraw();
        }
        equal(2, f.targetBattery.layouts, "unchanged rejected width has a bounded retry budget");
        equal(2, f.targetBattery.invalidations, "idle pre-draw must stop generating frames");
    }
    private static void committedWidthRenewsCorrectionBudget() throws Exception {
        Fixture f = new Fixture();
        f.module.control = 1f;
        f.target.draw = f.target.merge = true;
        f.targetBattery.width = 100;
        for (int frame = 0; frame < 3; frame++) { f.commitLayout(); f.preDraw(); }
        f.targetBattery.width = 150;
        f.commitLayout(); f.preDraw();
        equal(2, f.targetBattery.layouts, "committed geometry needs no correction");
        f.targetBattery.width = 100;
        for (int frame = 0; frame < 3; frame++) { f.commitLayout(); f.preDraw(); }
        equal(4, f.targetBattery.layouts, "a later width mismatch may retry after convergence");
    }
    private static void heldOpeningLeavesPackedNativePropertiesUnchanged() throws Exception {
        Fixture f = new Fixture();
        f.module.control = .5f; f.target.draw = f.target.merge = f.source.merge = true;
        f.target.expandedNeighbourBoundary = f.target.expandedRowBoundary = Float.NaN;
        set(f.module, "ignoredSlots", ViewGroup.class.getField("ignoredSlots"));
        set(f.module, "spacingField", ViewGroup.class.getField("spacing"));
        set(f.module, "displaySlot", View.class.getMethod("getSlot"));
        set(f.module, "displayVisible", View.class.getMethod("isIconVisible"));
        set(f.module, "displayBlocked", View.class.getMethod("isIconBlocked"));
        View statusBattery = new View(null);
        ViewGroup statusHost = new ViewGroup(null);
        configure(statusBattery, 840, 160, 48, f.targetBattery.resources, f.targetBattery.root);
        IconSession status = allocate(IconSession.class); f.session(status, 0, statusBattery, statusHost);
        View copied = new View(null), expanded = new View(null), collapsed = new View(null);
        configure(copied, 500, 24, 24, f.targetBattery.resources, f.targetBattery.root);
        configure(expanded, 650, 24, 24, f.targetBattery.resources, f.targetBattery.root);
        configure(collapsed, 800, 24, 24, f.targetBattery.resources, f.targetBattery.root);
        f.targetHost.children.add(copied); f.sourceHost.children.add(expanded); statusHost.children.add(collapsed);
        Field endpointsField = NativeRowMotion.class.getDeclaredField("endpoints"); endpointsField.setAccessible(true);
        NativeRowMotionPolicy.Endpoints endpoints = (NativeRowMotionPolicy.Endpoints) endpointsField.get(f.target.nativeRowMotion);
        endpoints.closed(824, 0); endpoints.expanded(674, 1, false);
        f.preDraw();
        if (copied.getTranslationX() == 0) throw new AssertionError("Fixture must exercise real native packing");
        int writes = copied.propertyChanges + expanded.propertyChanges;
        for (int frame = 0; frame < 12; frame++) { f.commitLayout(); f.preDraw(); }
        equal(writes, copied.propertyChanges + expanded.propertyChanges, "held opening must not restore and reapply the same properties");
        // The upper expansion range intentionally holds X; reverse into the moving stage.
        f.module.control = .1f; f.commitLayout(); f.preDraw();
        if (copied.propertyChanges + expanded.propertyChanges <= writes) throw new AssertionError("Gesture reversal must still move native icons");
        f.target.expandedNeighbourBoundary = 600; f.target.expandedRowBoundary = 750;
        f.module.control = 1; f.commitLayout(); f.preDraw();
        equal(0, copied.getTranslationX(), "expanded endpoint restores native copied-row translation");
        equal(0, expanded.getTranslationX(), "expanded endpoint restores native primary-row translation");
    }
    private static void fixedExpansionWidthOnlyRedraws() throws Exception {
        Fixture f = new Fixture(); f.expansionSession(0, 0, 24);
        for (float control : new float[] {.1f, .3f, .5f, .8f, 1f, .6f, .2f, 0f}) {
            f.module.control = control; f.target.expansionChanged();
        }
        equal(0, f.targetBattery.layouts, "fixed-width morph must not remeasure the status row");
        equal(0, f.targetHost.layouts, "fixed-width morph must leave the parent layout alone");
        equal(8, f.targetBattery.invalidations, "each changed expansion must still repaint");
        equal(0, f.target.progress, "reversal must reach the closed endpoint");
    }
    private static void subpixelExpansionWidthOnlyRedraws() throws Exception {
        Fixture f = new Fixture(); f.expansionSession(0, 70, 24);
        for (float control : new float[] {.001f, .002f, .003f, .004f}) {
            f.module.control = control; f.target.expansionChanged();
        }
        equal(0, f.targetBattery.layouts, "motion within one measured pixel must not remeasure");
        equal(4, f.targetBattery.invalidations, "subpixel animation must continue drawing");
    }
    private static void changedExpansionWidthStillRelayouts() throws Exception {
        Fixture f = new Fixture(); f.expansionSession(0, 70, 24);
        f.module.control = .5f; f.target.expansionChanged();
        equal(1, f.targetBattery.layouts, "24px to 59px must request layout");
        f.commitExpansionWidth(59);
        f.module.control = .5001f; f.target.expansionChanged();
        equal(1, f.targetBattery.layouts, "the committed 59px slot must be reused");
        f.module.control = 1f; f.target.expansionChanged();
        equal(2, f.targetBattery.layouts, "full expansion must reserve 94px");
        f.commitExpansionWidth(94);
        f.module.control = 0f; f.target.expansionChanged();
        equal(3, f.targetBattery.layouts, "closing must return the slot to 24px");
    }
    private static void solvedPrimaryWidthOnlyRedraws() throws Exception {
        Fixture f = new Fixture(); f.expansionSession(6, 70, 150);
        set(f.target, "controlCenterRow", f.source.controlCenterRow);
        for (float control : new float[] {.1f, .5f, .9f, 1f, .5f, 0f}) {
            f.module.control = control; f.target.expansionChanged();
        }
        equal(0, f.targetBattery.layouts, "a measured primary row must not remeasure for every morph sample");
        equal(6, f.targetBattery.invalidations, "the solved row must still follow the live gesture");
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
            // Unsafe skips ModuleMain's production field initializers.
            set(module, "state", new IconState());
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
            set(session, "icons", host); set(session, "handoff", new MotionHandoff());
            set(session, "controlCenterRow", new ControlCenterRowCoordinator(output -> false));
            set(session, "transitionRowOrigin", new int[2]); set(session, "nativeRowMotion", new NativeRowMotion());
            set(session, "expandedNeighbourCapture", new ExpandedNeighbourCapture());
            set(session, "widthPreDrawGuard", new WidthPreDrawGuard());
            // The public pre-draw adapter captures before its existing inactive-renderer early return.
            session.draw = false; module.batteries.put(battery, session);
        }
        void preDraw() {
            if (!ControlCenterRowReservation.readyAfterAlignment(target)) throw new AssertionError("Pre-draw cancelled");
        }
        void commitLayout() {
            targetBattery.layoutRequested = targetHost.layoutRequested = false;
        }
        void expansionSession(int from, int networkWidth, int width) throws Exception {
            set(target, "from", from);
            module.size = 24; module.control = 0f;
            target.draw = target.merge = true; target.progress = 0f;
            target.networkWidth = networkWidth; target.stockWidth = 12; target.stockHeight = 48;
            commitExpansionWidth(width);
        }
        void commitExpansionWidth(int width) {
            targetBattery.width = width; targetBattery.setMeasuredDimension(width, 48); commitLayout();
        }
        void oldEndpoints() {
            equal(OLD_NEIGHBOUR, target.expandedNeighbourBoundary, "uncommitted copied-row endpoint");
            equal(OLD_ROW, target.expandedRowBoundary, "uncommitted primary-row endpoint");
        }
        int measureBattery(int stockWidth, float progress, boolean stacked) throws Throwable {
            module.size = 160;
            module.measuredDimension = View.class.getMethod("setMeasuredDimension", int.class, int.class);
            set(module, "stackedShade", stacked);
            target.draw = target.merge = true;
            target.progress = progress;
            target.networkWidth = 70;
            int widthSpec = View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST);
            int heightSpec = View.MeasureSpec.makeMeasureSpec(48, View.MeasureSpec.EXACTLY);
            XposedInterface.Chain chain = (XposedInterface.Chain) Proxy.newProxyInstance(
                    XposedInterface.Chain.class.getClassLoader(), new Class<?>[] {XposedInterface.Chain.class},
                    (proxy, method, arguments) -> switch (method.getName()) {
                        case "getThisObject" -> targetBattery;
                        case "getArg" -> ((Integer) arguments[0]) == 0 ? widthSpec : heightSpec;
                        case "proceed" -> {
                            targetBattery.setMeasuredDimension(stockWidth, 48);
                            yield null;
                        }
                        default -> throw new AssertionError(method.getName());
                    });
            new SystemUiHookBootstrap(module).onBatteryMeasure(chain);
            return targetBattery.getMeasuredWidth();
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
