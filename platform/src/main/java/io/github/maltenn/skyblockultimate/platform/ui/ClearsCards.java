package io.github.maltenn.skyblockultimate.platform.ui;

/**
 * A full sheet of ours that stands alone: the HUD cards behind it leave while it is open (design-language.md 8).
 * Screens that show the HUD they change (the looks, the styles, the HUD editor) are not one.
 */
interface ClearsCards {
    /** Whether the cards are to be gone right now. */
    default boolean clearsCards() {
        return true;
    }
}
