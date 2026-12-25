package io.github.maltenn.skyblockultimate.features.everyday;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** What helped with a goal of this name on earlier cards. What the goal asks for always comes from the menu. */
final class BingoGuides {
    enum Difficulty { EASY, MEDIUM, HARD }

    /**
     * @param month the card this was written for, such as {@code Dec 2026}
     * @param was what the goal was then, for goals the menu keeps secret
     */
    record Guide(Difficulty difficulty, String month, String was, String how) {}

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
    /** Loaded with the first card, so a player without a Bingo profile never pays for it. */
    private static Map<String, Guide> known;

    private BingoGuides() {}

    static Optional<Guide> find(BingoGoal goal) {
        if (known == null) known = load();
        if (!goal.community()) return Optional.ofNullable(known.get(key("personal", goal.name())));
        // SkyHanni BingoApi.kt compares only the start of a community goal's name, so a tier may stand behind it.
        return Optional.ofNullable(known.get(key("community", goal.name())))
                .or(() -> Optional.ofNullable(known.get(key("community", goal.name().replaceFirst(" [IVX]+$", "")))));
    }

    private static String key(String type, String name) {
        return type + " " + name.toLowerCase(Locale.ROOT);
    }

    static Map<String, Guide> load() {
        var guides = new HashMap<String, Guide>();
        try (var reader = new BufferedReader(new InputStreamReader(
                BingoGuides.class.getResourceAsStream("/data/everyday/bingo_guides.tsv"), StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] f = line.split("\t");
                String month = MONTHS[Integer.parseInt(f[3].substring(5)) - 1] + " " + f[3].substring(0, 4);
                guides.put(key(f[0], f[1]), new Guide(Difficulty.valueOf(f[2].toUpperCase(Locale.ROOT)), month, f[4], f[5]));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Map.copyOf(guides);
    }

    /** Whole words on lines of at most this many characters. The last line kept says that there was more. */
    static List<String> wrap(String text, int width, int most) {
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!line.isEmpty() && line.length() + 1 + word.length() > width) {
                lines.add(line.toString());
                line.setLength(0);
                if (lines.size() == most) {
                    lines.set(most - 1, lines.getLast() + " …");
                    return lines;
                }
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        if (!line.isEmpty()) lines.add(line.toString());
        return lines;
    }
}
