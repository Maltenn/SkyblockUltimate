package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Plain reward messages shared by chat display and the independent profit readers. */
@Experimental
public final class PayoutPatterns {
    private PayoutPatterns() {}

    /** Source: SkyHanni ExperimentationTableApi.kt (exp), ExperimentationXPOverlay.kt (enchantingxp); OBSERVED */
    public static final TextPattern ENCHANTING_XP = TextPattern.of("text.experiment.enchanting_xp",
            "(?<amount>(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?)(?<unit>[kMB]?) Enchanting Exp",
            "131k Enchanting Exp", "42,000 Enchanting Exp", "300,000 Enchanting Exp",
            "151,000 Enchanting Exp", "6.5k Enchanting Exp", "5.5k Enchanting Exp",
            "31k Enchanting Exp", "41k Enchanting Exp", "137k Enchanting Exp", "3.5k Enchanting Exp");

    /** Source: SkyHanni ExperimentationTableApi.kt (claim), CompactExperimentRewards.kt (message); OBSERVED */
    public static final TextPattern CLAIMED = TextPattern.anchored("chat.experiment.claimed", "You claimed the ",
            "\\s*You claimed the (?<task>Superpairs|Chronomatron|Ultrasequencer) rewards!\\s*",
            "You claimed the Superpairs rewards!", "You claimed the Ultrasequencer rewards!",
            "You claimed the Chronomatron rewards!");

    /** Source: SkyHanni ExperimentationTableApi.kt (drop), CompactExperimentRewards.kt (drop); OBSERVED */
    public static final TextPattern DROP = TextPattern.anchored("chat.experiment.drop", "+",
            "\\s?\\+ ?(?:\\[Lvl \\d{1,3}] )?(?<reward>\\S.*?)\\s*",
            " +Metaphysical Serum", " +149k Enchanting Exp", " +600k Enchanting Exp",
            " +27k Enchanting Exp", " +400k Enchanting Exp", " +132k Enchanting Exp",
            " +143k Enchanting Exp", " +Thunderlord V", " +Grand Experience Bottle",
            " +Caster V", "+[Lvl 1] Guardian");

    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    public static final TextPattern FOUND = TextPattern.of("chat.mining.chest_found",
            "(?i)\\s*(?:you(?: have)? )?(?:uncovered|found|discovered) (?:a |the )?(?:treasure|powder) chest!?\\s*",
            "You uncovered a treasure chest!", "You have discovered Powder Chest");

    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    public static final TextPattern OPENED = TextPattern.anchored("chat.mining.chest_opened", "CHEST",
            "\\s*(?:(?:TREASURE|POWDER) CHEST(?: (?:LOCKPICKED|OPENED|UNLOCKED))?|CHEST LOCKPICKED)!?\\s*",
            "  CHEST LOCKPICKED ", "  TREASURE CHEST OPENED!  ", "POWDER CHEST LOCKPICKED");

    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    public static final TextPattern LOOT = TextPattern.anchored("chat.mining.chest_loot", "LOOT",
            "\\s*LOOT CHEST(?: COLLECTED| OPENED)?!?\\s*", "  LOOT CHEST COLLECTED ", " LOOT CHEST COLLECTED! ");

    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    public static final TextPattern REWARD = TextPattern.of("chat.mining.chest_reward",
            "(?:\\s*[+•·▪-]?\\s*(?=(?:[^\\d].*? [xX])?(?<amount>\\d{1,15}(?:,\\d{3}){0,4})(?:\\s|$))"
                    + "| {4}(?!REWARDS\\b|.*CHEST\\b))"
                    + "(?:\\k<amount>\\s+)?(?:[^\\p{L}\\d\\s]\uFE0F? )?(?<item>\\p{L}[^:!]*?)(?: [xX]\\k<amount>)?\\s*",
            "    Goblin Egg", "    ⸕ Rough Amber Gemstone x24", "    \uE015 Rough Amber Gemstone x24", "    FTX 3070",
            "+1,234 Gemstone Powder", "Glacite Powder x32", "• 2 Fine Ruby",
            "    Green Goblin Egg", "    Gold Essence x3", "    Gemstone Powder x537", "    Mithril Powder x153",
            "    ❤ Rough Ruby Gemstone x24", "    Wishing Compass x3", "    Treasurite",
            "    Diamond Essence", "    Gold Essence", "    Diamond Essence x2", "    Goblin Egg x2",
            "    Yellow Goblin Egg", "    Red Goblin Egg", "    Blue Goblin Egg", "    Ascension Rope",
            "    Wishing Compass", "    Oil Barrel", "    Prehistoric Egg", "    Pickonimbus 2000", "    Jungle Heart",
            "    Sludge Juice", "    Yoggie", "    Synthetic Heart", "    Control Switch", "    Robotron Reflector",
            "    Electron Transmitter", "    Superlite Motor", "    ❈ Rough Amethyst Gemstone x24",
            "    ❈ Flawed Amethyst Gemstone x4", "    ⸕ Fine Amber Gemstone", "    ⸕ Flawless Amber Gemstone",
            "    ⸕ Flawed Amber Gemstone", "    ⸕ Flawed Amber Gemstone x2", "    ❁ Rough Jasper Gemstone x24",
            "    ❁ Flawed Jasper Gemstone");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    public static final TextPattern CLAIM_REWARDS = TextPattern.of("chat.garden.contest_claim_rewards",
            "\\s*REWARDS\\s*",
            "  REWARDS");

    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    public static final TextPattern PICKED = TextPattern.anchored("chat.filter.chest_picked", "picked the lock",
            "You have successfully picked the lock on this chest! *",
            "You have successfully picked the lock on this chest!", "You have successfully picked the lock on this chest! ");

    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    public static final TextPattern LOOTED = TextPattern.anchored("chat.filter.chest_looted", "already been looted",
            "This chest has already been looted[.] *",
            "This chest has already been looted.", "This chest has already been looted. ");

    /** Source: SkyHanni PowderMiningChatFilter.kt; OBSERVED */
    public static final TextPattern POWER = TextPattern.anchored("chat.filter.tool_power", "Breaking Power",
            "You need a tool with a Breaking Power of [0-9]+ to mine .+",
            "You need a tool with a Breaking Power of 6 to mine Ruby Gemstone Block! Speak to Fragilis by the entrance to the Crystal Hollows to learn more!",
            "You need a tool with a Breaking Power of 4 to mine Mithril! Speak to Fragilis by the entrance to the Crystal Hollows to learn more!");
}
