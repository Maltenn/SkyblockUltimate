package io.github.maltenn.skyblockultimate.domain.chat;

import io.github.maltenn.skyblockultimate.api.skyblock.AuctionPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.DyePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.RiftRacePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.NpcSalePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.StashPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.LoadoutChatPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.MinionChatPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.PiggyPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SacrificePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.WeirdoPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.RelayPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

/** Whole cleaned chat lines, except ADS which matches only the public message body. */
public final class ChatPatterns {
    private static final String NAME = "[A-Za-z0-9_]{1,16}";
    private static final String RANK = "(?:\\[[A-Za-zዞ][A-Za-z0-9ዞ+ -]*\\] )?";
    private static final String PLAYER = RANK + NAME;
    /**
     * Any symbol or foreign letter ({@code ツ}, {@code ᛝ}, {@code ⸎}). {@link io.github.maltenn.skyblockultimate.domain.text.CleanText}
     * drops emoji and private-use ones and leaves the space behind them.
     */
    private static final String EMBLEM = "(?:[\\p{S}\\p{Co}⸎※[\\p{L}&&[^A-Za-z]]]? )?";
    /** After the name: the Crimson Isle faction (Odin ChatCommands.kt, TemporaryWaypoints.kt) or the profile type. */
    private static final String BADGE = "(?: [\\p{S}ቾ])?";
    /** Behind a level or a channel. A quarter of the level emblems are letters or punctuation (Skyblocker
     * Constants.LEVEL_EMBLEMS), and of a private-use or emoji one the cleaned line keeps only the space. */
    private static final String ANY_EMBLEM = "(?:[^\\s\\[\\]A-Za-z0-9_]? )?";
    private static final String SENDER = RANK + "(?<sender>" + NAME + ")";
    private static final String BODY = ": (?<message>.+)";
    /** Private-island ranks and the guest mark ({@code [Buddy ツ]}, {@code [✌]}) before the Hypixel rank. */
    private static final String ISLAND_RANKS = "(?:\\[[^\\]\\d][^\\]]{0,23}\\] ){0,2}";
    private static final String GROUP = ANY_EMBLEM + SENDER + "(?: \\[[^\\]]+\\])?" + BODY;

    /** Source: SkyHanni PlayerChatManager.kt, Odin ChatCommands.kt (badges ቾ and ⚒ after the name); OBSERVED */
    public static final TextPattern PARTY = TextPattern.of(
            "chat.channel.party", "Party > " + EMBLEM + SENDER + BADGE + BODY,
            "Party > [MVP+] Name: hi", "Party > Name: hi", "Party > [MVP++] Name ✦: text",
            "Party > [MVP+] Name ቾ: !warp", "Party > Name ⚒: !warp");
    /** Source: SkyHanni PlayerChatManager.kt, SBO PartyCommandsTest.kt (♲ before the rank), Odin ChatCommands.kt; OBSERVED */
    public static final TextPattern COOP = TextPattern.of(
            "chat.channel.coop", "Co-op > " + EMBLEM + SENDER + BADGE + BODY,
            "Co-op > [VIP] Name: hallo", "Co-op > Name: hallo",
            "Co-op > ♲ [MVP+] Name: !since chim", "Co-op > ♲ Name: !since chim", "Co-op > Name ቾ: hallo");
    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    public static final TextPattern GUILD = TextPattern.of(
            "chat.channel.guild", "Guild > " + GROUP,
            "Guild > [MVP+] Name [Em]: text", "Guild > ⚔ [MVP++] Name: !warp", "Guild > Name [IRON]: 700 to go",
            "Guild > [MVP++] Name [IRON]: bat pet clueless", "Guild > [MVP+] Name [Iron]: h");
    /** Source: SkyHanni VanquisherWaypointShare.kt; OBSERVED */
    public static final TextPattern OFFICER = TextPattern.of(
            "chat.channel.officer", "Officer > " + GROUP, "Officer > [MVP+] Name [Officer]: text");
    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    public static final TextPattern PRIVATE_FROM = TextPattern.of(
            "chat.channel.private_from", "From (?!stash: )" + SENDER + BODY, "From [MVP+] Name: Boop!", "From Name: hi", "From [ዞ] Name: hi");
    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    public static final TextPattern PRIVATE_TO = TextPattern.of(
            "chat.channel.private_to", "To " + SENDER + BODY, "To [MVP+] Name: danke", "To Name: ok");
    /**
     * Public chat: SkyBlock level, emblem, private-island ranks, Hypixel rank, name, then an optional
     * profile badge. Source: SkyHanni PlayerChatManager.kt (global, privateislandrank, privateislandguest),
     * Odin TemporaryWaypoints.kt and Skysoft PlayerBadges.kt (badges); OBSERVED
     */
    public static final TextPattern PUBLIC = TextPattern.of(
            "chat.channel.public",
            "(?!(?:Bits|Purse|Piggy|Brass|Copper|Motes): [\\d,.]+(?: \\(\\+[\\d,.]+\\))?$)"
                    + "(?:\\[\\d+\\] " + ANY_EMBLEM + "|" + EMBLEM + ")" + ISLAND_RANKS + SENDER + "(?: [♲Ⓑ☀⚒ቾ])?" + BODY,
            "[264] [MVP+] Name: text", "[12] Name: hello", "[301] ♫ [MVP++] Name: hey",
            "[MVP+] Name: text", "Name: text", "♫ [VIP] Name: hello", "[233] ✿ [VIP] Name: thats not mine too",
            "[164] ᛝ Name: hi", "♫ [Buddy ツ] [MVP+] Name: hi", "♫ [✌] [Gamer] [MVP+] Name: hi",
            "[256] ⚡ [MVP+] Name: advertisement", "[264] [MVP+] Name ቾ: text", "[264] Name ⚒: text",
            "[480] ツ [MVP+] Name: hi", "[12]  Name: hi", "[300] α [MVP+] Name: a", "[290] ⸕ Name: hi");

