package io.github.maltenn.skyblockultimate.api.hud;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * When a HUD card is on screen (design-language.md 9.11, "Show"). The player picks it per card in
 * the HUD editor; {@link HudWidget#show()} is the default.
 */
@Experimental
public enum Show {
    /** Always on screen while it has something to show. The default only for the clock. */
    ALWAYS,
    /**
     * Fades out after {@link HudWidget#IDLE_SECONDS} without a change and back in when one of its
     * values changes. A card with a {@code warning} value or a held HUD details key always shows.
     */
    WHEN_ACTIVE
}
