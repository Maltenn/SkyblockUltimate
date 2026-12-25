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
    /** Source: Odin TickTimers.kt (stormPyRegex); OBSERVED */
    static final TextPattern STORM_CHARGE = TextPattern.anchored("chat.dungeon.f7.storm_charge",
            "[BOSS] Storm:", "^\\[BOSS] Storm: (?:ENERGY HEED MY CALL|THUNDER LET ME BE YOUR CATALYST)!$",
            "[BOSS] Storm: ENERGY HEED MY CALL!", "[BOSS] Storm: THUNDER LET ME BE YOUR CATALYST!");
    /** Source: NoammAddons F7Titles.kt ("Storm Crushed!"); OBSERVED */
    static final TextPattern STORM_CRUSHED = TextPattern.anchored("chat.dungeon.f7.storm_crushed",
            "[BOSS] Storm:", "^\\[BOSS] Storm: (?:Oof|Ouch, that hurt!)$",
            "[BOSS] Storm: Oof", "[BOSS] Storm: Ouch, that hurt!");
    /** Source: OdinLegacy TickTimers.kt, whose 60 ticks to Necron's drop start here; OBSERVED */
    static final TextPattern NECRON_DROP = TextPattern.anchored("chat.dungeon.f7.necron_drop",
            "[BOSS] Necron:", "^\\[BOSS] Necron: I'm afraid, your journey ends now\\.$",
            "[BOSS] Necron: I'm afraid, your journey ends now.");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern NECRON_INTRO = TextPattern.anchored("chat.dungeon.f7.necron_intro",
            "[BOSS] Necron:", "^\\[BOSS] Necron:\\s+Finally,? I heard so much about you\\b.*$",
            "[BOSS] Necron: Finally, I heard so much about you. The Eye likes you very much.",
            "[BOSS] Necron: Finally, I heard so much about you...");
}
