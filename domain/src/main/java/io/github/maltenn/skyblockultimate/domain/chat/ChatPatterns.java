package io.github.maltenn.skyblockultimate.domain.chat;

import io.github.maltenn.skyblockultimate.api.skyblock.AuctionPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.WeirdoPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

/** Whole cleaned chat lines, except ADS which matches only the public message body. */
public final class ChatPatterns {
    private static final String NAME = "[A-Za-z0-9_]{1,16}";
    private static final String RANK = "(?:\\[[A-Za-zዞ][A-Za-z0-9ዞ+ -]*\\] )?";
    private static final String PLAYER = RANK + NAME;
    private static final String EMBLEM = "(?:[\\p{S}\\p{Co}ᛝ] )?";
    private static final String SENDER = RANK + "(?<sender>" + NAME + ")";
    private static final String BODY = ": (?<message>.+)";
    private static final String GROUP = EMBLEM + SENDER + "(?: \\[[^\\]]+\\])?" + BODY;

    public static final TextPattern PARTY = TextPattern.of(
            "chat.channel.party", "Party > " + SENDER + "(?: \\p{S})?" + BODY,
            "Party > [MVP+] Name: hi", "Party > Name: hi", "Party > [MVP++] Name ✦: text");
    public static final TextPattern COOP = TextPattern.of(
            "chat.channel.coop", "Co-op > " + SENDER + BODY,
            "Co-op > [VIP] Name: hallo", "Co-op > Name: hallo");
    public static final TextPattern GUILD = TextPattern.of(
            "chat.channel.guild", "Guild > " + GROUP,
            "Guild > [MVP+] Name [Em]: text", "Guild > ⚔ [MVP++] Name: !warp", "Guild > Name [IRON]: 700 to go");
    public static final TextPattern OFFICER = TextPattern.of(
            "chat.channel.officer", "Officer > " + GROUP, "Officer > [MVP+] Name [Officer]: text");
    public static final TextPattern PRIVATE_FROM = TextPattern.of(
            "chat.channel.private_from", "From (?!stash: )" + SENDER + BODY, "From [MVP+] Name: Boop!", "From Name: hi", "From [ዞ] Name: hi");
    public static final TextPattern PRIVATE_TO = TextPattern.of(
            "chat.channel.private_to", "To " + SENDER + BODY, "To [MVP+] Name: danke", "To Name: ok");
    public static final TextPattern PUBLIC = TextPattern.of(
            "chat.channel.public",
            "(?!(?:Bits|Purse|Piggy|Brass|Copper|Motes): [\\d,.]+(?: \\(\\+[\\d,.]+\\))?$)"
                    + "(?:\\[\\d+\\] )?" + EMBLEM + SENDER + BODY,
            "[264] [MVP+] Name: text", "[12] Name: hello", "[301] ♫ [MVP++] Name: hey",
            "[MVP+] Name: text", "Name: text", "♫ [VIP] Name: hello");

    /** NPC dialogue; names may hold spaces ({@code [NPC] Bazaar Agent: ...}). */
    public static final TextPattern NPC = TextPattern.of(
            "chat.channel.npc", "\\[NPC\\] (?<sender>[A-Za-z0-9'. -]{1,32}?): (?<message>.+)",
            "[NPC] Jacob: Welcome to the Garden!", "[NPC] Bazaar Agent: Hello!", "[NPC] Name: hi");

    public static final TextPattern PARTY_INVITE = TextPattern.of(
            "chat.keep.party_invite", PLAYER + " has invited you to join (?:their|" + PLAYER + "'s) party!",
            "[MVP+] Name has invited you to join their party!", "Name has invited you to join [MVP+] Other's party!");
    public static final TextPattern TRADE_REQUEST = TextPattern.of(
            "chat.keep.trade_request",
            PLAYER + " has sent you a trade request\\.(?: Click here to accept!)?|You have sent a trade request to "
                    + PLAYER + "\\.",
            "[VIP] Name has sent you a trade request. Click here to accept!", "You have sent a trade request to Name.");
    public static final TextPattern FRIEND_REQUEST = TextPattern.of(
            "chat.keep.friend_request", "Friend request from " + PLAYER + "!?", "Friend request from [VIP] Name");
    public static final TextPattern GUILD_INVITE = TextPattern.of(
            "chat.keep.guild_invite", "(?:" + PLAYER + " has invited you|You have been invited) to join (?:the |their )?guild\\b.*",
            "Name has invited you to join their guild!", "You have been invited to join the guild Sky Players!");
    public static final TextPattern RARE_DROP = TextPattern.of(
            "chat.keep.rare_drop", "(?:(?:VERY |CRAZY )?RARE|PET|INSANE|PRAY TO RNGESUS) DROP!.*",
            "RARE DROP! Enchanted Bone", "PET DROP! Enderman", "VERY RARE DROP!", "CRAZY RARE DROP!",
            "INSANE DROP!", "PRAY TO RNGESUS DROP!");
    public static final TextPattern WARNING = TextPattern.of(
            "chat.keep.warning",
            "(?i)☠ .*|.*(?:warning|inventory is full).*|\\[Important\\] This server will restart soon.*",
            "☠ You died!", "WARNING! Low health", "WARNING: Your inventory is full!", "Your inventory is full!",
            "[Important] This server will restart soon: Scheduled Reboot");

