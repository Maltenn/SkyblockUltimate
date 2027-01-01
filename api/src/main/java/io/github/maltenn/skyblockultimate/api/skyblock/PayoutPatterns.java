package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Plain reward messages shared by chat display and the independent profit readers. */
@Experimental
public final class PayoutPatterns {
    /** Source: SBO MessageHider.kt and ChatSettings.kt, SkyHanni DianaProfitTracker.kt (treasure); OBSERVED */
    public static final TextPattern SPADE = TextPattern.of("chat.filter.spade",
            "(?:Follow the arrows(?: to find the treasure)?|There are blocks in the way|Couldn't find an appropriate burrow, try again"
                    + "|Defeat all the burrow defenders in order to dig it)!",
            "Follow the arrows!", "There are blocks in the way!", "Couldn't find an appropriate burrow, try again!",
            "Defeat all the burrow defenders in order to dig it!", "Follow the arrows to find the treasure!");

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

    private static final String NUMBER = "(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)";
    private static final String AMOUNT_FORM = "(?<amount>" + NUMBER + ")";
    private static final String CROP_FORM = "(?<crop>[\\w'-]+(?: +[\\w'-]+)*)";
    private static final String DATE_FORM = "(?<season>[A-Za-z]+(?: +[A-Za-z]+)?) +(?<day>[0-9]+)"
            + "(?:st|nd|rd|th), +Year +(?<year>" + NUMBER + ")";

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    public static final TextPattern CLAIM_OPEN = TextPattern.of("chat.garden.contest_claim_open",
            "\\s*FARMING CONTEST REWARDS CLAIMED\\s*",
            "  FARMING CONTEST REWARDS CLAIMED");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    public static final TextPattern CLAIM_CONTEST = TextPattern.of("chat.garden.contest_claim_contest",
            "\\s*» " + CROP_FORM + " Contest on " + DATE_FORM + "\\s*",
            "   » Sunflower Contest on Autumn 31st, Year 472",
            "   » Melon Slice Contest on Early Spring 17th, Year 473");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    public static final TextPattern CLAIM_TICKET = TextPattern.of("chat.garden.contest_claim_ticket",
            "\\s*(?<type>Jacob's|Carnival) Ticket(?: x" + AMOUNT_FORM + ")?\\s*",
            "    Jacob's Ticket x271",
            "    Carnival Ticket x21",
            "    Carnival Ticket");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    public static final TextPattern CLAIM_BOOK = TextPattern.of("chat.garden.contest_claim_book",
            "\\s*" + AMOUNT_FORM + "x Turbo-(?<crop>\\S+) I Book\\s*",
            "    1x Turbo-Cacti I Book",
            "    1x Turbo-Pumpkin I Book",
            "    4x Turbo-Wheat I Book",
            "    6x Turbo-Mushrooms I Book",
            "    1x Turbo-Warts I Book",
            "    1x Turbo-Sunflower I Book");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    public static final TextPattern CLAIM_MEDAL = TextPattern.of("chat.garden.contest_claim_medal",
            "\\s*\\+" + AMOUNT_FORM + " (?<tier>gold|silver|bronze) medals?\\s*",
            "    +8 gold medals",
            "    +7 silver medals",
            "    +5 bronze medals",
            "    +1 gold medal");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    public static final TextPattern CLAIM_BITS = TextPattern.of("chat.garden.contest_claim_bits",
            "\\s*\\+" + AMOUNT_FORM + " Bits\\s*",
            "    +2,293 Bits");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    public static final TextPattern CLAIM_OVERCLOCKER = TextPattern.of("chat.garden.contest_claim_overclocker",
            "\\s*Overclocker 3000(?: x" + AMOUNT_FORM + ")?\\s*",
            "    Overclocker 3000",
            "    Overclocker 3000 x4");

    /** Source: SkyHanni CompactJacobClaim.kt; OBSERVED */
    public static final TextPattern CLAIM_REWARDS = TextPattern.of("chat.garden.contest_claim_rewards",
            "\\s*REWARDS\\s*",
            "  REWARDS");

    /** Source: SkyHanni CompactBingoChat.kt (starts), SkillProgress.kt (the whole skill line); OBSERVED */
    public static final TextPattern SKILL_UP = TextPattern.anchored("chat.level_up.skill", "SKILL LEVEL UP",
            "\\s*SKILL LEVEL UP (?<what>\\S.*?)\\s*", "  SKILL LEVEL UP Farming III➜IV");

    /**
     * Source: SkyHanni CompactBingoChat.kt (start of the line; the numbers are made up); OBSERVED. In Marc's recordings of
     * 2026-12-30 the heading stands alone and {@link #SKYBLOCK_LEVEL} is the next message.
     */
    public static final TextPattern SKYBLOCK_UP = TextPattern.anchored("chat.level_up.skyblock", "SKYBLOCK LEVEL UP",
            "\\s*SKYBLOCK LEVEL UP(?: (?<what>Level \\S.*?))?\\s*", "  SKYBLOCK LEVEL UP", "  SKYBLOCK LEVEL UP Level 11➜12");

    /** The message after the heading. Source: Marc's recordings of 2026-12-30 (3 times); OBSERVED */
    public static final TextPattern SKYBLOCK_LEVEL = TextPattern.anchored("chat.level_up.skyblock_level", "Level ",
            "\\s*(?<what>Level \\[?\\d+]? ?[➜➡] ?\\[?\\d+]?)\\s*", "     Level 402 ➡ [403]");

    /** What follows in both lines, the arrow with or without air. Source: the same files; OBSERVED */
    public static final TextPattern LEVEL_STEP = TextPattern.of("text.level_up.step",
            "(?<name>\\S.*?) (?:\\[?(?<from>[IVXLC]+|\\d+)]? ?[➜➡] ?)?\\[?(?<to>[IVXLC]+|\\d+)]?",
            "Farming III➜IV", "Level 11➜12", "Level 402 ➡ [403]");

    /** Source: SkyHanni CompactBingoChat.kt (start of the line; the name is made up); OBSERVED */
    public static final TextPattern COLLECTION_UP = TextPattern.anchored("chat.level_up.collection", "COLLECTION LEVEL UP",
            "\\s*COLLECTION LEVEL UP (?<what>\\S.*?)\\s*", "  COLLECTION LEVEL UP Cobblestone III➜IV");

    /** Source: SkyHanni CompactBingoChat.kt; OBSERVED. New places and enchantments: what a level-up is read for. */
    public static final TextPattern UNLOCK = TextPattern.of("chat.level_up.unlock",
            "\\s*(?:Access to (?<place>\\S.*?)|(?<enchantment>[^\\s:][^:]* Enchantment))\\s*",
            "   Access to Bazaar", "   Access to Community Shop", "   Sharpness Enchantment");

    /** Source: SkyHanni CompactBingoChat.kt; OBSERVED. The line before it says of what. */
    public static final TextPattern RECIPE = TextPattern.of("chat.level_up.recipe", "\\s*(?:Trade|Recipe)\\s*",
            "   Recipe", "   Trade");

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
            "You need a tool with a\\s+(?:\\p{Co}\\s*)?Breaking Power of [0-9]+ to mine .+",
            "You need a tool with a \uE005 Breaking Power of 9 to mine Glacite!",
            "You need a tool with a Breaking Power of 6 to mine Ruby Gemstone Block! Speak to Fragilis by the entrance to the Crystal Hollows to learn more!",
            "You need a tool with a Breaking Power of 4 to mine Mithril! Speak to Fragilis by the entrance to the Crystal Hollows to learn more!");
}
