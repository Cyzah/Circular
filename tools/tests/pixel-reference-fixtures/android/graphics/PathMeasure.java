package android.graphics;

/** Deterministic line contours for testing the real stroke submission and clipping scopes. */
public final class PathMeasure {
    private Path path;
    private int begin, end;
    public void setPath(Path value, boolean forceClosed) { path = value; begin = 0; locateEnd(); }
    private void locateEnd() { end = begin + 1; while (end < path.points.size() && !path.starts.get(end)) end++; }
    public boolean nextContour() { if (end >= path.points.size()) return false; begin = end; locateEnd(); return true; }
    public float getLength() { float length = 0; for (int i = begin + 1; i < end; i++) length += distance(i); return length; }
    private float distance(int index) { float[] a = path.points.get(index - 1), b = path.points.get(index); return (float) Math.hypot(b[0] - a[0], b[1] - a[1]); }
    public boolean getPosTan(float at, float[] position, float[] tangent) {
        if (end <= begin + 1) return false;
        float remaining = Math.max(0, Math.min(getLength(), at));
        for (int i = begin + 1; i < end; i++) {
            float length = distance(i); if (remaining > length && i + 1 < end) { remaining -= length; continue; }
            float[] a = path.points.get(i - 1), b = path.points.get(i);
            float p = length == 0 ? 0 : remaining / length;
            if (position != null) { position[0] = a[0] + (b[0] - a[0]) * p; position[1] = a[1] + (b[1] - a[1]) * p; }
            if (tangent != null) { tangent[0] = (b[0] - a[0]) / length; tangent[1] = (b[1] - a[1]) / length; }
            return true;
        }
        return false;
    }
    public boolean getSegment(float from, float to, Path target, boolean move) {
        if (to <= from) return false;
        float[] a = new float[2], b = new float[2];
        if (!getPosTan(from, a, null) || !getPosTan(to, b, null)) return false;
        if (move) target.moveTo(a[0], a[1]); else target.lineTo(a[0], a[1]); target.lineTo(b[0], b[1]); return true;
    }
}
