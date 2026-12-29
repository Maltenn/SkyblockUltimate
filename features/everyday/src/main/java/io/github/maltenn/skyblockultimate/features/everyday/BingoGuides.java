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
import java.util.regex.Pattern;

/** What helped with a goal of this name on earlier cards. What the goal asks for always comes from the menu. */
final class BingoGuides {
    enum Difficulty { EASY, MEDIUM, HARD }

    /**
     * @param month the card this was written for, such as {@code Dec 2026}
     * @param was what the goal was then, for goals the menu keeps secret
     */
    record Guide(Difficulty difficulty, String month, String was, String how, boolean otherAmount) {
        Guide(Difficulty difficulty, String month, String was, String how) {
            this(difficulty, month, was, how, false);
        }

        /** Where a goal sorts. A tip written for another amount knows nothing about how hard this card's goal is. */
        Difficulty rank() {
            return otherAmount ? Difficulty.MEDIUM : difficulty;
        }
    }

    /** A number in a goal's text: 12, 2,500, 2.5k, 2M. */
    private static final Pattern AMOUNT = Pattern.compile("(\\d[\\d,]*(?:\\.\\d+)?)([kKmM])?(?![a-zA-Z])");

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
    /** Loaded with the first card, so a player without a Bingo profile never pays for it. */
    private static Map<String, Guide> known;
    /** Between a goal's name and the words its text needs for this tip, where one name asks for different things. */
    private static final String KIND = " = ";

    /** The words each such name knows, by the key of the name alone. */
    private static Map<String, List<String>> kinds;

    private BingoGuides() {}

    /**
     * The same goal name comes back with other amounts (3 or 12 pets, Slayer 2 or 5). Then the tip stays, marked with
     * {@link Guide#otherAmount}, and its difficulty counts for nothing.
     */
    static Optional<Guide> find(BingoGoal goal) {
        if (known == null) {
            known = load();
            kinds = new HashMap<>();
            for (String key : known.keySet()) {
                int at = key.indexOf(KIND);
                if (at > 0) kinds.computeIfAbsent(key.substring(0, at), k -> new ArrayList<>()).add(key.substring(at + KIND.length()));
            }
        }
        if (!goal.community()) {
            return personal(goal).map(guide -> {
                var then = amounts(guide.was());
                var now = goal.hidden() ? then : amounts(goal.text());
                // The card may name more numbers than the old note did.
                return then.isEmpty() || now.isEmpty() || now.containsAll(then) ? guide
                        : new Guide(guide.difficulty(), guide.month(), guide.was(), guide.how(), true);
            });
        }
        // SkyHanni BingoApi.kt compares only the start of a community goal's name, so a tier may stand behind it.
        return Optional.ofNullable(known.get(key("community", goal.name())))
                .or(() -> Optional.ofNullable(known.get(key("community", goal.name().replaceFirst(" [IVX]+$", "")))));
    }

    /** "Taking Flight" is a Magical and a Mystical soup on one card, "Rock Solid" once a Common and once an Uncommon pet. */
    private static Optional<Guide> personal(BingoGoal goal) {
        String name = key("personal", goal.name());
        String text = goal.text().toLowerCase(Locale.ROOT);
        for (String needs : kinds.getOrDefault(name, List.of())) {
            if (!goal.hidden() && text.contains(needs)) return Optional.of(known.get(name + KIND + needs));
        }
        return Optional.ofNullable(known.get(name));
    }

    static List<Double> amounts(String text) {
        var found = new ArrayList<Double>();
        var numbers = AMOUNT.matcher(text);
        while (numbers.find()) {
            String unit = numbers.group(2) == null ? "" : numbers.group(2).toLowerCase(Locale.ROOT);
            try {
                found.add(Double.parseDouble(numbers.group(1).replace(",", ""))
                        * (unit.equals("k") ? 1_000 : unit.equals("m") ? 1_000_000 : 1));
            } catch (NumberFormatException ignored) {
                // No amount after all.
            }
        }
        return found;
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
