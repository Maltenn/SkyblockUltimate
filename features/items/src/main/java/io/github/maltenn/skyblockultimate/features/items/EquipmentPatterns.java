package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Arrays;
import java.util.stream.Collectors;

final class EquipmentPatterns {
    private EquipmentPatterns() {}

    /** Source: 2026-12-14-menus.jsonl.gz and SBO EquipmentReader.kt; VERIFIED */
    static final TextPattern STATS_TITLE = TextPattern.anchored("menu.equipment.stats_title", "Equipment",
            "Stats & Equipment|Your Equipment(?: and Stats)?", "Your Equipment", "Stats & Equipment", "Your Equipment and Stats");
    private static final String RARITIES = Arrays.stream(Rarity.values()).map(Rarity::display)
            .collect(Collectors.joining("|"));
    /** Source: 2026-12-14-menus.jsonl.gz; VERIFIED */
    static final TextPattern TYPE_LINE = TextPattern.of("item.equipment.type_line",
            "(?:a )?(?:" + RARITIES + ") (?:DUNGEON )?(?<type>NECKLACE|CLOAK|BELT|GLOVES|BRACELET)(?: a)?",
            "EPIC BELT", "EPIC NECKLACE", "MYTHIC CLOAK", "LEGENDARY GLOVES", "a LEGENDARY BELT a");
    /** Source: SBO EquipmentReader.kt; OBSERVED */
    static final TextPattern EQUIPPED = TextPattern.anchored("chat.equipment.equipped", "You equipped ",
            "You equipped an? (?<item>.+)!", "You equipped a Snowy Gillsplash Cloak!", "You equipped a Mythos Necklace!",
            "You equipped a Molten Necklace!", "You equipped an Implosion Belt!");
}
