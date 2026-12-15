package android.graphics;

public final class Path {
    public enum Op { UNION, DIFFERENCE }
    public enum Direction { CW, CCW }
    public static int operations;
    public final java.util.List<float[]> points = new java.util.ArrayList<>();
    public final java.util.List<Boolean> starts = new java.util.ArrayList<>();
    public boolean closed;
    public Path() { }
    public void reset() { points.clear(); starts.clear(); closed = false; }
    public void moveTo(float x, float y) { points.add(new float[] {x, y}); starts.add(true); }
    public void lineTo(float x, float y) { points.add(new float[] {x, y}); starts.add(false); }
    public void set(Path source) { reset(); for (int i = 0; i < source.points.size(); i++) { points.add(source.points.get(i).clone()); starts.add(source.starts.get(i)); } closed = source.closed; }
    public boolean isEmpty() { return points.isEmpty(); }
    public boolean op(Path other, Op operation) { operations++; return true; }
    public void addCircle(float x, float y, float radius, Direction direction) { moveTo(x - radius, y); lineTo(x + radius, y); }
    public void arcTo(RectF oval, float start, float sweep, boolean forceMoveTo) {
        points.add(new float[] {oval.centerX(), oval.centerY()});
    }
    public void close() { closed = true; }
}