    /** NPC dialogue; names may hold spaces ({@code [NPC] Bazaar Agent: ...}). Source: SkyHanni CrystalNucleusChatFilter.kt; OBSERVED */
    public static final TextPattern NPC = TextPattern.of(
            "chat.channel.npc", "\\[NPC\\] (?<sender>[A-Za-z0-9'. -]{1,32}?): (?<message>.+)",
            "[NPC] Jacob: Welcome to the Garden!", "[NPC] Bazaar Agent: Hello!", "[NPC] Name: hi");

    /** Source: SkyHanni AbiphoneFeatures.kt (callRingPattern); OBSERVED */
    public static final TextPattern RING = TextPattern.of(
            "chat.phone.ring", "✆ (?:RING\\.{3} *){1,3}(?:\\[PICK UP\\])?",
            "✆ RING... [PICK UP]", "✆ RING... RING...  [PICK UP]", "✆ RING... RING... RING...");

    /** Bosses and talking mobs and crops: no player has these ranks, and in SkyBlock a player's line starts with a level.
     * Source: SkyHanni DungeonChatFilter.kt, PhantomleafSolver.kt, HideyhoFinder.kt / Skyblocker Trivia.java; OBSERVED */
    public static final TextPattern SPEAKER = TextPattern.of(
            "chat.channel.speaker", "\\[(?:BOSS|MOB|CROP|STATUE)\\] [^:]{1,32}: .+",
            "[BOSS] Sadan: ENOUGH!", "[CROP] Phantomleaf: You found me!");

