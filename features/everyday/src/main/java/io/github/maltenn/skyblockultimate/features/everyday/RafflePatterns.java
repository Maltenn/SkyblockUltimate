package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class RafflePatterns {
    /** Source: Skyblocker RaffleTaskHighlight.java, SkyHanni SkyblockGuideHighlightFeature.kt century.inventory; OBSERVED */
    static final TextPattern TASKS_TITLE = TextPattern.of("menu.raffle.tasks_title", "Raffle Tasks", "Raffle Tasks");
    /** Source: Skyblocker RaffleRewardHighlight.java; OBSERVED */
    static final TextPattern PREVIOUS_TITLE = TextPattern.of("menu.raffle.previous_title", "Previous Raffles",
            "Previous Raffles");
    /** Source: Skyblocker RaffleTaskHighlight.java, SkyHanni SkyblockGuideHighlightFeature.kt century.condition; OBSERVED */
    static final TextPattern TASK_STATE = TextPattern.of("lore.raffle.task_state",
            "^ *(?<state>COMPLETE|INCOMPLETE) *$", "COMPLETE", "INCOMPLETE");
    /** Source: Skyblocker RaffleRewardHighlight.java; OBSERVED */
    static final TextPattern PRIZE_CLAIMED = TextPattern.of("lore.raffle.prize_claimed",
            "^ *(?:You claimed your prize!|You've claimed this raffle!) *$",
            "You claimed your prize!", "You've claimed this raffle!");
    /** Source: Skyblocker RaffleRewardHighlight.java; OBSERVED */
    static final TextPattern PRIZE_WAITING = TextPattern.of("lore.raffle.prize_waiting",
            "^ *Click to reveal your prize! *$", "Click to reveal your prize!");

    static final List<TextPattern> ALL = List.of(TASKS_TITLE, PREVIOUS_TITLE, TASK_STATE, PRIZE_CLAIMED, PRIZE_WAITING);

    private RafflePatterns() {}
}
