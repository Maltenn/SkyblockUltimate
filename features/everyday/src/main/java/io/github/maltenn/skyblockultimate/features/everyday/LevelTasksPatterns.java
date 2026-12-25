package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** The SkyBlock XP task menus. Source of all: recording 2026-12-14; VERIFIED. */
final class LevelTasksPatterns {
    private static final String XP = " *(?<have>[0-9][0-9,]*)/(?<need>[0-9][0-9,]*) XP";

    private LevelTasksPatterns() {}

    static final TextPattern TITLE = TextPattern.of("menu.everyday.level_tasks",
            "Ways to Level Up|Tasks ➜ .+|Skill Related Tasks",
            "Ways to Level Up", "Tasks ➜ Core", "Skill Related Tasks", "Tasks ➜ Essence Shop");
    static final TextPattern TASK = TextPattern.of("lore.everyday.level_task", "▶ (?<task>\\S.*)",
            "▶ Skill Level Up", "▶ Jacob's Farming Contest");
    static final TextPattern COUNT = TextPattern.of("lore.everyday.level_task_xp", XP,
            "                          7,580/8,710 XP", "                          0/100 XP");
    static final TextPattern CATEGORY = TextPattern.of("lore.everyday.level_category",
            "Progress to Complete Category: [0-9]+(?:\\.[0-9]+)?%",
            "Progress to Complete Category: 76.7%", "Progress to Complete Category: 51%");

    static final List<TextPattern> ALL = List.of(TITLE, TASK, COUNT, CATEGORY);
}
