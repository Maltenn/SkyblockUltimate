package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Slayer quest lines that more than one module listens to. */
@Experimental
public final class SlayerQuestPatterns {
    private SlayerQuestPatterns() {}

    /** Source: SkyHanni SlayerApi.kt; OBSERVED */
    public static final TextPattern STARTED = TextPattern.anchored("chat.combat.slayer_started",
            "SLAYER QUEST STARTED!", "\\s*SLAYER QUEST STARTED!\\s*", "  SLAYER QUEST STARTED!");
}
