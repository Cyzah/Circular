package android.graphics;

/** Software pixel boundary; repeated writes change generation even for identical pixels. */
public final class Bitmap {
    public enum Config { ARGB_8888 }
    private final int width, height;
    private final int[] pixels;
    private int generation = 1;
    private boolean recycled;
    private Bitmap(int width, int height) {
        this.width = width; this.height = height; pixels = new int[width * height];
    }
    public static Bitmap createBitmap(int width, int height, Config config) { return new Bitmap(width, height); }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getGenerationId() { return generation; }
    public int getPixel(int x, int y) { return pixels[y * width + x]; }
    public void setPixel(int x, int y, int colour) { pixels[y * width + x] = colour; generation++; }
    public void eraseColor(int colour) { java.util.Arrays.fill(pixels, colour); generation++; }
    public void getPixels(int[] target, int offset, int stride, int x, int y, int width, int height) {
        for (int row = 0; row < height; row++)
            System.arraycopy(pixels, (y + row) * this.width + x, target, offset + row * stride, width);
    }
    public void recycle() { recycled = true; }
    public boolean isRecycled() { return recycled; }
}
