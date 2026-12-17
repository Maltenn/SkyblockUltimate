package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class DoorPatterns {
    // Unverified until a ranked and an unranked opener are recorded.
    static final TextPattern WITHER_DOOR_OPEN = TextPattern.of("chat.dungeon.wither_door_open",
            "^(?:\\[[^\\]]+\\] )?(?<player>\\w+) opened a WITHER door!",
            "[MVP+] Player1 opened a WITHER door!", "Player2 opened a WITHER door!");

    private DoorPatterns() {}
}
