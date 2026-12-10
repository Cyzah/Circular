package android.view;

/** Only endpoint-frame dimensions and layout direction cross this boundary. */
public class View {
    public static final int VISIBLE = 0, INVISIBLE = 4;
    public static final int LAYOUT_DIRECTION_RTL = 1;
    public int width = 160, height = 48, direction, invalidations;
    public int windowVisibility = VISIBLE;
    public boolean attached = true, shown = true;
    public float alpha = 1;
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getMeasuredWidth() { return width; }
    public int getLayoutDirection() { return direction; }
    public boolean isAttachedToWindow() { return attached; }
    public boolean isShown() { return shown; }
    public int getWindowVisibility() { return windowVisibility; }
    public float getAlpha() { return alpha; }
    public void invalidate() { invalidations++; }
}
