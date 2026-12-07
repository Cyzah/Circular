package android.graphics;

/** Pure ARGB operations needed when the real battery renderer initializes on the host. */
public final class Color {
    public static final int TRANSPARENT = 0, BLACK = 0xff000000, WHITE = 0xffffffff;
    public static int alpha(int color) { return color >>> 24; }
    public static int red(int color) { return color >> 16 & 255; }
    public static int green(int color) { return color >> 8 & 255; }
    public static int blue(int color) { return color & 255; }
    public static int rgb(int red, int green, int blue) { return argb(255, red, green, blue); }
    public static int argb(int alpha, int red, int green, int blue) {
        return (alpha & 255) << 24 | (red & 255) << 16 | (green & 255) << 8 | blue & 255;
    }
}
