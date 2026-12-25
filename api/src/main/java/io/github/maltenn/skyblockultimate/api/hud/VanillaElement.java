package io.github.maltenn.skyblockultimate.api.hud;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * Parts of the game's own HUD that a widget can be placed against, so it moves with them (for
 * example "just above the hotbar") and the editor can snap to them. The platform reports where
 * each one is on the current frame.
 */
@Experimental
public enum VanillaElement {
    HOTBAR, EXPERIENCE_BAR, HEALTH_AND_FOOD, ACTION_BAR, TITLE, BOSS_BAR, SIDEBAR, STATUS_EFFECTS, CHAT, SUBTITLES,
    /** The name of the held item, shown over the hotbar for a moment after it changes. */
    HELD_ITEM_NAME
}
