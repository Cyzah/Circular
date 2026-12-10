package android.view;

import android.content.Context;

/** Native neighbours and slot policy for the actual pre-draw row alignment. */
public class ViewGroup extends View {
    public final java.util.ArrayList<View> children = new java.util.ArrayList<>();
    public final java.util.ArrayList<String> ignoredSlots = new java.util.ArrayList<>();
    public int spacing = 6;
    public ViewGroup(Context context) { super(context); }
    public int getChildCount() { return children.size(); }
    public View getChildAt(int index) { return children.get(index); }
}
