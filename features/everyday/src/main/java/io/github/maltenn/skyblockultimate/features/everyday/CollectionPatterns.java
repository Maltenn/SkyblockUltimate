package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;

/** Menu titles the collection log reads to credit reward-chest loot (docs/collection-log.md). */
final class CollectionPatterns {
    /**
     * A dungeon or Kuudra reward chest, opened at the end of a run or from Croesus. Source: SkyHanni
     * InstanceChestAPI.kt (CroesusChestType, getByInventoryName strips " Chest Chest" and " Chest";
     * kuudrachest REGEX-TEST "Paid Chest", "Free Chest"; KuudraApi.kt kuudrachest REGEX-TEST "Paid Chest Chest",
     * "Free Chest Chest"); OBSERVED
     */
    static final TextPattern REWARD_CHEST = TextPattern.of("menu.collection.reward_chest",
            "(?<chest>Wood|Gold|Diamond|Emerald|Obsidian|Bedrock|Free|Paid)(?: Chest){0,2}",
            "Paid Chest", "Paid", "Free Chest", "Free", "Wood Chest", "Bedrock Chest", "Obsidian", "Emerald Chest Chest",
            "Paid Chest Chest", "Free Chest Chest");
    /** A Croesus run page, which names the floor or tier. Source: SkyHanni InstanceChestAPI.kt runname REGEX-TEST; OBSERVED */
    static final TextPattern RUN_PAGE = TextPattern.of("menu.collection.run_page",
            "(?<master>Master (?:Mode )?)?(?:The )?Catacombs - (?:Floor (?<floor>[IVX]+)|(?<entrance>Entrance))"
                    + "|Kuudra - (?<tier>Basic|Hot|Burning|Fiery|Infernal)(?: Tier)?",
            "Master Catacombs - Floor II", "Catacombs - Floor V", "Kuudra - Infernal");
    static final List<TextPattern> ALL = List.of(REWARD_CHEST, RUN_PAGE);

    private static final List<String> ROMAN = List.of("I", "II", "III", "IV", "V", "VI", "VII");
    private static final List<String> TIERS = List.of("Basic", "Hot", "Burning", "Fiery", "Infernal");

    private CollectionPatterns() {}

    static boolean rewardChest(String title) {
        return REWARD_CHEST.compiled().matcher(title.strip()).matches();
    }

    /** {@code F7}, {@code M2}, {@code E} or {@code K5} for a Croesus run page title. */
    static Optional<String> runPage(String title) {
        var m = RUN_PAGE.compiled().matcher(title.strip());
        if (!m.matches()) return Optional.empty();
        if (m.group("tier") != null) return Optional.of("K" + (TIERS.indexOf(m.group("tier")) + 1));
        if (m.group("entrance") != null) return Optional.of("E");
        int floor = ROMAN.indexOf(m.group("floor")) + 1;
        if (floor == 0) return Optional.empty();
        return Optional.of((m.group("master") != null ? "M" : "F") + floor);
    }
}
