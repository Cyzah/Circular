package com.cyzah.circular.hook.runtime;

import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.view.View;
import com.cyzah.circular.core.graphics.IconPainter;
import com.cyzah.circular.core.graphics.BatteryShapeRenderer;
import com.cyzah.circular.core.graphics.BatteryTransferRingRenderer;
import com.cyzah.circular.core.graphics.WifiGlyphRenderer;
import com.cyzah.circular.core.graphics.animation.BatteryTransferState;
import com.cyzah.circular.core.graphics.animation.BatteryTransferTimeline;
import com.cyzah.circular.core.graphics.animation.NativeClosingMotion;
import com.cyzah.circular.domain.settings.BatteryNumberPlacement;
import com.cyzah.circular.domain.settings.ContentOffsets;
import com.cyzah.circular.domain.settings.DualStyle;
import com.cyzah.circular.domain.settings.SettingsSchema;
import com.cyzah.circular.domain.settings.SettingsSnapshot;
import com.cyzah.circular.domain.settings.SettingsValues;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import sun.misc.Unsafe;

/** Runs the real private runtime draw method with recorded Android/process boundaries. */
public final class ClosedEndpointDrawTest {
    private static final ContentOffsets OFFSETS = new ContentOffsets(3, -5, 11, -7, -13, 17);
    private static final int TINT = 0xff123abc;
    private static final float SHIFT = 4.25f;
    private static int checks;

    public static void main(String[] args) throws Throwable {
        softwareFrameComparisonIncludesEveryRow();
        unchangedNativeFrameKeepsItsPublishedPixels();
        changedNativeFrameRequestsOneTraversal();
        nativeViewportChangesRequestOneTraversal();
        failedNativeDrawDoesNotStartARetryLoop();
        for (DualStyle style : DualStyle.values()) {
            for (int host : new int[] {5, 6}) {
                for (int phase = 0; phase < 3; phase++) {
                    projectedUserEndpoint(style, host, phase);
                }
            }
            for (boolean rtl : new boolean[] {false, true}) {
                missingHostKeepsPhysicalPixels(style, rtl);
                retainedMergedRowKeepsItsLocalFrame(style, rtl);
            }
            drawFailureRestoresCanvas(style);
            nativeOpeningRingLeavesBeforeTheBatteryExpands(style);
            nativeRingStillReturnsAtTheClosedEndpoint(style);
            nativeTransitionFollowsTheLiveFakeTint(style);
            transferContentRemainsVisibleWithoutAnotherOwner(style);
            contentHandoffRequiresVisiblePaintingHost(style);
            contentHandoffRespectsThePreferredComponentOwner(style);
            solvedHiddenSlotsStillYieldToFallbackPainters(style);
            fallbackTechnologyRequiresDrawableText(style);
        }
        nativeSingleDuoWifiUsesTheLiveEndpointOpacity();
        hiddenNativeBatteryNumberStillAnimatesWithoutATextView();
        System.out.println("PASS " + checks + " actual closed-endpoint/native-transition checks: four styles, both hosts, "
                + "normal/waiting/transfer masks, visible content handoff, partial content ownership, user offsets, projected/local pixels, live native tint, opening ring exit, percentage without native text and Canvas cleanup");
    }

