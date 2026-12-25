package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/**
 * Lore of the menus that show what a profile did before: SkyBlock XP tasks, Fast Travel, Crafted Minions and
 * Boss Collections. Lines are clean and stripped. Examples come from testkit's live recordings of 2026-12-14
 * unless a source is named.
 */
@Experimental
public final class ProgressPatterns {
    private ProgressPatterns() {}

    private static final String N = "\\d{1,3}(?:,\\d{3})+|\\d+";

    /** A task in the list on a category button. Its bar is the next line, when bars are shown. */
    public static final TextPattern HEAD = TextPattern.of("lore.progress.task",
            "▶ (?<task>.+)", "▶ Skill Level Up", "▶ Commission Milestones", "▶ Anita's Shop Upgrades");
    public static final TextPattern BAR = TextPattern.of("lore.progress.task_xp",
            "(?<xp>" + N + ")/(?<max>" + N + ") XP", "7,580/8,710 XP", "0/49 XP", "255/255 XP");
    /** Heads a task's own bar. A category says "Progress to Complete Category" instead. */
    public static final TextPattern TOTAL = TextPattern.of("lore.progress.task_total",
            "Total Progress: (?<percent>\\d{1,3}(?:\\.\\d+)?)%",
            "Total Progress: 87%", "Total Progress: 56.2%", "Total Progress: 100%");
    /** Tasks without a maximum, such as Pet Score. */
    public static final TextPattern GAINED = TextPattern.of("lore.progress.task_gained",
            "XP Gained from Task: (?<xp>" + N + ") XP", "XP Gained from Task: 1,294 XP", "XP Gained from Task: 990 XP");
    public static final TextPattern COUNT = TextPattern.of("lore.progress.task_count",
            "(?<count>\\d+) Tasks?", "27 Tasks", "6 Tasks");
    public static final TextPattern STEP = TextPattern.of("lore.progress.task_step",
            "(?<mark>[✔✖]) (?<step>.+?)(?: \\((?<count>\\d+)/(?<total>\\d+)\\))?",
            "✔ Defeat Revenant Horror (5/5)", "✖ Defeat Sven Packmaster (4/5)", "✔ Complete The Catacombs (8/8)",
            "✔ Slay Superior Dragon", "✖ Defeat Kuudra Fiery Tier", "✔ SkyBlock Hub - Museum");
    public static final TextPattern DONE = TextPattern.of("lore.progress.task_done",
            "You have completed this task!", "You have completed this task!");
    /** Source: SkyHanni SkyblockGuideHighlightFeature.kt; OBSERVED */
    public static final TextPattern ONCE = TextPattern.of("lore.progress.task_open",
            "This task can only be completed once!", "This task can only be completed once!");

    public static final TextPattern WARP = TextPattern.of("lore.progress.warp",
            "/warp (?<warp>[a-z_]+)", "/warp dungeon_hub", "/warp home", "/warp wizard_tower");
    public static final TextPattern WARP_OPEN = TextPattern.of("lore.progress.warp_open",
            "(?:Right-)?Click to warp!|You are here!", "Click to warp!", "Right-Click to warp!", "You are here!");
    public static final TextPattern WARP_LOCKED = TextPattern.of("lore.progress.warp_locked",
            "Warp not unlocked!", "Warp not unlocked!");

    public static final TextPattern CRAFTED = TextPattern.of("lore.progress.crafted_minions",
            "Crafted minions: (?<crafted>" + N + ")/(?<all>" + N + ")", "Crafted minions: 668/798");
    public static final TextPattern MINION_LIMIT = TextPattern.of("lore.progress.minion_limit",
            "Minion limit: (?<limit>\\d+)/(?<max>\\d+)", "Minion limit: 31/33");

    public static final TextPattern BOSS_NEXT = TextPattern.of("lore.progress.boss_next",
            "Progress to (?<boss>.+?) (?<tier>[IVX]+): \\d{1,3}(?:\\.\\d+)?%",
            "Progress to Bonzo I: 88%", "Progress to The Professor I: 72%", "Progress to Kuudra II: 14%");
    /** The line under it: kills, then the goal, which can be short ({@code 22/1k}). */
    public static final TextPattern BOSS_BAR = TextPattern.of("lore.progress.boss_bar",
            "(?<kills>" + N + ")/(?:" + N + "|\\d+(?:\\.\\d+)?[kM])", "22/25", "14/100", "22/1k");
    /** Source: SkyHanni SkyblockGuideHighlightFeature.kt; OBSERVED (its line starts so, the rest is not proven) */
    public static final TextPattern BOSS_NONE = TextPattern.of("lore.progress.boss_none",
            "Kill this boss once to view collection.*", "Kill this boss once to view collection");

    /** Seen in the live recordings. */
    public static final List<TextPattern> RECORDED = List.of(HEAD, BAR, TOTAL, GAINED, COUNT, STEP, DONE, WARP,
            WARP_OPEN, WARP_LOCKED, CRAFTED, MINION_LIMIT, BOSS_NEXT, BOSS_BAR);
}
