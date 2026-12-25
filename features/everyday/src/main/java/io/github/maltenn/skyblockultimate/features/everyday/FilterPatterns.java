package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class FilterPatterns {
    private FilterPatterns() {}

    // Level emblems are any of ~80 symbols and letters (Skyblocker Constants.LEVEL_EMBLEMS), some outside the BMP.
    private static final String PLAYER = "(?:\\[\\d{1,4}\\] )?(?:[^\\s\\[\\]A-Za-z0-9_] )?(?:\\[[A-Z]+\\+*\\] )?\\w{1,16}(?: [♲Ⓑ☀⚒ቾ])?";
    private static final String NUMBER = "\\d[\\d,]*";
    private static final String CLASS = "(?:Archer|Berserk|Healer|Mage|Tank)";

    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern WARPING = TextPattern.of("chat.filter.warping", "(?:Warping(?: you to your SkyBlock island| using transfer token)?\\.\\.\\.|Finding player\\.\\.\\."
                    + "|Sending a visit request\\.\\.\\.|Warped to .+!)",
            "Warping...", "Warping you to your SkyBlock island...",
            "Warping using transfer token...", "Finding player...", "Sending a visit request...",
            "Warped to Canvas Room!", "Warped to Void Sepulture!");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern SENDING = TextPattern.of("chat.filter.sending", "(?:Sending to server|Request join for) .+\\.\\.\\.",
            "Sending to server mini123A...", "Request join for Hub #12 (mini123A)...",
            "Request join for Dungeon Hub #1...");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern PROFILE = TextPattern.of("chat.filter.profile", "(?:You are playing on profile: .+|Profile ID: [0-9A-Fa-f-]+|"
            + "Welcome to Hypixel SkyBlock!)", "You are playing on profile: Apple",
            "Profile ID: ABCD-1234", "Profile ID: 0b6e6c1a-1d2b-4c35-8b1d-2f3a4b5c6d7e", "Welcome to Hypixel SkyBlock!",
            "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16",
            "You are playing on profile: 691d6a3b-23ea-4541-80b5-771facc73b16");
    /** Source: Skyblocker ImplosionFilter.java; OBSERVED */
    static final TextPattern ABILITY_DAMAGE = TextPattern.of("chat.filter.ability_damage", "Your .+ hit [\\d,]+ enem(?:y|ies) for [\\d,.]+ damage\\.",
            "Your Implosion hit 3 enemies for 1,234,567.8 damage.",
            "Your Implosion hit 1 enemy for 636,116.8 damage.",
            "Your Implosion hit 7 enemies for 4,452,817.4 damage.",
            "Your Spirit Sceptre hit 1 enemy for 47,253.4 damage.",
            "Your Spirit Sceptre hit 3 enemies for 141,760.1 damage.");
    /** Source: Skyblocker AbilityFilter.java; OBSERVED */
    static final TextPattern COOLDOWNS = TextPattern.of("chat.filter.cooldowns", "(?:This ability is on cooldown for \\d+(?:\\.\\d+)?s\\."
                    + "|No more charges, next one in \\d+(?:\\.\\d+)?s!|There are blocks in the way!)",
            "This ability is on cooldown for 3s.", "There are blocks in the way!",
            "This ability is on cooldown for 42s.",
            "This ability is on cooldown for 0.5s.",
            "No more charges, next one in 13.2s!");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern LOBBY_JOINS = TextPattern.of("chat.filter.lobby_joins", "(?: >>> )?(?:\\[[A-Z+]+\\] )?\\w{1,16} (?:joined|spooked into|slid into) the lobby!(?: <<<)?",
            "[MVP+] Someone joined the lobby!", " >>> [MVP++] Someone joined the lobby! <<<",
            "Alex spooked into the lobby!",
            "Alex slid into the lobby!");
    /** Source: Skysoft ChatTabMessageRouter.kt; OBSERVED */
    static final TextPattern LOGINS = TextPattern.of("chat.filter.logins", "(?:Friend|Guild) > \\w{1,16} (?:joined|left)\\.",
            "Friend > Someone joined.", "Guild > Someone left.");
    private static final String COMBO_COUNT = "(?:\\d++|\\d{1,3}(?:,\\d{3})++|\\d{1,3}(?:\\.\\d{3})++)";
    /** Source: Recording 2026-12-14_09-51-05, Skyblocker ComboFilter.java, SkyHanni GhostTracker.kt; VERIFIED */
    static final TextPattern KILL_COMBO = TextPattern.of("chat.filter.kill_combo",
            "\\+" + COMBO_COUNT + " Kill Combo(?: .+)?"
                    + "|Your Kill Combo has expired! You reached a " + COMBO_COUNT + " Kill Combo!?",
            "+1,000 Kill Combo", "Your Kill Combo has expired! You reached a 1,187 Kill Combo!",
            "+5 Kill Combo +3% ✯ Magic Find", "Your Kill Combo has expired! You reached a 12 Kill Combo",
            "+5 Kill Combo +3%  Magic Find",
            "+10 Kill Combo +10 coins per kill",
            "+20 Kill Combo +15☯ Combat Wisdom",
            "+50 Kill Combo", "+175 Kill Combo", "+1,175 Kill Combo", "+5 Kill Combo +3% ✯ Magic Find",
            "Your Kill Combo has expired! You reached a 11 Kill Combo!");

    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern TRANSACTIONS = TextPattern.anchored("chat.filter.transactions", "...",
            "(?i)(?:Putting (?:coins|item) in escrow|Claiming order"
                    + "|\\[Bazaar] (?:Submitting (?:sell offer|buy order)|Executing instant (?:buy|sell)"
                    + "|Cancelling order|Claiming order|Putting goods in escrow)|Setting up the auction|Depositing coins"
                    + "|Withdrawing coins|Claiming BIN auction|Processing (?:purchase|bid))\\.\\.\\.",
            "Putting coins in escrow...", "Claiming order...", "Setting up the auction...",
            "Depositing coins...", "Withdrawing coins...", "Claiming BIN auction...",
            "Putting item in escrow...",
            "[Bazaar] Submitting sell offer...",
            "[Bazaar] Submitting buy order...",
            "[Bazaar] Executing instant sell...",
            "[Bazaar] Executing instant buy...",
            "[Bazaar] Cancelling order...",
            "[Bazaar] Claiming order...",
            "[Bazaar] Putting goods in escrow...", "Processing purchase...", "Processing bid...");
    /** Source: Skyblocker AutopetFilter.java; OBSERVED */
    static final TextPattern AUTOPET = TextPattern.anchored("chat.filter.autopet", "Autopet ",
            "Autopet equipped your \\[Lvl \\d+\\] .+!(?: (?:VIEW RULE|\\[VIEW RULE\\]))?",
            "Autopet equipped your [Lvl 43] Wolf!", "Autopet equipped your [Lvl 89] Blue Whale! VIEW RULE",
            "Autopet equipped your [Lvl 85] Tiger! VIEW RULE");
    /** Source: Skyblocker HealFilter.java; OBSERVED */
    static final TextPattern HEALS = TextPattern.anchored("chat.filter.heals", " healed ",
            "(?:You healed yourself|\\w{1,16} healed you) for " + NUMBER + "(?:\\.\\d+)? health!",
            "You healed yourself for 180 health!", "Example_1 healed you for 1,500 health!",
            "You healed yourself for 18.3 health!",
            "H3aler_ healed you for 56 health!");
    /** Source: Skyblocker TeleportPadFilter.java; OBSERVED */
    static final TextPattern TELEPORT_PADS = TextPattern.anchored("chat.filter.teleport_pads", "eleport ",
            "(?:(?:You (?:were )?)?[Ww]arped from (?:the )?(?:[Tt]eleport [Pp]ad .+ to .+"
                    + "|.+ [Tt]eleport [Pp]ad to .+ [Tt]eleport [Pp]ad)"
                    + "|This [Tt]eleport [Pp]ad (?:has no destination(?: set)?|does not have a destination set))[!.]",
            "You warped from Teleport Pad Blue to Teleport Pad Red!", "This teleport pad has no destination.",
            "Warped from Blue Teleport Pad to Red Teleport Pad!",
            "Warped from the Base Teleport Pad to the Minion Teleport Pad!",
            "This Teleport Pad does not have a destination set!");
    /** Source: Skyblocker ShowOffFilter.java; OBSERVED */
    static final TextPattern SHOW_OFF = TextPattern.anchored("chat.filter.show_off", "[",
            PLAYER + " (?:is holding|is wearing|has|is friends with a) \\[.+\\]!?",
            "[250] [VIP] Someone is wearing [Miner Helmet]", "Example_1 has [Wolf]",
            "[MVP+] hannibal2 is holding [Heroic Aspect of the Void]",
            "[MVP+] hannibal2 is holding [[Lvl 2] Spider]",
            "[MVP+] hannibal2 is friends with a [[Lvl 200] [103✦] Golden Dragon]",
            "[MVP+] hannibal2 is wearing [Glistening Implosion Belt]",
            "[MVP+] hannibal2 is friends with a [[Lvl 100] Enderman]",
            "[209] [MVP+] lrg89 is holding [Heroic Aspect of the Void]",
            "[179] [MVP+] Frogthink ♲ is holding [Blessed Melon Dicer 3.0]",
            "[164] ᛝ Vinc1x is holding [Stellar Titanium Drill DR-X655]",
            "[290] ⚡ [MVP+] Player is holding [Withered Dark Claymore ✪✪✪✪✪➎]",
            "[290] ⚡ [MVP+] Player is wearing [Ancient Storm's Chestplate ✪✪✪✪✪➎]",
            "[290] [MVP+] Player is friends with a [[Lvl 200] Golden Dragon]",
            "[290] ⚡ [MVP+] Player has [Withered Hyperion ✪✪✪✪✪]",
            "[MVP+] Player is holding [Mithril Drill SX-R226]",
            "[290] ⚡ Player is holding [Oak Leaves]",
            "Player is holding [Nether Star]", "[300] α [MVP+] Player is holding [Hyperion]");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern GUILD_EXP = TextPattern.anchored("chat.filter.guild_exp", "EXP",
            "(?:You earned " + NUMBER + " (?:GEXP|Event EXP)(?: \\+ " + NUMBER + " Event EXP)? from playing SkyBlock!|\\+" + NUMBER + " Event EXP!?)",
            "You earned 1,040 GEXP from playing SkyBlock!", "+70 Event EXP",
            "You earned 50 Event EXP from playing SkyBlock!",
            "You earned 1,000 GEXP + 40 Event EXP from playing SkyBlock!",
            "You earned 2 GEXP from playing SkyBlock!", "You earned 2 GEXP + 210 Event EXP from playing SkyBlock!",
            "You earned 10 Event EXP from playing SkyBlock!");
    /** Source: Skyblocker SkyMallFilter.java; OBSERVED */
    static final TextPattern SKY_MALL = TextPattern.of("chat.filter.sky_mall",
            "(?:(?:\\[Sky Mall\\]|Sky Mall[!:]|Sky Mall buff:) .+|Your (?:new )?Sky Mall buff .+"
                    + "|New day! Your Sky Mall buff changed!|New buff: .+ (?:Mining Speed|Mining Fortune"
                    + "|more Powder while mining|Pickaxe Ability cooldowns|chance to find Golden and Diamond Goblins"
                    + "|Titanium drops)\\.?|You can disable this messaging by toggling Sky Mall in your /hotm!"
                    + "|You can disable this message(?: in (?:the )?(?:HotM|Heart of the Mountain|Sky Mall).*)?[!.])",
            "Sky Mall! Today's buff is extra Mining Speed.", "You can disable this message in the HotM menu.",
            "New buff: Gain +100 Mining Speed.",
            "New buff: Gain +50 Mining Fortune.",
            "New day! Your Sky Mall buff changed!",
            "New buff: Gain +15% more Powder while mining.",
            "New buff: -20% Pickaxe Ability cooldowns.",
            "New buff: 10x chance to find Golden and Diamond Goblins.",
            "New buff: Gain 5x Titanium drops.",
            "New buff: Gain 5x Titanium drops",
            "You can disable this messaging by toggling Sky Mall in your /hotm!");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern ANNOUNCEMENTS = TextPattern.of("chat.filter.announcements",
            "(?i)(?:Fire Sale[!: ].+|A FIRE SALE A.*|\\s*♨ (?:A )?Fire Sales? for .+ (?:ended|(?:is|are) starting soon)!"
                    + "|\\s*♨ .+ (?:Skin|Rune|Dye) (?:for a limited time )?\\(.+ left\\)!?"
                    + "|\\s*♨ Visit the Community Shop in the next .+ to grab yours!.*|\\s*♨ And \\d+ more!"
                    + "|\\s*♨ Selling multiple items for a limited time!|(?:Hypixel )?(?:Store|Rank) (?:Sale|Promotion)[!: ].+"
                    + "|(?:Visit|Check out) (?:the )?Hypixel Store[! .].*|Buy (?:a rank|ranks) .+)",
            "FIRE SALE! A new skin is available!", "Hypixel Store Sale: Save on ranks!", "Rank Sale! Ends today.",
            "♨ A Fire Sale for Hat is starting soon!",
            "♨ Fire Sales for Hats are starting soon!",
            "♨ Fire Sales for Hats ended!",
            "♨ Hat Skin (100 left)!", "A FIRE SALE A", "♨ Selling multiple items for a limited time!",
            "♨ Visit the Community Shop in the next 3h to grab yours! [WARP]", "   ♨ And 4 more!");
    /** Source: SkyHanni WatchdogHider.kt; OBSERVED */
    static final TextPattern WATCHDOG = TextPattern.of("chat.filter.watchdog",
            "\\s*(?:[▬=\\- ]*\\[WATCHDOG ANNOUNCEMENT\\][▬=\\- ]*"
                    + "|(?i:(?:Watchdog|(?:Our )?Staff(?: members)?)(?: has| have)? banned (?:an additional )?" + NUMBER
                    + "(?: (?:more |additional |other )?players)?(?: in the last 7 days)?[!.]?"
                    + "|Blacklisted (?:mods|modifications) are (?:a )?bannable(?: offen[cs]e)?[!.]))\\s*",
            "▬ [WATCHDOG ANNOUNCEMENT] ▬", "Watchdog banned 4,000 players in the last 7 days.",
            "Staff banned 370 more players!", "Blacklisted mods are bannable!", "[WATCHDOG ANNOUNCEMENT]",
            "Watchdog has banned 5,565 players in the last 7 days.",
            "Staff have banned an additional 1,234 in the last 7 days.",
            "Blacklisted modifications are a bannable offense!");
    // Outside dungeons (the category is off there): any reason after another player's name.
    /** Source: SkyHanni PlayerDeathManager.kt, DungeonDeathCounter.kt; OBSERVED */
    static final TextPattern DEATHS = TextPattern.anchored("chat.filter.deaths", "☠ ",
            "\\s*☠ (?!You\\b)\\w{1,16} (?:was killed by .+|died(?: .+)?[!.]?|(?!was\\b|died\\b).+[!.])",
            "☠ Someone was killed by Zombie.", "☠ Example_1 died in the void.",
            " ☠ ZeroHazel was killed by Ashfang.",
            " ☠ Someone was killed by Someone and became a ghost.",
            " ☠ Someone died to a trap and became a ghost.",
            " ☠ Someone died to a mob and became a ghost.",
            " ☠ Someone died and became a ghost.",
            " ☠ ZeroHazel fell into the void.", " ☠ Someone burned to death.",
            " ☠ Someone fell to their death with help from Someone and became a ghost.",
            " ☠ Someone suffocated and became a ghost.");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern DUNGEON_CLASS = TextPattern.of("chat.filter.dungeon_class",
            "(?:Your " + CLASS + " stats are doubled because you are the only player using this class[!.]"
                    + "|(?:" + CLASS + "|Class) Milestone (?:[0-9]+|[IVX]+|[❶-❿①-⑩])(?:[ :!].*)?"
                    + "|\\[" + CLASS + "\\] .+ ->.+)",
            "Your Mage stats are doubled because you are the only player using this class!",
            "Healer Milestone 2: 1,500 health restored",
            "Mage Milestone ❷: You have dealt 300,000 Total Damage so far! 07s",
            "[Mage] Intelligence 420 -> 840",
            "Tank Milestone ❷: You have tanked and dealt 180,000 Total Damage so far! 16s");
    /** Source: SkyHanni DungeonChatFilter.kt; OBSERVED */
    static final TextPattern DUNGEON_NOISE = TextPattern.of("chat.filter.dungeon_noise",
            "(?:(?:This|The) chest (?:is locked|has already been searched)|You already searched this chest"
                    + "|This lever has already been used|You have already opened this dungeon chest"
                    + "|[\\w']+ the Fairy: (?:Have a great life|You killed me! (?:Take this Revive Stone"
                    + "|I'll revive (?:you|your friend \\w+)) so that my death is not in vain)"
                    + "|(?:This|The) (?:[Ll]ever|[Ss]tone) does nothing"
                    + "|A mystical force prevents you (?:from digging that block|digging in this room|digging there)"
                    + "|You don't have enough charges to break this block right now"
                    + "|(?:\\[NPC\\] )?Fairy: .+[Rr]evive [Ss]tone.*)[!.]",
            "This chest is locked!", "This lever does nothing.", "[NPC] Fairy: Take a Revive Stone!",
            "This lever has already been used.",
            "This chest has already been searched!",
            "You have already opened this dungeon chest!",
            "Bob the Fairy: You killed me! Take this Revive Stone so that my death is not in vain!",
            "Bob the Fairy: You killed me! I'll revive you so that my death is not in vain!",
            "Bob the Fairy: You killed me! I'll revive your friend Alex so that my death is not in vain!",
            "Bob the Fairy: Have a great life!", "A mystical force prevents you from digging that block!",
            "You don't have enough charges to break this block right now!");
    /** Source: SkyHanni ChatFilter.kt, Skyblocker SlayerManager.java; OBSERVED */
    static final TextPattern SLAYER_QUESTS = TextPattern.of("chat.filter.slayer_quests",
            "\\s*(?:SLAYER QUEST (?:STARTED|COMPLETE)!|NICE! SLAYER BOSS SLAIN!|» Slay .+ Combat XP worth of .+\\."
                    + "|» Talk to Maddox to claim your .+ Slayer XP!|\\w+ Slayer LVL \\d - (?:LVL MAXED OUT!|Next LVL in [\\d,]+ XP!)"
                    + "|You received kill credit for assisting on a slayer miniboss!)\\s*",
            "  SLAYER QUEST STARTED!", "   » Slay 2,400 Combat XP worth of Zombies.", "  SLAYER QUEST COMPLETE!",
            "   Zombie Slayer LVL 9 - LVL MAXED OUT!", "   Wolf Slayer LVL 7 - Next LVL in 350,000 XP!",
            "   » Talk to Maddox to claim your Zombie Slayer XP!",
            "  NICE! SLAYER BOSS SLAIN!", "You received kill credit for assisting on a slayer miniboss!");
    /** Source: live recording 2026-12-14 and SkyHanni BazaarOrderApi.kt (with {@code [Bazaar]}), ChatFilter.kt; OBSERVED */
    static final TextPattern ORDER_SETUP = TextPattern.of("chat.filter.order_setup",
            "(?:(?:\\[Bazaar\\] )?(?:Buy Order|Sell Offer) Setup! .+ for [\\d,.]+ coins[.!]?"
                    + "|(?:\\[Bazaar\\] )?(?:(?:Buy Order|Sell Offer) )?Cancelled! Refunded .+[.!]|Visit the Auction House to collect your item!)",
            "[Bazaar] Buy Order Setup! 50x Enchanted Iron Ingot for 26,085 coins.",
            "[Bazaar] Sell Offer Setup! 5x Enchanted Melon Block for 250,303 coins.",
            "[Bazaar] Cancelled! Refunded 12,345 coins from cancelling Buy Order!",
            "Buy Order Setup! 50x Enchanted Iron Ingot for 26,085 coins.",
            "Sell Offer Setup! 5x Enchanted Melon Block for 250,303 coins.",
            "Cancelled! Refunded 12,345 coins from cancelling Buy Order!",
            "Cancelled! Refunded 26x Titanoboa Shard from cancelling Sell Offer!",
            "Visit the Auction House to collect your item!");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern NPC_TIPS = TextPattern.anchored("chat.filter.npc_tips", "[NPC] ",
            "\\[NPC\\] (?:Jacob: (?:My contest has started!|Your Anita's \\w+ is giving you \\+\\d{1,2}\\S? .+ Fortune during the contest!)"
                    + "|Feast Chef Ted: Thanks for the donation! I've added .+ Kernels? to your purse\\.)",
            "[NPC] Jacob: My contest has started!",
            "[NPC] Jacob: Your Anita's Talisman is giving you +25☘ Carrot Fortune during the contest!",
            "[NPC] Jacob: Your Anita's Ring is giving you +25 Carrot Fortune during the contest!",
            "[NPC] Feast Chef Ted: Thanks for the donation! I've added a Kernel to your purse.");
    /** Source: SkyHanni ChatFilter.kt and PestApi.kt; the throttled menu: live recording 2026-12-14; OBSERVED */
    static final TextPattern BLOCKED_ACTIONS = TextPattern.of("chat.filter.blocked_actions",
            "(?:You are sending commands too fast! Please slow down\\.|You can't use this while in combat!"
                    + "|You can not modify your equipped armor set!|Please wait a few seconds between refreshing!"
                    + "|This item is not salvageable!|Place a Dungeon weapon or armor piece above the anvil to salvage it!"
                    + "|This menu has been throttled! Please slow down\\.{3}|Whoa! Slow down there!|Wait a moment before confirming!"
                    + "|There are not any Pests on your Garden right now! Keep farming!)",
            "You are sending commands too fast! Please slow down.", "You can't use this while in combat!",
            "You can not modify your equipped armor set!", "Please wait a few seconds between refreshing!",
            "This item is not salvageable!", "Place a Dungeon weapon or armor piece above the anvil to salvage it!",
            "This menu has been throttled! Please slow down...", "Whoa! Slow down there!", "Wait a moment before confirming!",
            "There are not any Pests on your Garden right now! Keep farming!");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern SNOW_CANNON = TextPattern.anchored("chat.filter.snow_cannon", "Snow Cannon",
            "☃ .+ mounted a Snow Cannon!", "☃ Alex mounted a Snow Cannon!", "☃ [MVP+] Alex mounted a Snow Cannon!");
    private static final String PICKAXE_ABILITIES = "(?:Mining Speed Boost|Pickobulus|Tunnel Vision|Maniac Miner"
            + "|Gemstone Infusion|Sheer Force|Anomalous Desire|Vein Seeker|Hazardous Miner)";
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern PICKAXE_ABILITY = TextPattern.of("chat.filter.pickaxe_ability",
            "(?:You used your " + PICKAXE_ABILITIES + " Pickaxe Ability!|Your " + PICKAXE_ABILITIES + " has expired!"
                    + "|" + PICKAXE_ABILITIES + " is now available!)",
            "You used your Mining Speed Boost Pickaxe Ability!", "Your Mining Speed Boost has expired!",
            "Mining Speed Boost is now available!");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern SMALL_NOTICES = TextPattern.of("chat.filter.small_notices",
            "(?:Your previous .+ Power Orb was removed!"
                    + "|(?:You have just received|Since you've been away you earned) 0 coins as interest in your (?:personal|co-op) bank account!"
                    + "|Your Blessing enchant got you double drops!"
                    + "|GOOD CATCH! You found a (?:(?:Fish|Blessed|Dark|Light|Hot|Spooky) Bait|Grand Experience Bottle)\\."
                    + "|Obtain a Booster Cookie from the community shop in the hub!)",
            "Your previous Plasmaflux Power Orb was removed!",
            "You have just received 0 coins as interest in your personal bank account!",
            "Since you've been away you earned 0 coins as interest in your personal bank account!",
            "You have just received 0 coins as interest in your co-op bank account!",
            "Your Blessing enchant got you double drops!", "GOOD CATCH! You found a Fish Bait.",
            "GOOD CATCH! You found a Grand Experience Bottle.",
            "Obtain a Booster Cookie from the community shop in the hub!");
    /** Source: SkyHanni DianaProfitTracker.kt and GriffinBurrowHelper.kt, SBO MessageHider.kt and ChatSettings.kt; OBSERVED */
    static final TextPattern BURROWS = TextPattern.anchored("chat.filter.burrows", "You",
            "(?:You dug out a Griffin Burrow!(?: \\(\\d/\\d\\))?|You finished the Griffin [Bb]urrow chain!(?: \\(\\d/\\d\\))?"
                    + "|Wow! You dug out [\\d,]+ coins!|RARE DROP! You dug out a (?:Griffin Feather|Mythos Fragment)!"
                    + "|Your [A-Z][\\w' -]+ strayed too far from it's burrow and has returned\\.\\.\\.)",
            "You dug out a Griffin Burrow! (4/8)", "You dug out a Griffin Burrow!",
            "You finished the Griffin burrow chain! (8/8)", "Wow! You dug out 120,000 coins!",
            "RARE DROP! You dug out a Griffin Feather!", "RARE DROP! You dug out a Mythos Fragment!",
            "Your Empyrean Siamese Lynx strayed too far from it's burrow and has returned...");
    /** Source: Skyblocker RareCropFilter.java; OBSERVED */
    static final TextPattern RARE_CROP = TextPattern.anchored("chat.filter.rare_crop", "RARE CROP!",
            "RARE CROP!\\s+(?<item>[\\w\\s]+?)\\s+\\(\\+\\d+(?:\\.\\d+)?[☘\\p{Co}]?\\).*",
            "RARE CROP! Ethereal Vine (+134)", "RARE CROP! Burrowing Spores (+97.5)");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern ACHIEVEMENTS = TextPattern.anchored("chat.filter.achievements", "Achievement ",
            "(?:.>>   |[▬=\\- ]*)Achievement (?:Unlocked|Reward): .+",
            "▬ Achievement Unlocked: New Heights ▬", "Achievement Reward: 5 points",
            "a>>   Achievement Unlocked: Agile   <<a");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern BLANK_LINES = TextPattern.of("chat.filter.blank_lines", "\\s*(?:[▬=\\-]{10,}\\s*)?",
            "", "   ", "▬▬▬▬▬▬▬▬▬▬", "----------", "==========");
    // An NPC, a boss or a talking crop is no advertiser, though it may sell something.
    // The boundary before "visit" also covers /visit. The prefix excludes group chats and DMs.
    /** Source: Skyblocker AdFilter.java; OBSERVED */
    static final TextPattern ADS = TextPattern.anchored("chat.filter.ads", ": ",
            "(?!\\[(?:NPC|BOSS|MOB|CROP|STATUE)\\] )" + PLAYER + ": (?i:.*\\b(?:visit|lowball(?:ing)?|selling|buying|carry|carries"
                    + "|party finder|giveaway|buy|sell|trade|trading|(?:on|in|check|at) my (?:ah|bin)|discord\\.gg)\\b.*)",
            "[300] [MVP+] Someone: SELLING stone", "Example_1: /visit Example_1 for a giveaway",
            "[256] ⚡ [MVP+] Advertiser: selling stone",
            "[320] [MVP+] b2dderr: buying prismapump",
            "[70] [VIP] Tecnoisnoob: SELLING REJUVENATE 5 Book on ah!",
            "[144] [VIP] Player1: Hey, Visit my Island, i spent lots of time to build it! I also made donate room! <<<<<<<<<<<<<<<<<<<");

    /** Source: SkyHanni ChatFilter.kt, SkyOcean BlazetekkHider.kt; OBSERVED */
    static final TextPattern RADIO = TextPattern.anchored("chat.filter.radio", "Your radio ",
            "Your radio (?:(?<weak>is weak\\. Find another enjoyer to boost it\\.)|(?<strong>signal is strong!)"
                    + "|(?<lost>lost signal\\. There's too many enjoyers on this channel\\.))",
            "Your radio is weak. Find another enjoyer to boost it.",
            "Your radio signal is strong!",
            "Your radio lost signal. There's too many enjoyers on this channel.");

    /** Source: SkyHanni ChatFilter.kt unmineable-tree; OBSERVED */
    static final TextPattern TREES = TextPattern.of("chat.filter.trees",
            "(?:You cannot damage a tree while it is regenerating|The toughness of this tree is way too high)!",
            "You cannot damage a tree while it is regenerating!", "The toughness of this tree is way too high!");
    /** Source: SkyHanni ChatFilter.kt redundant-comments, swoop-axe-message; OBSERVED */
    static final TextPattern HUNTING = TextPattern.of("chat.filter.hunting",
            "(?:Mochibear ate too much and passed out! You caught it!"
                    + "|You caught yourself an invisibug! The shard was sent to your Hunting Box!"
                    + "|The Frog is exhausted\\.\\.\\."
                    + "|\\[NPC\\] Swoop: Wow! I forgot to tell you, monsters around here can only take damage from Axes!)",
            "Mochibear ate too much and passed out! You caught it!",
            "You caught yourself an invisibug! The shard was sent to your Hunting Box!",
            "The Frog is exhausted...",
            "[NPC] Swoop: Wow! I forgot to tell you, monsters around here can only take damage from Axes!");
    /** Source: Skyblocker CritterCaptureFilter.java, SkyHanni AttributeShardsData.kt captured.shard; OBSERVED */
    static final TextPattern CAPTURES = TextPattern.anchored("chat.filter.captures", "CAPTURE!",
            "(?:\\p{Co} )?CAPTURE! .+", "CAPTURE! You caught a Strongarm and gained a Strongarm Shard!",
            "CAPTURE! You caught a Solsnatcher and gained 2x Solsnatcher Shard!");
    /** Source: Feesh HideLootshareMessages.kt and ShardsCaughtPublisher.kt, SBO DianaState.kt,
     * SkyHanni AttributeShardsData.kt loot.share.shard; OBSERVED */
    static final TextPattern LOOT_SHARE = TextPattern.anchored("chat.filter.loot_share", "LOOT SHARE",
            "LOOT SHARE!? You received .+ (?:for assisting " + PLAYER + "!?|from " + PLAYER + "(?: catching .+)?!)",
            "LOOT SHARE You received loot for assisting Schnabbelschnutz!",
            "LOOT SHARE! You received 3 Torrid Shards for assisting oorryyyxx!",
            "LOOT SHARE! You received an Alligator Shard for assisting KingOFFLies!",
            "LOOT SHARE! You received a Titanoboa Shard for assisting fshbowl_!",
            "LOOT SHARE! You received loot for assisting [MVP+] River_7!",
            "LOOT SHARE! You received 2x Parakeet Shard from Finch catching a Parakeet!");
    /** Source: Skyblocker LotteryFilter.java, LotteryFilterTest.java, BeekeeperFilter.java; live recording; OBSERVED */
    static final TextPattern LOTTERY = TextPattern.of("chat.filter.lottery",
            "(?:New day! Your (?:Lottery|Beekeeper) buff changed!"
                    + "|New buff: Gain .+(?:Sweep|(?:Fig|Mangrove|Helix) Fortune)\\."
                    + "|New buff: .*(?:Honeyhives?|Honeycomb|Critter|Trees lathered).*\\."
                    + "|You can disable this messaging by toggling (?:Lottery|Bee[Kk]eeper) in your /hotf!)",
            "New day! Your Lottery buff changed!", "New buff: Gain +50\u2618 Fig Fortune.",
            "New buff: Gain +50\u2618 Mangrove Fortune.", "New buff: Gain +5% \u222E Sweep.",
            "New buff: Gain +50\uE054 Helix Fortune.", "New buff: Gain +10 Sweep.",
            "You can disable this messaging by toggling Lottery in your /hotf!",
            "New day! Your Beekeeper buff changed!", "New buff: Honeyhives refill 20% faster.",
            "New buff: Gain 2x Honeycomb from Honeyhives and Trees lathered with Honeycomb.",
            "You can disable this messaging by toggling BeeKeeper in your /hotf!");
    static final TextPattern EGG_SPAWN = HoppityEggPatterns.SPAWN;
    /** Source: SkyHanni ChatFilter.kt factoryUpgradePatterns (wording, no captured example); OBSERVED */
    static final TextPattern FACTORY = TextPattern.of("chat.filter.factory",
            "(?:[^:]+ has been promoted to \\[[^\\]]+\\] [^:]+!"
                    + "|Your Rabbit Barn capacity has been increased to " + NUMBER + " Rabbits!"
                    + "|You will now produce " + NUMBER + " Chocolate per click!)",
            "Rabbit Bro has been promoted to [20] Employee!",
            "Your Rabbit Barn capacity has been increased to 240 Rabbits!",
            "You will now produce 5 Chocolate per click!");
    /** Source: SkyHanni ChatFilter.kt sacrificePatterns; OBSERVED. Your own lines read "You turned" and "You also received". */
    static final TextPattern SACRIFICES = TextPattern.of("chat.filter.sacrifices",
            "(?:SACRIFICE! (?!You turned )" + PLAYER + " turned .+ into " + NUMBER + " Dragon Essence!"
                    + "|BONUS LOOT! They also received .+ from their sacrifice!)",
            "SACRIFICE! [MVP++] Mikecraft1224 turned Young Dragon Boots into 40 Dragon Essence!",
            "BONUS LOOT! They also received Ritual Residue from their sacrifice!");
    /** Source: SkyHanni ChatFilter.kt parkourPatterns; OBSERVED. The finish time and what went wrong stay. */
    static final TextPattern PARKOUR = TextPattern.anchored("chat.filter.parkour", "parkour ",
            "(?:Started parkour .+|Reached checkpoint #\\d+ for parkour .+)!",
            "Started parkour cocoa!", "Reached checkpoint #4 for parkour cocoa!");
    /** Source: SkyHanni ChatFilter.kt eventPatterns; live recording 2026-12-17; VERIFIED */
    static final TextPattern EVENT_LEVEL = TextPattern.of("chat.filter.event_level",
            " *(?:You are now Event Level " + NUMBER + "!|You earned " + NUMBER + " Event Silver!|\\S LEVEL UP! \\S)",
            "                       You are now Event Level 63!", "                       You earned 26 Event Silver!",
            "                                # LEVEL UP! #");
    /** Source: SkyHanni ChatFilter.kt lobbyMessagesContains, uselessNotificationPatterns; OBSERVED */
    static final TextPattern NETWORK = TextPattern.of("chat.filter.network",
            "\\s*(?:HYPIXEL is hosting an? [A-Z ]+ tournament!|HYPIXEL [A-Z ]+ tournament is live!"
                    + "|You are still radiating with Generosity!"
                    + "|You tipped " + NUMBER + " players? in " + NUMBER + "(?: different)? games?!)[^:]*",
            "HYPIXEL is hosting a BED WARS DOUBLES tournament!", "HYPIXEL BED WARS DOUBLES tournament is live!",
            "HYPIXEL is hosting a TNT RUN tournament!", "You are still radiating with Generosity!",
            "You tipped 12 players in 9 different games!", "You tipped 1 player in 1 game!");
    /** Source: SkyHanni ChatFilter.kt seasonal-bundles, legacyItems; OBSERVED */
    static final TextPattern REMINDERS = TextPattern.of("chat.filter.reminders",
            "(?:You haven't claimed your \\w+ Rewards yet!"
                    + "|You currently have one or more Legacy Items in your inventory or sacks .+)",
            "You haven't claimed your Summer Rewards yet!",
            "You currently have one or more Legacy Items in your inventory or sacks that are no longer used throughout the game!"
                    + " Exchange them in the Legacy Trades menu, accessed through /legacytrades!");
    /** Only right after an unclaimed reward. Source: SkyHanni ChatFilter.kt seasonal-bundles; OBSERVED */
    static final TextPattern REWARD_NPC = TextPattern.of("chat.filter.reward_npc",
            "Talk to the .+ in the .+!", "Talk to the Summer Sloth in the Hub!",
            "Talk to the Random NPC in the Forbidden Zone!");
    /**
     * Source: SkyHanni GardenVisitorChat.kt visitorarrive; OBSERVED. The second example is the same line with another
     * visitor from that file.
     */
    static final TextPattern VISITORS = TextPattern.anchored("chat.filter.visitors", " has arrived on your Garden!",
            "(?<name>[^:]+?) has arrived on your Garden!", "Banker Broadjaw has arrived on your Garden!",
            "Resident Snooty has arrived on your Garden!");
    /** Hidden only for a name that waits on the Garden. Source: SkyHanni GardenVisitorChat.kt visitorchat; OBSERVED */
    static final TextPattern VISITOR_TALK = TextPattern.anchored("chat.filter.visitor_talk", "[NPC] ",
            "\\[NPC\\] (?<name>[^:]{1,40}): .*",
            "[NPC] Queen Mismyla: Oh, you refuse to work as well? I should have known.",
            "[NPC] Resident Snooty: I don't really converse with your kind, but today I'll make an exception.");

    static final TextPattern UNCOVERED = PayoutPatterns.FOUND;
    static final TextPattern PICKED = PayoutPatterns.PICKED;
    static final TextPattern LOOTED = PayoutPatterns.LOOTED;
    static final TextPattern SPADE = PayoutPatterns.SPADE;
    static final TextPattern METAL = io.github.maltenn.skyblockultimate.api.skyblock.MetalPatterns.FOUND;
    static final TextPattern POWER = PayoutPatterns.POWER;

    static final List<TextPattern> ALL = List.of(TRANSACTIONS, AUTOPET, HEALS, TELEPORT_PADS, SHOW_OFF,
            SLAYER_QUESTS, ORDER_SETUP, NPC_TIPS, BLOCKED_ACTIONS, SNOW_CANNON, PICKAXE_ABILITY, SMALL_NOTICES, BURROWS,
            RARE_CROP,
            GUILD_EXP, SKY_MALL, ANNOUNCEMENTS, WATCHDOG, DEATHS, DUNGEON_CLASS, DUNGEON_NOISE,
            ACHIEVEMENTS, BLANK_LINES, ADS, UNCOVERED, PICKED, LOOTED, POWER, METAL, SPADE, RADIO,
            TREES, HUNTING, CAPTURES, LOOT_SHARE, LOTTERY, EGG_SPAWN, FACTORY, SACRIFICES, PARKOUR,
            EVENT_LEVEL, NETWORK, REMINDERS, VISITORS);
    /** Only hidden by what came before them ({@link FilterMemory}), so no kind lists them. */
    static final List<TextPattern> FOLLOWING = List.of(REWARD_NPC, VISITOR_TALK);
}
