package android.graphics;

/** Records positioning and signal geometry without Android native rasterization. */
public final class Canvas {
    private int saves = 1;
    public float lastTranslateX, lastTranslateY;
    public final java.util.List<float[]> circles = new java.util.ArrayList<>();
    public final java.util.List<float[]> arcs = new java.util.ArrayList<>();
    public final java.util.List<float[]> lines = new java.util.ArrayList<>();
    public final java.util.List<Path> clipPaths = new java.util.ArrayList<>();
    public final java.util.List<String> events = new java.util.ArrayList<>();
    public int pathDrawCount;
    public boolean throwOnClipOutPath;
    public final java.util.List<float[]> pathCenters = new java.util.ArrayList<>();
    public final java.util.List<float[]> roundRects = new java.util.ArrayList<>();
    public final java.util.List<Integer> roundRectAlphas = new java.util.ArrayList<>();
    public final java.util.List<Integer> textColors = new java.util.ArrayList<>();
    public final java.util.List<Integer> textAlphas = new java.util.ArrayList<>();
    public int save() { events.add("save"); return saves++; }
    public void translate(float x, float y) { lastTranslateX = x; lastTranslateY = y; }
    public void scale(float x, float y) { }
    public void restoreToCount(int count) { events.add("restore"); saves = count; }
    public boolean clipOutPath(Path path) {
        events.add("clipOutPath");
        clipPaths.add(path);
        if (throwOnClipOutPath) throw new IllegalStateException("test clip failure");
        return true;
    }
    public void drawArc(RectF bounds, float start, float sweep, boolean useCenter, Paint paint) {
        events.add("drawArc");
        arcs.add(new float[] {bounds.left, bounds.top, bounds.right, bounds.bottom,
                start, sweep, useCenter ? 1 : 0, paint.getAlpha(), paint.getStrokeWidth(),
                paint.getStrokeCap().ordinal(), paint.getColor()});
    }
    public void drawCircle(float x, float y, float radius, Paint paint) {
        events.add("drawCircle");
        circles.add(new float[] {x, y, radius});
    }
    public void drawLine(float x1, float y1, float x2, float y2, Paint paint) {
        events.add("drawLine");
        lines.add(new float[] {x1, y1, x2, y2, paint.getAlpha(), paint.getStrokeWidth(),
                paint.getStrokeCap().ordinal(), paint.getColor()});
    }
    public void drawRoundRect(RectF bounds, float rx, float ry, Paint paint) {
        roundRects.add(new float[] {bounds.left, bounds.top, bounds.right, bounds.bottom});
        roundRectAlphas.add(paint.getAlpha());
    }
    public void drawPath(Path path, Paint paint) {
        events.add("drawPath");
        pathDrawCount++;
        float x = 0, y = 0;
        for (float[] point : path.points) { x += point[0]; y += point[1]; }
        pathCenters.add(new float[] {x / path.points.size(), y / path.points.size()});
    }
    public void drawText(String text, float x, float y, Paint paint) {
        textColors.add(paint.getColor());
        textAlphas.add(paint.getAlpha());
    }
}
