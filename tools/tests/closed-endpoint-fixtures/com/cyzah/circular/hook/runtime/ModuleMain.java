package com.cyzah.circular.hook.runtime;

import com.cyzah.circular.core.graphics.IconPainter;
import com.cyzah.circular.core.graphics.animation.BatteryTransferState;
import com.cyzah.circular.core.graphics.geometry.RingGeometry;
import com.cyzah.circular.core.network.IconState;

/** Keeps real immutable SessionSettings while replacing the Android module boundary. */
public final class ModuleMain {
    public SessionSettings sourceSettings, centerSettings, lastRulerSettings;
    public final IconState state = new IconState();
    public final IconPainter endpoint = new IconPainter();
    public final RingGeometry ring = new RingGeometry();
    public IconSession statusHost, host5, host6;
    public float control, duoWifiProgress, morph;
    public int mode = 2;
    public boolean stackedEnabled = true;
    public BatteryTransferState transfer;
    public java.lang.reflect.Field batteryText;
    public final java.util.WeakHashMap<android.view.View, Integer> nativeBatteryTints = new java.util.WeakHashMap<>();
    public float currentDuoWifiProgress() { return duoWifiProgress; }
    public float contentPixelUnit(SessionSettings ignored) { return .375f; }
    public com.cyzah.circular.core.graphics.StatusFont getStatusFont$app() { return null; }
    public SessionSettings sessionSettings() { return sourceSettings; }
    public SessionSettings controlCenterSettings() { return centerSettings; }
    public RingGeometry transferRingGeometry(IconState ignored) { return ring; }
    public boolean stackedOn() { return stackedEnabled; }
    public float morphValue() { return morph; }
    public IconSession transferHost(int from) {
        return from == 0 ? statusHost : from == 5 ? host5 : from == 6 ? host6 : null;
    }
    public boolean transferHostAvailable(int from) {
        IconSession session = transferHost(from);
        return session != null && !session.closed && !session.ambient && session.battery.isAttachedToWindow()
                && session.battery.getWindowVisibility() == android.view.View.VISIBLE
                && session.battery.getWidth() > 0 && session.battery.getHeight() > 0
                && session.battery.getAlpha() > .001f && (from == 0 || session.battery.isShown());
    }
    public boolean transferHostAttached(int from) {
        IconSession session = transferHost(from);
        return session != null && !session.closed && session.battery.isAttachedToWindow()
                && session.battery.getWidth() > 0 && session.battery.getHeight() > 0;
    }
    public IconSession preferredAttachedControlCenterHost() {
        return transferHostAttached(6) ? host6 : transferHostAttached(5) ? host5 : null;
    }
    public IconSession preferredBatteryPaintHost() {
        return transferHost(SessionPaintPolicy.preferredBatteryPaintHost(
                transferHostAvailable(6), transferHostAvailable(5),
                transferHostAttached(6), transferHostAttached(5)));
    }
    public BatteryTransferState batteryTransferState() { return transfer; }
    public IconPainter capsuleRuler(SessionSettings settings) {
        lastRulerSettings = settings; endpoint.settings = settings; return endpoint;
    }
}
