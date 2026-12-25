package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** The Cake Counter block on a private island, and the soul a slice of cake can hold. */
final class CakeCounterPatterns {
    static final String SOURCE = "SkyHanni CakeCounterFeatures.kt misc.cakecounter";

    static final TextPattern EATEN = TextPattern.of("name_tag.cake_counter.eaten",
            "Cakes Eaten: (?<count>[\\d,]+)", "Cakes Eaten: 9,453,416");
    static final TextPattern SOULS = TextPattern.of("name_tag.cake_counter.souls",
            "Souls Found: (?<count>[\\d,]+)", "Souls Found: 9,341");
    static final TextPattern SOUL = TextPattern.anchored("chat.cake_soul", "You found a Cake Soul",
            "You found a Cake Soul!", "You found a Cake Soul!");

    private CakeCounterPatterns() {}
}
