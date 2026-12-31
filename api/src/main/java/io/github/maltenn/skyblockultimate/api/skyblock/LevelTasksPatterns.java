package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** The SkyBlock XP task menus. Source of all: recording 2026-12-14; VERIFIED. */
@Experimental
public final class LevelTasksPatterns {
    private static final String XP = " *(?<have>[0-9][0-9,]*)/(?<need>[0-9][0-9,]*) XP";

    private LevelTasksPatterns() {}

    public static final TextPattern TITLE = TextPattern.of("menu.everyday.level_tasks",
            "Ways to Level Up|Tasks ➜ .+|Skill Related Tasks",
            "Ways to Level Up", "Tasks ➜ Core", "Tasks ➜ Consumables", "Skill Related Tasks", "Tasks ➜ Essence Shop");
    public static final TextPattern TASK = TextPattern.of("lore.everyday.level_task", "▶ (?<task>\\S.*)",
            "▶ Skill Level Up", "▶ Jacob's Farming Contest");
    public static final TextPattern COUNT = TextPattern.of("lore.everyday.level_task_xp", XP,
            "                          7,580/8,710 XP", "                          0/100 XP");
    public static final TextPattern CATEGORY = TextPattern.of("lore.everyday.level_category",
            "Progress to Complete Category: [0-9]+(?:\\.[0-9]+)?%",
            "Progress to Complete Category: 76.7%", "Progress to Complete Category: 51%");

    public static final TextPattern FOODS = TextPattern.of("menu.everyday.food_tasks",
            "Tasks ➜ Consumables", "Tasks ➜ Consumables");
    public static final TextPattern SUMMARY = TextPattern.of("menu.everyday.food_summary",
            "Consumables Tasks", "Consumables Tasks");
    public static final TextPattern GAIN = TextPattern.of("lore.everyday.food_xp",
            "Gain \\+(?<gain>[1-9][0-9,]*) XP(?: .*)?",
            "Gain +10 XP by eating a Reaper", "Gain +5 XP by drinking a Metaphysical",
            "Gain +5 XP for consuming Moby-Duck:", "Gain +5 XP per Brain Food consumed.",
            "Gain +2 XP for consuming the Very");
    public static final TextPattern NEXT = TextPattern.of("menu.everyday.food_next",
            "Next Page", "Next Page");

    public static final List<TextPattern> ALL = List.of(TITLE, TASK, COUNT, CATEGORY, FOODS, SUMMARY, GAIN, NEXT);
}
