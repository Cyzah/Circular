package android.graphics;

public final class Path {
    public final java.util.List<float[]> points = new java.util.ArrayList<>();
    public boolean closed;
    public Path() { }
    public void reset() { points.clear(); }
    public void moveTo(float x, float y) { points.add(new float[] {x, y}); }
    public void lineTo(float x, float y) { points.add(new float[] {x, y}); }
    public void arcTo(RectF oval, float start, float sweep, boolean forceMoveTo) {
        points.add(new float[] {oval.centerX(), oval.centerY()});
    }
    public void close() { closed = true; }
}
