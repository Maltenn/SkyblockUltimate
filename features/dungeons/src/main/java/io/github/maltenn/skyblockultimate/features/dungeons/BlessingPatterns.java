package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Pickup examples fill SkyHanni's chat shapes with neutral names, types and levels. */
final class BlessingPatterns {
    private BlessingPatterns() {}

    private static final String ITEM = io.github.maltenn.skyblockultimate.api.world.DungeonTags.BLESSING_ITEM;
    private static final String PLAYER = "(?:\\[[^]]+] )?(?<player>[A-Za-z0-9_]+)";

    /** Source: SkyHanni DungeonApi.kt, Skyblocker DungeonBuffWidget.java; OBSERVED */
    static final TextPattern LEVEL = TextPattern.of("tab.dungeon.blessing", "^" + ITEM + "(?: .*)?$",
            "Blessing of Power V", "Blessing of Time V");
    /** Source: SkyHanni DungeonApi.kt; OBSERVED */
    static final TextPattern NONE = TextPattern.of("tab.dungeon.blessing_none",
            "^No Buffs active\\. Find them by exploring the Dungeon!$",
            "No Buffs active. Find them by exploring the Dungeon!");
    /** Source: SkyHanni TabListReader.kt, Skyblocker DungeonBuffWidget.java; OBSERVED */
    static final TextPattern HEADER = TextPattern.of("tab.dungeon.blessing_header", "^Dungeon Buffs$", "Dungeon Buffs");

    /** Source: SkyHanni DungeonChatFilter.kt; OBSERVED */
    static final TextPattern FOUND = TextPattern.anchored("chat.dungeon.blessing_found", "Blessing of",
            "^DUNGEON BUFF! (?:" + PLAYER + " found a (?=[^!]+[IVXLCDM]!)|A (?=[^!]+ was found!))" + ITEM
                    + "(?:!.*| was found!(?: .*)?)$",
            "DUNGEON BUFF! Player1 found a Blessing of Power V!",
            "DUNGEON BUFF! You found a Blessing of Life II!",
            "DUNGEON BUFF! A Blessing of Stone I was found!");
    /** Source: SkyHanni DungeonChatFilter.kt; OBSERVED */
    static final TextPattern PICKED = TextPattern.anchored("chat.dungeon.blessing_picked", "Blessing of",
            "^A " + ITEM + " was picked up!$", "A Blessing of Power V was picked up!");
    /** Source: SkyHanni DungeonChatFilter.kt; OBSERVED */
    static final TextPattern OBTAINED = TextPattern.anchored("chat.dungeon.blessing_obtained", "Blessing of",
            "^" + PLAYER + " has obtained " + ITEM + "!$", "[MVP+] Player1 has obtained Blessing of Wisdom II!");
    /** Source: no reference; UNVERIFIED (wiki snapshot in docs/game/dungeons.md) */
    static final TextPattern GRANTED = TextPattern.anchored("chat.dungeon.blessing_granted", "Blessing of",
            "^\\[NPC] Wizard: Granted your team a " + ITEM + "\\.?$",
            "[NPC] Wizard: Granted your team a Blessing of Wisdom I");

    static final List<TextPattern> CHAT = List.of(FOUND, PICKED, OBTAINED, GRANTED);
    static final List<TextPattern> ALL = List.of(LEVEL, NONE, HEADER, FOUND, PICKED, OBTAINED, GRANTED);
}
