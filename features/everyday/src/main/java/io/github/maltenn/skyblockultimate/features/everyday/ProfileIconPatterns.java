package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ProfileIconPatterns {
    private ProfileIconPatterns() {}

    private static final String NAME = "(?<name>[A-Za-z0-9_]{1,16})";
    private static final String EMBLEM = "(?:[^\\s\\[\\]A-Za-z0-9_] )?";
    // A profile icon the server already sent stays out (nothing to add); a Crimson Isle faction badge is another thing.
    private static final String FACTION = "(?: [⚒ቾ])?";
    private static final String RANK = "(?:(?!\\[(?:NPC|BOSS)])\\[[^\\[\\]:]+] )";

    /** Source: no reference; UNVERIFIED (☀ after a tab name). */
    static final TextPattern STRANDED_ICON = TextPattern.of("tab.profile_icons.stranded_icon", "☀", "☀");

    /** Source: SkyHanni AdvancedPlayerList.kt, TabListReader.kt, DungeonApi.kt, HypixelData.kt; OBSERVED.
     * The ☀ suffix is speculative, tracked separately above. */
    static final TextPattern PLAYER = TextPattern.of("tab.profile_icons.player",
            "\\[\\d+] (?:\\[[A-Za-z+]+] )?" + NAME + "(?: \\S*?(?<icon>♲|Ⓑ|" + STRANDED_ICON.regex() + "))?(?: .*)?",
            "[290] Skirtwearer ꀾ♲", "[14] ColombianoGood Ⓑ", "[441] Throwpo ♲", "[164] CalMWolfs ᛝ♲",
            "[393] [YOUTUBE] Remittal Σ♲ (Mage XL)", "[218] nightdives", "[328] vayness ☠",
            "[281] [YOUTUBE] Remittal");

    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    static final TextPattern PUBLIC = TextPattern.anchored("chat.profile_icons.public", ": ",
            "(?:\\[\\d+] )?" + EMBLEM + RANK + "{0,3}" + NAME + FACTION + ": .*",
            "[58] nea89o: haiiiii", "[266] ♫ [MVP+] lrg89: a", "[302] ♫ [MVP+] lrg89: problematic",
            "[233] ✿ [VIP] dawnbound: thats not mine too",
            "[323] [MVP+] xatarna: can somebody get these beggars out of here", "[300] α [MVP+] lrg89: a", "[300] [MVP+] Name ቾ: a");

    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    static final TextPattern CHANNEL = TextPattern.anchored("chat.profile_icons.channel", " > ",
            "(?<channel>Party|Guild|Officer|Co-op) > " + EMBLEM + RANK + "?" + NAME + FACTION + "(?: \\[[^\\]:]+])?: .*",
            "Party > [MVP+] lrg89: peee", "Party > nea89o: peee", "Co-op > nea89o: hallooooo",
            "Guild > [MVP+] infave [Em]: CEMENT DRINKERS INCORPORATED",
            "Guild > ⚔ [MVP++] RealBacklight: !warp", "Guild > [MVP+] lrg89 [Iron]: h",
            "Guild > [MVP+] B2Square1 [IRON]: 700 to go", "Guild > [MVP++] Throwpo [IRON]: bat pet clueless",
            "Officer > [MVP+] Name [Officer]: text", "Party > [MVP+] Name ⚒: hi");

    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    static final TextPattern PRIVATE = TextPattern.anchored("chat.profile_icons.private", ": ",
            "(?!From stash: )(?:From|To) " + RANK + "?" + NAME + ": .*",
            "To nea89o: lol", "From nea89o: hiii", "From [MVP+] Eisengolem: Boop!",
            "To [MVP+] Eisengolem: Boop!", "To [MVP+] Eisengolem: danke");

    static final List<TextPattern> ALL = List.of(PLAYER, STRANDED_ICON, PUBLIC, CHANNEL, PRIVATE);
}
