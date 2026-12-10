package com.cyzah.circular.core.graphics;

import android.graphics.Canvas;
import android.graphics.RectF;
import com.cyzah.circular.core.network.IconState;
import com.cyzah.circular.hook.runtime.SessionSettings;

/** Endpoint draw boundary: record masks, user appearance and physical-pixel reference. */
public final class IconPainter {
    public static final int MASK_HIDE_CENTRE = 8;
    public static final int MASK_HIDE_SIGNALS = 16;
    public static final int MASK_HIDE_BATTERY = 32;
    public static final int MASK_HIDE_WIFI = 64;
    public static final int MASK_HIDE_TECHNOLOGY = 128;
    public static final int MASK_HIDE_BATTERY_RING = 256;
    public SessionSettings settings;
    public float pixelUnit = .375f, motion = .67f;
    public int calls, mask, tint, motionCalls;
    public float x, y, size, alpha, reference;
    public boolean coloured;
    public boolean showPercent;
    public IconState state;
    public RuntimeException drawFailure;
    public WifiGlyphRenderer wifiGlyphs;
    public int wifiCalls;
    public float wifiAlpha;
    public boolean duoTechnologyAvailable;
    public boolean hasDuoTechnology(IconState state) {
        return !state.centreTechnology().isEmpty() || duoTechnologyAvailable;
    }
    public float contentPixelUnit() { return pixelUnit; }
    public void setContentPixelUnit(float value) { pixelUnit = value; }
    public void setMotion(float value) { motionCalls++; motion = value; }
    public void setStatusFont$app(StatusFont font) { }
    public void setWeightPercent(int value) { }
    public void setSignalWeightPercent(int value) { }
    public void setDuoSingleDotWeightPercent(int value) { }
    public void setContentOffsets(com.cyzah.circular.domain.settings.ContentOffsets value) { }
    public void setFixedBottomOpening(boolean enabled, int angle) { }
    public void setNetworkWeights(int wifi, int technology) { }
    public void setLowBatteryThreshold(int value) { }
    public void setShowPercent(boolean value) { showPercent = value; }
    public void batteryDigitsBounds(IconState state, RectF out) {
        out.setEmpty();
        if (showPercent && state != null && state.battery >= 0) out.set(48, 12, 72, 36);
    }
    public void batteryReadoutBounds(IconState state, RectF out) { batteryDigitsBounds(state, out); }
    public void setShowChargeGlyph(boolean value) { }
    public void setBatteryText(int value) { }
    public void setBatteryWeightPercent(int value) { }
    public void setSwapContents(boolean value) { }
    public void setGroupedDots(boolean value) { }
    public void setCapsuleDual(boolean value) { }
    public void setDuoDual(boolean value) { }
    public void setDuoWifiProgress(float value) { }
    public void setStatusColors(int charge, int low, int saver, int performance) { }
    public void setCentreSizes(int wifi, int technology) { }
    public boolean wifiBounds(IconState state, RectF out) {
        if (!state.showWifi()) return false;
        out.set(wifiGlyphs.bounds());
        return true;
    }
    public void drawWifiOnly(Canvas canvas, IconState state, int tint,
            float centreX, float centreY, float scale, float alpha) {
        wifiCalls++; wifiAlpha = alpha; this.state = state; this.tint = tint;
    }
    public void drawPartMasked(Canvas canvas, float x, float y, float size,
            IconState state, int tint, boolean coloured, int mask, float alpha) {
        calls++; this.x = x; this.y = y; this.size = size; this.state = state;
        this.tint = tint; this.coloured = coloured; this.mask = mask;
        this.alpha = alpha;
        if (drawFailure != null) throw drawFailure;
    }
    public void drawPartMaskedAtReferenceUnit(Canvas canvas, float x, float y, float size,
            IconState state, int tint, boolean coloured, int mask, float alpha, float reference) {
        calls++; this.x = x; this.y = y; this.size = size; this.state = state;
        this.tint = tint; this.coloured = coloured; this.mask = mask;
        this.alpha = alpha; this.reference = reference;
        if (motion != 0.0f) throw new AssertionError("Endpoint inherited nonzero animation motion");
        if (drawFailure != null) throw drawFailure;
        canvas.markReadout(tint, alpha);
    }
}
