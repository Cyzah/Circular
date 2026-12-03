package android.graphics;
/** Leases are constructed but this committed-layout capture never transforms a point. */
public class Matrix {
    public Matrix() { }
    public void reset() { throw new AssertionError("Unexpected matrix operation during capture"); }
    public void mapPoints(float[] points) { throw new AssertionError("Unexpected point transform"); }
    public void mapVectors(float[] vectors) { throw new AssertionError("Unexpected vector transform"); }
}
