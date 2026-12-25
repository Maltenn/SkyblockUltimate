package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class HotspotPatterns {
    private HotspotPatterns() {}

    /** Source: Feesh HotspotNametagLoadedPublisher.kt and Skysoft FishingHotspotDetector.kt; VERIFIED in our recordings */
    static final TextPattern TAG = TextPattern.anchored("fishing.hotspot.tag", "HOTSPOT",
            "^\\s*HOTSPOT\\s*$", "HOTSPOT", " HOTSPOT ");

    /** Source: SkyOcean HotspotAPI.kt HotspotType and Skysoft FishingHotspotDetector.kt; VERIFIED in our recordings
     * for Double Hook and Treasure Chance, OBSERVED for the others */
    static final TextPattern BONUS = TextPattern.anchored("fishing.hotspot.bonus", "+",
            "^\\s*\\+(?<amount>[0-9]+(?:\\.[0-9]+)?)%?\\s?[\uE000-\uF8FF☂α⚓⛃♔]?\\s?"
                    + "(?<stat>Fishing Speed|Sea Creature Chance|Double Hook Chance|Treasure Chance|Trophy(?: Fish)? Chance)\\s*$",
            "+5α Sea Creature Chance", "+15☂ Fishing Speed", "+2⚓ Double Hook Chance", "+1⛃ Treasure Chance",
            "+5♔ Trophy Chance", "+5\uE021 Sea Creature Chance", "+15\uE00C Fishing Speed",
            "+2\uE009 Double Hook Chance", "+10 Sea Creature Chance", "+5\uE02A Trophy Fish Chance",
            "+1\uE025 Treasure Chance");

    /** Source: SkyOcean HotspotAPI.kt HotspotType.SHARD; OBSERVED (constructed examples) */
    static final TextPattern SHARD = TextPattern.anchored("fishing.hotspot.shard", "Chance of ",
            "^\\s*(?:\\+[0-9]+(?:\\.[0-9]+)?[%x×]?\\s)?Chance of (?<shard>[\\p{L}' -]{2,40}?) Shard\\s*$",
            "Chance of Bayou Shard", "Chance of Lord Jawbus Shard", "+2× Chance of Bayou Shard");

    static final List<TextPattern> ALL = List.of(TAG, BONUS, SHARD);
}
