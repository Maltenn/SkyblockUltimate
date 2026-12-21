package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class PetLevelingPatterns {
    private PetLevelingPatterns() {}

    // The optional skin star is our extension, following chat.pet.summon.
    /** Source: SkyHanni PetXpEstimateApi.kt, Feesh PetLevelUpPublisher.kt, Skysoft PetXpEstimator.kt; OBSERVED */
    static final TextPattern UP = TextPattern.anchored("chat.items.pet_level_up", " leveled up to level ",
            "Your (?<pet>.+?)(?: ✦)? leveled up to level (?<level>[1-9]\\d{0,2})!",
            "Your Squid leveled up to level 19!", "Your Rose Dragon leveled up to level 100!",
            "Your Ender Dragon leveled up to level 81!");
    static final List<TextPattern> ALL = List.of(UP);
}
