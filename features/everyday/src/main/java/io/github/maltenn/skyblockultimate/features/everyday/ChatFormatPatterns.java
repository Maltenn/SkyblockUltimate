package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ChatFormatPatterns {
    private ChatFormatPatterns() {}

    /** Source: SkyHanni PlayerChatManager.kt (privateislandrank, privatemessage); OBSERVED */
    static final TextPattern HYPIXEL_RANK = TextPattern.of("chat.format.hypixel_rank",
            "\\[(?:VIP\\+*|MVP\\+*|YOUTUBE|ADMIN|MOD|GM|ዞ)]",
            "[VIP]", "[VIP+]", "[MVP]", "[MVP+]", "[MVP++]", "[YOUTUBE]", "[ADMIN]", "[MOD]", "[GM]", "[ዞ]");

    /** Source: SkyHanni PlayerChatManager.kt (privateislandrank); OBSERVED */
    static final TextPattern STAFF_RANK = TextPattern.of("chat.format.staff_rank",
            "\\[(?:ADMIN|MOD|GM)]", "[ADMIN]", "[MOD]", "[GM]");

    /** Source: SkyHanni PlayerChatManager.kt (privateislandguest); OBSERVED */
    static final TextPattern GUEST = TextPattern.of("chat.format.guest", "\\[✌]", "[✌]");

    // One Unicode code point, including non-ASCII letters and supplementary emblems.
    private static final String EMBLEM = "(?:(?<emblem>[^\\s\\[\\]A-Za-z0-9_]) )?";
    private static final String BRACKET = "(?!\\[(?:NPC|BOSS)])\\[[^\\[\\]:]+]";
    private static final String RANK = "(?:(?<rank>(?<youtube>\\[YOUTUBE])|" + BRACKET + ") )?";
    private static final String NAME = "(?<name>[A-Za-z0-9_]{1,16})";
    private static final String BODY = ": (?<message>.+)";
    private static final String LOCAL = "(?!" + HYPIXEL_RANK.regex() + ")" + BRACKET;

    // "Wiki: ..." looks just like a player without a rank; these words are never a sender.
    private static final String WITHOUT_LEVEL = "(?=(?:[^\\s\\[\\]A-Za-z0-9_] )?(?:(?:\\[[^\\[\\]:]+] ){0,2}"
            + HYPIXEL_RANK.regex() + " |(?!(?:Bits|Purse|Piggy|Brass|Copper|Motes|Bank|Wiki|Server|Profile|Party|Guild|From|To): )"
            + "[A-Za-z0-9_]{3,16}(?: [♲Ⓑ☀ቾ⚒])?: ))";

    /**
     * The level is missing for a player who does not show it. Source: SkyHanni PlayerChatManager.kt, Skyblocker
     * AdFilterTest.java, Constants.java, Odin TemporaryWaypoints.kt (Crimson Isle faction); OBSERVED. Without a level: live recordings 2026-12-14 in the Hub; VERIFIED
     */
    static final TextPattern PUBLIC = TextPattern.anchored("chat.format.public", ": ",
            "(?:\\[(?<level>\\d+)] |" + WITHOUT_LEVEL + ")" + EMBLEM + "(?:(?<island>(?:(?<guest>" + GUEST.regex() + ")|"
                    + LOCAL + ")(?: " + LOCAL + ")??) )??"
                    + RANK + NAME + "(?: (?<badge>[♲Ⓑ☀ቾ⚒]))?" + BODY,
            "[58] nea89o: haiiiii", "[266] ♫ [MVP+] lrg89: a", "[302] ♫ [MVP+] lrg89: problematic",
            "[233] ✿ [VIP] dawnbound: thats not mine too",
            "[323] [MVP+] xatarna: can somebody get these beggars out of here",
            "[280] [VIP] Advertiser: advertisement", "[256] ⚡ [MVP+] Advertiser: advertisement",
            "[222] [MVP++] Advertiser: advertisement", "[70] [VIP] Tecnoisnoob: SELLING REJUVENATE 5 Book on ah!",
            "[301] ♫ [MVP++] Name: hey", "[164] ᛝ Name: hi", "[233] ✿ [VIP] Name: thats not mine too",
            "[12] ♫ [Buddy ツ] [MVP+] Name: hi", "[12] ♫ [✌] [Gamer] [MVP+] Name: hi",
            "[12] ♫ [✌] [Buddy ツ] [MVP+] lrg89: hi", "[300] α [MVP+] lrg89: a",
            "[12] ☢ [MVP+] hannibal2: hi", "[12] ☢ hannibal2: hi", "[12] 🐸 Name: hi",
            "[12] ※ [MVP+] Alea1337: hi", "[302] ♫ [MVP+] Name: hello",
            "[VIP+] Name: hello", "[MVP] Name: hello", "Name: hello", "♫ [VIP] Name: hello", "[271] Name ቾ: hi", "[366] [MVP+] Name ⚒: hi");

    /** Source: SkyHanni PlayerChatManager.kt, VanquisherWaypointShare.kt, live guild tag 2026-12-22,
     * Odin ChatCommands.kt (Crimson Isle faction after the name); OBSERVED */
    static final TextPattern CHANNEL = TextPattern.anchored("chat.format.channel", " > ",
            "(?<channel>Party|Guild|Officer|Co-op) > " + EMBLEM + RANK + NAME
                    + "(?: (?<badge>[\\p{S}ቾ]))?(?: (?<guildRank>\\[[^\\[\\]]+]))?" + BODY,
            "Party > [MVP+] lrg89: peee", "Party > nea89o: peee", "Co-op > nea89o: hallooooo",
            "Guild > [MVP+] infave [Em]: CEMENT DRINKERS INCORPORATED",
            "Guild > ⚔ [MVP++] RealBacklight: !warp", "Guild > [MVP+] lrg89 [Iron]: h",
            "Guild > [MVP+] B2Square1 [IRON]: 700 to go", "Guild > [MVP++] Throwpo [IRON]: bat pet clueless",
            "Officer > [MVP+] Name [Officer]: text", "Party > [MVP++] Name ✦: text",
            "Guild > [MVP+] Name [purr]: choco", "Party > [MVP+] Name ቾ: hi", "Co-op > Name ⚒: hi");

    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    static final TextPattern PRIVATE = TextPattern.anchored("chat.format.private", ": ",
            "(?!From stash: )(?<direction>From|To) " + RANK + NAME + BODY,
            "To nea89o: lol", "From nea89o: hiii", "From [MVP+] Eisengolem: Boop!",
            "To [MVP+] Eisengolem: Boop!", "To [MVP+] Eisengolem: danke", "From [ዞ] Name: hi");

    static final TextPattern PREFIX = io.github.maltenn.skyblockultimate.api.text.ChatFormatPatterns.PREFIX;

    static final List<TextPattern> ALL = List.of(PREFIX, CHANNEL, PRIVATE, PUBLIC, HYPIXEL_RANK, STAFF_RANK, GUEST);
}
