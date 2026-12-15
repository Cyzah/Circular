package android.graphics;

/** Minimal host metrics for geometry tests; does not claim to rasterize fonts. */
public class Paint {
    public static int fillPathCalls;
    public static final int ANTI_ALIAS_FLAG = 1, SUBPIXEL_TEXT_FLAG = 128;
    public enum Style { FILL, STROKE, FILL_AND_STROKE }
    public enum Align { LEFT, CENTER, RIGHT }
    public enum Cap { BUTT, ROUND, SQUARE }
    public enum Join { MITER, ROUND, BEVEL }
    public static final class FontMetrics {
        public float top, ascent, descent, bottom, leading;
    }
    private float textSize = 12, strokeWidth, textScaleX = 1;
    private String fontFeatureSettings;
    private int color, alpha = 255, flags;
    private Typeface typeface;
    private Align align = Align.LEFT;
    private Style style = Style.FILL;
    private Cap cap = Cap.BUTT;
    private Join join = Join.MITER;
    public Paint() { }
    public Paint(int flags) { this.flags = flags; }
    public void set(Paint source) { color = source.color; alpha = source.alpha; style = source.style; cap = source.cap; join = source.join; strokeWidth = source.strokeWidth; }
    public boolean getFillPath(Path source, Path destination) { fillPathCalls++; destination.set(source); return !source.isEmpty(); }
    public void setColor(int color) { this.color = color; }
    public int getColor() { return color; }
    public void setAlpha(int alpha) { this.alpha = alpha; }
    public int getAlpha() { return alpha; }
    public void setStyle(Style style) { this.style = style; }
    public Style getStyle() { return style; }
    public void setStrokeCap(Cap cap) { this.cap = cap; }
    public Cap getStrokeCap() { return cap; }
    public void setStrokeJoin(Join join) { this.join = join; }
    public Join getStrokeJoin() { return join; }
    public float getStrokeMiter() { return 4; }
    public void setStrokeWidth(float width) { strokeWidth = width; }
    public float getStrokeWidth() { return strokeWidth; }
    public void setTextSize(float size) { textSize = size; }
    public float getTextSize() { return textSize; }
    public void setTextScaleX(float scale) { textScaleX = scale; }
    public float getTextScaleX() { return textScaleX; }
    public float getTextSkewX() { return 0; }
    public int getFlags() { return flags; }
    public int getHinting() { return 1; }
    public void setFontFeatureSettings(String settings) { fontFeatureSettings = settings; }
    public String getFontFeatureSettings() { return fontFeatureSettings; }
    public String getFontVariationSettings() { return null; }
    public android.os.LocaleList getTextLocales() { return null; }
    public boolean isElegantTextHeight() { return false; }
    public void setTextAlign(Align align) { this.align = align; }
    public Align getTextAlign() { return align; }
    public Typeface setTypeface(Typeface face) { Typeface before = typeface; typeface = face; return before; }
    public Typeface getTypeface() { return typeface; }
    public float getFontMetrics(FontMetrics out) {
        out.ascent = out.top = -textSize * .8f;
        out.descent = out.bottom = textSize * .2f;
        return textSize;
    }
    public float measureText(String text) { return text.length() * textSize * .5f * textScaleX; }
    public void getTextBounds(String text, int start, int end, Rect out) {
        if (start == end) out.setEmpty();
        else out.set(0, -(int) textSize, (int) ((end - start) * textSize * .5f * textScaleX), 0);
    }
}