    /** Source: SkyHanni AcceptLastPartyInvite.kt, Skyblocker AcceptRepartyTest.java; OBSERVED */
    public static final TextPattern PARTY_INVITE = TextPattern.of(
            "chat.keep.party_invite", PLAYER + " has invited you to join (?:their|" + PLAYER + "'s) party!",
            "[MVP+] Name has invited you to join their party!", "Name has invited you to join [MVP+] Other's party!");
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern TRADE_REQUEST = TextPattern.of(
            "chat.keep.trade_request",
            PLAYER + " has sent you a trade request\\.(?: Click here to accept!)?|You have sent a trade request to "
                    + PLAYER + "\\.",
            "[VIP] Name has sent you a trade request. Click here to accept!", "You have sent a trade request to Name.");
    /** Source: Skysoft ChatTabMessageRouter.kt (wording, no captured example); OBSERVED */
    public static final TextPattern FRIEND_REQUEST = TextPattern.of(
            "chat.keep.friend_request", "Friend request from " + PLAYER + "!?", "Friend request from [VIP] Name");
    /** Source: Skysoft ChatTabMessageRouter.kt (wording, no captured example); OBSERVED */
    public static final TextPattern GUILD_INVITE = TextPattern.of(
            "chat.keep.guild_invite", "(?:" + PLAYER + " has invited you|You have been invited) to join .{0,40}?guild\\b.*",
            "Name has invited you to join their guild!", "You have been invited to join the guild Sky Players!",
            "You have been invited to join [MVP+] Name's guild!", "[VIP] Name has invited you to join their guild, Sky Players!");
    /** Source: SkyHanni RareDropMessages.kt; OBSERVED */
    public static final TextPattern RARE_DROP = TextPattern.of(
            "chat.keep.rare_drop", "(?:(?:VERY |CRAZY )?RARE|PET|INSANE|PRAY TO RNGESUS) DROP!.*",
            "RARE DROP! Enchanted Bone", "PET DROP! Enderman", "VERY RARE DROP!", "CRAZY RARE DROP!",
            "INSANE DROP!", "PRAY TO RNGESUS DROP!", "PET DROP! Baby Yeti (+168% ✯ Magic Find)",
            "RARE DROP! Enchanted Book (+208% ✯ Magic Find)");
    /** Source: no reference; UNVERIFIED, except the death line (live recording 2026-12-17) */
    public static final TextPattern WARNING = TextPattern.of(
            "chat.keep.warning",
            "(?i)☠ .*|.*(?:warning|inventory is full).*|\\[Important\\] This server will restart soon.*",
            "☠ Player1 was killed by Revenant Horror V.", "☠ You died!", "WARNING! Low health", "WARNING: Your inventory is full!", "Your inventory is full!",
            "[Important] This server will restart soon: Scheduled Reboot");

