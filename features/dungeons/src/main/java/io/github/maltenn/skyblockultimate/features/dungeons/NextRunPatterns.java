package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

public final class NextRunPatterns {
    /** OBSERVED in SkyHanni dungeon.join and Odin DungeonQueue.kt enterRegex. */
    public static final TextPattern ENTERED = TextPattern.anchored("chat.dungeon.entered", " entered ",
            "^-+\n(?:\\[[^\\]\\r\\n]+] )?(?<player>\\w+) entered (?:(?<master>MM) )?"
                    + "The Catacombs, (?<floor>[^!\\r\\n]+)!\n-+$",
            "--------------------\n[MVP+] Chissl entered The Catacombs, Floor I!\n--------------------",
            "--------------------\n[MVP+] Chissl entered MM The Catacombs, Floor I!\n--------------------");

    private NextRunPatterns() {}
}