    public static final TextPattern SEPARATORS = TextPattern.of(
            "chat.fold.separators", " *+(?:[-▬=─━⎯_▃] *+){8,}+| *", "", "--------", "▬ ▬ ▬ ▬ ▬ ▬ ▬ ▬");
    public static final TextPattern LOBBY = TextPattern.of(
            "chat.fold.lobby",
            "(?:>>> )?" + PLAYER + " joined the lobby!(?: <<<)?"
                    + "|Welcome to Hypixel SkyBlock!|Latest update: SkyBlock v.+"
                    + "|Sending to server \\w+\\.\\.\\.|Warping(?: using transfer token| you to your SkyBlock island)?\\.\\.\\."
                    + "|Request join for .+ #\\d+ \\(\\w+\\)\\.\\.\\."
                    + "|You are playing on profile: [\\w ]+(?: \\((?:Co-op|Ironman|Stranded|Bingo)\\))?|Profile ID: [a-fA-F0-9.-]+"
                    + "|\\[WATCHDOG ANNOUNCEMENT\\]|Watchdog has banned [\\d,]+ players in the last 7 days\\."
                    + "|Staff have banned an additional [\\d,]+ in the last 7 days\\."
                    + "|Blacklisted modifications are a bannable offense!",
            "[MVP+] Name joined the lobby!", ">>> [MVP++] Name joined the lobby! <<<",
            "Welcome to Hypixel SkyBlock!", "Latest update: SkyBlock v0.20.3 - The Foraging Update",
            "Sending to server mini123A...", "Warping using transfer token...", "Warping...", "Warping you to your SkyBlock island...",
            "Request join for Hub #12 (mini55B)...", "You are playing on profile: Apple",
            "You are playing on profile: Blueberry (Co-op)", "Profile ID: 1234-abcd",
            "[WATCHDOG ANNOUNCEMENT]", "Watchdog has banned 5,432 players in the last 7 days.",
            "Staff have banned an additional 1,234 in the last 7 days.", "Blacklisted modifications are a bannable offense!");
    public static final TextPattern ABILITY = TextPattern.of(
            "chat.fold.ability",
            "This ability is on cooldown for \\d+(?:\\.\\d+)?s\\.|No more charges, next one in \\d+(?:\\.\\d+)?s!"
                    + "|\\+\\d+ Kill Combo(?: .+)?"
                    + "|Your Kill Combo has expired! You reached a \\d+ Kill Combo!"
                    + "|(?:You healed yourself|" + PLAYER + " healed you) for [\\d,]+ health!"
                    + "|Autopet equipped your \\[Lvl \\d+\\] .+! VIEW RULE"
                    + "|Warped from the .+? Teleport Pad to the .+ Teleport Pad!|There are blocks in the way!"
                    + "|Your .+? hit \\d+ enem(?:y|ies) for [\\d,.]+ damage\\."
                    + "|This item is on cooldown(?: for \\d+(?:\\.\\d+)?s)?\\.?"
                    + "|You do not have enough mana to do this!|Whoa! Slow down there!",
            "This ability is on cooldown for 3s.", "No more charges, next one in 13.2s!", "No more charges, next one in 12s!", "+50 Kill Combo", "+5 Kill Combo +3% ✯ Magic Find",
            "Your Kill Combo has expired! You reached a 15 Kill Combo!", "You healed yourself for 1,234 health!",
            "Name healed you for 500 health!", "Autopet equipped your [Lvl 100] Golden Dragon! VIEW RULE",
            "Warped from the Hub Teleport Pad to the Farm Teleport Pad!", "There are blocks in the way!",
            "Your Implosion hit 3 enemies for 1,234,567.8 damage.", "Your Wither Impact hit 1 enemy for 52,000 damage.",
            "This item is on cooldown.", "This item is on cooldown for 2s.", "You do not have enough mana to do this!",
            "Whoa! Slow down there!");
    public static final TextPattern ADS = TextPattern.of(
            "chat.fold.ads", "(?i).*(?:/visit|\\b(?:visit (?:me|my island)|lowballing|buying|selling|(?:check|on|at|in) my (?:ah|bin)|party finder))\\b.*"
                    + "|(?i)(?:(?:i|im|i am|i'm|(?:is )?any(?: ?one|1)) )?(?:buy|sell|lowball|trade|trading)\\b.*"
                    + "|.*(.)\\1{7,}.*",
            "I am trading", "on my bin", ">>>>>>>>", "visit me", "/visit Name", "visit my island", "LOWBALLING", "buying", "Selling items", "check my ah", "party finder");
    public static final TextPattern SKY_MALL = TextPattern.of(
            "chat.fold.sky_mall",
            "New day! Your (?:Sky Mall|Lottery) buff changed!|New buff: .+"
                    + "|You can disable this messaging by toggling Sky Mall in your /hotm!",
            "New day! Your Sky Mall buff changed!", "New buff: Gain +100 ⸕ Mining Speed.",
            "New day! Your Lottery buff changed!", "New buff: Gain +20 Helix Fortune.", "New buff: Gain 5x Titanium drops",
            "You can disable this messaging by toggling Sky Mall in your /hotm!");