    /** Source: SkyHanni ChatFilter.kt; live recording 2026-12-14; VERIFIED */
    public static final TextPattern SEPARATORS = io.github.maltenn.skyblockultimate.api.text.ChatFormatPatterns.SEPARATORS;
    /** Source: SkyHanni ChatFilter.kt, WatchdogHider.kt, Skyblocker ChatRulesHandlerTest.java; live recording 2026-12-14; VERIFIED */
    public static final TextPattern LOBBY = TextPattern.of(
            "chat.fold.lobby",
            "(?:>>> )?" + PLAYER + " (?:joined|(?:spooked|slid) into) the lobby!(?: <<<)?"
                    + "|Welcome to Hypixel SkyBlock!|Latest update: SkyBlock v.+"
                    + "|Sending to server \\w+\\.\\.\\.|Warping(?: using transfer token| you to your SkyBlock island)?\\.\\.\\."
                    + "|Request join for .+\\.\\.\\."
                    + "|You are playing on profile: [\\w -]+(?: \\((?:Co-op|Ironman|Stranded|Bingo)\\))?|Profile ID: [a-fA-F0-9.-]+"
                    + "|\\[WATCHDOG ANNOUNCEMENT\\]|Watchdog has banned [\\d,]+ players in the last 7 days\\."
                    + "|Staff have banned an additional [\\d,]+ in the last 7 days\\."
                    + "|Blacklisted modifications are a bannable offense!",
            "[MVP+] Name joined the lobby!", ">>> [MVP++] Name joined the lobby! <<<",
            "Welcome to Hypixel SkyBlock!", "Latest update: SkyBlock v0.20.3 - The Foraging Update",
            "Sending to server mini123A...", "Warping using transfer token...", "Warping...", "Warping you to your SkyBlock island...",
            "Request join for Hub #12 (mini55B)...", "Request join for Dungeon Hub #3 (mini12C)...",
            "You are playing on profile: Apple", "You are playing on profile: 691d6a3b-23ea-4541-80b5-771facc73b16",
            "[MVP++] Name spooked into the lobby!", "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16",
            "You are playing on profile: Blueberry (Co-op)", "Profile ID: 1234-abcd",
            "[WATCHDOG ANNOUNCEMENT]", "Watchdog has banned 5,432 players in the last 7 days.",
            "Staff have banned an additional 1,234 in the last 7 days.", "Blacklisted modifications are a bannable offense!");
    private static final String COMBO_COUNT = "(?:\\d++|\\d{1,3}(?:,\\d{3})++|\\d{1,3}(?:\\.\\d{3})++)";
    /** Source: Skyblocker AbilityFilterTest.java, ComboFilterTest.java, HealFilterTest.java, AutopetFilterTest.java, TeleportPadFilterTest.java, AoteFilterTest.java; SkyHanni ChatFilter.kt, GhostTracker.kt; OBSERVED */
    public static final TextPattern ABILITY = TextPattern.of(
            "chat.fold.ability",
            "This ability is on cooldown for \\d+(?:\\.\\d+)?s\\.|No more charges, next one in \\d+(?:\\.\\d+)?s!"
                    + "|\\+" + COMBO_COUNT + " Kill Combo(?: .+)?"
                    + "|Your Kill Combo has expired! You reached a " + COMBO_COUNT + " Kill Combo!"
                    + "|(?:You healed yourself|" + PLAYER + " healed you) for [\\d,]+(?:\\.\\d+)? health!"
                    + "|Autopet equipped your \\[Lvl \\d+\\] .+! VIEW RULE(?: \\(\\d+\\))?"
                    + "|Warped from the .+? Teleport Pad to the .+ Teleport Pad!|This Teleport Pad does not have a destination set!"
                    + "|There are blocks in the way!"
                    + "|Your .+? hit \\d+ enem(?:y|ies) for [\\d,.]+ damage\\."
                    + "|This item is on cooldown(?: for \\d+(?:\\.\\d+)?s)?\\.?"
                    + "|You do not have enough mana to do this!|Whoa! Slow down there!",
            "This ability is on cooldown for 3s.", "No more charges, next one in 13.2s!", "No more charges, next one in 12s!", "+50 Kill Combo", "+5 Kill Combo +3% ✯ Magic Find",
            "+1,000 Kill Combo", "Your Kill Combo has expired! You reached a 11 Kill Combo!",
            "Your Kill Combo has expired! You reached a 32 Kill Combo!",
            "Your Kill Combo has expired! You reached a 1,187 Kill Combo!",
            "Your Kill Combo has expired! You reached a 15 Kill Combo!", "You healed yourself for 1,234 health!",
            "Name healed you for 500 health!", "Autopet equipped your [Lvl 100] Golden Dragon! VIEW RULE",
            "Warped from the Hub Teleport Pad to the Farm Teleport Pad!", "There are blocks in the way!",
            "Your Implosion hit 3 enemies for 1,234,567.8 damage.", "Your Wither Impact hit 1 enemy for 52,000 damage.",
            "This item is on cooldown.", "This item is on cooldown for 2s.", "You do not have enough mana to do this!",
            "Whoa! Slow down there!", "You healed yourself for 18.3 health!", "H3aler_ healed you for 56 health!",
            "+10 Kill Combo +10 coins per kill", "+20 Kill Combo +15☯ Combat Wisdom", "This ability is on cooldown for 42s.",
            "Autopet equipped your [Lvl 85] Tiger! VIEW RULE", "This Teleport Pad does not have a destination set!");
    /** Source: Skyblocker AdFilter.java, AdFilterTest.java; live recording 2026-12-14; VERIFIED */
    public static final TextPattern ADS = TextPattern.of(
            "chat.fold.ads", "(?i).*(?:/visit|\\b(?:visit (?:me|my island)|lowballing|buying|selling|(?:check|on|at|in) my (?:ah|bin)|party finder))\\b.*"
                    + "|(?i)(?:(?:i|im|i am|i'm|(?:is )?any(?: ?one|1)) )?(?:buy|sell|lowball|trade|trading)\\b.*"
                    + "|.*(.)\\1{7,}.*",
            "I am trading", "on my bin", ">>>>>>>>", "visit me", "/visit Name", "visit my island", "LOWBALLING", "buying", "Selling items", "check my ah", "party finder");
    /** Source: Skyblocker SkyMallFilterTest.java, LotteryFilterTest.java; live recording 2026-12-14; VERIFIED */
    public static final TextPattern SKY_MALL = TextPattern.of(
            "chat.fold.sky_mall",
            "New day! Your (?:Sky Mall|Lottery) buff changed!|New buff: .+"
                    + "|You can disable this messaging by toggling (?:Sky Mall in your /hotm|Lottery in your /hotf)!",
            "You can disable this messaging by toggling Lottery in your /hotf!", "New day! Your Sky Mall buff changed!", "New buff: Gain +100 ⸕ Mining Speed.",
            "New day! Your Lottery buff changed!", "New buff: Gain +20 Helix Fortune.", "New buff: Gain +50 Helix Fortune.",
            "New buff: -20% Pickaxe Ability cooldowns.", "New buff: 10x chance to find Golden and Diamond Goblins.", "New buff: Gain 5x Titanium drops",
            "You can disable this messaging by toggling Sky Mall in your /hotm!");

