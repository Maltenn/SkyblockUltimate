package io.github.maltenn.skyblockultimate.platform.menu;

/**
 * Where the cursor was when a menu closed, so the next menu can open with the cursor in the same
 * place. Kept as a share of the window, so a window resized in between still lands on the same
 * spot. Pure logic: the game hooks live in {@link CursorKeeper}.
 */
final class CursorMemory {
    private double shareX;
    private double shareY;
    private long leftAt = Long.MIN_VALUE;
    private boolean held;

    /** A menu closed with the cursor at {@code x, y} in a window of {@code width x height} pixels. */
    void leave(double x, double y, int width, int height, long nowMillis) {
        if (width <= 0 || height <= 0) {
            held = false;
            return;
        }
        shareX = clamp(x / width);
        shareY = clamp(y / height);
        leftAt = nowMillis;
        held = true;
    }

    /**
     * The spot to put the cursor on as a menu opens, in window pixels, or {@code null} when no
     * menu closed within {@code windowMillis}. Used up either way: one closed menu restores once.
     */
    double[] restore(int width, int height, long nowMillis, long windowMillis) {
        if (!held) {
            return null;
        }
        held = false;
        long gap = nowMillis - leftAt;
        if (gap < 0 || gap > windowMillis || width <= 0 || height <= 0) {
            return null;
        }
        return new double[] {shareX * width, shareY * height};
    }

    void forget() {
        held = false;
    }

    private static double clamp(double share) {
        return Double.isNaN(share) ? 0.5 : Math.max(0, Math.min(1, share));
    }
}
