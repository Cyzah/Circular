package com.cyzah.circular.core.graphics;

import android.graphics.Canvas;

/** Verifies capsule contour construction and continuous native progress endpoints. */
public final class CapsuleRingArcRendererTest {
    public static void main(String[] args) {
        fullTrackUsesOnePathForTheTwoOpenRuns();
        partialFillKeepsItsRoundHeadAtTheProgressBoundary();
        System.out.println("PASS capsule one-pass path coverage and partial-progress round heads");
    }

    private static void fullTrackUsesOnePathForTheTwoOpenRuns() {
        Canvas canvas = new Canvas();
        new CapsuleStyleRenderer().drawRing(
                canvas, 220f, 104f, 20f, 25f, 6f,
                0xffaabbcc, 48, 0f, 1f, 1.2f, 1f);

        require(canvas.pathDrawCount == 1, "The two visible track runs must be stroked in one draw call");
        require(canvas.arcs.isEmpty() && canvas.lines.isEmpty(),
                "A split set of native primitives would antialias each join independently");
        require(canvas.circles.isEmpty(), "Run-end caps must be part of the stroked path");
        require(canvas.events.contains("drawPath"), "The ring contour must reach Canvas as one path");
    }

    private static void partialFillKeepsItsRoundHeadAtTheProgressBoundary() {
        Canvas canvas = new Canvas();
        new CapsuleStyleRenderer().drawRing(
                canvas, 220f, 104f, 20f, 25f, 6f,
                0xff33cc77, 255, 0f, .49f, 1.2f, 1f);

        require(canvas.pathDrawCount == 1, "Partial fill must be one continuous stroked contour");
        require(canvas.arcs.isEmpty() && canvas.lines.isEmpty(),
                "The progress head must not split from the contour antialiasing");
        require(canvas.circles.isEmpty(), "The round progress head must come from the path stroke cap");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
