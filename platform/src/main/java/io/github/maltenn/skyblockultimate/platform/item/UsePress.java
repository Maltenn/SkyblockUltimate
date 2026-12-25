package io.github.maltenn.skyblockultimate.platform.item;

import java.util.function.BooleanSupplier;

/**
 * One right click at a block is two questions from the game, first about the block and then about the item.
 * Both get the answer of the first, or a confirmed click would be asked to confirm again.
 */
final class UsePress {
    private boolean stopped;
    /** The click whose block question was allowed and whose item question may still come. */
    private boolean carried;
    private int carriedTick;
    private int carriedHand;

    boolean block(int tick, int hand, BooleanSupplier allowed) {
        carried = false;
        carried = ask(allowed);
        carriedTick = tick;
        carriedHand = hand;
        return carried;
    }

    boolean item(int tick, int hand, BooleanSupplier allowed) {
        boolean same = carried && carriedTick == tick && carriedHand == hand;
        carried = false;
        return same || ask(allowed);
    }

    /** Repeats from holding use must never reach the confirmation window. */
    private boolean ask(BooleanSupplier allowed) {
        if (stopped) return false;
        stopped = !allowed.getAsBoolean();
        return !stopped;
    }

    void released() {
        stopped = false;
    }
}
