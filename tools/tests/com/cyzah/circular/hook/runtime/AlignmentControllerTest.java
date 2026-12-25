package com.cyzah.circular.hook.runtime;
import com.cyzah.circular.hook.platform.Compatibility;
import com.cyzah.circular.domain.settings.SettingsSnapshot;
import com.cyzah.circular.domain.settings.SettingsValues;
import com.cyzah.circular.core.graphics.ChargingAlignmentPolicy;
import com.cyzah.circular.core.network.IconState;


import io.github.libxposed.api.XposedInterface;
import android.view.Display;
import android.view.View;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;


/** Exercises native reflection and exception cleanup without constructing Android views. */
public final class AlignmentControllerTest {
    public static void main(String[] args) throws Throwable {
        AlignmentControllerTest tests = new AlignmentControllerTest();
        tests.nativeUpdateSeesMaskedIslandAndOriginalValueIsRestored();
        tests.nativeIslandAlignmentRemainsActiveWhenControlCenterReplacementIsDisabled();
        tests.keepMergedMasksFinalIslandAlignment();
        tests.replacementMasksFinalIslandAlignment();
        tests.finalControlCenterAlignmentIsReadOnlyWhenBothOptionsAreDisabled();
        tests.nativeFailureStillRestoresIslandAndPreservesFailure();
        tests.nativeIslandBatteryIsNeverMasked();
        tests.callbackCaptureAndOffsetRestoreUseTheOriginalController();
        tests.acceptedZeroWithSameHostSkipsScreenCoordinates();
        tests.replacedStatusHostInvalidatesCalibrationBeforeCachedReturn();
        tests.onlyDetachOfACalibratedHostResetsSampling();
        tests.chargingWidthChangesHoldCapturedOffsetAcrossExpandedEndpoint();
        tests.nativeChargingIslandAtExpandedEndpointKeepsNativeOffset();
        System.out.println("Alignment controller behavior checks passed (13)");
    }

    private static void assertTrue(boolean actual) {
        if (!actual) throw new AssertionError("Expected true");
    }

    private static void assertFalse(boolean actual) {
        if (actual) throw new AssertionError("Expected false");
    }

    private static void assertSame(Object expected, Object actual) {
        if (expected != actual) throw new AssertionError("Original value must be preserved");
    }

