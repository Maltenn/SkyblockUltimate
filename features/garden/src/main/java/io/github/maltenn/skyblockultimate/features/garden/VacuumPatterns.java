package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class VacuumPatterns {
    /**
     * Source: SkyHanni ItemDisplayOverlayFeatures.kt (vacuum), CurrencyApi.kt (pests.amount), SBU raw recording 2026-12-14_09-51-05 (not committed)
     * ("Vacuum Bag: 205 \uE07F Pests"); VERIFIED. Held items keep the icon; cleaned menu lore leaves two spaces.
     */
    static final TextPattern BAG = TextPattern.anchored("garden.vacuum_bag", "Vacuum Bag:",
            "Vacuum Bag: (?<pests>\\d{1,3}(?:,\\d{3})+|\\d+) +(?:[\uE018\uE07F] +)?Pests?",
            "Vacuum Bag: 1 Pest", "Vacuum Bag: 444 Pests", "Vacuum Bag: 1,652 Pests",
            "Vacuum Bag: 2,161 \uE018 Pests", "Vacuum Bag: 2,161 \uE07F Pests", "Vacuum Bag: 205 \uE07F Pests",
            "Vacuum Bag: 205  Pests");

    /** Source: SkyHanni FarmingFortuneDisplay.kt (pestfortunebuff-no-color), SBU raw recording 2026-12-14_09-51-05 (not committed) ("INACTIVE"); OBSERVED */
    static final TextPattern BONUS = TextPattern.of("tab.garden.pest_bonus",
            "(?<inactive>INACTIVE)|\\+(?<fortune>\\d+)[\\p{S}\\p{Co}]? (?<time>(?:\\d{1,6}[dhms] ?){1,4})",
            "INACTIVE", "+200 29m", "+200 5m 2s", "+200 8s",
            "+200\uE051 29m", "+200\uE051 5m 2s", "+200\uE051 8s");

    static final List<TextPattern> ALL = List.of(BAG, BONUS);

    private VacuumPatterns() {}
}
