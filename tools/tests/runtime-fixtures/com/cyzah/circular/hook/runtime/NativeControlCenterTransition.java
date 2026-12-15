package com.cyzah.circular.hook.runtime;
import android.graphics.Canvas;

/** Pre-draw output boundary for the real SystemUI dispatch hook. */
public final class NativeControlCenterTransition {
    public boolean prepared, drawSucceeds = true;
    public int preparations, acquisitions, draws, releases;
    public boolean prepare(IconSession session) { preparations++; return prepared; }
    public boolean acquireNativeSources() { acquisitions++; return prepared; }
    public boolean active() { return prepared; }
    public boolean draw(Canvas canvas) { draws++; return drawSucceeds; }
    public void release() { releases++; prepared = false; }
}
