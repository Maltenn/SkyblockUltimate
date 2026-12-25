package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.List;
import java.util.Locale;

/**
 * The text a task looks for: plain words, {@code *} for anything between them and {@code  | } between texts of
 * which any will do. No regular expressions, so no text a player shares can slow the game down. In front,
 * {@code sidebar:}, {@code tab:} or {@code bar:} says where to read instead of chat.
 */
record TodoWords(Where where, List<List<String>> any) {
    private static final int LONGEST = 1000;

    /** Where the text is read. All but chat stay on screen, so they count when the text appears. */
    enum Where {
        CHAT(""), SIDEBAR("sidebar:"), TAB("tab:"), BAR("bar:");

        final String prefix;

        Where(String prefix) { this.prefix = prefix; }

        static Where of(String text) {
            String lower = text.stripLeading().toLowerCase(Locale.ROOT);
            for (Where where : values()) if (where != CHAT && lower.startsWith(where.prefix)) return where;
            return CHAT;
        }

        /** The text without the word in front. */
        String rest(String text) {
            return this == CHAT ? text : text.stripLeading().substring(prefix.length()).strip();
        }
    }

    static TodoWords of(String chat) {
        Where where = Where.of(chat);
        // Icons are gone from the sidebar and tab list lines, so a text copied with one matches around it.
        String gap = where == Where.SIDEBAR || where == Where.TAB ? "[*\\p{Co}]" : "\\*";
        return new TodoWords(where, List.of(where.rest(chat).toLowerCase(Locale.ROOT).split(" \\| ")).stream()
                .map(one -> List.of(one.split(gap)).stream().map(String::strip).filter(p -> !p.isEmpty()).toList())
                .filter(parts -> !parts.isEmpty()).toList());
    }

    /** Every text needs three letters to go by, or it would tick on nearly every line. */
    static boolean usable(String chat) {
        if (chat.length() > LONGEST) return false;
        var any = of(chat).any;
        return any.size() == Where.of(chat).rest(chat).split(" \\| ", -1).length
                && any.stream().allMatch(parts -> parts.stream().mapToInt(String::length).sum() >= 3);
    }

    /** @param line in lower case */
    boolean in(String line) {
        for (var parts : any) {
            int at = 0;
            for (String part : parts) {
                at = line.indexOf(part, at);
                if (at < 0) break;
                at += part.length();
            }
            if (at >= 0) return true;
        }
        return false;
    }
}
