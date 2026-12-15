package android.graphics;

/** Records positioning and signal geometry without Android native rasterization. */
public final class Canvas {
    private int saves = 1;
    private int activeLayerAlpha = 255;
    private final java.util.Map<Integer, Integer> savedLayerAlphas = new java.util.HashMap<>();
    public float lastTranslateX, lastTranslateY;
    public final java.util.List<float[]> circles = new java.util.ArrayList<>();
    public final java.util.List<float[]> arcs = new java.util.ArrayList<>();
    public final java.util.List<float[]> lines = new java.util.ArrayList<>();
    public final java.util.List<float[]> alphaLayers = new java.util.ArrayList<>();
    public final java.util.List<Integer> arcLayerAlphas = new java.util.ArrayList<>();
    public final java.util.List<Integer> lineLayerAlphas = new java.util.ArrayList<>();
    public final java.util.List<Path> clipPaths = new java.util.ArrayList<>();
    public final java.util.List<String> events = new java.util.ArrayList<>();
    public int pathDrawCount;
    public boolean hardwareAccelerated;
    public boolean throwOnDrawPath;
    public final java.util.List<Paint.Style> pathStyles = new java.util.ArrayList<>();
    public boolean isHardwareAccelerated() { return hardwareAccelerated; }
    public boolean throwOnClipOutPath;
    public boolean throwOnDrawArc;
    public Paint lastArcPaint;
    public final java.util.List<float[]> pathCenters = new java.util.ArrayList<>();
    public final java.util.List<float[]> roundRects = new java.util.ArrayList<>();
    public final java.util.List<Integer> roundRectAlphas = new java.util.ArrayList<>();
    public final java.util.List<Integer> textColors = new java.util.ArrayList<>();
    public final java.util.List<Integer> textAlphas = new java.util.ArrayList<>();
    public final java.util.List<float[]> textPlacements = new java.util.ArrayList<>();
    public int save() { events.add("save"); return pushSave(); }
    private int pushSave() { savedLayerAlphas.put(saves, activeLayerAlpha); return saves++; }
    public int saveLayerAlpha(RectF bounds, int alpha) {
        return saveLayerAlpha(bounds.left, bounds.top, bounds.right, bounds.bottom, alpha);
    }
    public int saveLayerAlpha(float left, float top, float right, float bottom, int alpha) {
        events.add("saveLayerAlpha");
        int count = pushSave();
        activeLayerAlpha = alpha;
        alphaLayers.add(new float[] {left, top, right, bottom, alpha});
        return count;
    }
    public int getSaveCount() { return saves; }
    public void translate(float x, float y) { lastTranslateX = x; lastTranslateY = y; }
    public void scale(float x, float y) { }
    // This fixture records local submitted primitives; both scale overloads keep that convention.
    public void scale(float x, float y, float pivotX, float pivotY) { scale(x, y); }
    public void restoreToCount(int count) {
        events.add("restore");
        Integer restoredAlpha = savedLayerAlphas.get(count);
        if (restoredAlpha != null) activeLayerAlpha = restoredAlpha;
        savedLayerAlphas.keySet().removeIf(saved -> saved >= count);
        saves = count;
    }
    public boolean clipOutPath(Path path) {
        events.add("clipOutPath");
        clipPaths.add(path);
        if (throwOnClipOutPath) throw new IllegalStateException("test clip failure");
        return true;
    }
    public void drawArc(RectF bounds, float start, float sweep, boolean useCenter, Paint paint) {
        events.add("drawArc");
        lastArcPaint = paint;
        if (throwOnDrawArc) throw new IllegalStateException("test arc failure");
        arcLayerAlphas.add(activeLayerAlpha);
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
        lineLayerAlphas.add(activeLayerAlpha);
        lines.add(new float[] {x1, y1, x2, y2, paint.getAlpha(), paint.getStrokeWidth(),
                paint.getStrokeCap().ordinal(), paint.getColor()});
    }
    public void drawRoundRect(RectF bounds, float rx, float ry, Paint paint) {
        roundRects.add(new float[] {bounds.left, bounds.top, bounds.right, bounds.bottom});
        roundRectAlphas.add(paint.getAlpha());
    }
    public void drawPath(Path path, Paint paint) {
        events.add("drawPath");
        if (throwOnDrawPath) throw new IllegalStateException("test path failure");
        pathStyles.add(paint.getStyle());
        pathDrawCount++;
        float x = 0, y = 0;
        for (float[] point : path.points) { x += point[0]; y += point[1]; }
        pathCenters.add(new float[] {x / path.points.size(), y / path.points.size()});
    }
    public void drawText(String text, float x, float y, Paint paint) {
        textColors.add(paint.getColor());
        textAlphas.add(paint.getAlpha());
        textPlacements.add(new float[] {x, y, paint.measureText(text), paint.getTextAlign().ordinal()});
    }
}
