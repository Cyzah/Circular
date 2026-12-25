package android.view;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Matrix;

/** Measurement and committed-layout boundary for the real row reservation adapter. */
public class View {
    public static final int VISIBLE = 0, LAYOUT_DIRECTION_LTR = 0, LAYOUT_DIRECTION_RTL = 1;
    public int width, height, screenX, screenY, direction;
    public int measuredWidth, measuredHeight, layouts, invalidations, propertyChanges;
    public String slot = "net_speed";
    public boolean attached = true, layoutRequested;
    public Resources resources;
    public View root = this;
    private float translationX;
    private float alpha = 1;
    public View(Context context) { }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getMeasuredWidth() { return measuredWidth; }
    public int getMeasuredHeight() { return measuredHeight; }
    public void setMeasuredDimension(int width, int height) { measuredWidth = width; measuredHeight = height; }
    public int getLayoutDirection() { return direction; }
    public boolean isAttachedToWindow() { return attached; }
    public boolean isLayoutRequested() { return layoutRequested; }
    public void requestLayout() { layouts++; layoutRequested = true; }
    public void invalidate() { invalidations++; }
    public boolean removeCallbacks(Runnable action) { return true; }
    public void postOnAnimation(Runnable action) { }
    public Resources getResources() { return resources; }
    public View getRootView() { return root; }
    public void getLocationOnScreen(int[] location) { location[0] = screenX; location[1] = screenY; }
    public float getTranslationX() { return translationX; }
    public void setTranslationX(float value) { if (translationX != value) propertyChanges++; translationX = value; }
    public float getAlpha() { return alpha; }
    public void setAlpha(float value) { if (alpha != value) propertyChanges++; alpha = value; }
    public int getVisibility() { return VISIBLE; }
    public String getSlot() { return slot; }
    public boolean isIconVisible() { return true; }
    public boolean isIconBlocked() { return false; }
    public ViewParent getParent() { return null; }
    public void transformMatrixToGlobal(Matrix matrix) { matrix.preTranslate(screenX + translationX, screenY); }
    public static int resolveSize(int requested, int spec) {
        int mode = MeasureSpec.getMode(spec), size = MeasureSpec.getSize(spec);
        return mode == MeasureSpec.EXACTLY ? size : mode == MeasureSpec.AT_MOST ? Math.min(requested, size) : requested;
    }
    public static final class MeasureSpec {
        public static final int UNSPECIFIED = 0, EXACTLY = 0x40000000, AT_MOST = 0x80000000;
        public static int getMode(int spec) { return spec & 0xc0000000; }
        public static int getSize(int spec) { return spec & 0x3fffffff; }
        public static int makeMeasureSpec(int size, int mode) { return (size & 0x3fffffff) | mode; }
    }
}