    /** Source: live recording 2026-12-14; VERIFIED */
    public static final TextPattern SACKS = TextPattern.of(
            "chat.fold.sacks", "\\[Sacks\\] [+-][\\d,]+ items?(?:, -[\\d,]+ items?)?\\. \\(Last \\d+s\\.\\)",
            "[Sacks] +1 item. (Last 20s.)", "[Sacks] +1,204 items. (Last 30s.)", "[Sacks] +12 items, -3 items. (Last 30s.)",
            "[Sacks] -5 items. (Last 30s.)", "[Sacks] +1 item. (Last 5s.)");
    /** Source: SkyHanni ChatFilter.kt; live recording 2026-12-14; VERIFIED */
    public static final TextPattern TRAVEL = TextPattern.of(
            "chat.fold.travel",
            "Warping you to .+\\.\\.\\.|Sending a visit request\\.\\.\\.|Finding player\\.\\.\\."
                    + "|You are already connected to this server!?|Evacuating to Hub\\.\\.\\."
                    + "|Your spawn location was obstructed so you were spawned at the highest non-obstructed point!"
                    + "|This menu has been throttled! Please slow down\\.\\.\\.",
            "Warping you to the Garden...", "Sending a visit request...", "Finding player...",
            "You are already connected to this server", "Evacuating to Hub...",
            "Your spawn location was obstructed so you were spawned at the highest non-obstructed point!",
            "This menu has been throttled! Please slow down...");
    /** Source: SkyHanni ChatFilter.kt; live recording 2026-12-14; VERIFIED */
    public static final TextPattern PRESENCE = TextPattern.of(
            "chat.fold.presence",
            "(?:Friend|Guild) > " + NAME + " (?:joined|left)\\."
                    + "|You earned [\\d,]+ (?:GEXP|Event EXP)(?: \\+ [\\d,]+ Event EXP)? from playing SkyBlock!",
            "You earned 12 Event EXP from playing SkyBlock!", "Friend > Name joined.", "Guild > Name left.", "You earned 12 GEXP + 6 Event EXP from playing SkyBlock!",
            "You earned 1,234 GEXP from playing SkyBlock!", "You earned 23 GEXP + 69 Event EXP from playing SkyBlock!",
            "You earned 2 GEXP + 210 Event EXP from playing SkyBlock!");

    private ChatPatterns() {
    }

