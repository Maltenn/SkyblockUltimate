package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** A corner of an item slot, for the short text of a {@link SlotDecoration}. */
@Experimental
public enum SlotCorner {
    BOTTOM_RIGHT, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT;

    public boolean left() {
        return this == TOP_LEFT || this == BOTTOM_LEFT;
    }

    public boolean top() {
        return this == TOP_LEFT || this == TOP_RIGHT;
    }

    /**
     * Where the main text really goes: a stack keeps its count bottom right, so a text meant for that corner
     * moves top left.
     */
    public SlotCorner main(boolean stack) {
        return stack && this == BOTTOM_RIGHT ? TOP_LEFT : this;
    }

    /**
     * Where the second, smaller text goes beside a main text in {@code main}: top left, or bottom right when the
     * main text sits there. Empty on a stack, whose count holds that corner.
     */
    public static java.util.Optional<SlotCorner> second(SlotCorner main, boolean stack) {
        if (main != TOP_LEFT) return java.util.Optional.of(TOP_LEFT);
        return stack ? java.util.Optional.empty() : java.util.Optional.of(BOTTOM_RIGHT);
    }
}
