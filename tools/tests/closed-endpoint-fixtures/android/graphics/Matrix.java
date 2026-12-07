package android.graphics;

/** Axis-aligned host transforms used by the real native battery text handoff. */
public final class Matrix {
    public enum ScaleToFit { FILL, START, CENTER, END }
    private float sx = 1, sy = 1, tx, ty;
    public Matrix() { }
    public Matrix(Matrix source) { set(source); }
    public void reset() { sx = sy = 1; tx = ty = 0; }
    public void set(Matrix source) { sx = source.sx; sy = source.sy; tx = source.tx; ty = source.ty; }
    public boolean preTranslate(float x, float y) { tx += sx * x; ty += sy * y; return true; }
    public boolean preScale(float x, float y) { sx *= x; sy *= y; return true; }
    public boolean mapRect(RectF rect) { return mapRect(rect, rect); }
    public boolean mapRect(RectF target, RectF source) {
        float left = source.left * sx + tx, right = source.right * sx + tx;
        float top = source.top * sy + ty, bottom = source.bottom * sy + ty;
        target.set(Math.min(left, right), Math.min(top, bottom), Math.max(left, right), Math.max(top, bottom));
        return true;
    }
    public boolean invert(Matrix target) {
        if (sx == 0 || sy == 0) return false;
        target.sx = 1 / sx; target.sy = 1 / sy; target.tx = -tx / sx; target.ty = -ty / sy;
        return true;
    }
    public boolean setRectToRect(RectF source, RectF target, ScaleToFit mode) {
        if (source.isEmpty() || target.isEmpty()) return false;
        if (mode != ScaleToFit.FILL) throw new UnsupportedOperationException("Only FILL is used by this handoff");
        sx = target.width() / source.width(); sy = target.height() / source.height();
        tx = target.left - source.left * sx; ty = target.top - source.top * sy;
        return true;
    }
}
