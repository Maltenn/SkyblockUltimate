package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class TickPatterns {
    private TickPatterns() {}

    /**
     * Source: Skyblocker GoldorWaypointsManager.java, Odin TickTimers.kt; OBSERVED. The "At least my son" fallback
     * (Storm's second death line) has no reference.
     */
    static final TextPattern STORM_DEFEATED = TextPattern.anchored("chat.dungeon.f7.storm_defeated",
            "[BOSS] Storm:", "^\\[BOSS] Storm:\\s+(?:I should have known (?:that )?I stood no chance"
                    + "|At least my son died by your hands)\\b.*$",
            "[BOSS] Storm: I should have known that I stood no chance.",
            "[BOSS] Storm: At least my son died by your hands.");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern NECRON_INTRO = TextPattern.anchored("chat.dungeon.f7.necron_intro",
            "[BOSS] Necron:", "^\\[BOSS] Necron:\\s+Finally,? I heard so much about you\\b.*$",
            "[BOSS] Necron: Finally, I heard so much about you. The Eye likes you very much.",
            "[BOSS] Necron: Finally, I heard so much about you...");
}
