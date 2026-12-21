package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SuperpairsPatterns {
    /** Source: SkyHanni ExperimentationTableApi.kt (inventory.experiment.current-type-and-tier), Skyblocker SuperpairsSolver.java; OBSERVED */
    static final TextPattern TITLE = TextPattern.anchored("menu.experiment.superpairs", "Superpairs (",
            "Superpairs \\((?<tier>\\w+)\\)", "Superpairs (Metaphysical)", "Superpairs (Beginner)",
            "Superpairs (High)", "Superpairs (Grand)", "Superpairs (Supreme)", "Superpairs (Transcendent)");

    /** Source: SkyHanni ExperimentationTableApi.kt (inventory.experiment-over); OBSERVED */
    static final TextPattern OVER = TextPattern.of("menu.experiment.over", "Experiment [oO]ver|Superpairs Rewards",
            "Experiment Over", "Experiment over", "Superpairs Rewards");

    /** Source: SkyHanni ExperimentationSuperpairApi.kt (superpairs.unknown-click), Skyblocker SuperpairsSolver.java; OBSERVED */
    static final TextPattern HIDDEN = TextPattern.of("menu.experiment.card_hidden",
            "(?:[?]|Click (?:any|a second) button|Next button is instantly rewarded)!?",
            "?", "Click any button!", "Click a second button!", "Next button is instantly rewarded!");

    /** Source: Skyblocker SuperpairsSolver.java, SkyHanni ExperimentationSuperpairApi.kt (superpairs.unknown-click); OBSERVED */
    static final TextPattern SECOND = TextPattern.of("menu.experiment.second_click",
            "Click a second button!?", "Click a second button!");

    /** Source: SkyHanni ExperimentationSuperpairApi.kt (superpairs.unknown-click); OBSERVED */
    static final TextPattern INSTANT = TextPattern.of("menu.experiment.instant_find",
            "Next button is instantly rewarded!?", "Next button is instantly rewarded!");

    /** Source: SkyHanni ExperimentationSuperpairApi.kt (clicks); OBSERVED */
    static final TextPattern CLICKS = TextPattern.anchored("menu.experiment.clicks", "Remaining Clicks",
            "Remaining Clicks: (?<clicks>[0-9]+)", "Remaining Clicks: 22", "Remaining Clicks: 0");

    /** Source: SkyHanni ExperimentationSuperpairApi.kt (powerups.lore, same expression, so "Powerups" counts too); OBSERVED */
    static final TextPattern POWERUP = TextPattern.of("menu.experiment.powerup",
            "(?i).*powerup.*", "Superpairs Powerup");

    /** Source: SkyHanni ExperimentationTableApi.kt (book, inventory.experiment-over.rewards); OBSERVED */
    static final TextPattern BOOK = TextPattern.of("menu.experiment.book_enchant",
            "(?<enchant>[A-Za-z][A-Za-z '-]* [IVXLCDM]+)", "Smite VII", "Growth VI", "Blast Protection VI");

    /** Source: SkyHanni ExperimentationTableApi.kt (inventory.experiment-over.rewards), ExperimentationSuperpairApi.kt; OBSERVED */
    static final TextPattern PET = TextPattern.of("menu.experiment.pet",
            "\\[Lvl [0-9]+] (?<pet>.+)", "[Lvl 1] Guardian");

    static final List<TextPattern> ALL = List.of(TITLE, OVER, HIDDEN, SECOND, INSTANT, CLICKS, POWERUP, BOOK, PET);

    private SuperpairsPatterns() {}
}
