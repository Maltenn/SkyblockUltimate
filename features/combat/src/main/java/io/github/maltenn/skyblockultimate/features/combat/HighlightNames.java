package io.github.maltenn.skyblockultimate.features.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The text of {@code combat.mob_highlight.names}: entries between commas. A plain entry finds every
 * mob whose name contains it. One in quotes means the whole name, and may list several names with a
 * {@code |} between them: {@code "Enderman|Nest Enderman"} is one Bestiary mob and its variants.
 */
final class HighlightNames {
    /** @param names one text when not exact, else the family first and its variants after it */
    record Entry(boolean exact, List<String> names) {
        String key() {
            return Family.key(names.getFirst());
        }

        private String text() {
            return exact ? '"' + String.join("|", names) + '"' : names.getFirst();
        }
    }

    private HighlightNames() {}

    static List<Entry> read(String text) {
        var entries = new ArrayList<Entry>();
        for (String part : text.split(",")) {
            String entry = part.strip();
            boolean exact = entry.length() > 1 && entry.startsWith("\"") && entry.endsWith("\"");
            if (!exact) {
                if (!entry.isEmpty()) entries.add(new Entry(false, List.of(entry)));
                continue;
            }
            var names = java.util.Arrays.stream(entry.substring(1, entry.length() - 1).split("\\|"))
                    .map(String::strip).filter(s -> !s.isEmpty()).toList();
            if (!names.isEmpty()) entries.add(new Entry(true, names));
        }
        return List.copyOf(entries);
    }

    static String write(List<Entry> entries) {
        return entries.stream().map(Entry::text).collect(Collectors.joining(", "));
    }

    /** The family's name first, then the variants it does not cover. Names that would break the text are left out. */
    static Entry family(String name, List<String> variants) {
        var names = new ArrayList<String>();
        names.add(name);
        for (String variant : variants) {
            if (names.stream().noneMatch(variant::equalsIgnoreCase) && safe(variant)) names.add(variant);
        }
        return new Entry(true, List.copyOf(names));
    }

    static boolean safe(String name) {
        return !name.isBlank() && name.chars().noneMatch(c -> c == ',' || c == '|' || c == '"');
    }

    static String lower(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
