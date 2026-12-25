package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** What a menu icon says about its own state: a switch that is on or off, a task that is done. */
@Experimental
public final class SwitchPatterns {
    private SwitchPatterns() {}

    /** Source: SkyblockTweaks MenuHighlights.java (Toggle Potion Effects); OBSERVED (other switches recorded 2026-12-14) */
    public static final TextPattern OFF = TextPattern.of("lore.items.switch_off", "Click to enable!", "Click to enable!");
    /** Source: SkyblockTweaks MenuHighlights.java (Toggle Potion Effects); OBSERVED (other switches recorded 2026-12-14) */
    public static final TextPattern ON = TextPattern.of("lore.items.switch_on", "Click to disable!", "Click to disable!");
    /** Source: SkyblockTweaks MenuHighlights.java; OBSERVED (recorded 2026-12-14) */
    public static final TextPattern DONE = TextPattern.of("lore.items.task_done",
            "(?:Total Progress|Progress to Complete Category): 100%|You have completed this task!",
            "Total Progress: 100%", "Progress to Complete Category: 100%", "You have completed this task!");
}
