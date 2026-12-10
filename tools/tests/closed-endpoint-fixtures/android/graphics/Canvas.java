package android.graphics;

/** Records the actual endpoint method's outer transform; does not rasterize. */
public final class Canvas {
    private final Bitmap bitmap;
    public Bitmap lastBitmap;
    public RuntimeException drawFailure;
    public Canvas() { bitmap = null; }
    public Canvas(Bitmap bitmap) { this.bitmap = bitmap; }
    private int count = 1;
    public int translations, scales, restores;
    public float translateX, translateY, scaleX, scaleY;
    public int save() { return count++; }
    public int getSaveCount() { return count; }
    public void translate(float x, float y) { translations++; translateX = x; translateY = y; }
    public void scale(float x, float y) { scales++; scaleX = x; scaleY = y; }
    public void concat(Matrix matrix) { }
    public void restoreToCount(int value) { restores++; count = value; }
    public void drawColor(int colour, PorterDuff.Mode mode) { bitmap.eraseColor(colour); }
    public void drawBitmap(Bitmap source, float left, float top, Paint paint) {
        if (drawFailure != null) throw drawFailure;
        lastBitmap = source; translateX = left; translateY = top;
    }
    public void markReadout(int colour, float alpha) {
        if (bitmap != null) bitmap.setPixel(0, 0, colour ^ Float.floatToIntBits(alpha));
    }
}
