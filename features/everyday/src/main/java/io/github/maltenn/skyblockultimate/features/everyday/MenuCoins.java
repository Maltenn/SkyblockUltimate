package io.github.maltenn.skyblockultimate.features.everyday;

/** Tells coins that were found from coins a menu paid out, which are a sale. */
final class MenuCoins {
    /** A sale can reach the sidebar after its menu closed. */
    private static final long AFTER_MS = 3000;
    private boolean open;
    private long closed = -AFTER_MS;

    void menu(boolean open, long now) {
        this.open = open;
        closed = now;
    }

    boolean found(long difference, long now) {
        return difference > 0 && !open && now - closed >= AFTER_MS;
    }
}
