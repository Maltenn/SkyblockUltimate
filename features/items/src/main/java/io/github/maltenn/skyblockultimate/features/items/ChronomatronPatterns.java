package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ChronomatronPatterns {
    /** Source: Skyblocker ChronomatronSolver.java and SkyHanni ExperimentsAddonsHelper.kt; OBSERVED */
    static final TextPattern WATCH = TextPattern.of("menu.experiment.chrono_watch",
            "Remember the pattern!", "Remember the pattern!");
    /** Source: SkyHanni ExperimentsAddonsHelper.kt and Skyblocker ChronomatronSolver.java; OBSERVED */
    static final TextPattern TIMER = TextPattern.of("menu.experiment.chrono_timer",
            "Timer: (?<seconds>[0-9]+)s", "Timer: 3s", "Timer: 10s");
    /** Source: SkyHanni ExperimentsAddonsHelper.kt; OBSERVED */
    static final TextPattern ROUND = TextPattern.of("menu.experiment.chrono_round",
            "Round: (?<round>[0-9]+)", "Round: 1", "Round: 2");
    /** Source: SkyHanni SuperpairsClicksAlert.kt; OBSERVED suffix only, full example ours. */
    static final TextPattern STAKES = TextPattern.of("menu.experiment.stakes_menu",
            ".*Stakes", "Chronomatron ➜ Stakes");
    /** Source: SkyHanni SuperpairsClicksAlert.kt; OBSERVED Chain form, number ours. */
    static final TextPattern CHAIN = TextPattern.of("menu.experiment.chain_goal",
            "Chain of (?<chain>[0-9]+):", "Chain of 9:");

    static final List<TextPattern> ALL = List.of(WATCH, TIMER, ROUND, STAKES, CHAIN);

    private ChronomatronPatterns() {}
}
