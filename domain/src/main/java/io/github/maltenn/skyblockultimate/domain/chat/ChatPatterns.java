package io.github.maltenn.skyblockultimate.domain.chat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.LiveEvidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

/** Whole cleaned chat lines, except ADS which matches only the public message body. */
public final class ChatPatterns {
    private static final String NAME = "[A-Za-z0-9_]{1,16}";
    private static final String RANK = "(?:\\[[A-Za-z][A-Za-z0-9+ -]*\\] )?";
    private static final String PLAYER = RANK + NAME;
    private static final String EMBLEM = "(?:\\p{S} )?";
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
            "chat.channel.private_from", "From " + SENDER + BODY, "From [MVP+] Name: Boop!", "From Name: hi");
    public static final TextPattern PRIVATE_TO = TextPattern.of(
            "chat.channel.private_to", "To " + SENDER + BODY, "To [MVP+] Name: danke", "To Name: ok");
    public static final TextPattern PUBLIC = TextPattern.of(
            "chat.channel.public",
            "(?!(?:Bits|Purse|Piggy|Brass|Copper|Motes): [\\d,.]+(?: \\(\\+[\\d,.]+\\))?$)"
                    + "(?:\\[\\d+\\] " + EMBLEM + ")?" + SENDER + BODY,
            "[264] [MVP+] Name: text", "[12] Name: hello", "[301] ♫ [MVP++] Name: hey",
            "[MVP+] Name: text", "Name: text");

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
                    + "|Sending to server \\w+\\.\\.\\.|Warping(?: you to your SkyBlock island)?\\.\\.\\."
                    + "|Request join for .+ #\\d+ \\(\\w+\\)\\.\\.\\."
                    + "|You are playing on profile: \\w+|Profile ID: [a-fA-F0-9.-]+"
                    + "|\\[WATCHDOG ANNOUNCEMENT\\]|Watchdog has banned [\\d,]+ players in the last 7 days\\."
                    + "|Staff have banned an additional [\\d,]+ in the last 7 days\\."
                    + "|Blacklisted modifications are a bannable offense!",
            "[MVP+] Name joined the lobby!", ">>> [MVP++] Name joined the lobby! <<<",
            "Welcome to Hypixel SkyBlock!", "Latest update: SkyBlock v0.20.3 - The Foraging Update",
            "Sending to server mini123A...", "Warping...", "Warping you to your SkyBlock island...",
            "Request join for Hub #12 (mini55B)...", "You are playing on profile: Apple", "Profile ID: 1234-abcd",
            "[WATCHDOG ANNOUNCEMENT]", "Watchdog has banned 5,432 players in the last 7 days.",
            "Staff have banned an additional 1,234 in the last 7 days.", "Blacklisted modifications are a bannable offense!");
    public static final TextPattern ABILITY = TextPattern.of(
            "chat.fold.ability",
            "This ability is on cooldown for \\d+(?:\\.\\d+)?s\\.|No more charges, next one in \\d+s!"
                    + "|\\+\\d+ Kill Combo \\+\\d+% ✯ Magic Find"
                    + "|Your Kill Combo has expired! You reached a \\d+ Kill Combo!"
                    + "|(?:You healed yourself|" + PLAYER + " healed you) for [\\d,]+ health!"
                    + "|Autopet equipped your \\[Lvl \\d+\\] .+! VIEW RULE"
                    + "|Warped from the .+? Teleport Pad to the .+ Teleport Pad!|There are blocks in the way!",
            "This ability is on cooldown for 3s.", "No more charges, next one in 12s!", "+5 Kill Combo +3% ✯ Magic Find",
            "Your Kill Combo has expired! You reached a 15 Kill Combo!", "You healed yourself for 1,234 health!",
            "Name healed you for 500 health!", "Autopet equipped your [Lvl 100] Golden Dragon! VIEW RULE",
            "Warped from the Hub Teleport Pad to the Farm Teleport Pad!", "There are blocks in the way!");
    public static final TextPattern ADS = TextPattern.of(
            "chat.fold.ads", "(?i).*(?:/visit|\\b(?:visit (?:me|my island)|lowballing|buying|selling|check my ah|party finder))\\b.*",
            "visit me", "/visit Name", "visit my island", "LOWBALLING", "buying", "Selling items", "check my ah", "party finder");
    public static final TextPattern SKY_MALL = TextPattern.of(
            "chat.fold.sky_mall",
            "New day! Your Sky Mall buff changed!|New buff: .+\\."
                    + "|You can disable this messaging by toggling Sky Mall in your /hotm!",
            "New day! Your Sky Mall buff changed!", "New buff: Gain +100 ⸕ Mining Speed.",
            "You can disable this messaging by toggling Sky Mall in your /hotm!");

    private ChatPatterns() {
    }

    public static void register(PatternCatalog catalog) {
        register(catalog, Confidence.OBSERVED, "reference-mod pattern tests",
                PARTY, COOP, GUILD, OFFICER, PRIVATE_FROM, PRIVATE_TO, PUBLIC, SEPARATORS, LOBBY, ABILITY, ADS, SKY_MALL);
        register(catalog, Confidence.UNVERIFIED, "game knowledge (unverified)",
                NPC, PARTY_INVITE, TRADE_REQUEST, FRIEND_REQUEST, GUILD_INVITE, RARE_DROP, WARNING);
    }

    private static void register(PatternCatalog catalog, Confidence confidence, String source, TextPattern... patterns) {
        for (TextPattern pattern : patterns) {
            String key = pattern.key().value();
            catalog.add(pattern, LiveEvidence.confidence(key, confidence), LiveEvidence.source(key, source));
        }
    }
}
