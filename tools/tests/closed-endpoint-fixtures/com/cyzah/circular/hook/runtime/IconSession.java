package com.cyzah.circular.hook.runtime;

import android.view.View;
import com.cyzah.circular.core.graphics.BatteryTransferRingRenderer;
import com.cyzah.circular.core.graphics.IconPainter;
import com.cyzah.circular.core.graphics.animation.BatteryTransferProjection;

/** Only process/UI state used by the actual private endpoint draw method. */
public final class IconSession {
    public ModuleMain module;
    public View battery = new View();
    public android.view.ViewGroup host = new android.view.ViewGroup();
    public int from = 6, painterMask = 255;
    public float driftX = 2.5f, driftY = -1.5f, stackedAlpha = .75f;
    public boolean stackedDrawing = true, ambient, closed, draw, merge, stackedActive;
    public final java.util.ArrayList<View> parts = new java.util.ArrayList<>();
    public final ControlCenterRowCoordinator controlCenterRow = new ControlCenterRowCoordinator(output -> false);
    public final IconPainter painter = new IconPainter();
    public final BatteryTransferProjection batteryTransferProjection = new BatteryTransferProjection();
    public final SwappedWifiTransfer swappedWifiTransfer = new SwappedWifiTransfer();
    public final BatteryTransferRingRenderer batteryRingRenderer = new BatteryTransferRingRenderer();
    public int dp(int value) { return value * 2; }
    public float statusBarIconOffsetX() { return 0f; }
    public float statusBarIconOffsetY() { return 0f; }
    public boolean coversSignals() { return false; }
    public boolean rowWifiVisible(boolean liveVisible) { return liveVisible; }
}
