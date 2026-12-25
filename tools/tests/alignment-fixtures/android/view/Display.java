package android.view;

/** Same-display boundary for the real native alignment adapter. */
public final class Display {
    private final int id;
    public Display(int id) { this.id = id; }
    public int getDisplayId() { return id; }
}
