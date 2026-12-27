package io.github.maltenn.skyblockultimate.features.everyday.profile;

import java.util.*;

public record ProfileCommand(String profile, boolean list, String error) {
    public static ProfileCommand run(String input) {
        String word = input.strip();
        if (word.chars().anyMatch(Character::isWhitespace)) return new ProfileCommand("", false, "Use /sbu pv [profile|list]");
        return new ProfileCommand(word, word.equalsIgnoreCase("list"), "");
    }

    static String choice(ProfileSheet sheet) {
        return (sheet.key().startsWith("alpha-") ? "alpha-" : "") + sheet.name();
    }

    /** What to add to the name of each sheet, by key: nothing for the first one of a name, then "-other", "-other-2". */
    static Map<String, String> others(List<ProfileSheet> sheets) {
        var seen = new HashMap<String, Integer>();
        var others = new HashMap<String, String>();
        for (var sheet : sheets) {
            // Known by name only for a moment after a warp: it is one of the others, not one more.
            int before = sheet.provisional() ? 0 : seen.merge(choice(sheet), 1, Integer::sum) - 1;
            others.put(sheet.key(), before == 0 ? "" : before == 1 ? "-other" : "-other-" + before);
        }
        return others;
    }

    public static List<String> names(String saved) {
        var sheets = ProfileSheetCodec.summaries(saved);
        var others = others(sheets);
        return sheets.stream().map(s -> choice(s) + others.get(s.key())).distinct().toList();
    }
}
