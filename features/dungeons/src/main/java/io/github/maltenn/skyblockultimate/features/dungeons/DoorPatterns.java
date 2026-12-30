package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class DoorPatterns {
    /** Source: Skyblocker DungeonManager.java, Odin DoorHighlight.kt; OBSERVED */
    static final TextPattern WITHER_DOOR_OPEN = TextPattern.of("chat.dungeon.wither_door_open",
            "^(?:\\[[^\\]]+\\] ?)?(?<player>\\w{1,16}) opened a WITHER door!$",
            "[MVP+] Player1 opened a WITHER door!", "Player2 opened a WITHER door!");

    /**
     * The keys the team holds now: the first mark is the Blood Key, the number the Wither Keys.
     * Source: SkyHanni 9.8.0 ScoreboardPattern.kt, live recording 2026-12-29; OBSERVED
     */
    static final TextPattern KEYS = TextPattern.of("sidebar.dungeon.keys",
            "Keys: ?■ ?(?<blood>[✗✓]) ?■ ?(?<wither>\\d{1,2})x",
            "Keys: ■ ✗ ■ 1x", "Keys: ■ ✓ ■ 0x");

    private DoorPatterns() {}
}
