package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class BroodPatterns {
    /** Source: SkyHanni SpidersDenApi.kt (combat.spidersden.broodmother); OBSERVED */
    static final TextPattern SIDEBAR = TextPattern.of("sidebar.combat.broodmother",
            "Broodmother: *(?<stage>Slain|Dormant|Soon|Awakening|Imminent|Alive)!?",
            "Broodmother: Soon", "Broodmother: Dormant", "Broodmother: Alive!",
            "Broodmother: Imminent", "Broodmother: Slain", "Broodmother: Awakening");
    static final List<TextPattern> ALL = List.of(SIDEBAR);
}
