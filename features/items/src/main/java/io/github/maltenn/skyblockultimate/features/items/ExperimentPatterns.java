package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ExperimentPatterns {
    /** Source: SkyHanni ExperimentationTableApi.kt (inventories); OBSERVED */
    static final TextPattern TABLE = TextPattern.of("menu.experiment.table",
            "Experimentation Table",
            "Experimentation Table");

    /** Source: SkyHanni ExperimentationTableApi.kt (current-type-and-tier), Skyblocker ChronomatronSolver.java / UltrasequencerSolver.java (High example ours); OBSERVED */
    static final TextPattern ADDON = TextPattern.of("menu.experiment.addon",
            "(?<task>Chronomatron|Ultrasequencer) \\((?<tier>\\w+)\\)",
            "Chronomatron (Metaphysical)", "Ultrasequencer (Metaphysical)",
            "Chronomatron (High)");

    /** Source: SkyHanni ExperimentationTableApi.kt (inventory.bottles-of-enchanting); OBSERVED */
    static final TextPattern BOTTLES = TextPattern.of("menu.experiment.bottles",
            "Bottles of Enchanting",
            "Bottles of Enchanting");

    /** Source: SkyHanni ExperimentationTableApi.kt (task type from over item name); OBSERVED */
    static final TextPattern OVER_TASK = TextPattern.of("menu.experiment.over_task",
            "(?<task>Superpairs|Chronomatron|Ultrasequencer)",
            "Superpairs", "Chronomatron", "Ultrasequencer");

    /** Source: SkyHanni ExperimentationTableApi.kt (inventory.experiment-over.stakes, Supreme example ours); OBSERVED */
    static final TextPattern STAKES = TextPattern.of("menu.experiment.stakes",
            "Stakes: (?<tier>\\w+)",
            "Stakes: Metaphysical", "Stakes: Supreme");

    /** Source: SkyHanni ExperimentationTableApi.kt (rewards-start); OBSERVED */
    static final TextPattern REWARDS_START = TextPattern.of("menu.experiment.rewards_start",
            "Rewards:",
            "Rewards:");

    /** Source: SkyHanni ExperimentationTableApi.kt (rewards-end); OBSERVED */
    static final TextPattern REWARDS_END = TextPattern.of("menu.experiment.rewards_end",
            "Click to claim rewards!",
            "Click to claim rewards!");

    /** Source: SkyHanni ExperimentationTableApi.kt (inventory.experiment-over.rewards); OBSERVED */
    static final TextPattern REWARD = TextPattern.of("menu.experiment.reward",
            "\\s*\\+ ?(?:\\[Lvl \\d{1,3}] )?(?<reward>.+?)(?: \\((?<source>Stakes|Pairs)\\))?\\s*",
            " +300,000 Enchanting Exp (Stakes)", " +151,000 Enchanting Exp (Pairs)",
            " +172,000 Enchanting Exp (Pairs)", " + [Lvl 1] Guardian", " + Growth VI",
            " + Titanic Experience Bottle", " + Grand Experience Bottle",
            " + Blast Protection VI");

    /** Source: SkyHanni ExperimentationTableApi.kt (skips rewards ending "Superpairs clicks", suffix only, example ours); OBSERVED */
    static final TextPattern BONUS_CLICKS = TextPattern.of("menu.experiment.bonus_clicks",
            ".*\\bSuperpairs [Cc]licks",
            "+3 Superpairs clicks");

    /** Source: SkyHanni ExperimentationTableApi.kt (ultrarare, obfuscated XX survive colour removal); OBSERVED */
    static final TextPattern ULTRA_RARE = TextPattern.of("menu.experiment.ultra_rare",
            "(?:\\S{1,4} )?ULTRA-RARE BOOK!(?: \\S{1,4})?",
            "XX ULTRA-RARE BOOK! XX", "ULTRA-RARE BOOK!");

    /** Source: SkyHanni ExperimentationTableApi.kt (exp), ExperimentationXPOverlay.kt (enchantingxp); OBSERVED */
    static final TextPattern ENCHANTING_XP = TextPattern.of("text.experiment.enchanting_xp",
            "(?<amount>(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?)(?<unit>[kMB]?) Enchanting Exp",
            "131k Enchanting Exp", "42,000 Enchanting Exp", "300,000 Enchanting Exp",
            "151,000 Enchanting Exp", "6.5k Enchanting Exp", "5.5k Enchanting Exp",
            "31k Enchanting Exp", "41k Enchanting Exp", "137k Enchanting Exp", "3.5k Enchanting Exp");

    /** Source: SkyHanni ExperimentationTableApi.kt (chat.xpbottle); OBSERVED */
    static final TextPattern BOTTLE = TextPattern.of("text.experiment.bottle",
            "(?<size>Colossal |Titanic |Grand )?Experience Bottle",
            "Titanic Experience Bottle", "Grand Experience Bottle", "Experience Bottle",
            "Colossal Experience Bottle");

    /** Source: SkyHanni ExperimentationTableApi.kt (claim), CompactExperimentRewards.kt (message); OBSERVED */
    static final TextPattern CLAIMED = TextPattern.anchored("chat.experiment.claimed", "You claimed the ",
            "\\s*You claimed the (?<task>Superpairs|Chronomatron|Ultrasequencer) rewards!\\s*",
            "You claimed the Superpairs rewards!", "You claimed the Ultrasequencer rewards!");

    /** Source: SkyHanni ExperimentationTableApi.kt (drop), CompactExperimentRewards.kt (drop); OBSERVED */
    static final TextPattern DROP = TextPattern.anchored("chat.experiment.drop", "+",
            "\\s?\\+ ?(?:\\[Lvl \\d{1,3}] )?(?<reward>\\S.*?)\\s*",
            " +Metaphysical Serum", " +149k Enchanting Exp", " +600k Enchanting Exp",
            " +27k Enchanting Exp", " +400k Enchanting Exp", " +132k Enchanting Exp",
            " +143k Enchanting Exp", " +Thunderlord V", " +Grand Experience Bottle",
            " +Caster V", "+[Lvl 1] Guardian");

    /** Source: SkyHanni ExperimentationTableApi.kt (renew); OBSERVED */
    static final TextPattern BONUS_CHARGE = TextPattern.anchored("chat.experiment.bonus_charge", "You bought a bonus charge",
            "\\s*(?:☕ )?You bought a bonus charge for the Experimentation Table! \\((?<charge>[1-3])/3\\)\\s*",
            "☕ You bought a bonus charge for the Experimentation Table! (1/3)",
            "☕ You bought a bonus charge for the Experimentation Table! (3/3)");

    static final List<TextPattern> ALL = List.of(TABLE, ADDON, BOTTLES, OVER_TASK, STAKES, REWARDS_START,
            REWARDS_END, REWARD, BONUS_CLICKS, ULTRA_RARE, ENCHANTING_XP, BOTTLE, CLAIMED, DROP, BONUS_CHARGE);

    private ExperimentPatterns() {}
}
