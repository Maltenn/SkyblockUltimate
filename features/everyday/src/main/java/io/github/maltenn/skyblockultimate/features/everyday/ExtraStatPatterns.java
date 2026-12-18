package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class ExtraStatPatterns {
    private ExtraStatPatterns() {}

    /**
     * Source: Skyblocker DungeonsTabPlaceholder.java, SkyHanni SkyblockStat.kt (stats.tablist.no-color.speed); OBSERVED
     * The second and third examples are synthetic variants of SkyHanni's shape.
     */
    static final TextPattern SPEED = TextPattern.of("tab.everyday.speed",
            "\\s*Speed:\\s*[✦\\x{e022}]?\\s*(?<value>[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\s.*)?",
            " Speed: ✦319", "Speed: \uE022400", "Speed: 1,000");
}
