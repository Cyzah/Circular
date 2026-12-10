package android.graphics;
/** Translation-only screen coordinates for the real native-row alignment adapter. */
public class Matrix {
    private float x, y;
    public Matrix() { }
    public void reset() { x = y = 0; }
    public void preTranslate(float dx, float dy) { x += dx; y += dy; }
    public void mapPoints(float[] points) { points[0] += x; points[1] += y; }
    public void mapVectors(float[] vectors) { }
}
