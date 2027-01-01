package io.github.maltenn.skyblockultimate.domain.guide;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the player does to make the game show each pattern, for the recording guide, from {@code recording-hints.tsv}.
 * Several patterns that one action shows share one line there, and the file's order is the order of the guide. A hint
 * that turns out wrong is harmless, since the item ticks off by itself when the text is seen anywhere.
 */
final class Hints {
    /**
     * @param text what to do, short enough for the panel
     * @param detail more about it, or empty
     * @param order the line in the file: hints of one line belong to one step
     */
    record Hint(String area, String text, String detail, boolean optional, int order) {
    }

    /** What {@link RecordingGuide#accept} looks at. Text anywhere else (item lore, name tags) cannot tick anything. */
    private static final List<String> READ = List.of("sidebar.", "tab.", "menu.", "actionbar.", "chat.", "fame.projects.",
            "lore.progress.", "lore.chocolate_factory.");
    /** A null hint: no recording can tick this key, for example a button that is no menu title. */
    private static final Map<String, Hint> HINTS = new HashMap<>();

    static {
        try (InputStream in = Hints.class.getResourceAsStream("/skyblockultimate/recording-hints.tsv")) {
            int order = 0;
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (line.startsWith("#")) continue;
                String[] cells = line.split("\t");
                Hint hint = cells[0].equals("never") ? null
                        : new Hint(cells[1], cells[2], cells[3], cells[0].equals("maybe"), order++);
                for (String key : cells[4].split(" ")) HINTS.put(key, hint);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Hints() {
    }

    /** Whether a recording can tick this key at all. */
    static boolean reachable(String key) {
        return READ.stream().anyMatch(key::startsWith) && (!HINTS.containsKey(key) || HINTS.get(key) != null);
    }

    /** Whether somebody wrote a hint for this key, or said that it can never tick. */
    static boolean known(String key) {
        return HINTS.containsKey(key);
    }

    static Hint of(String key, List<String> examples) {
        Hint hint = HINTS.get(key);
        if (hint != null) return hint;
        String example = examples.isEmpty() ? key : examples.getFirst().strip();
        String area = "Chat";
        String text = "See \"" + example + "\" in chat";
        if (key.startsWith("menu.")) {
            area = "Menus";
            text = "Open the \"" + example + "\" menu";
        } else if (key.startsWith("sidebar.")) {
            area = "Sidebar";
            text = "See \"" + example + "\" in the sidebar";
        } else if (key.startsWith("tab.")) {
            area = "Tab list";
            text = "See \"" + example + "\" in the tab list";
        } else if (key.startsWith("actionbar.")) {
            area = "Action bar";
            text = "See \"" + example + "\" above the hotbar";
        }
        return new Hint(area, text, "", false, Integer.MAX_VALUE);
    }
}