    private static void assertEquals(int expected, int actual) {
        if (expected != actual) throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    public static boolean nativeBatteryIsland;

    public static final class NativeController {
        public boolean island = true;
        public Object realIcons = new Object();
        public int offset = 23;
    }

    public static final class NativeCallback {
        public NativeController controller;
    }

    public static final class SamplingView extends View {
        SamplingView() { super(null); }
        @Override public Display getDisplay() { return null; }
        @Override public int getLayoutDirection() { return View.LAYOUT_DIRECTION_LTR; }
        @Override public boolean isAttachedToWindow() { return false; }
        @Override public void getLocationOnScreen(int[] location) {
            throw new AssertionError("A calibrated row must not sample screen coordinates");
        }
    }

    public static final class GeometryResources extends Resources {
        DisplayMetrics metrics;
        GeometryResources() { super(null, null, null); }
        @Override public DisplayMetrics getDisplayMetrics() { return metrics; }
    }

    public static final class GeometryView extends View {
        Display display;
        Resources resources;
        GeometryView() { super(null); }
        @Override public int getVisibility() { return View.VISIBLE; }
        @Override public int getLayoutDirection() { return View.LAYOUT_DIRECTION_LTR; }
        @Override public Display getDisplay() { return display; }
        @Override public Resources getResources() { return resources; }
    }

    public void chargingWidthChangesHoldCapturedOffsetAcrossExpandedEndpoint() throws Throwable {
        GeometryFixture fixture = new GeometryFixture();
        fixture.frame(0f, 129, 100);
        fixture.frame(0.998f, 200, 100);
        fixture.frame(1f, 100, 100);
        fixture.frame(0.998f, 200, 100);
    }

    public void nativeChargingIslandAtExpandedEndpointKeepsNativeOffset() throws Throwable {
        GeometryFixture fixture = new GeometryFixture();
        fixture.frame(0f, 129, 100);
        fixture.fixture.module.control = 1f;
        nativeBatteryIsland = true;
        assertSame(null, fixture.fixture.alignment.applyAlignment());
        assertEquals(23, fixture.fixture.nativeController.offset);
        nativeBatteryIsland = false;
        fixture.frame(0.998f, 200, 100);
    }

    private static final class GeometryFixture {
        final Fixture fixture = new Fixture();
        final GeometryView source = allocate(GeometryView.class);
        final GeometryView panel = allocate(GeometryView.class);

        GeometryFixture() throws Exception {
            GeometryResources resources = allocate(GeometryResources.class);
            resources.metrics = allocate(DisplayMetrics.class);
            resources.metrics.density = 3f;
            source.resources = panel.resources = resources;
            source.display = panel.display = new Display(0);
            IconSession sourceSession = fixture.module.containers.get(fixture.nativeController.realIcons);
            set(sourceSession, "from", 5);
            set(sourceSession, "battery", source);
            IconSession panelSession = allocate(IconSession.class);
            set(panelSession, "from", 6);
            set(panelSession, "battery", panel);
            panelSession.merge = true;
            java.util.IdentityHashMap<View, IconSession> batteries = new java.util.IdentityHashMap<>();
            batteries.put(source, sourceSession);
            batteries.put(panel, panelSession);
            set(fixture.module, "batteries", batteries);
            IconState state = new IconState();
            state.charging = true;
            set(fixture.module, "state", state);
            set(fixture.alignment, "alignmentController", fixture.nativeController);
            set(fixture.alignment, "chargingAlignmentPolicy", new ChargingAlignmentPolicy());
        }

        void frame(float control, int sourceWidth, int panelWidth) throws Throwable {
            fixture.module.control = control;
            source.width = sourceWidth;
            panel.width = panelWidth;
            fixture.nativeController.offset = 23;
            Integer previous = fixture.alignment.applyAlignment();
            if (previous == null) throw new AssertionError("Charging alignment must be available at " + control);
            assertEquals(23, previous);
            try {
                fixture.expectedNativeOffset = 29;
                fixture.update(null, null);
                assertEquals(29, fixture.nativeController.offset);
                assertTrue(fixture.nativeController.island);
            } finally {
                fixture.expectedNativeOffset = null;
                fixture.alignment.restoreOffset(fixture.nativeController, previous);
            }
            assertEquals(23, fixture.nativeController.offset);
        }
    }

    public void nativeUpdateSeesMaskedIslandAndOriginalValueIsRestored() throws Throwable {
        Fixture fixture = new Fixture();
        fixture.controlCenterOwnership(true, false);
        Object expected = new Object();
        assertSame(expected, fixture.update(expected, null));
        assertTrue(fixture.nativeController.island);
        assertSame(fixture.nativeController, fixture.alignment.controller());
    }

    public void nativeIslandAlignmentRemainsActiveWhenControlCenterReplacementIsDisabled() throws Throwable {
        Fixture fixture = new Fixture();
        nativeBatteryIsland = false;
        fixture.controlCenterOwnership(false, false);
        fixture.expectMask = false;
        fixture.update(null, null);
        assertTrue(fixture.nativeController.island);
    }

    public void finalControlCenterAlignmentIsReadOnlyWhenBothOptionsAreDisabled() throws Throwable {
        Fixture fixture = new Fixture();
        set(fixture.module.containers.get(fixture.nativeController.realIcons), "from", 6);
        fixture.controlCenterOwnership(false, false);
        nativeBatteryIsland = false;
        fixture.expectMask = false;
        fixture.update(null, null);
        assertTrue(fixture.nativeController.island);
    }

    public void keepMergedMasksFinalIslandAlignment() throws Throwable {
        Fixture fixture = new Fixture();
        set(fixture.module.containers.get(fixture.nativeController.realIcons), "from", 6);
        fixture.controlCenterOwnership(false, true);
        nativeBatteryIsland = false;
        fixture.expectMask = true;
        fixture.update(null, null);
        assertTrue(fixture.nativeController.island);
    }

    public void replacementMasksFinalIslandAlignment() throws Throwable {
        Fixture fixture = new Fixture();
        set(fixture.module.containers.get(fixture.nativeController.realIcons), "from", 6);
        fixture.controlCenterOwnership(true, false);
        nativeBatteryIsland = false;
        fixture.expectMask = true;
        fixture.update(null, null);
        assertTrue(fixture.nativeController.island);
    }

    public void nativeFailureStillRestoresIslandAndPreservesFailure() throws Throwable {
        Fixture fixture = new Fixture();
        fixture.controlCenterOwnership(true, false);
        Throwable expected = new IllegalStateException("native update");
        try {
            fixture.update(null, expected);
            throw new AssertionError("Expected native failure");
        } catch (Throwable actual) {
            assertSame(expected, actual);
        }
        assertTrue(fixture.nativeController.island);
    }

    public void nativeIslandBatteryIsNeverMasked() throws Throwable {
        Fixture fixture = new Fixture();
        fixture.controlCenterOwnership(true, false);
        nativeBatteryIsland = true;
        fixture.expectMask = false;
        fixture.update(null, null);
        assertTrue(fixture.nativeController.island);
    }

    public void callbackCaptureAndOffsetRestoreUseTheOriginalController() throws Exception {
        Fixture fixture = new Fixture();
        NativeCallback callback = new NativeCallback();
        callback.controller = fixture.nativeController;
        fixture.alignment.captureController(callback);
        assertSame(fixture.nativeController, fixture.alignment.controller());
        NativeController replacement = new NativeController();
        replacement.offset = 99;
        callback.controller = replacement;
        fixture.alignment.captureController(callback);
        fixture.nativeController.offset = -7;
        fixture.alignment.restoreOffset(fixture.nativeController, 23);
        assertEquals(23, fixture.nativeController.offset);
        assertEquals(99, replacement.offset);
    }

    public void acceptedZeroWithSameHostSkipsScreenCoordinates() throws Exception {
        AlignmentController alignment = allocate(AlignmentController.class);
        ModuleMain module = allocate(ModuleMain.class);
        RowAlignmentCalibration calibration = new RowAlignmentCalibration();
        calibration.sample(100, 100);
        calibration.sample(100, 100);
        SamplingView panel = allocate(SamplingView.class);
        SamplingView status = allocate(SamplingView.class);
        IconSession statusSession = allocate(IconSession.class);
        set(statusSession, "from", 5);
        set(statusSession, "battery", status);
        java.util.IdentityHashMap<View, IconSession> batteries = new java.util.IdentityHashMap<>();
        batteries.put(status, statusSession);
        set(module, "batteries", batteries);
        set(alignment, "module", module);
        set(alignment, "rowCalibration", calibration);
        set(alignment, "panelHost", panel);
        set(alignment, "statusHost", status);
        set(alignment, "rowDisplayId", -1);
        set(alignment, "rowLayoutDirection", View.LAYOUT_DIRECTION_LTR);
        alignment.sampleRowAlign(panel);
        assertTrue(calibration.isCalibrated());
    }

    public void onlyDetachOfACalibratedHostResetsSampling() throws Exception {
        AlignmentController alignment = allocate(AlignmentController.class);
        RowAlignmentCalibration calibration = new RowAlignmentCalibration();
        calibration.sample(100, 162);
        calibration.sample(100, 162);
        SamplingView panel = allocate(SamplingView.class);
        SamplingView status = allocate(SamplingView.class);
        set(alignment, "rowCalibration", calibration);
        set(alignment, "panelHost", panel);
        set(alignment, "statusHost", status);
        alignment.onHostDetached(allocate(SamplingView.class));
        assertTrue(calibration.isCalibrated());
        alignment.onHostDetached(status);
        assertFalse(calibration.isCalibrated());
        assertTrue(alignment.rowAlignHostShift() == 0.0f);
        assertFalse(calibration.sample(100, 162));
        assertTrue(calibration.sample(100, 162));
    }

    public void replacedStatusHostInvalidatesCalibrationBeforeCachedReturn() throws Exception {
        AlignmentController alignment = allocate(AlignmentController.class);
        ModuleMain module = allocate(ModuleMain.class);
        RowAlignmentCalibration calibration = new RowAlignmentCalibration();
        calibration.sample(100, 162);
        calibration.sample(100, 162);
        SamplingView panel = allocate(SamplingView.class);
        SamplingView previousStatus = allocate(SamplingView.class);
        SamplingView replacementStatus = allocate(SamplingView.class);
        IconSession replacement = allocate(IconSession.class);
        set(replacement, "from", 5);
        set(replacement, "battery", replacementStatus);
        java.util.IdentityHashMap<View, IconSession> batteries = new java.util.IdentityHashMap<>();
        batteries.put(replacementStatus, replacement);
        set(module, "batteries", batteries);
        set(alignment, "module", module);
        set(alignment, "rowCalibration", calibration);
        set(alignment, "panelHost", panel);
        set(alignment, "statusHost", previousStatus);
        set(alignment, "rowDisplayId", -1);
        set(alignment, "rowLayoutDirection", View.LAYOUT_DIRECTION_LTR);

        alignment.sampleRowAlign(panel);

        assertFalse(calibration.isCalibrated());
        assertTrue(alignment.rowAlignSpeedShift() == 0.0f);
    }

    private static final class Fixture {
        final ModuleMain module = allocate(ModuleMain.class);
        final AlignmentController alignment = allocate(AlignmentController.class);
        final NativeController nativeController = new NativeController();
        boolean expectMask = true;
        Integer expectedNativeOffset;

        Fixture() throws Exception {
            nativeBatteryIsland = false;
            module.compatibility = new Compatibility.Result();
            set(module, "containers", new HashMap<>());
            controlCenterOwnership(true, false);
            IconSession session = allocate(IconSession.class);
            session.merge = true;
            // The battery field is static so no Android View is needed for this reflection path.
            module.batteryIsland = AlignmentControllerTest.class.getField("nativeBatteryIsland");
            ((java.util.Map) module.containers).put(nativeController.realIcons, session);
            set(alignment, "module", module);
            set(alignment, "alignmentReal", NativeController.class.getField("realIcons"));
            set(alignment, "alignmentIsland", NativeController.class.getField("island"));
            set(alignment, "alignmentDiff", NativeController.class.getField("offset"));
            set(alignment, "alignmentOuter", NativeCallback.class.getField("controller"));
        }

        void controlCenterOwnership(final boolean replacement, final boolean keepMerged) {
            SettingsValues values = new SettingsValues() {
                @Override public boolean contains(String key) { return false; }
                @Override public int getInt(String key, int fallback) { return fallback; }
                @Override public boolean getBoolean(String key, boolean fallback) {
                    if ("stacked_shade".equals(key)) return replacement;
                    if ("keep_merged_shade".equals(key)) return keepMerged;
                    return fallback;
                }
                @Override public String getString(String key, String fallback) { return fallback; }
            };
            try {
                set(module, "sessionSettings", SessionSettings.from(SettingsSnapshot.from(values), true));
            } catch (Exception error) {
                throw new AssertionError(error);
            }
        }

        Object update(final Object result, final Throwable failure) throws Throwable {
            XposedInterface.Chain chain = (XposedInterface.Chain) Proxy.newProxyInstance(
                    XposedInterface.Chain.class.getClassLoader(),
                    new Class<?>[]{XposedInterface.Chain.class},
                    (proxy, method, arguments) -> {
                        if ("getThisObject".equals(method.getName())) {
                            return nativeController;
                        }
                        if ("proceed".equals(method.getName())) {
                            if (expectedNativeOffset != null) {
                                assertEquals(expectedNativeOffset, nativeController.offset);
                            }
                            if (expectMask) {
                                assertFalse(nativeController.island);
                            } else {
                                assertTrue(nativeController.island);
                            }
                            if (failure != null) {
                                throw failure;
                            }
                            return result;
                        }
                        throw new AssertionError(method.getName());
                    });
            return this.alignment.handleAlignmentProgress(chain);
        }
    }

    private static <T> T allocate(Class<T> type) {
        try {
            Class<?> unsafeType = Class.forName("sun.misc.Unsafe");
            Field field = unsafeType.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            Object unsafe = field.get(null);
            return type.cast(unsafeType.getMethod("allocateInstance", Class.class)
                    .invoke(unsafe, type));
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
