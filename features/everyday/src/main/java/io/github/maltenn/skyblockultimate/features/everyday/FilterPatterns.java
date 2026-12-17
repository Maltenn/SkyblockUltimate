package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Synthetic plain-text examples for #339. All wording is unverified. */
final class FilterPatterns {
    private FilterPatterns() {}

    private static final String PLAYER = "(?:\\[\\d{1,3}\\] )?(?:\\[[A-Z]+\\+*\\] )?\\w{1,16}";
    private static final String NUMBER = "\\d[\\d,]*";
    private static final String CLASS = "(?:Archer|Berserk|Healer|Mage|Tank)";

    static final TextPattern TRANSACTIONS = TextPattern.anchored("chat.filter.transactions", "...",
            "(?i)(?:Putting coins in escrow|Claiming order|Setting up the auction|Depositing coins"
                    + "|Withdrawing coins|Claiming BIN auction)\\.\\.\\.",
            "Putting coins in escrow...", "Claiming order...", "Setting up the auction...",
            "Depositing coins...", "Withdrawing coins...", "Claiming BIN auction...");
    static final TextPattern AUTOPET = TextPattern.anchored("chat.filter.autopet", "Autopet ",
            "Autopet equipped your \\[Lvl \\d+\\] .+!(?: (?:VIEW RULE|\\[VIEW RULE\\]))?",
            "Autopet equipped your [Lvl 43] Wolf!", "Autopet equipped your [Lvl 89] Blue Whale! VIEW RULE");
    static final TextPattern HEALS = TextPattern.anchored("chat.filter.heals", " healed ",
            "(?:You healed yourself|\\w{1,16} healed you) for " + NUMBER + " health!",
            "You healed yourself for 180 health!", "Example_1 healed you for 1,500 health!");
    static final TextPattern TELEPORT_PADS = TextPattern.anchored("chat.filter.teleport_pads", "eleport ",
            "(?:(?:You (?:were )?)?[Ww]arped from (?:the )?(?:[Tt]eleport [Pp]ad .+ to .+"
                    + "|.+ [Tt]eleport [Pp]ad to .+ [Tt]eleport [Pp]ad)"
                    + "|This [Tt]eleport [Pp]ad has no destination(?: set)?)[!.]",
            "You warped from Teleport Pad Blue to Teleport Pad Red!", "This teleport pad has no destination.",
            "Warped from Blue Teleport Pad to Red Teleport Pad!");
    static final TextPattern SHOW_OFF = TextPattern.anchored("chat.filter.show_off", "[",
            PLAYER + " (?:is holding|is wearing|has|is friends with a) \\[.+\\]!?",
            "[250] [VIP] Someone is wearing [Miner Helmet]", "Example_1 has [Wolf]");
    static final TextPattern GUILD_EXP = TextPattern.anchored("chat.filter.guild_exp", "EXP",
            "(?:You earned " + NUMBER + " GEXP from playing SkyBlock!|\\+" + NUMBER + " Event EXP!?)",
            "You earned 1,040 GEXP from playing SkyBlock!", "+70 Event EXP");
    static final TextPattern SKY_MALL = TextPattern.of("chat.filter.sky_mall",
            "(?:(?:\\[Sky Mall\\]|Sky Mall[!:]|Sky Mall buff:) .+|Your (?:new )?Sky Mall buff .+"
                    + "|You can disable this message(?: in (?:the )?(?:HotM|Heart of the Mountain|Sky Mall).*)?[!.])",
            "Sky Mall! Today's buff is extra Mining Speed.", "You can disable this message in the HotM menu.");
    static final TextPattern ANNOUNCEMENTS = TextPattern.of("chat.filter.announcements",
            "(?i)(?:Fire Sale[!: ].+|(?:Hypixel )?(?:Store|Rank) (?:Sale|Promotion)[!: ].+"
                    + "|(?:Visit|Check out) (?:the )?Hypixel Store[! .].*|Buy (?:a rank|ranks) .+)",
            "FIRE SALE! A new skin is available!", "Hypixel Store Sale: Save on ranks!", "Rank Sale! Ends today.");
    static final TextPattern WATCHDOG = TextPattern.of("chat.filter.watchdog",
            "\\s*(?:[▬=\\- ]*\\[WATCHDOG ANNOUNCEMENT\\][▬=\\- ]*"
                    + "|(?i:(?:Watchdog|(?:Our )?Staff(?: members)?)(?: has| have)? banned " + NUMBER
                    + " (?:more |additional |other )?players(?: in the last 7 days)?[!.]?"
                    + "|Blacklisted (?:mods|modifications) are bannable[!.]))\\s*",
            "▬ [WATCHDOG ANNOUNCEMENT] ▬", "Watchdog banned 4,000 players in the last 7 days.",
            "Staff banned 370 more players!", "Blacklisted mods are bannable!");
    static final TextPattern DEATHS = TextPattern.anchored("chat.filter.deaths", "☠ ",
            "☠ (?!You\\b)\\w{1,16} (?:was killed by .+|died(?: .+)?[!.]?)",
            "☠ Someone was killed by Zombie.", "☠ Example_1 died in the void.");
    static final TextPattern DUNGEON_CLASS = TextPattern.of("chat.filter.dungeon_class",
            "(?:Your " + CLASS + " stats are doubled because you are the only player using this class[!.]"
                    + "|(?:" + CLASS + "|Class) Milestone (?:[0-9]+|[IVX]+|[①-⑩])(?:[ :!].*)?)",
            "Your Mage stats are doubled because you are the only player using this class!",
            "Healer Milestone 2: 1,500 health restored");
    static final TextPattern DUNGEON_NOISE = TextPattern.of("chat.filter.dungeon_noise",
            "(?:(?:This|The) chest (?:is locked|has already been searched)|You already searched this chest"
                    + "|(?:This|The) (?:[Ll]ever|[Ss]tone) does nothing"
                    + "|(?:\\[NPC\\] )?Fairy: .+[Rr]evive [Ss]tone.*)[!.]",
            "This chest is locked!", "This lever does nothing.", "[NPC] Fairy: Take a Revive Stone!");
    static final TextPattern ACHIEVEMENTS = TextPattern.anchored("chat.filter.achievements", "Achievement ",
            "[▬=\\- ]*Achievement (?:Unlocked|Reward): .+",
            "▬ Achievement Unlocked: New Heights ▬", "Achievement Reward: 5 points");
    static final TextPattern BLANK_LINES = TextPattern.of("chat.filter.blank_lines", "\\s*(?:[▬=\\-]{10,}\\s*)?",
            "", "   ", "▬▬▬▬▬▬▬▬▬▬", "----------", "==========");
    // The boundary before "visit" also covers /visit. The prefix excludes group chats and DMs.
    static final TextPattern ADS = TextPattern.anchored("chat.filter.ads", ": ",
            PLAYER + ": (?i:.*\\b(?:visit|lowball(?:ing)?|selling|buying|carry|carries"
                    + "|party finder|giveaway|discord\\.gg)\\b.*)",
            "[300] [MVP+] Someone: SELLING stone", "Example_1: /visit Example_1 for a giveaway");

    static final List<TextPattern> ALL = List.of(TRANSACTIONS, AUTOPET, HEALS, TELEPORT_PADS, SHOW_OFF,
            GUILD_EXP, SKY_MALL, ANNOUNCEMENTS, WATCHDOG, DEATHS, DUNGEON_CLASS, DUNGEON_NOISE,
            ACHIEVEMENTS, BLANK_LINES, ADS);
}
