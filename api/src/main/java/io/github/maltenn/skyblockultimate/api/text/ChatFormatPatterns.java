package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Shared by the domain catalogue and the everyday display decorator. */
@Experimental
public final class ChatFormatPatterns {
    private ChatFormatPatterns() {}

    /** Same catalogue key used by chat folding. Source: SkyHanni ChatFilter.kt. */
    public static final TextPattern SEPARATORS = TextPattern.of(
            "chat.fold.separators", " *+(?:[-▬=─━⎯_▃] *+){8,}+| *", "", "--------", "▬ ▬ ▬ ▬ ▬ ▬ ▬ ▬");

    public static boolean isSeparator(String row) {
        return SEPARATORS.compiled().matcher(row.strip()).matches();
    }

    /** Offset of the first row that can carry a mark, retaining its indentation. */
    public static int firstRow(String line, java.util.function.Predicate<String> separator) {
        int start = 0;
        while (start < line.length()) {
            if (Character.isLetterOrDigit(line.charAt(start)) || line.charAt(start) == '[') return start;
            int end = line.indexOf('\n', start);
            if (end < 0) end = line.length();
            String row = line.substring(start, end);
            if (!row.isBlank() && !separator.test(row)) return start;
            start = end + 1;
        }
        return -1;
    }

    public static final String SOURCE = "SkyHanni PlayerChatManager.kt, SkyOcean StylizedChatPrefixes.kt, "
            + "live Guild, Friend and NPC recordings";
    public static final TextPattern PREFIX = TextPattern.of("chat.format.prefix",
            "(?<prefix>(?<channel>Party|Guild|Officer|Friend|Co-op|\\[NPC])"
                    + "(?:(?<=]) (?=[A-Za-z0-9'. -]{1,32}: .)|(?<!]) > )).+",
            "Party > [MVP+] lrg89: peee", "Party > nea89o: peee",
            "Guild > [MVP+] infave [Em]: CEMENT DRINKERS INCORPORATED", "Guild > Name left.",
            "Guild > ⚔ [MVP++] RealBacklight: !warp", "Officer > [MVP+] Name [Officer]: text",
            "Friend > Name joined.", "Friend > Name left.", "Co-op > nea89o: hallooooo",
            "[NPC] Jacob: My contest has started!", "[NPC] Bazaar Agent: Hello!");
}
