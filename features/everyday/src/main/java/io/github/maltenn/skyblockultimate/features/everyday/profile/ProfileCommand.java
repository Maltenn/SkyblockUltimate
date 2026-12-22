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

    public static List<String> names(String saved) {
        return ProfileSheetCodec.summaries(saved).stream().map(ProfileCommand::choice).toList();
    }
}
