package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.regex.Matcher;

/** Who wrote a chat line. The keys are older than this class: profile icons read them first. */
@Experimental
public final class ChatSenderPatterns {
    private ChatSenderPatterns() {}

    private static final String NAME = "(?<name>[A-Za-z0-9_]{1,16})";
    private static final String EMBLEM = "(?:[^\\s\\[\\]A-Za-z0-9_] )?";
    private static final String RANK = "(?:(?!\\[(?:NPC|BOSS)])\\[[^\\[\\]:]+] )";
    // After the name: the profile kind (Ironman, Bingo, Stranded) and the Crimson Isle faction.
    private static final String FACTION = "(?: [♲Ⓑ☀⚒ቾ]){0,2}";

    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    public static final TextPattern PUBLIC = TextPattern.anchored("chat.profile_icons.public", ": ",
            "(?:\\[\\d+] )?" + EMBLEM + RANK + "{0,3}" + NAME + FACTION + ": .*",
            "[58] nea89o: haiiiii", "[266] ♫ [MVP+] lrg89: a", "[302] ♫ [MVP+] lrg89: problematic",
            "[233] ✿ [VIP] dawnbound: thats not mine too",
            "[323] [MVP+] xatarna: can somebody get these beggars out of here", "[300] α [MVP+] lrg89: a", "[300] [MVP+] Name ቾ: a",
            "[179] [MVP+] Name ♲: hi");

    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    public static final TextPattern CHANNEL = TextPattern.anchored("chat.profile_icons.channel", " > ",
            "(?<channel>Party|Guild|Officer|Co-op) > " + EMBLEM + RANK + "?" + NAME + FACTION + "(?: \\[[^\\]:]+])?: .*",
            "Party > [MVP+] lrg89: peee", "Party > nea89o: peee", "Co-op > nea89o: hallooooo",
            "Guild > [MVP+] infave [Em]: CEMENT DRINKERS INCORPORATED",
            "Guild > ⚔ [MVP++] RealBacklight: !warp", "Guild > [MVP+] lrg89 [Iron]: h",
            "Guild > [MVP+] B2Square1 [IRON]: 700 to go", "Guild > [MVP++] Throwpo [IRON]: bat pet clueless",
            "Officer > [MVP+] Name [Officer]: text", "Party > [MVP+] Name ⚒: hi");

    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    public static final TextPattern PRIVATE = TextPattern.anchored("chat.profile_icons.private", ": ",
            "(?!From stash: )(?:From|To) " + RANK + "?" + NAME + ": .*",
            "To nea89o: lol", "From nea89o: hiii", "From [MVP+] Eisengolem: Boop!",
            "To [MVP+] Eisengolem: Boop!", "To [MVP+] Eisengolem: danke");

    /** The match with the group {@code name}, or null for a line no player wrote. */
    public static Matcher sender(String line) {
        if (line.indexOf(": ") < 0) return null;
        for (var pattern : new TextPattern[] {CHANNEL, PRIVATE, PUBLIC}) {
            var match = pattern.compiled().matcher(line);
            if (match.matches()) return match;
        }
        return null;
    }
}
