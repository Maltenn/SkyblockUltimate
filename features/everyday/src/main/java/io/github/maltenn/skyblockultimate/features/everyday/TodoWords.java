package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.List;
import java.util.Locale;

/**
 * The chat text a task looks for: plain words, {@code *} for anything between them and {@code  | } between texts of
 * which any will do. No regular expressions, so no text a player shares can slow the game down.
 */
record TodoWords(List<List<String>> any) {
    private static final int LONGEST = 1000;

    static TodoWords of(String chat) {
        return new TodoWords(List.of(chat.toLowerCase(Locale.ROOT).split(" \\| ")).stream()
                .map(one -> List.of(one.split("\\*")).stream().map(String::strip).filter(p -> !p.isEmpty()).toList())
                .filter(parts -> !parts.isEmpty()).toList());
    }

    /** Every text needs three letters to go by, or it would tick on nearly every line. */
    static boolean usable(String chat) {
        if (chat.length() > LONGEST) return false;
        var any = of(chat).any;
        return any.size() == chat.split(" \\| ", -1).length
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
