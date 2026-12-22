package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ParkQuestPatterns {
    /** Source: SkyHanni ForagingTutorialQuest.kt onChat; OBSERVED */
    static final TextPattern GATE_CHAT = TextPattern.anchored("foraging.quest.gate_chat", "You must complete the ",
            "You must complete the (?<quest>.+?) Quest to use this!",
            "You must complete the Into the Woods Quest to use this!",
            "You must complete the A Helping Hand Quest to use this!",
            "You must complete the The Rebuild Quest to use this!");
    /** Source: SkyHanni ForagingTutorialQuest.kt onPlayerSpawn; OBSERVED */
    static final TextPattern GATE_TAG = TextPattern.anchored("foraging.quest.gate_tag", "Requires ",
            "\\s*Requires (?<quest>.+?) Quest\\s*", "Requires Foraging Tutorial Quest",
            "Requires Into the Woods Quest", "Requires The Campfire Cult Quest");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern TASK_DONE = TextPattern.anchored("foraging.quest.task_done", "✔",
            "\\s*✔\\s+(?<quest>.+?)\\s*", " ✔ Into the Woods", " ✔ A Helping Hand", " ✔ The Rebuild");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern TASK_OPEN = TextPattern.anchored("foraging.quest.task_open", "✖",
            "\\s*✖\\s+(?<quest>.+?)\\s*", " ✖ Into the Woods");
    /** Source: SkyHanni ScoreboardPattern.kt thirdobjectiveline; OBSERVED */
    static final TextPattern PROGRESS = TextPattern.of("foraging.quest.objective_progress",
            "\\s*\\((?<have>[0-9][0-9,.]*[kKmM]?)/(?<need>[0-9][0-9,.]*[kKmM]?)\\)\\s*",
            "(1/100)", "  (41/64)", "(1,024/2k)");

    static final List<TextPattern> ALL = List.of(GATE_CHAT, GATE_TAG, TASK_DONE, TASK_OPEN, PROGRESS);

    private ParkQuestPatterns() {}
}