    private static void softwareFrameComparisonIncludesEveryRow() {
        NativeFramePixels comparison = new NativeFramePixels();
        Bitmap first = Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888);
        Bitmap second = Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888);
        require(comparison.same(first, second), "Equal software pixels must share a frame");
        second.setPixel(2, 1, 0xff123456);
        require(!comparison.same(first, second), "The last pixel in the last row must trigger an update");
        first.setPixel(2, 1, 0xff123456);
        require(comparison.same(first, second), "Equal updated software pixels must settle again");
        require(!comparison.same(null, second), "The first image always needs publication");
        require(!comparison.same(first, Bitmap.createBitmap(4, 2, Bitmap.Config.ARGB_8888)),
                "Different dimensions must trigger an update");
        checks++;
    }

    private static void unchangedNativeFrameKeepsItsPublishedPixels() throws Throwable {
        NativeFrameFixture f = new NativeFrameFixture();
        f.render();
        Bitmap published = f.bitmap();
        int generation = published.getGenerationId();
        for (int frame = 0; frame < 12; frame++) f.render();
        require(f.bitmap() == published && published.getGenerationId() == generation,
                "Identical native frames must not rewrite the published bitmap");
        f.request();
        require(f.session.host.invalidations == 1, "A new native image must request one draw");
        for (int frame = 0; frame < 12; frame++) { f.render(); f.request(); }
        require(f.session.host.invalidations == 1, "A culled native host must not request frames forever");
        checks++;
    }

    private static void changedNativeFrameRequestsOneTraversal() throws Throwable {
        NativeFrameFixture f = new NativeFrameFixture();
        f.render(); f.request();
        require(f.transition.draw(new Canvas()), "The initial native image must draw");
        int firstPixel = f.bitmap().getPixel(0, 0);
        set(f.transition, "tint", 0xff654321);
        f.render();
        require(f.bitmap().getPixel(0, 0) != firstPixel, "A tint change must publish new pixels");
        // Return to the original pixels before draw; a reused buffer still needs recording.
        set(f.transition, "tint", TINT);
        f.render(); f.request();
        require(f.bitmap().getPixel(0, 0) == firstPixel, "Reversal must restore the original pixels");
        require(f.session.host.invalidations == 2, "A changed image must request another traversal");
        require(f.transition.draw(new Canvas()), "A changed native image must draw");
        f.render(); f.request();
        require(f.session.host.invalidations == 2, "A drawn stable image must stay idle");
        checks++;
    }

    private static void nativeViewportChangesRequestOneTraversal() throws Throwable {
        NativeFrameFixture f = new NativeFrameFixture();
        f.render(); f.request();
        f.session.host.width += 10;
        f.render(); f.request();
        require(f.bitmap().getWidth() == 170, "A resized host must publish matching pixels");
        require(f.session.host.invalidations == 2, "A resized host must request one update");
        set(f.transition, "frameViewport", new NativeClosingMotion.Bounds(-5, 0, 170, 48));
        f.render(); f.request();
        Canvas destination = new Canvas();
        require(f.transition.draw(destination), "An offset viewport must draw");
        close(-5, destination.translateX, "An offset viewport must retain its drawing origin");
        f.render(); f.request();
        require(f.session.host.invalidations == 3, "An unchanged viewport must stop requesting frames");
        checks++;
    }

    private static void failedNativeDrawDoesNotStartARetryLoop() throws Throwable {
        NativeFrameFixture f = new NativeFrameFixture();
        f.render(); f.request();
        Canvas broken = new Canvas(); broken.drawFailure = new IllegalStateException("draw rejected");
        require(!f.transition.draw(broken), "A failed native draw must report failure");
        for (int frame = 0; frame < 12; frame++) { f.render(); f.request(); }
        require(f.session.host.invalidations == 1, "A rejected draw must not drive unbounded redraws");
        require(f.transition.draw(new Canvas()), "An external redraw must still recover");
        checks++;
    }

    private static final class NativeFrameFixture {
        final NativeControlCenterTransition transition = allocate(NativeControlCenterTransition.class);
        final IconSession session = new IconSession();
        final Method render = NativeControlCenterTransition.class.getDeclaredMethod("renderBitmap");
        NativeFrameFixture() throws Throwable {
            session.module = new ModuleMain(); session.module.state.battery = 88;
            IconPainter painter = new IconPainter(); painter.setShowPercent(true); painter.setMotion(0);
            NativeControlCenterTextTransition text = new NativeControlCenterTextTransition();
            updateNativeTextTargets(text, session.module.state, painter, new Matrix(),
                    allocate(BatteryShapeRenderer.class), new NativeClosingMotion.Bounds(20, 20, 100, 40), 0, 1);
            set(transition, "owner", session); set(transition, "sources", new java.util.ArrayList<>());
            set(transition, "textTransition", text); set(transition, "componentPainter", painter);
            set(transition, "framePixels", new NativeFramePixels());
            set(transition, "endpointToHost", new Matrix()); set(transition, "tint", TINT);
            set(transition, "ready", true); render.setAccessible(true);
        }
        void render() throws Throwable {
            try { require(Boolean.TRUE.equals(render.invoke(transition)), "Native frame must render"); }
            catch (InvocationTargetException failure) { throw failure.getCause(); }
        }
        Bitmap bitmap() throws Exception {
            Field field = transition.getClass().getDeclaredField("frameBitmap"); field.setAccessible(true);
            return (Bitmap) field.get(transition);
        }
        void request() throws Throwable {
            Method method = transition.getClass().getDeclaredMethod("invalidateFrame", IconSession.class);
            method.setAccessible(true);
            try { method.invoke(transition, session); }
            catch (InvocationTargetException failure) { throw failure.getCause(); }
        }
    }

    private static void hiddenNativeBatteryNumberStillAnimatesWithoutATextView() throws Throwable {
        NativeControlCenterTextTransition text = new NativeControlCenterTextTransition();
        IconPainter painter = new IconPainter();
        painter.setShowPercent(true);
        painter.setMotion(0);
        com.cyzah.circular.core.network.IconState state = new com.cyzah.circular.core.network.IconState();
        state.battery = 88;
        Matrix endpointToHost = new Matrix();
        endpointToHost.preTranslate(260, 30);
        endpointToHost.preScale(.5f, .75f);
        BatteryShapeRenderer renderer = allocate(BatteryShapeRenderer.class);
        NativeClosingMotion.Bounds battery = new NativeClosingMotion.Bounds(20, 20, 218.44f, 114.2f);
        float middleAlpha = -1;
        try {
            // No capture call and no Android TextView: HIDDEN has no native glyph to capture.
            for (float progress : new float[] {0, .5f, 1, .5f, 0}) {
                updateNativeTextTargets(text, state, painter, endpointToHost, renderer, battery,
                        1f - progress, .4f);
                require(text.hasBatteryNumberTarget(),
                        "Merged battery percentage must remain an animation target without a native TextView");
                NativeClosingMotion.Bounds viewport = text.drawingViewport(100, 20, null);
                require(viewport.getRight() >= 296 && viewport.getBottom() >= 57,
                        "Native text viewport must contain the translated, nonuniformly scaled number endpoint");
                int before = painter.calls;
                Canvas canvas = new Canvas();
                text.draw(canvas, progress, endpointToHost, painter, state, TINT, false,
                        .4f, 1f - progress);
                require(canvas.getSaveCount() == 1, "Battery number handoff must restore the Canvas");
                if (progress == 0) {
                    require(painter.calls == before, "Hidden expanded battery must have no invented native number");
                    continue;
                }
                require(painter.calls == before + 1, "Merged number must draw once during the native handoff");
                require(painter.mask == (1 | IconPainter.MASK_HIDE_BATTERY_RING | IconPainter.MASK_HIDE_CENTRE
                        | IconPainter.MASK_HIDE_SIGNALS | IconPainter.MASK_HIDE_WIFI | IconPainter.MASK_HIDE_TECHNOLOGY),
                        "Number handoff must draw only battery content");
                close(.375f, painter.reference, "Number handoff must preserve the host pixel reference");
                if (progress == 1) close(.4f, painter.alpha, "Closed number must preserve host opacity");
                else {
                    require(painter.alpha > 0 && painter.alpha < .4f, "Hidden number must fade continuously");
                    if (middleAlpha < 0) middleAlpha = painter.alpha;
                    else close(middleAlpha, painter.alpha, "Reversed gesture must retrace the number opacity");
                }
                checks++;
            }
            for (float control : new float[] {0, .125f, .25f}) {
                updateNativeTextTargets(text, state, painter, endpointToHost, renderer, battery, 0, .4f);
                int before = painter.calls;
                text.draw(new Canvas(), 1f - control, endpointToHost, painter, state, TINT, false,
                        .4f, control);
                require(painter.calls == before + 1,
                        "The first opening quarter must retain the complete merged percentage");
                close(.4f, painter.alpha, "Opening plateau must preserve the complete number and host opacity");
                checks++;
            }
            painter.setShowPercent(false);
            updateNativeTextTargets(text, state, painter, endpointToHost, renderer, battery, 0, .4f);
            require(!text.hasBatteryNumberTarget(), "Disabling percentage must release the number target");
            int before = painter.calls;
            text.draw(new Canvas(), 1, endpointToHost, painter, state, TINT, false,
                    .4f, 0);
            require(painter.calls == before, "Disabled percentage must not retain the previous moving number");
        } finally { text.release(); }
    }

    private static void updateNativeTextTargets(NativeControlCenterTextTransition text,
            com.cyzah.circular.core.network.IconState state, IconPainter painter, Matrix endpointToHost,
            BatteryShapeRenderer renderer, NativeClosingMotion.Bounds battery, float expansion, float opacity)
            throws Throwable {
        require(text.updateTargets(state, painter, endpointToHost, java.util.Collections.emptyList(),
                renderer, battery, BatteryNumberPlacement.HIDDEN, expansion, opacity),
                "Native battery number target preparation failed");
    }

    private static void transferContentRemainsVisibleWithoutAnotherOwner(DualStyle style) throws Throwable {
        Method draw = IconSessionPainter.class.getDeclaredMethod(
                "drawSimple", IconSession.class, Canvas.class, int.class);
        draw.setAccessible(true);
        // Low bits keep the complete content; only the ring and explicitly owned parts are masked.
        int[][] samples = {{0, 263}, {64, 327}, {16, 279}};
        for (int[] sample : samples) {
            Fixture f = new Fixture(style, false, 2);
            f.owner.from = 0;
            f.module.transfer = f.transfer;
            f.frame.minimum = 48;
            f.frame.ringTransferOwner = true;
            int saveCount = f.canvas.getSaveCount();
            try { draw.invoke(f.renderer, f.owner, f.canvas, sample[0]); }
            catch (InvocationTargetException error) { throw error.getCause(); }

            IconPainter content = f.owner.painter;
            String context = " style=" + style + " extraMask=" + sample[0];
            require(content.calls == 1, "Transfer must paint its remaining content exactly once" + context);
            require((content.mask & 7) == 7, "Transfer must retain battery, network and signal draw parts" + context);
            require(content.mask == sample[1],
                    "Only the static ring and explicitly owned components may be hidden; actual=" + content.mask + context);
            close(1, content.alpha, "Remaining transfer content opacity" + context);
            close(0, content.motion, "Restored content must use its static endpoint geometry" + context);
            require(content.state == f.module.state && content.state.showWifi(),
                    "Transfer must preserve the live network state" + context);
            require(content.tint == TINT && content.coloured == f.module.sourceSettings.coloured(),
                    "Transfer must preserve user colours" + context);
            close(48, content.size, "Remaining transfer content size" + context);
            BatteryTransferRingRenderer ring = f.owner.batteryRingRenderer;
            require(ring.calls == 1 && ring.settledCalls == 0 && ring.reopenCalls == 0 && ring.openingCalls == 0,
                    "Transfer must draw exactly one animated ring" + context);
            require(ring.geometry == f.module.ring && ring.state == f.transfer,
                    "Transfer must retain its shared geometry and timeline" + context);
            close(content.x, ring.x, "Content and animated ring origin X" + context);
            close(content.y, ring.y, "Content and animated ring origin Y" + context);
            close(.4f, ring.unit, "Animated ring unit" + context);
            require(f.canvas.getSaveCount() == saveCount, "Simple transfer must balance its Canvas" + context);
            checks++;
        }
    }

    private static void contentHandoffRequiresVisiblePaintingHost(DualStyle style) throws Throwable {
        Method prepare = SessionPaintFrame.class.getDeclaredMethod("prepareContentHandoff", IconSession.class);
        prepare.setAccessible(true);
        Method draw = IconSessionPainter.class.getDeclaredMethod(
                "drawSimple", IconSession.class, Canvas.class, int.class);
        draw.setAccessible(true);
        for (int host : new int[] {5, 6}) {
            Fixture f = new Fixture(style, false, 2);
            f.owner.from = 0;
            f.module.statusHost = f.owner;
            f.module.transfer = f.transfer;
            f.module.control = f.module.morph = .5f;
            f.frame.minimum = 48;
            f.frame.ringTransferOwner = true;
            String context = " style=" + style + " host=" + host;
            require(f.module.state.readyForMerge() && f.module.state.stackedReady(),
                    "Handoff fixture must have complete network state" + context);
            verifyContentHandoff(f, prepare, draw, 0, 263, "no control-center host" + context);

            IconSession panel = new IconSession();
            panel.module = f.module;
            panel.from = host;
            panel.draw = panel.merge = true;
            panel.battery.shown = false;
            panel.battery.windowVisibility = View.INVISIBLE;
            if (host == 5) f.module.host5 = panel; else f.module.host6 = panel;
            require(f.module.preferredAttachedControlCenterHost() == panel,
                    "Invisible fixture must still be the attached battery host" + context);
            verifyContentHandoff(f, prepare, draw, 0, 263, "attached but invisible host" + context);

            panel.battery.shown = true;
            panel.battery.windowVisibility = View.VISIBLE;
            panel.draw = false;
            verifyContentHandoff(f, prepare, draw, 0, 263, "host drawing disabled" + context);
            panel.draw = true;
            panel.merge = false;
            verifyContentHandoff(f, prepare, draw, 0, 263, "host merging disabled" + context);
            panel.merge = true;
            require(panel.parts.isEmpty() && !panel.controlCenterRow.currentSnapshot().valid(),
                    "Handoff fixture must use the ordinary fallback rather than a signal overlay" + context);
            verifyContentHandoff(f, prepare, draw, 80, 343, "visible painting host" + context);

            if (host == 5) f.module.host5 = null; else f.module.host6 = null;
            verifyContentHandoff(f, prepare, draw, 0, 263, "removed host restores content" + context);

            if (host == 5) f.module.host5 = panel; else f.module.host6 = panel;
            f.module.control = f.module.morph = 1;
            verifyContentHandoff(f, prepare, draw, 64, 327, "expanded host without signal overlay" + context);
            require((f.owner.painter.mask & 16) == 0,
                    "Signals must stay on the status host when no expanded overlay can paint them" + context);
        }
    }

    private static void verifyContentHandoff(Fixture f, Method prepare, Method draw,
            int expectedHandoff, int expectedPaint, String context) throws Throwable {
        try { prepare.invoke(f.frame, f.owner); }
        catch (InvocationTargetException error) { throw error.getCause(); }
        require(f.frame.transferredContentMask == expectedHandoff,
                "Only available component painters may receive status-host ownership; actual="
                        + f.frame.transferredContentMask + "; " + context);
        int contentCalls = f.owner.painter.calls;
        int ringCalls = f.owner.batteryRingRenderer.calls;
        int saveCount = f.canvas.getSaveCount();
        try { draw.invoke(f.renderer, f.owner, f.canvas, f.frame.transferredContentMask); }
        catch (InvocationTargetException error) { throw error.getCause(); }
        require(f.owner.painter.calls == contentCalls + 1 && f.owner.painter.mask == expectedPaint,
                "Status-host content must yield only the components accepted by the panel; actual="
                        + f.owner.painter.mask + "; " + context);
        require((f.owner.painter.mask & 7) == 7, "All unclaimed status-host parts must remain enabled; " + context);
        close(1, f.owner.painter.alpha, "Unclaimed content opacity; " + context);
        close(0, f.owner.painter.motion, "Unclaimed content must clear stale motion; " + context);
        require(f.owner.batteryRingRenderer.calls == ringCalls + (f.frame.ringTransferOwner ? 1 : 0),
                "Content handoff must preserve transfer-ring ownership; " + context);
        require(f.canvas.getSaveCount() == saveCount, "Content handoff must balance its Canvas; " + context);
        checks++;
    }

    private static void contentHandoffRespectsThePreferredComponentOwner(DualStyle style) throws Throwable {
        Fixture f = new Fixture(style, false, 1);
        f.owner.from = 0;
        f.module.statusHost = f.owner;
        f.module.transfer = f.transfer;
        f.module.control = f.module.morph = .5f;
        f.frame.minimum = 48;
        f.frame.ringTransferOwner = true;
        require(f.transfer.batteryShapeVisible(), "Component-owner fixture must be able to hand off its battery readout");
        IconSession preferred = new IconSession();
        preferred.module = f.module;
        preferred.from = 6;
        preferred.merge = true;
        preferred.draw = false;
        IconSession fallback = new IconSession();
        fallback.module = f.module;
        fallback.from = 5;
        fallback.draw = fallback.merge = true;
        f.module.host6 = preferred;
        f.module.host5 = fallback;
        require(f.module.preferredBatteryPaintHost() == preferred,
                "Visible host 6 must remain the preferred battery host even when its content draw is disabled");
        Method prepare = SessionPaintFrame.class.getDeclaredMethod("prepareContentHandoff", IconSession.class);
        prepare.setAccessible(true);
        Method draw = IconSessionPainter.class.getDeclaredMethod(
                "drawSimple", IconSession.class, Canvas.class, int.class);
        draw.setAccessible(true);
        verifyContentHandoff(f, prepare, draw, 16, 279, "fallback host 5 lacks preferred Wi-Fi and battery ownership; style=" + style);
        require((f.owner.painter.mask & (64 | 32)) == 0,
                "Status-host Wi-Fi and digits must remain when the fallback panel owns neither; style=" + style);
    }

    private static void solvedHiddenSlotsStillYieldToFallbackPainters(DualStyle style) throws Throwable {
        Fixture f = new Fixture(style, false, 2);
        f.owner.from = 0;
        f.module.statusHost = f.owner;
        f.module.transfer = f.transfer;
        f.module.control = f.module.morph = .5f;
        f.frame.minimum = 48;
        f.frame.ringTransferOwner = true;
        IconSession panel = new IconSession();
        panel.module = f.module;
        panel.from = 6;
        panel.draw = panel.merge = true;
        f.module.host6 = panel;

        ControlCenterRowInput input = new ControlCenterRowInput();
        input.setBounds(160, 160);
        input.set(ControlCenterRowComponent.BATTERY, true, 48, 0, 0, 0, 0);
        input.set(ControlCenterRowComponent.WIFI, false, 24, 0, 0, 0, 0);
        input.set(ControlCenterRowComponent.CELLULAR, false, 24, 0, 0, 0, 0);
        ControlCenterRowLayout layout = new ControlCenterRowLayout();
        require(layout.solve(input), "Fallback fixture must solve a valid battery-only row; style=" + style);
        ControlCenterRowSnapshot snapshot = new ControlCenterRowSnapshot();
        require(snapshot.copyFrom(layout, 1) && panel.controlCenterRow.currentSnapshot().copyFrom(snapshot),
                "Fallback fixture must publish the solved row through its real coordinator; style=" + style);
        ControlCenterRowSnapshot row = panel.controlCenterRow.currentSnapshot();
        require(row.valid() && !row.visible(ControlCenterRowComponent.WIFI)
                        && !row.visible(ControlCenterRowComponent.CELLULAR),
                "Fallback fixture must have solved hidden Wi-Fi and cellular slots; style=" + style);
        require(f.module.state.showWifi() && panel.parts.isEmpty() && !panel.coversSignals(),
                "Live Wi-Fi and missing native parts must exercise the component fallback; style=" + style);
        Method prepare = SessionPaintFrame.class.getDeclaredMethod("prepareContentHandoff", IconSession.class);
        prepare.setAccessible(true);
        Method draw = IconSessionPainter.class.getDeclaredMethod(
                "drawSimple", IconSession.class, Canvas.class, int.class);
        draw.setAccessible(true);
        verifyContentHandoff(f, prepare, draw, 80, 343,
                "solved hidden slots still have ordinary Wi-Fi and signal fallback painters; style=" + style);
    }

    private static void fallbackTechnologyRequiresDrawableText(DualStyle style) throws Throwable {
        // Wi-Fi, data, DUO progress, cached text, live technology, ordinary/DUO handoff and paint masks.
        float[][] samples = {
                {0, 1, 0, 0, 1, 144, 407, 144, 407},
                {0, 1, 1, 0, 1, 144, 407, 16, 279},
                {0, 0, .5f, 1, 1, 16, 279, 16, 279},
                {1, 1, .5f, 0, 1, 80, 343, 80, 343},
                {1, 1, .5f, 1, 1, 80, 343, 208, 471},
                {1, 1, 1, 1, 1, 80, 343, 80, 343},
                {1, 0, .5f, 1, 1, 80, 343, 80, 343},
                {0, 1, 0, 0, 0, 16, 279, 16, 279}
        };
        Method prepare = SessionPaintFrame.class.getDeclaredMethod(
                "prepareContentHandoff", IconSession.class);
        prepare.setAccessible(true);
        Method draw = IconSessionPainter.class.getDeclaredMethod(
                "drawSimple", IconSession.class, Canvas.class, int.class);
        draw.setAccessible(true);
        for (int source : new int[] {0, 1}) {
            for (int host : new int[] {5, 6}) {
                for (float[] sample : samples) {
                    Fixture f = new Fixture(style, false, 2);
                    f.owner.from = source;
                    f.module.statusHost = f.owner;
                    f.module.transfer = f.transfer;
                    f.module.control = f.module.morph = .5f;
                    f.module.state.wifiEnabled = f.module.state.wifiConnected = sample[0] != 0;
                    f.module.state.dataEnabled = sample[1] != 0;
                    f.module.state.mobileTechnology = sample[4] != 0 ? "5G" : "";
                    f.module.duoWifiProgress = sample[2];
                    f.frame.minimum = 48;
                    f.frame.ringTransferOwner = source == 0;
                    IconSession panel = new IconSession();
                    panel.module = f.module;
                    panel.from = host;
                    panel.draw = panel.merge = true;
                    panel.painter.duoTechnologyAvailable = sample[3] != 0;
                    if (host == 5) f.module.host5 = panel; else f.module.host6 = panel;
                    int expected = style == DualStyle.DUO ? 7 : 5;
                    int expectedPaint = (int) sample[expected + 1] - (source == 1 ? 256 : 0);
                    verifyContentHandoff(f, prepare, draw, (int) sample[expected], expectedPaint,
                            "drawable technology style=" + style + " source=" + source + " panel=" + host
                                    + " wifi=" + sample[0] + " data=" + sample[1]
                                    + " progress=" + sample[2] + " cached=" + sample[3]
                                    + " technology=" + sample[4]);
                }
            }
        }
    }

    private static void nativeSingleDuoWifiUsesTheLiveEndpointOpacity() throws Throwable {
        float[][] samples = {
                {0f, 0f, .8f}, {0f, .5f, .4f}, {0f, 1f, 0f},
                {.4f, 1f, .32f}, {.4f, .5f, .56f}, {1f, 1f, .8f}, {.4f, 0f, .8f}
        };
        Method draw = NativeControlCenterTransition.class.getDeclaredMethod(
                "drawWifiInBounds", Canvas.class, RectF.class,
                com.cyzah.circular.core.network.IconState.class, float.class);
        draw.setAccessible(true);
        for (DualStyle style : new DualStyle[] {DualStyle.LAYERED, DualStyle.DUO}) {
            ModuleMain module = new ModuleMain();
            module.sourceSettings = settings(style, false, false);
            module.state.wifiKnown = module.state.wifiEnabled = module.state.wifiConnected = true;
            module.state.simPresent = module.state.mobileKnown = module.state.inService = true;
            module.state.mobileSlot = 1;
            IconSession owner = new IconSession();
            owner.module = module;
            IconPainter painter = new IconPainter();
            painter.wifiGlyphs = allocate(WifiGlyphRenderer.class);
            set(painter.wifiGlyphs, "bounds", new RectF(35, 40, 85, 74));
            NativeControlCenterTransition transition = allocate(NativeControlCenterTransition.class);
            set(transition, "owner", owner);
            set(transition, "componentPainter", painter);
            set(transition, "imageRect", new RectF());
            set(transition, "tint", TINT);
            Canvas canvas = new Canvas();
            for (float[] sample : samples) {
                module.duoWifiProgress = sample[0];
                set(transition, "progress", sample[1]);
                painter.wifiCalls = 0;
                try { draw.invoke(transition, canvas, new RectF(0, 0, 20, 14), module.state, .8f); }
                catch (InvocationTargetException error) { throw error.getCause(); }
                require(painter.wifiCalls == 1, "Native Wi-Fi must use the module glyph draw boundary");
                close(style == DualStyle.DUO ? sample[2] : .8f, painter.wifiAlpha,
                        "Native Wi-Fi opacity must meet the live single-SIM endpoint; style=" + style
                                + " wifi=" + sample[0] + " close=" + sample[1]);
                require(canvas.getSaveCount() == 1, "Native Wi-Fi drawing must balance its Canvas");
            }
            checks++;
        }
    }

    private static void nativeTransitionFollowsTheLiveFakeTint(DualStyle style) throws Throwable {
        ModuleMain module = new ModuleMain();
        module.sourceSettings = settings(style, false, false);
        IconSession source = new IconSession();
        source.module = module;
        View finalBattery = new View();
        module.nativeBatteryTints.put(finalBattery, -1);
        NativeControlCenterTransition transition = allocate(NativeControlCenterTransition.class);
        set(transition, "componentPainter", new IconPainter());
        set(transition, "singleSignalPainter", new IconPainter());
        Method configure = NativeControlCenterTransition.class.getDeclaredMethod("configurePainters",
                IconSession.class, View.class);
        configure.setAccessible(true);
        Field tint = NativeControlCenterTransition.class.getDeclaredField("tint");
        tint.setAccessible(true);
        // FINAL stays white while the live FAKE changes with the native dark dispatcher.
        for (int expected : new int[] {0xff121212, 0xffeeeeee, 0x80123456, 0xff121212}) {
            module.nativeBatteryTints.put(source.battery, expected);
            try { configure.invoke(transition, source, finalBattery); }
            catch (InvocationTargetException error) { throw error.getCause(); }
            require(tint.getInt(transition) == expected,
                    "Native transition must follow the live FAKE tint rather than FINAL; expected="
                            + Integer.toHexString(expected) + " actual=" + Integer.toHexString(tint.getInt(transition)));
        }
        module.nativeBatteryTints.remove(source.battery);
        configure.invoke(transition, source, finalBattery);
        require(tint.getInt(transition) == -1, "Missing native tint and TextView must retain the neutral fallback");
        checks++;
    }

    private static void nativeOpeningRingLeavesBeforeTheBatteryExpands(DualStyle style) throws Throwable {
        for (boolean statusVisible : new boolean[] {false, true}) {
            NativeRingFixture f = new NativeRingFixture(style, 0);
            if (!statusVisible) f.fixture.module.statusHost = null;
            for (float expansion : new float[] {.045f, .09f, .125f, .24999f, .25f, .5f, .99f,
                    .5f, .25f, .24999f, .125f, .09f, .045f}) {
                f.draw(expansion, true, .7f);
                require(f.rings.calls == 0 && f.rings.settledCalls == 0 && f.rings.reopenCalls == 0,
                        "An ordinary opening must only route the retracting ring: " + expansion);
                if (expansion < .25f) {
                    require(f.rings.openingCalls == 1,
                            "The first quarter must draw one retracting ring in both directions: " + expansion);
                    close(expansion / .25f, f.rings.openingProgress,
                            "Ring retraction must follow the live gesture in both directions");
                    close(.7f, f.rings.openingOpacity,
                            "Contour retraction must preserve native source opacity");
                    require(f.rings.geometry == f.fixture.module.ring && f.rings.battery == 82,
                            "Opening must keep the user ring geometry and battery level");
                } else {
                    require(f.rings.openingCalls == 0,
                            "The ring must finish before the battery expands: " + expansion);
                }
                require(f.fixture.canvas.getSaveCount() == 1, "Native ring drawing must balance its Canvas");
            }
            checks++;
        }
    }

    private static void nativeRingStillReturnsAtTheClosedEndpoint(DualStyle style) throws Throwable {
        NativeRingFixture normal = new NativeRingFixture(style, 0);
        normal.fixture.module.statusHost = null;
        normal.draw(0, true);
        close(1, normal.rings.settledOpacity, "A closed fallback must retain the full ring");
        require(normal.rings.settledCalls == 1 && normal.rings.openingCalls == 0,
                "The closed fallback must keep its settled-ring route");
        normal.fixture.module.statusHost = new IconSession();
        normal.draw(0, true);
        require(normal.rings.settledCalls == 0 && normal.rings.calls == 0 && normal.rings.openingCalls == 0,
                "A visible status host must own the closed ring once");
        normal.fixture.module.statusHost = null;
        normal.draw(.5f, false);
        require(normal.rings.settledCalls == 0 && normal.rings.calls == 0 && normal.rings.reopenCalls == 0
                        && normal.rings.openingCalls == 0,
                "A closing battery must reach its endpoint before the ring returns");
        for (int phase = 1; phase <= 2; phase++) {
            NativeRingFixture transfer = new NativeRingFixture(style, phase);
            transfer.fixture.module.statusHost = null;
            transfer.draw(0, false);
            require(transfer.rings.calls == 1 && transfer.rings.settledCalls == 0
                            && transfer.rings.openingCalls == 0,
                    "The closed point and path must preserve the live ring animation");
            require(transfer.rings.state == transfer.fixture.transfer, "Closed animation must use the shared timeline");
        }
        NativeRingFixture reopening = new NativeRingFixture(style, 2);
        reopening.fixture.module.statusHost = null;
        reopening.fixture.transfer.update(.5f, 0, .5f, true, true, false, true, reopening.fixture.now);
        reopening.draw(.5f, true);
        require(reopening.rings.reopenCalls == 1 && reopening.rings.settledCalls == 0
                        && reopening.rings.openingCalls == 0,
                "Reopening may retain the interrupted trace without repainting the full ring");
        reopening.fixture.now += 60;
        reopening.fixture.transfer.update(.125f, 0, .125f, true, true, false, true, reopening.fixture.now);
        reopening.draw(.125f, true, .6f);
        require(reopening.rings.reopenCalls == 1 && reopening.rings.settledCalls == 0
                        && reopening.rings.openingCalls == 1 && reopening.rings.calls == 0,
                "An interrupted trace may fade while the opening contour follows a reversed gesture");
        close(.5f, reopening.rings.openingProgress, "The faded opening contour must retain gesture progress");
        close(.3f, reopening.rings.openingOpacity,
                "The opening contour must multiply native opacity by the interrupted snapshot blend");
        reopening.fixture.now += 61;
        reopening.fixture.transfer.update(.5f, 0, .5f, true, true, false, true, reopening.fixture.now);
        reopening.draw(.5f, true);
        require(reopening.rings.reopenCalls == 0 && reopening.rings.settledCalls == 0
                        && reopening.rings.openingCalls == 0,
                "The interrupted trace must expire while the gesture is held");
        checks++;
    }

    private static final class NativeRingFixture {
        final Fixture fixture;
        final NativeControlCenterTransition transition;
        final BatteryTransferRingRenderer rings = new BatteryTransferRingRenderer();
        final Method draw;

        NativeRingFixture(DualStyle style, int phase) throws Exception {
            fixture = new Fixture(style, false, phase);
            fixture.module.sourceSettings = settings(style, false, false);
            fixture.module.centerSettings = fixture.module.sourceSettings.controlCenter();
            fixture.module.transfer = fixture.transfer;
            transition = allocate(NativeControlCenterTransition.class);
            set(transition, "ringRenderer", rings);
            set(transition, "ringGeometry", fixture.module.ring);
            set(transition, "tint", TINT);
            draw = NativeControlCenterTransition.class.getDeclaredMethod("drawBatteryRing",
                    Canvas.class, IconSession.class, float.class);
            draw.setAccessible(true);
        }

        void draw(float expansion, boolean opening) throws Throwable {
            draw(expansion, opening, 1f);
        }

        void draw(float expansion, boolean opening, float alpha) throws Throwable {
            fixture.module.control = expansion;
            set(transition, "openingTransition", opening);
            set(transition, "progress", 1 - expansion);
            rings.calls = rings.settledCalls = rings.reopenCalls = rings.openingCalls = 0;
            rings.settledOpacity = 0;
            rings.openingProgress = Float.NaN;
            rings.openingOpacity = 0;
            try { draw.invoke(transition, fixture.canvas, fixture.owner, alpha); }
            catch (InvocationTargetException error) { throw error.getCause(); }
        }
    }

    private static void projectedUserEndpoint(DualStyle style, int host, int phase) throws Throwable {
        Fixture f = new Fixture(style, false, phase);
        f.owner.from = host;
        f.draw();
        f.verifyCommon(phase);
        require(f.owner.batteryTransferProjection.calls == 1, "The source endpoint must be projected");
        require(f.owner.batteryTransferProjection.source == f.module.statusHost, "Projection must use host 0");
        require(f.owner.batteryTransferProjection.target == f.owner, "Projection must target the active copy");
        close(SHIFT, f.owner.batteryTransferProjection.canvasShift, "Copied-row transform must be included");
        close(17.25f, f.canvas.translateX, "Projected origin X");
        close(-8.75f, f.canvas.translateY, "Projected origin Y");
        close(.625f, f.canvas.scaleX, "Projected X scale must survive independently");
        close(.8f, f.canvas.scaleY, "Projected Y scale must survive independently");
        close(.375f, f.module.endpoint.reference, "Projected content must retain the source pixel reference");
        checks++;
    }

    private static void missingHostKeepsPhysicalPixels(DualStyle style, boolean rtl) throws Throwable {
        Fixture f = new Fixture(style, false, 1);
        f.module.statusHost = null;
        f.owner.battery.direction = rtl ? View.LAYOUT_DIRECTION_RTL : 0;
        f.draw();
        f.verifyCommon(1);
        require(f.owner.batteryTransferProjection.calls == 1, "A missing source must exercise projection failure");
        f.verifyLocal(rtl);
        checks++;
    }

    private static void retainedMergedRowKeepsItsLocalFrame(DualStyle style, boolean rtl) throws Throwable {
        Fixture f = new Fixture(style, true, 0);
        f.owner.battery.direction = rtl ? View.LAYOUT_DIRECTION_RTL : 0;
        f.draw();
        f.verifyCommon(0);
        require(f.owner.batteryTransferProjection.calls == 0, "Retained merged rows must not adopt host-0 coordinates");
        f.verifyLocal(rtl);
        checks++;
    }

    private static void drawFailureRestoresCanvas(DualStyle style) throws Throwable {
        Fixture f = new Fixture(style, false, 1);
        RuntimeException primary = new IllegalStateException("endpoint draw");
        f.module.endpoint.drawFailure = primary;
        Throwable actual = null;
        try { f.draw(); } catch (Throwable error) { actual = error; }
        require(actual == primary, "Drawing must preserve the primary failure");
        require(f.canvas.getSaveCount() == 1 && f.canvas.restores == 1, "Drawing failure must restore the outer Canvas");
        require(f.owner.batteryRingRenderer.calls == 0, "Failed content must not continue into another layer");
        checks++;
    }

    private static final class Fixture {
        final ModuleMain module = new ModuleMain();
        final IconSession owner = new IconSession();
        final Canvas canvas = new Canvas();
        final IconSessionPainter renderer;
        final SessionPaintFrame frame = new SessionPaintFrame();
        final BatteryTransferState transfer;
        final Method draw;
        long now = 1000;

        Fixture(DualStyle style, boolean keep, int phase) throws Exception {
            module.sourceSettings = settings(style, keep);
            module.centerSettings = module.sourceSettings.controlCenter();
            module.statusHost = new IconSession();
            module.state.battery = 82;
            module.state.wifiKnown = module.state.wifiEnabled = module.state.wifiConnected = true;
            module.state.wifiLevel = 3;
            module.state.mobileKnown = module.state.secondaryKnown = true;
            module.state.simPresent = module.state.secondarySimPresent = true;
            module.state.inService = module.state.secondaryInService = true;
            module.state.mobileLevel = 4; module.state.secondaryLevel = 2;
            owner.module = module;
            transfer = new BatteryTransferState(new BatteryTransferTimeline(() -> now));
            transfer.update(0, 0, 0, true, true, true, true, now);
            if (phase > 0) {
                transfer.update(1, 0, 1, true, true, true, false, now);
                transfer.update(0, 0, 0, true, true, true, false, now);
                require(transfer.pointVisible() && !transfer.ringTransferVisible(), "Fixture must reach the held endpoint");
                if (phase == 2) transfer.update(0, 0, 0, true, true, true, true, now);
            }
            frame.currentTextColor = TINT;
            frame.transferState = transfer;
            renderer = allocate(IconSessionPainter.class);
            set(renderer, "frame", frame);
            set(renderer, "canvasRowShift", SHIFT);
            draw = IconSessionPainter.class.getDeclaredMethod("drawClosedControlCenterEndpoint", IconSession.class, Canvas.class);
            draw.setAccessible(true);
        }

        void draw() throws Throwable {
            try { draw.invoke(renderer, owner, canvas); }
            catch (InvocationTargetException error) { throw error.getCause(); }
        }

        void verifyCommon(int phase) {
            IconPainter endpoint = module.endpoint;
            require(endpoint.calls == 1, "Exactly one complete endpoint must be painted");
            require(module.lastRulerSettings == module.sourceSettings, "The endpoint must use user settings, not control-center settings");
            require(endpoint.settings.dualStyle() == module.sourceSettings.dualStyle(), "User style must survive the handoff");
            require(OFFSETS.equals(endpoint.settings.contentOffsets()), "All six user offsets must survive the handoff");
            require(ContentOffsets.DEFAULT.equals(module.centerSettings.contentOffsets()), "Fixture must distinguish the zero-offset control-center template");
            require(endpoint.state == module.state && endpoint.state.showWifi(), "Current Wi-Fi and battery state must reach the full draw");
            require(endpoint.coloured == module.sourceSettings.coloured() && endpoint.tint == TINT, "Tint and colour setting must be forwarded");
            require(endpoint.mask == (phase == 0 ? 7 : 263), "Only the ring may be hidden during waiting/transfer, mask=" + endpoint.mask);
            require(endpoint.motionCalls == 1 && endpoint.motion == 0, "Static endpoint must explicitly clear inherited motion");
            close(0, endpoint.x, "Content-local origin X"); close(0, endpoint.y, "Content-local origin Y");
            close(120, endpoint.size, "Content draw uses the canonical frame"); close(1, endpoint.alpha, "Complete endpoint opacity");
            require(!owner.stackedDrawing && owner.stackedAlpha == 0 && owner.painterMask == 0, "Closed endpoint must discard overlay ownership");
            require(owner.swappedWifiTransfer.resets == 1, "Moving Wi-Fi state must reset");
            require(canvas.translations == 1 && canvas.scales == 1 && canvas.restores == 1 && canvas.getSaveCount() == 1,
                    "The complete draw must share one balanced outer transform");
            require(owner.batteryRingRenderer.calls == (phase == 0 ? 0 : 1), "Waiting point and released trace must both have ring ownership");
            if (phase > 0) {
                require(owner.batteryRingRenderer.geometry == module.ring && owner.batteryRingRenderer.state == transfer,
                        "The transition layer must use the same user ring and live state");
                close(0, owner.batteryRingRenderer.x, "Transfer ring local X");
                close(0, owner.batteryRingRenderer.y, "Transfer ring local Y");
                close(1, owner.batteryRingRenderer.unit, "Transfer ring must share the content's outer scale");
            }
        }

        void verifyLocal(boolean rtl) {
            // Size 28dp at density 2 is 56px; drawing intentionally overflows the 48px host slot.
            close((rtl ? 0 : 160 - 56) + 2.5f - SHIFT, canvas.translateX, "Fallback local origin X");
            close((48 - 56) / 2.0f - 1.5f, canvas.translateY, "Fallback local origin Y");
            close(56f / 120f, canvas.scaleX, "Fallback local X scale");
            close(56f / 120f, canvas.scaleY, "Fallback local Y scale");
            close(56f / 120f, module.endpoint.reference, "Fallback pixel reference must match its configured frame");
        }
    }

    private static SessionSettings settings(DualStyle style, boolean keep) {
        return settings(style, keep, true);
    }

    private static SessionSettings settings(DualStyle style, boolean keep, boolean replacement) {
        MapValues values = new MapValues();
        values.data.put(SettingsSchema.MODE, 2); values.data.put(SettingsSchema.SIZE, 28);
        values.data.put(SettingsSchema.COLOUR, style.ordinal() % 2 == 0);
        values.data.put(SettingsSchema.GROUPED_DOTS, style == DualStyle.GROUPED);
        values.data.put(SettingsSchema.CAPSULE_DUAL, style == DualStyle.CAPSULE);
        values.data.put(SettingsSchema.DUO_DUAL, style == DualStyle.DUO);
        values.data.put(SettingsSchema.KEEP_MERGED_SHADE, keep);
        values.data.put(SettingsSchema.STACKED_SHADE, replacement);
        values.data.put(SettingsSchema.TOP_CONTENT_OFFSET_X_HALF_PX, OFFSETS.topX);
        values.data.put(SettingsSchema.TOP_CONTENT_OFFSET_Y_HALF_PX, OFFSETS.topY);
        values.data.put(SettingsSchema.CENTER_CONTENT_OFFSET_X_HALF_PX, OFFSETS.centerX);
        values.data.put(SettingsSchema.CENTER_CONTENT_OFFSET_Y_HALF_PX, OFFSETS.centerY);
        values.data.put(SettingsSchema.BOTTOM_CONTENT_OFFSET_X_HALF_PX, OFFSETS.bottomX);
        values.data.put(SettingsSchema.BOTTOM_CONTENT_OFFSET_Y_HALF_PX, OFFSETS.bottomY);
        return SessionSettings.from(SettingsSnapshot.from(values), true);
    }

    private static final class MapValues implements SettingsValues {
        final Map<String, Object> data = new HashMap<>();
        public boolean contains(String key) { return data.containsKey(key); }
        public int getInt(String key, int fallback) { Object value = data.get(key); return value instanceof Number ? ((Number) value).intValue() : fallback; }
        public boolean getBoolean(String key, boolean fallback) { Object value = data.get(key); return value instanceof Boolean ? (Boolean) value : fallback; }
        public String getString(String key, String fallback) { Object value = data.get(key); return value instanceof String ? (String) value : fallback; }
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true);
        return type.cast(((Unsafe) field.get(null)).allocateInstance(type));
    }

    private static void set(Object owner, String name, Object value) throws Exception {
        Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true); field.set(owner, value);
    }

    private static void close(float expected, float actual, String label) {
        if (!(Math.abs(expected - actual) <= .0001f)) {
            throw new AssertionError(label + "; expected=" + expected + " actual=" + actual);
        }
    }

    private static void require(boolean condition, String label) { if (!condition) throw new AssertionError(label); }
}
