package android.view;

import android.content.Context;
import android.content.res.Resources;

/** Geometry boundary for native alignment tests; width retains Android's final getter contract. */
public class View {
    public static final int VISIBLE = 0, LAYOUT_DIRECTION_LTR = 0, LAYOUT_DIRECTION_RTL = 1;
    public int width;

    public View(Context context) { }
    public final int getWidth() { return width; }
    public int getVisibility() { return VISIBLE; }
    public int getLayoutDirection() { return LAYOUT_DIRECTION_LTR; }
    public Display getDisplay() { return null; }
    public Resources getResources() { return null; }
    public boolean isAttachedToWindow() { return false; }
    public void getLocationOnScreen(int[] location) { location[0] = 0; location[1] = 0; }
}
