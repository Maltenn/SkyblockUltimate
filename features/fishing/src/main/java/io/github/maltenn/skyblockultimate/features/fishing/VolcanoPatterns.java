package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class VolcanoPatterns {
    private VolcanoPatterns() {}

    // The header shape is observed. Both example status words are ours.
    /** Source: SkyHanni TabWidget.kt VOLCANO, VolcanoExplosivityDisplay.kt; OBSERVED */
    static final TextPattern HEADER = TextPattern.of("tab.fishing.volcano",
            "Volcano:\\h*(?<status>\\S.*)", "Volcano: INACTIVE", "Volcano: ACTIVE");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern ERUPTING = TextPattern.of("tab.fishing.volcano_erupting",
            "(?i).*\\berupt.*", "ERUPTING", "Eruption");
}
