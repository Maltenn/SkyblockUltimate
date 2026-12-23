package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class DicePatterns {
    /**
     * Source: SkyHanni ItemAddManager.kt data.itemmanager.diceroll (the bonus tail) and Feesh
     * ArchfiendDiceProfitTracker.kt (the start of the line, up to 7); OBSERVED. What follows a 7 is not known.
     */
    static final TextPattern ROLL = TextPattern.anchored("chat.archfiend_dice.roll", "Archfiend Dice rolled a",
            "^ *Your (?<high>High Class )?Archfiend Dice rolled a (?<number>[1-7])!(?: .*)?$",
            "Your Archfiend Dice rolled a 3! Bonus: -30❤", "Your High Class Archfiend Dice rolled a 6! Bonus: +300❤",
            "Your Archfiend Dice rolled a 7!");

    /** Source: item list of Skysoft items.json (ARCHFIEND_DICE, HIGH_CLASS_ARCHFIEND_DICE); OBSERVED */
    static final TextPattern COST = TextPattern.of("item.archfiend_dice.cost",
            "^ *Costs (?<coins>[0-9][0-9,.]*[kMB]?) coins to roll\\b.*$",
            "Costs 666.7k coins to roll between 1-6.", "Costs 6.7M coins to roll between 1-6.");

    /** Source: item list of Skysoft items.json (ARCHFIEND_DICE, HIGH_CLASS_ARCHFIEND_DICE); OBSERVED */
    static final TextPattern PAYOUT = TextPattern.of("item.archfiend_dice.payout",
            "^ *If you roll a 6, earn (?<coins>[0-9][0-9,.]*[kMB]?) coins\\b.*$",
            "If you roll a 6, earn 15M coins but lose this dice.", "If you roll a 6, earn 100M coins but lose this dice.");

    private DicePatterns() {}
}
