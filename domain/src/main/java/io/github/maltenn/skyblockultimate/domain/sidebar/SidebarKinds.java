package io.github.maltenn.skyblockultimate.domain.sidebar;

import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;
import java.util.regex.Matcher;

/**
 * Names what each sidebar line is ({@link Sidebar#kinds()}), so a player's choice about a line holds while its
 * numbers change. A line nobody wrote a pattern for gets its name from its own label or heading, so new lines work too.
 */
final class SidebarKinds {
    private static final int MAX_LABEL = 24;
    private static final int MAX_ID = 40;

    private record Known(TextPattern pattern, String kind) {}

    private static final Known FOOTER = new Known(SidebarPatterns.FOOTER, "footer");
    private static final List<Known> KNOWN = List.of(new Known(SidebarPatterns.PURSE, "purse"),
            new Known(SidebarPatterns.BITS, "bits"), new Known(SidebarPatterns.DATE, "date"),
            new Known(SidebarPatterns.TIME, "time"), new Known(SidebarPatterns.AREA, "area"),
            new Known(SidebarPatterns.SERVER, "server"), new Known(SidebarPatterns.PROFILE_MODE, "profile_mode"),
            FOOTER);

    private final BiFunction<TextPattern, String, Matcher> match;
    private final List<String> kinds = new ArrayList<>();
    /** The unlabelled line this section began with; what stands under it belongs to it. */
    private String heading;

    SidebarKinds(BiFunction<TextPattern, String, Matcher> match) {
        this.match = match;
    }

    void blank() {
        kinds.add("");
        heading = null;
    }

    /** The place, where only its spot after the time gives it away. */
    void area() {
        kinds.add("area");
    }

    void add(String line) {
        kinds.add(kind(line));
    }

    List<String> all() {
        return kinds;
    }

    private String kind(String line) {
        if (heading != null) {
            // A full scoreboard has no blank line left above the website.
            return match.apply(FOOTER.pattern(), line) != null ? FOOTER.kind() : heading;
        }
        for (Known known : KNOWN) {
            if (match.apply(known.pattern(), line) != null) {
                return known.kind();
            }
        }
        int colon = line.indexOf(':');
        if (colon > 0 && colon <= MAX_LABEL) {
            return id(line.substring(0, colon));
        }
        // The garden plot stands straight under the place, without a heading of its own.
        if (!kinds.isEmpty() && kinds.getLast().equals("area")) {
            return "area_detail";
        }
        heading = id(line);
        return heading;
    }

    private static String id(String label) {
        String id = label.toLowerCase(Locale.ROOT).replace("'", "").replaceAll("[^a-z]+", "_").replaceAll("^_|_$", "");
        if (id.isEmpty()) {
            return "other";
        }
        return id.length() <= MAX_ID ? id : id.substring(0, MAX_ID);
    }
}
