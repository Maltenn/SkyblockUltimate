package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CapsulePatterns {
    private static final String ICON = "(?:\\p{Co} )?";
    private static final String KIND = "(?<critter>[A-Za-z0-9 .’'&-]{1,60})";

    /** Source: Skysoft CapsuleHelper.kt THROW_MESSAGE; OBSERVED */
    static final TextPattern THROWN = TextPattern.anchored("foraging.capsule.thrown", "Critter Capsule",
            ICON + "You threw a Critter Capsule at the " + KIND + "!?",
            "You threw a Critter Capsule at the Strongarm!",
            "You threw a Critter Capsule at the Gimmiegold!",
            "You threw a Critter Capsule at the Areita!");

    /** Source: Skysoft CapsuleHelper.kt ESCAPE_MESSAGE; OBSERVED */
    static final TextPattern ESCAPED = TextPattern.anchored("foraging.capsule.escaped", "Critter Capsule",
            ICON + "The " + KIND + " escaped your Critter Capsule!?",
            "The Strongarm escaped your Critter Capsule!", "The Solsnatcher escaped your Critter Capsule!");

    /** Source: Skysoft CapsuleHelper.kt CAPTURE_MESSAGE and SkyHanni AttributeShardsData.kt captured.shard; OBSERVED */
    static final TextPattern CAUGHT = TextPattern.anchored("foraging.capsule.caught", "CAPTURE!",
            ICON + "CAPTURE! You caught an? " + KIND + " and gained .+!",
            "CAPTURE! You caught a Strongarm and gained a Strongarm Shard!",
            "CAPTURE! You caught a Gimmiegold and gained a Gimmiegold Shard!",
            "CAPTURE! You caught an Areita and gained an Areita Shard!",
            "CAPTURE! You caught a Solsnatcher and gained 2x Solsnatcher Shard!");

    /** Source: Skysoft SafariCritterDetector.kt and Skyblocker SafariGlowAdder.java; OBSERVED */
    static final TextPattern TAG = TextPattern.of("foraging.capsule.tag", "\\p{Co}\\s*(?<name>\\S.*)",
            "\uE087 Strongarm", "\uE087 SPARKLING Gimmiegold");

    static final List<TextPattern> ALL = List.of(THROWN, ESCAPED, CAUGHT, TAG);

    private CapsulePatterns() {}
}
