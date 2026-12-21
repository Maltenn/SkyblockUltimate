package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class FrogPatterns {
    private FrogPatterns() {}

    private static final String TIER = "(?<tier>BRONZE|SILVER|GOLD|DIAMOND)";

    /** Source: Feesh TrophyCatchPublisher.kt (TROPHY_FROG_CATCH_PATTERN and its three examples); OBSERVED.
     * Feesh's leading glyph is optional here to allow stripped lines. */
    static final TextPattern CATCH = TextPattern.anchored("chat.fishing.trophy_frog", "TROPHY FROG!",
            "(?:\\S )?TROPHY FROG! You caught (?:an? )?(?<frog>[A-Za-z0-9_'-][A-Za-z0-9_' -]*?) " + TIER
                    + "(?: x(?<count>\\d{1,3}))?[!.]",
            "TROPHY FROG! You caught a Bullfrog BRONZE!",
            "TROPHY FROG! You caught Common Frog GOLD!",
            "TROPHY FROG! You caught Reality Hopper BRONZE x2!",
            "\uE02A TROPHY FROG! You caught a Bullfrog BRONZE!",
            "TROPHY FROG! You caught a Common Frog BRONZE.");

    /** Source: Feesh TrophyCatchPublisher.kt (NEW_FROG_DISCOVERY_PATTERN; frogs and fish share the line),
     * Skyblocker special/TrophySpecialEffects.java DIAMOND_PATTERN; OBSERVED */
    static final TextPattern DISCOVERY = TextPattern.anchored("chat.fishing.trophy_discovery", "NEW DISCOVERY:",
            "NEW DISCOVERY:\\s+(?<name>.+?)\\s+" + TIER,
            "NEW DISCOVERY: Blessed Frog BRONZE", "NEW DISCOVERY: Mana Ray BRONZE",
            "NEW DISCOVERY: Cave Frog DIAMOND", "NEW DISCOVERY: Blobfish DIAMOND");

    /** Source: Feesh InventoryItemPickupPublisher.kt (a chest title containing "Trophy Frogs"); OBSERVED.
     * The singular form is ours. */
    static final TextPattern TITLE = TextPattern.of("menu.fishing.trophy_frogs", "Trophy Frogs?", "Trophy Frogs", "Trophy Frog");

    static final List<TextPattern> ALL = List.of(CATCH, DISCOVERY, TITLE);
}