    public static final TextPattern SACKS = TextPattern.of(
            "chat.fold.sacks", "\\[Sacks\\] [+-][\\d,]+ items?(?:, -[\\d,]+ items?)?\\. \\(Last \\d+s\\.\\)",
            "[Sacks] +1 item. (Last 20s.)", "[Sacks] +1,204 items. (Last 30s.)", "[Sacks] +12 items, -3 items. (Last 30s.)",
            "[Sacks] -5 items. (Last 30s.)");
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
    public static final TextPattern PRESENCE = TextPattern.of(
            "chat.fold.presence",
            "(?:Friend|Guild) > " + NAME + " (?:joined|left)\\."
                    + "|You earned [\\d,]+ (?:GEXP|Event EXP)(?: \\+ [\\d,]+ Event EXP)? from playing SkyBlock!",
            "You earned 12 Event EXP from playing SkyBlock!", "Friend > Name joined.", "Guild > Name left.", "You earned 12 GEXP + 6 Event EXP from playing SkyBlock!",
            "You earned 1,234 GEXP from playing SkyBlock!");

    private ChatPatterns() {
    }

    public static void register(PatternCatalog catalog) {
        catalog.observed("Skyblocker ThreeWeirdos.java", WeirdoPatterns.NPC);
        catalog.observed("SkyHanni DungeonChatFilter.kt", WeirdoPatterns.SOLVED);
        catalog.unverified(WeirdoPatterns.FAILED);
        for (WeirdoPatterns clause : WeirdoPatterns.values()) {
            switch (clause) {
                case SELF_HOLDS, SELF_NOT, OTHER_HOLDS, OTHER_NOT, NONE_HOLD, BOTH_TRUTHFUL,
                        ALL_TRUTHFUL, SOME_LIAR, SELF_TRUTHFUL ->
                        catalog.observed("Skyblocker ThreeWeirdos.java", clause.pattern());
                default -> catalog.unverified(clause.pattern());
            }
        }
        catalog.observed("SkyHanni PlayerChatManager.kt", PARTY, COOP, GUILD, PRIVATE_FROM, PRIVATE_TO, PUBLIC);
        catalog.observed("SkyHanni VanquisherWaypointShare.kt", OFFICER);
        catalog.observed("SkyHanni CrystalNucleusChatFilter.kt", NPC);
        catalog.observed("SkyHanni AcceptLastPartyInvite.kt", PARTY_INVITE);
        catalog.observed("SkyHanni RareDropMessages.kt", RARE_DROP);
        catalog.observed("SkyHanni ChatFilter.kt", SEPARATORS, LOBBY, TRAVEL, PRESENCE);
        catalog.observed("SkyHanni FishingProfitTracker.kt, ChatFilter.kt, RareDropMessages.kt, AttributeShardsData.kt, Feesh TreasureCatchPublisher.kt",
                io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns.CATCH);
        catalog.observed("Skyblocker AbilityFilterTest.java / SkyHanni ChatFilter.kt", ABILITY);
        catalog.observed("Skyblocker AdFilter.java", ADS);
        catalog.observed("Skyblocker SkyMallFilterTest.java", SKY_MALL);
        catalog.observed("SkyHanni AuctionOutbidWarning.kt", AuctionPatterns.OUTBID);
        catalog.observed("SkyHanni PurseApi.kt", AuctionPatterns.COLLECTED);
        catalog.observed("SkyHanni ShortenCoins.kt", AuctionPatterns.SOLD);
        catalog.unverified(AuctionPatterns.BID_PLACED,
                TRADE_REQUEST, FRIEND_REQUEST, GUILD_INVITE, WARNING);
        catalog.add(SACKS, Confidence.VERIFIED, "live recording 2026-12-14 (testkit recordings/live)");
    }
}