    public static void register(PatternCatalog catalog) {
        catalog.observed("SkyHanni GFSPiggyBank.kt / SkyOcean PiggyBankRepairHelper.kt", PiggyPatterns.DAMAGE);
        catalog.observed("SkyHanni MinionFeatures.kt (minion.chat.pickup)", MinionChatPatterns.PICKED_UP);
        catalog.observed("SkyHanni RiftGunthersRace.kt", RiftRacePatterns.START, RiftRacePatterns.FINISH,
                RiftRacePatterns.CANCEL);
        catalog.observed("SkyHanni DraconicSacrificeTracker.kt, ChatFilter.kt",
                SacrificePatterns.OWN, SacrificePatterns.BONUS);
        catalog.observed(io.github.maltenn.skyblockultimate.api.text.ChatFormatPatterns.SOURCE,
                io.github.maltenn.skyblockultimate.api.text.ChatFormatPatterns.PREFIX);
        catalog.observed("Skyblocker ThreeWeirdos.java", WeirdoPatterns.NPC);
        catalog.observed("SkyHanni Relay.kt", RelayPatterns.JOBS.toArray(TextPattern[]::new));
        catalog.observed("SkyHanni TiaRelayWaypoints.kt", RelayPatterns.FINISHED);
        catalog.observed("SkyHanni DungeonChatFilter.kt", WeirdoPatterns.SOLVED);
        catalog.observed("Odin PuzzleSolvers.kt (failRegex, any puzzle)", WeirdoPatterns.FAILED);
        // The clauses split an NPC's sentence into logical parts. No reference reads clauses: Skyblocker
        // ThreeWeirdos.java and Odin WeirdosSolver.kt match whole sentences (the dungeons keys
        // chat.dungeon.weirdos.answer and .wrong), so every clause stays unverified until a recording.
        for (WeirdoPatterns clause : WeirdoPatterns.values()) {
            catalog.unverified(clause.pattern());
        }
        catalog.observed("SkyHanni PlayerChatManager.kt", PARTY, COOP, GUILD, PRIVATE_FROM, PRIVATE_TO, PUBLIC);
        catalog.observed("SkyHanni VanquisherWaypointShare.kt", OFFICER);
        catalog.observed("SkyHanni CrystalNucleusChatFilter.kt", NPC);
        catalog.observed("SkyHanni AbiphoneFeatures.kt", RING);
        catalog.observed("SkyHanni DungeonChatFilter.kt, PhantomleafSolver.kt, HideyhoFinder.kt / Skyblocker Trivia.java", SPEAKER);
        catalog.observed("SkyHanni AcceptLastPartyInvite.kt, Skyblocker AcceptRepartyTest.java", PARTY_INVITE);
        catalog.observed("Skysoft ChatTabMessageRouter.kt", FRIEND_REQUEST, GUILD_INVITE);
        catalog.observed("SkyHanni RareDropMessages.kt", RARE_DROP);
        catalog.observed("Feesh RareDropsPublisher.kt, SBO ArchfiendHelmet.kt", HelmetPatterns.ALL.toArray(TextPattern[]::new));
        catalog.observed("Feesh RareDropsPublisher.kt", DyePatterns.SHARED);
        catalog.observed("Skyblocker DyeSpecialEffects.java, DyeSpecialEffectsTest.java", DyePatterns.FOUND);
        catalog.observed("SkyHanni ChatFilter.kt", SEPARATORS, TRAVEL, PRESENCE);
        catalog.observed("SkyHanni ChatFilter.kt, WatchdogHider.kt, Skyblocker ChatRulesHandlerTest.java", LOBBY);
        catalog.observed("SkyHanni FishingProfitTracker.kt, ChatFilter.kt, RareDropMessages.kt, AttributeShardsData.kt, Feesh TreasureCatchPublisher.kt",
                io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns.CATCH);
        catalog.observed("Feesh ChumBucketAutoPickupAlert.kt CHUM_BUCKET_PICKED_UP_MESSAGE",
                io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns.CHUM);
        catalog.unverified(io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns.CHUMCAP);
        catalog.observed("Feesh ConsumablesPublishers.kt MOBY_DUCK_CONSUMED_MESSAGE",
                io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns.MOBY);
        catalog.observed("Skyblocker AbilityFilterTest.java, ComboFilterTest.java / SkyHanni ChatFilter.kt, GhostTracker.kt", ABILITY);
        catalog.observed("Skyblocker AdFilter.java", ADS);
        catalog.observed("Skyblocker SkyMallFilterTest.java", SKY_MALL);
        catalog.observed("SkyHanni StashCompact.kt", StashPatterns.COUNT, StashPatterns.TYPES,
                StashPatterns.PICKUP, StashPatterns.ADDED);
        catalog.observed("SkyHanni PlayerChatManager.kt", StashPatterns.FROM);
        catalog.observed("SkyHanni AuctionOutbidWarning.kt", AuctionPatterns.OUTBID);
        catalog.observed("SkyHanni PurseApi.kt", AuctionPatterns.COLLECTED);
        catalog.observed("SkyHanni ShortenCoins.kt", AuctionPatterns.SOLD);
        catalog.add(NpcSalePatterns.SOLD, Confidence.OBSERVED, "live recording 2026-12-17, SkyHanni NpcDayLimitTracker.kt");
        catalog.observed("Feesh InventoryItemPickupPublisher.kt", NpcSalePatterns.BUYBACK);
        catalog.unverified(AuctionPatterns.BID_PLACED, TRADE_REQUEST, WARNING);
        catalog.add(LoadoutChatPatterns.EQUIPPED, Confidence.VERIFIED, "live recording 2026-12-30 (silent recordings, three swaps)");
        catalog.unverified(LoadoutChatPatterns.RENAMED);
        catalog.add(SACKS, Confidence.VERIFIED, "live recording 2026-12-14 (testkit recordings/live)");
    }
}
