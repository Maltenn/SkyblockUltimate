package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** What the slot labels key does. While no key is bound, labels always show. */
@Experimental
public enum SlotLabelKey {
    HOLD_TO_HIDE, HOLD_TO_SHOW, PRESS_TO_SWITCH;

    /**
     * @param down whether the key is held now
     * @param off whether the last press switched the labels off
     */
    public boolean hides(boolean down, boolean off) {
        return switch (this) {
            case HOLD_TO_HIDE -> down;
            case HOLD_TO_SHOW -> !down;
            case PRESS_TO_SWITCH -> off;
        };
    }
}
