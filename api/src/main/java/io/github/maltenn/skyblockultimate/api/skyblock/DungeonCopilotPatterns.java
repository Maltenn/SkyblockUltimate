package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

@io.github.maltenn.skyblockultimate.api.annotation.Experimental
public final class DungeonCopilotPatterns {
    private DungeonCopilotPatterns() {}

    private static final String PLAYER = "^(?:\\[[^\\]]+\\] ?)?(?<player>\\w{1,16})";

    /** Source: SkyHanni DungeonCopilot.kt; OBSERVED */
    public static final TextPattern COUNTDOWN = TextPattern.of("chat.dungeon.countdown",
            PLAYER + " has started the dungeon countdown\\. The dungeon will begin in 1 minute\\.$",
            "Player1 has started the dungeon countdown. The dungeon will begin in 1 minute.",
            "[MVP+] Player1 has started the dungeon countdown. The dungeon will begin in 1 minute.");

    /** Source: SkyHanni DungeonCopilot.kt; OBSERVED */
    public static final TextPattern READY = TextPattern.of("chat.dungeon.ready", PLAYER + " is now ready!$",
            "Player1 is now ready!", "[VIP] Player2 is now ready!");
}
