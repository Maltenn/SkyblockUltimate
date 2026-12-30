package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Text of the menus Chapters and Quest Log. Lore is clean; examples come from the live recording of 2026-12-14 unless a source is named. */
@Experimental
public final class QuestPatterns {
    private QuestPatterns() {}

    /** {@code /chapters}: one head for each set. VERIFIED */
    public static final TextPattern CHAPTERS = TextPattern.of("menu.world.chapters", "Chapters", "Chapters");
    /** {@code /quests}. VERIFIED */
    public static final TextPattern QUEST_LOG = TextPattern.of("menu.world.quest_log", "Quest Log", "Quest Log");
    /** Source: the button's name in the live recording; the page itself has no reference; UNVERIFIED */
    public static final TextPattern COMPLETED = TextPattern.of("menu.world.quests_completed",
            "(?:.+ ➜ )?Completed Quests|(?:\\(\\d+/\\d+\\) )?Completed Quests(?: \\(\\d+/\\d+\\))?",
            "Completed Quests", "Quest Log ➜ Completed Quests", "(1/2) Completed Quests");
    /** A chapter on the menu of its island. VERIFIED */
    public static final TextPattern CHAPTER = TextPattern.of("menu.world.chapter",
            "Chapter (?<number>[IVX]+)", "Chapter I", "Chapter IV", "Chapter VII");
    /** Under "Total Progress" and "Chapter IV Progress". VERIFIED */
    public static final TextPattern COUNT = TextPattern.of("lore.world.chapter_count",
            "\\s*(?<done>\\d{1,3})/(?<total>\\d{1,3})\\s*", "28/38", "5/6", "   0/3");
    /** A set the player has not begun has this instead of a count. VERIFIED */
    public static final TextPattern NOT_BEGUN = TextPattern.of("lore.world.chapters_closed",
            "Talk to (?:the )?(?<npc>.+?) in the.*", "Talk to Golemsmith Gabriel in the", "Talk to the Lift Operator in the Deep",
            "Talk to Fisherman Gerald in the");
    /** A step of a quest; what comes after the open one is not listed. VERIFIED */
    public static final TextPattern STEP = TextPattern.of("lore.world.quest_step",
            "\\s*(?<mark>[✔✖])\\s+(?<step>\\S.*?)\\s*", " ✔ Talk to Shaggy.", " ✖ Kill an Arachne's Keeper.",
            " ✖ Races Completed: 12/96", " ✖ Search for the Hidden Relics. (11/28)", " ✔ Collect Dark Oak Logs. (0/512)");
    /** The rest of a step that did not fit in one line. VERIFIED */
    public static final TextPattern MORE = TextPattern.of("lore.world.quest_step_more",
            "\\s{3,}(?<more>[^\\s✔✖].*?)\\s*", "     Talisman.", "     Adventurer.");
    /** VERIFIED */
    public static final TextPattern STARTED = TextPattern.of("lore.world.quest_started", "Started:", "Started:");
    /** Chat after a step. Only the text under the mouse names the quest. Source: live recording of 2026-12-30. VERIFIED */
    public static final TextPattern OBJECTIVE_DONE = TextPattern.of("chat.world.quest_objective_done",
            "\\s*OBJECTIVE COMPLETE\\s*", "  OBJECTIVE COMPLETE");
    /** First line under the mouse; the steps follow as in the Quest Log. Source: live recording of 2026-12-30. VERIFIED */
    public static final TextPattern OBJECTIVE_QUEST = TextPattern.of("chat.world.quest_objective_name",
            "\\s*Quest: (?<quest>\\S.*?)\\s*", "Quest: Smeltin' Time");
    /**
     * A task on the page of one chapter that is done. Source: a video of the release day shows CLAIMED (no reference for the
     * others, which are the game's usual words for it); UNVERIFIED
     */
    public static final TextPattern TASK_DONE = TextPattern.of("lore.world.chapter_task_done",
            "\\s*(?:✔.*|(?:.*\\s)?(?:CLAIMED|COMPLETED?)!?|Click to claim.*|You have completed this task!)\\s*",
            "CLAIMED", "COMPLETE", "COMPLETED!", "✔ Completed", "Click to claim!", "You have completed this task!");

    public static final List<TextPattern> ALL = List.of(CHAPTERS, QUEST_LOG, COMPLETED, CHAPTER, COUNT, NOT_BEGUN, STEP, MORE, STARTED,
            OBJECTIVE_DONE, OBJECTIVE_QUEST, TASK_DONE);
}
