package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Skyblocker and SkyHanni also read the shared Chronomatron WATCH and TIMER texts here. */
final class UltraPatterns {
    /** Source: Skyblocker UltrasequencerSolver.java and SkyHanni ExperimentsAddonsHelper.kt, OBSERVED (12 ours). */
    static final TextPattern NUMBER = TextPattern.of("menu.experiment.ultra_number",
            "(?<number>[1-9][0-9]?)", "1", "12");
    /** Source: SkyHanni ExperimentationTableApi.kt inventories, OBSERVED ending, full example ours. */
    static final TextPattern STAKES = TextPattern.of("menu.experiment.ultra_stakes",
            "Ultrasequencer ?➜ Stakes", "Ultrasequencer ➜ Stakes");
    /** Source: SkyHanni SuperpairsClicksAlert.kt, OBSERVED forms, numbers ours. */
    static final TextPattern GOAL = TextPattern.of("menu.experiment.series_goal",
            "(?:Series|Chain) of (?<chain>[0-9]+):", "Series of 9:", "Chain of 9:");

    static final List<TextPattern> ALL = List.of(NUMBER, STAKES, GOAL);

    private UltraPatterns() {}
}
