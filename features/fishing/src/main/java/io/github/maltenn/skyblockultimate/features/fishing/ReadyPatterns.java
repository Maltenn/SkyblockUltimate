package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ReadyPatterns {
    private ReadyPatterns() {}

    /** Source: Feesh FishingBaitSackDisabledAlert.kt; OBSERVED */
    static final TextPattern TOGGLE = TextPattern.anchored("chat.fishing.bait_sack_toggle", "Use Baits From Sacks",
            "\\s*Use Baits From Sacks are now (?<state>enabled|disabled)!\\s*",
            "Use Baits From Sacks are now disabled!", "Use Baits From Sacks are now enabled!");
    /** Source: Feesh FishingBaitSackDisabledAlert.kt; OBSERVED */
    static final TextPattern ITEM = TextPattern.of("menu.fishing.bait_sack_toggle_item",
            "Use Baits From Sacks", "Use Baits From Sacks");
    /** Source: Feesh FishingBaitSackDisabledAlert.kt; OBSERVED for disable. The enable example is ours. */
    static final TextPattern ACTION = TextPattern.of("lore.fishing.bait_sack_toggle",
            ".*Click to (?<action>disable|enable)!.*", "Click to disable!", "Click to enable!");
    /** Source: Feesh NonFishingArmorAlert.kt (Sea Creature Chance, Fishing Speed, Treasure Chance,
     * Trophy Chance); OBSERVED. Trophy Fish Chance and Double Hook Chance come from docs/game.
     * Number examples are ours. */
    static final TextPattern STAT = TextPattern.of("lore.fishing.armor_stat",
            "\\s*(?<stat>Sea Creature Chance|Fishing Speed|Treasure Chance|Trophy (?:Fish )?Chance|Double Hook Chance): .*",
            "Sea Creature Chance: +4.5%", "Fishing Speed: +30", "Treasure Chance: +1%",
            "Trophy Fish Chance: +10%", "Trophy Chance: +5%", "Double Hook Chance: +2%");
    /** Source: Feesh ItemUtils.kt (isFishingRod, a name that contains "Carnival Rod"); OBSERVED.
     * Optional Fishing and a name prefix (reforge, star icon) are ours. */
    static final TextPattern CARNIVAL = TextPattern.of("item.fishing.carnival_rod",
            "(?:.+ )?Carnival (?:Fishing )?Rod", "Carnival Rod");
    /** Source: Feesh ItemUtils.kt (isFishingRod); OBSERVED */
    static final TextPattern BROKEN = TextPattern.of("lore.fishing.broken_rod",
            ".*This rod is broken.*", "This rod is broken");

    /**
     * On each piece of Hunter Armor, with "Gain immunity to Sea Creatures but they are immune to you and you can no
     * longer catch them." below it. Source: SBU raw recordings of December 2026 (not committed); VERIFIED
     */
    static final TextPattern PEACE_TREATY = TextPattern.anchored("lore.fishing.peace_treaty", "Peace Treaty",
            "\\s*Tiered Bonus: Peace Treaty \\(\\d/(?<need>\\d)\\)\\s*", "Tiered Bonus: Peace Treaty (0/2)");

    static final List<TextPattern> ALL = List.of(TOGGLE, ITEM, ACTION, STAT, CARNIVAL, BROKEN, PEACE_TREATY);
}
