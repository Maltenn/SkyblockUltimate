package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Locale;
import java.util.function.Predicate;

/** The short id of a new entry, made from the name the player gave it. */
final class ListIds {
    private ListIds() {}

    static String free(String name, String otherwise, int max, Predicate<String> taken) {
        String id = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^[_0-9]+|_+$", "");
        if (id.length() > max - 3) id = id.substring(0, max - 3).replaceAll("_+$", "");
        if (id.isEmpty()) id = otherwise;
        String free = id;
        for (int n = 2; taken.test(free); n++) free = id + "_" + n;
        return free;
    }
}
