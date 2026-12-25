package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Menu lore arrives without colour codes and stat symbols. Goal texts are joined to one line first. */
final class BingoPatterns {
    /** Source: SkyHanni BingoCardReader.kt, BingoCardTips.kt bingo.card.tips.new.card; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.bingo.title", "(?:\\(\\d+/\\d+\\) )?Bingo Card", "Bingo Card");
    /** Source: SkyHanni BingoCardReader.kt (goalType, by the end of the line); OBSERVED */
    static final TextPattern TYPE = TextPattern.of("lore.bingo.type", ".*(?<type>Personal|Community) Goal",
            "Personal Goal", "Community Goal");
    /** Source: SkyHanni BingoCardReader.kt (anywhere in the line), ItemDisplayOverlayFeatures.kt; OBSERVED */
    static final TextPattern DONE = TextPattern.of("lore.bingo.done", ".*GOAL REACHED.*", "GOAL REACHED", "GOAL REACHED!");
    /** Source: SkyHanni BingoCardReader.kt bingo.card.percentage; OBSERVED. The reward table's "Top 1% - 5 Bingo Points" is not it. */
    static final TextPattern TOP = TextPattern.of("lore.bingo.top", " *Top (?<percent>\\d+(?:\\.\\d+)?)%", "  Top 5%", "  Top 0.8%");
    /** Source: SkyHanni BingoCardReader.kt bingo.card.hiddengoal; OBSERVED (the times are made up). A time written another way is still a secret goal. */
    static final TextPattern NEXT_HINT = TextPattern.of("lore.bingo.next_hint",
            ".*The next hint will unlock in (?:(?=\\d)(?:(?<d>\\d{1,3})d)?,? *(?:(?<h>\\d{1,2})h)?,? *(?:(?<m>\\d{1,2})m)?,? *(?:(?<s>\\d{1,2})s)?\\.?|(?<other>.+))",
            "The next hint will unlock in 3h 12m 5s", "Secret. The next hint will unlock in 1d 2h");
    /** Source: SkyHanni BingoCardReader.kt getHiddenGoalData; OBSERVED */
    static final TextPattern UNREVEALED = TextPattern.of("lore.bingo.unrevealed",
            "This goal will be revealed when it hits Tier (?<tier>[IVX]+)\\.",
            "This goal will be revealed when it hits Tier IV.");
    /** Source: SkyHanni BingoCardTips.kt bingo.card.tips.new.row.name (rows only); the others no reference; OBSERVED */
    static final TextPattern ROW = TextPattern.of("menu.bingo.row", "Row #(?<number>[1-5])", "Row #4");
    /** Source: no reference (community wiki, Bingo Card/UI); UNVERIFIED */
    static final TextPattern COLUMN = TextPattern.of("menu.bingo.column", "Column #(?<number>[1-5])", "Column #2");
    /** Source: no reference (community wiki); UNVERIFIED. "Community Diagonal" needs no personal goal. */
    static final TextPattern DIAGONAL = TextPattern.of("menu.bingo.diagonal", "Diagonal", "Diagonal");
    /** Source: no reference (community wiki); UNVERIFIED */
    static final TextPattern BONUS_OPEN = TextPattern.of("lore.bingo.bonus_open", " *INCOMPLETE *", "INCOMPLETE");
    /** Source: no reference (community wiki); UNVERIFIED */
    static final TextPattern POINTS = TextPattern.of("lore.bingo.points", " *(?<points>\\d{1,4}) Bingo Points?",
            "5 Bingo Points", "10 Bingo Points", "1 Bingo Point");
    /** Source: no reference (community wiki); UNVERIFIED */
    static final TextPattern TIER = TextPattern.of("lore.bingo.tier",
            "Progress to .+ (?<tier>[IVX]+): (?<percent>\\d+(?:\\.\\d+)?)%",
            "Progress to Goblin Slayer V: 45.2%", "Progress to Zealous I: 0%");

    /** Source: SkyHanni BingoCardReader.kt bingo.card.goalcomplete; OBSERVED */
    static final TextPattern COMPLETE = TextPattern.anchored("chat.bingo.goal_complete", "BINGO GOAL COMPLETE!",
            "BINGO GOAL COMPLETE! (?<name>.+)", "BINGO GOAL COMPLETE! A Real Head Scratcher");

    /** Source: SkyHanni BingoNextStepHelper.kt bingo.steps.skill; OBSERVED */
    static final TextPattern SKILL = TextPattern.of("lore.bingo.goal_skill",
            "Obtain level (?<level>\\d{1,2}) in the (?<skill>\\w+) Skill\\.", "Obtain level 10 in the Foraging Skill.");
    /** Source: no reference (Hypixel's public Bingo resource, December 2026); UNVERIFIED */
    static final TextPattern HEALTH = TextPattern.of("lore.bingo.goal_health",
            "Reach (?<amount>\\d+(?:,\\d+)*) (?:\\S )?Health\\.", "Reach 500 Health.");
    /** Source: no reference (community wiki); UNVERIFIED */
    static final TextPattern SOULS = TextPattern.of("lore.bingo.goal_souls",
            "Obtain (?<amount>\\d{1,3}) Fairy Souls\\.", "Obtain 50 Fairy Souls.");

    /** Source: no reference (Hypixel's public Bingo resource, December 2026); UNVERIFIED */
    static final TextPattern UNIQUE_MINIONS = TextPattern.of("lore.bingo.goal_minions",
            "Obtain (?<amount>\\d{1,3}) unique [Mm]inions\\.", "Obtain 25 unique Minions.");

    static final List<TextPattern> OBSERVED = List.of(TITLE, TYPE, DONE, TOP, NEXT_HINT, UNREVEALED, ROW, COMPLETE, SKILL);
    static final List<TextPattern> UNVERIFIED = List.of(COLUMN, DIAGONAL, BONUS_OPEN, POINTS, TIER, HEALTH, SOULS, UNIQUE_MINIONS);

    private BingoPatterns() {}
}
