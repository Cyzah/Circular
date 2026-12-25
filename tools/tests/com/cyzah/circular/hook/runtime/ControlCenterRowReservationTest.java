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
                "changed expansion width still relayouts", "solved primary width only redraws",
                "active row aborts when its status host is replaced",
                "active row retains frozen content when live state changes",
                "expanded row starts closing at its painted position",
                "expanded row finishes opening at its painted position",
                "closing row follows a committed native origin change",
                "opening row follows a committed native origin change",
                "held row keeps its screen right across opposite origin and width changes",
                "held row follows a committed native width change",
                "held row follows a committed native origin change",
                "opening aligns a cached expanded row after stable generation changes",
                "settled closed row keeps its screen position across native layout commits"};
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
                    case 18 -> activeRowAbortsWhenItsStatusHostIsReplaced();
                    case 19 -> activeRowRetainsFrozenContentWhenLiveStateChanges();
                    case 20 -> expandedRowStartsClosingAtItsPaintedPosition();
                    case 21 -> expandedRowFinishesOpeningAtItsPaintedPosition();
                    case 22 -> closingRowFollowsACommittedNativeOriginChange();
                    case 23 -> openingRowFollowsACommittedNativeOriginChange();
                    case 24 -> heldRowFollowsCommittedNativeGeometry(650, 250, 855f, 950f, true);
                    case 25 -> heldRowFollowsCommittedNativeGeometry(700, 250, 880f, 975f, false);
                    case 26 -> heldRowFollowsCommittedNativeGeometry(650, 200, 830f, 925f, false);
                    case 27 -> openingAlignsCachedExpandedRowAfterStableGenerationChanges();
                    case 28 -> settledClosedRowKeepsItsScreenPositionAcrossNativeLayoutCommits();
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
        for (float control : new float[] {.5f, .5001f, 1f, 0f}) {
            f.module.control = control; f.target.expansionChanged();
        }
        equal(0, f.targetBattery.layouts, "expansion changes must not relayout the status row every frame");
        equal(4, f.targetBattery.invalidations, "expansion changes must keep repainting the row");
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
    private static void activeRowAbortsWhenItsStatusHostIsReplaced() throws Exception {
        Fixture f = new Fixture(); f.activeRowTransition();
        IconSession previous = f.module.transferHost(0);
        previous.battery.attached = false; f.module.batteries.remove(previous.battery);
        View replacementBattery = new View(null);
        configure(replacementBattery, 840, 160, 48, f.sourceBattery.resources, f.sourceBattery.root);
        f.session(allocate(IconSession.class), 0, replacementBattery, new ViewGroup(null));
        if (!f.module.transferHostAttached(0)) throw new AssertionError("Replacement status host must be attached");
        f.module.state.battery = 51;

        f.source.synchronizeControlCenterRowTransition();

        if (f.source.controlCenterRow.transitioning()) throw new AssertionError("A replaced source host must abort the active row");
        if (f.source.controlCenterRow.currentSnapshot().valid()) throw new AssertionError("Aborting must discard the previous host's row geometry");
        equal(51, f.source.rowBatteryForContent(51), "aborting must release frozen content");
    }
    private static void activeRowRetainsFrozenContentWhenLiveStateChanges() throws Exception {
        Fixture f = new Fixture(); f.activeRowTransition();
        f.module.state.battery = 51; f.module.state.wifiLevel = 3;

        f.source.synchronizeControlCenterRowTransition();

        if (!f.source.controlCenterRow.transitioning()) throw new AssertionError("Live generation changes must preserve the active row");
        equal(50, f.source.rowBatteryForContent(51), "the same source host retains frozen content");
    }
    private static void expandedRowStartsClosingAtItsPaintedPosition() throws Throwable {
        for (boolean charging : new boolean[] {false, true}) {
            Fixture f = new Fixture(); f.expandedRowHandoff(charging, 700, 200);
            f.assertPaintedBattery(750f, 900f, "settled expanded row");
            f.module.control = .9989f;
            f.assertPaintedBattery(750f, 900f, "first closing frame");
            if (!f.source.controlCenterRow.transitioning()) throw new AssertionError("Closing sample must enter the real transition");
        }
    }
    private static void expandedRowFinishesOpeningAtItsPaintedPosition() throws Throwable {
        for (boolean charging : new boolean[] {false, true}) {
            Fixture f = new Fixture(); f.expandedRowHandoff(charging, 700, 200);
            f.reopenTowardsExpanded();
            f.module.control = .9989f;
            f.assertPaintedBattery(750f, 900f, "last opening frame");
            f.module.control = 1f;
            f.assertPaintedBattery(750f, 900f, "settled opening frame");
        }
    }
    private static void closingRowFollowsACommittedNativeOriginChange() throws Throwable {
        Fixture f = new Fixture(); f.expandedRowHandoff(true, 700, 200);
        f.module.control = .9989f;
        f.assertPaintedBattery(750f, 900f, "closing before native commit");
        // Charging can change the OEM meter width while its screen right stays at 900px.
        // The hook lays out stockWidth (250), although the row's measured width is 150.
        f.commitSourceNativeLayout(650, 250);
        f.assertPaintedBattery(750f, 900f, "held closing frame after native commit");
    }
    private static void openingRowFollowsACommittedNativeOriginChange() throws Throwable {
        Fixture f = new Fixture(); f.expandedRowHandoff(true, 650, 250);
        f.reopenTowardsExpanded();
        f.commitSourceNativeLayout(700, 200);
        f.module.control = .9989f;
        f.assertPaintedBattery(750f, 900f, "last opening frame after native commit");
        f.module.control = 1f;
        f.assertPaintedBattery(750f, 900f, "settled opening after native commit");
    }
    private static void heldRowFollowsCommittedNativeGeometry(
            int nativeLeft, int nativeWidth, float expectedLeft, float expectedRight,
            boolean reverseAfterCommit) throws Throwable {
        Fixture f = new Fixture(); f.expandedRowHandoff(true, 700, 200);
        f.module.control = .5f;
        f.assertPaintedBattery(855f, 950f, "half-closed row before native commit");
        // The fixed closed battery is [960,1000]. Its halfway blend with the live
        // expanded battery is independently specified in each main-case literal.
        f.module.state.battery = 51;
        f.commitSourceNativeLayout(nativeLeft, nativeWidth);
        f.source.synchronizeControlCenterRowTransition();
        if (!f.source.controlCenterRow.transitioning())
            throw new AssertionError("A native layout commit with live battery changes must preserve the active row");
        equal(50, f.source.rowBatteryForContent(51), "native layout commit retains frozen battery content");
        f.assertPaintedBattery(expectedLeft, expectedRight, "held half-closed row after native commit");
        if (reverseAfterCommit) {
            f.module.control = .6f;
            f.assertPaintedBattery(855f, 950f, "first reversed frame after native commit");
            if (!f.source.controlCenterRow.transitioning())
                throw new AssertionError("Reversal must retain the active row");
            equal(50, f.source.rowBatteryForContent(51), "reversal retains frozen battery content");
            f.commitSourceNativeLayout(650, 300);
            // The reversed source inherits a half-expanded anchor: +50px of live
            // screen right moves the held first frame by 25px.
            f.assertPaintedBattery(880f, 975f, "held reversed frame after second native commit");
            equal(50, f.source.rowBatteryForContent(51), "second native commit retains frozen battery content");
        }
    }
    private static void openingAlignsCachedExpandedRowAfterStableGenerationChanges() throws Throwable {
        Fixture f = new Fixture(); f.expandedRowHandoff(true, 700, 200);
        if (f.source.controlCenterRow.stableSnapshot().generation() != 1L)
            throw new AssertionError("Expanded fixture must cache generation 1");
        ControlCenterRowCoordinator.MeasurementSource measurement = input -> {
            input.reset(); input.setBounds(150f, 1000f);
            input.set(ControlCenterRowComponent.BATTERY, true, 150f, 0f, 0f, 0f, 0f);
            return true;
        };
        set(f.source.controlCenterRow, "measurementSource", measurement);
        f.module.control = 0f;
        if (!f.source.controlCenterRow.updateStable(2L, 0L, false)
                || f.source.controlCenterRow.stableSnapshot().generation() != 2L)
            throw new AssertionError("Stable row must refresh through its measurement source");
        f.module.control = .5f; f.source.synchronizeControlCenterRowTransition();
        f.module.control = .6f; f.source.synchronizeControlCenterRowTransition();
        f.module.control = .9989f;
        f.assertPaintedBattery(750f, 900f, "cached expanded endpoint after stable generation refresh");
    }
    private static void settledClosedRowKeepsItsScreenPositionAcrossNativeLayoutCommits() throws Throwable {
        Fixture f = new Fixture(); f.expandedRowHandoff(true, 700, 200);
        if (!f.module.panelGestureReleased())
            throw new AssertionError("The fixture must release panel tracking before closing settles");
        f.module.control = .5f; f.source.synchronizeControlCenterRowTransition();
        f.module.control = 0f;
        f.assertPaintedBattery(960f, 1000f, "settled closed row before native commit");
        if (f.source.controlCenterRow.transitioning() || f.source.controlCenterRow.usesMeasuredGeometry())
            throw new AssertionError("The closed endpoint must retain a settled transition snapshot");
        f.commitSourceNativeLayout(650, 250);
        ControlCenterRowSnapshot settled = f.source.controlCenterRow.currentSnapshot();
        near(960f, f.sourceBattery.screenX + settled.left(ControlCenterRowComponent.BATTERY),
                "settled snapshot screen left after native commit");
        near(1000f, f.sourceBattery.screenX + settled.right(ControlCenterRowComponent.BATTERY),
                "settled snapshot screen right after native commit");
        f.reopenTowardsExpanded();
        f.module.control = 1f;
        f.assertPaintedBattery(750f, 900f, "reopened row after settled native commit");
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
        void activeRowTransition() throws Exception {
            SettingsValues values = new SettingsValues() {
                public boolean contains(String key) { return false; }
                public int getInt(String key, int fallback) { return fallback; }
                public boolean getBoolean(String key, boolean fallback) { return fallback; }
                public String getString(String key, String fallback) { return fallback; }
            };
            SessionSettings settings = SessionSettings.from(SettingsSnapshot.from(values), true);
            set(module, "sessionSettings", settings); set(module, "controlCenterSettings", settings.controlCenter());
            set(module, "keyguards", new IdentityHashMap<View, IconSession>());
            module.state.battery = 50; module.control = .5f;
            View statusBattery = new View(null);
            configure(statusBattery, 840, 160, 48, sourceBattery.resources, sourceBattery.root);
            session(allocate(IconSession.class), 0, statusBattery, new ViewGroup(null));
            ControlCenterRowSnapshot collapsed = new ControlCenterRowSnapshot();
            if (!collapsed.copyTranslatedFrom(source.controlCenterRow.stableSnapshot(), 90)
                    || !source.controlCenterRow.beginTransition(collapsed, 1L))
                throw new AssertionError("Invalid active row fixture");
            IconSessionRowTransition transition = new IconSessionRowTransition(source);
            set(source, "rowTransition", transition);
            set(transition, "rowTransitionLastExpansion", .5f);
            set(transition, "rowTransitionStartExpansion", 1f);
            set(transition, "rowTransitionExpanding", false);
            java.lang.reflect.Method freeze = IconSessionRowTransition.class.getDeclaredMethod("freezeRowContent");
            freeze.setAccessible(true);
            if (!Boolean.TRUE.equals(freeze.invoke(transition))) throw new AssertionError("Active row must freeze its content");
            equal(50, source.rowBatteryForContent(51), "active row fixture must expose frozen content");
        }
        void expandedRowHandoff(boolean charging, int left, int stockWidth) throws Throwable {
            activeRowTransition();
            module.state.charging = charging;
            module.state.wifiKnown = module.state.mobileKnown = true;
            module.state.simPresent = module.state.inService = true; module.state.mobileLevel = 3;
            ControlCenterRowSnapshot measured = new ControlCenterRowSnapshot();
            if (!measured.copyFrom(source.controlCenterRow.stableSnapshot()))
                throw new AssertionError("Expanded row measurement must exist");
            // Keep the actual session owner so beginTransition samples its live host right.
            ControlCenterRowCoordinator row = new ControlCenterRowCoordinator(source);
            if (!row.stableSnapshot().copyFrom(measured)) throw new AssertionError("Invalid measured row");
            set(source, "controlCenterRow", row);
            IconSessionRowTransition transition = new IconSessionRowTransition(source);
            set(source, "rowTransition", transition);
            CollapsedControlCenterRowCapture capture = new CollapsedControlCenterRowCapture();
            set(module, "collapsedControlCenterRowCapture", capture);
            java.lang.reflect.Method generation = IconSessionRowTransition.class.getDeclaredMethod("controlCenterRowTargetGeneration");
            generation.setAccessible(true);
            long targetGeneration = (Long) generation.invoke(transition);
            ControlCenterRowSnapshot collapsed = new ControlCenterRowSnapshot();
            if (!collapsed.copyFromRects(new boolean[] {true, false, false},
                    new float[] {120, 0, 0}, new float[] {160, 0, 0},
                    new float[] {40, 0, 0}, targetGeneration)
                    || !capture.capture(collapsed, module.transferHost(0), 840))
                throw new AssertionError("Invalid status-row endpoint");
            commitSourceNativeLayout(left, stockWidth);
            module.control = 1f;
            source.synchronizeControlCenterRowTransition();
        }
        void reopenTowardsExpanded() {
            module.control = .5f; source.synchronizeControlCenterRowTransition();
            module.control = .6f; source.synchronizeControlCenterRowTransition();
            module.control = .99f; source.synchronizeControlCenterRowTransition();
        }
        void assertPaintedBattery(float left, float right, String label) throws Exception {
            source.synchronizeControlCenterRowTransition();
            ControlCenterRowSnapshot row = source.controlCenterRow.currentSnapshot();
            SessionPaintFrame frame = new SessionPaintFrame();
            java.lang.reflect.Method select = SessionPaintFrame.class.getDeclaredMethod(
                    "selectRow", IconSession.class, SessionSettings.class);
            select.setAccessible(true); select.invoke(frame, source, module.controlCenterSettings());
            if (!frame.solvedRowActive) throw new AssertionError("Painted row must remain solved");
            // Expected screen endpoints come from each scenario, independently of
            // the current solved geometry and the OEM host width.
            near(left, sourceBattery.screenX + frame.solvedRow.left(ControlCenterRowComponent.BATTERY)
                    + frame.solvedRowTranslationX, label + " screen left");
            near(right, sourceBattery.screenX + frame.solvedRow.right(ControlCenterRowComponent.BATTERY)
                    + frame.solvedRowTranslationX, label + " screen right");
        }
        void commitSourceNativeLayout(int left, int stockWidth) throws Throwable {
            source.draw = source.merge = true; source.stockWidth = stockWidth;
            sourceBattery.setMeasuredDimension(150, 48);
            Object[] layout = {false, left, 0, left + 150, 48};
            XposedInterface.Chain chain = (XposedInterface.Chain) Proxy.newProxyInstance(
                    XposedInterface.Chain.class.getClassLoader(), new Class<?>[] {XposedInterface.Chain.class},
                    (proxy, method, arguments) -> switch (method.getName()) {
                        case "getThisObject" -> sourceBattery;
                        case "getArgs" -> java.util.Arrays.asList(layout);
                        case "proceed" -> {
                            Object[] committed = arguments != null && arguments.length == 1
                                    && arguments[0] instanceof Object[] ? (Object[]) arguments[0] : layout;
                            sourceBattery.screenX = (Integer) committed[1];
                            sourceBattery.width = (Integer) committed[3] - sourceBattery.screenX;
                            sourceBattery.layoutRequested = false;
                            yield null;
                        }
                        default -> throw new AssertionError(method.getName());
                    });
            new SystemUiHookBootstrap(module).onBatteryLayout(chain);
            equal(stockWidth, sourceBattery.width, "real battery layout keeps the native meter width");
            equal(150, sourceBattery.getMeasuredWidth(), "row measurement remains independent of the native layout");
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
    private static void near(float expected, float actual, String label) {
        if (!Float.isFinite(actual) || Math.abs(expected - actual) > .01f)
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
