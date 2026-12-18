package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class FrogPatterns {
    private FrogPatterns() {}

    private static final String TIER = "(?<tier>BRONZE|SILVER|GOLD|DIAMOND)";

    /** Source: no reference; shape follows chat.fishing.trophy_fish (SkyHanni TrophyFishMessages.kt), synthetic examples; UNVERIFIED */
    static final TextPattern CATCH = TextPattern.anchored("chat.fishing.trophy_frog", "TROPHY FROG!",
            "(?:[\\p{Co}] )?TROPHY FROG! You caught (?:an? )?(?<frog>[A-Za-z0-9_'-][A-Za-z0-9_' -]*?) " + TIER + "[!.]",
            "TROPHY FROG! You caught a Common Frog BRONZE.",
            "\uE02A TROPHY FROG! You caught Puddle Jumper SILVER!",
            "TROPHY FROG! You caught an Exploding Frog DIAMOND.");

    /** Source: no reference example; shape follows Skyblocker special/TrophySpecialEffects.java DIAMOND_PATTERN (Diamond only), other tiers guessed; UNVERIFIED */
    static final TextPattern DISCOVERY = TextPattern.anchored("chat.fishing.trophy_discovery", "NEW DISCOVERY:",
            "NEW DISCOVERY:\\s+(?<name>.+?)\\s+" + TIER,
            "NEW DISCOVERY: Cave Frog DIAMOND", "NEW DISCOVERY: Bullfrog GOLD", "NEW DISCOVERY: Blobfish DIAMOND");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern TITLE = TextPattern.of("menu.fishing.trophy_frogs", "Trophy Frogs?", "Trophy Frogs", "Trophy Frog");

    static final List<TextPattern> ALL = List.of(CATCH, DISCOVERY, TITLE);
}
