package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class TemplePatterns {
    /** Source: Skyblocker Area.java, Skysoft SkyBlockLocationCatalog.kt; OBSERVED */
    static final TextPattern AREA = TextPattern.of("sidebar.foraging.desert_temple",
            "(?<area>Desert Temple|Torrhus Springs)", "Desert Temple", "Torrhus Springs");

    private TemplePatterns() {}
}
