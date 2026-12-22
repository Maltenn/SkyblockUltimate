package io.github.maltenn.skyblockultimate.features.mining;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class MuncherBook {
    record Fossil(String key, String name, String riddle) {}

    static final List<Fossil> ALL;

    static {
        try (var input = MuncherBook.class.getResourceAsStream("/data/mining/fossil_muncher.csv")) {
            if (input == null) throw new IllegalStateException("Missing fossil_muncher.csv");
            var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            ALL = parse(reader.lines().filter(s -> !s.isBlank() && !s.startsWith("#")).toList());
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private MuncherBook() {}

    static List<Fossil> parse(List<String> rows) {
        if (rows.size() != 9 || !rows.getFirst().equals("key;name;riddle")) {
            throw new IllegalArgumentException("Expected eight Fossil Muncher riddles");
        }
        var keys = new HashSet<String>();
        var names = new HashSet<String>();
        var clues = new HashSet<String>();
        return rows.stream().skip(1).map(row -> {
            String[] f = row.split(";", -1);
            if (f.length != 3 || f[0].isBlank() || f[1].isBlank() || clean(f[2]).isBlank()
                    || !keys.add(f[0]) || !names.add(f[1]) || !clues.add(clean(f[2]))) {
                throw new IllegalArgumentException("Invalid Fossil Muncher row " + row);
            }
            return new Fossil(f[0], f[1], clean(f[2]));
        }).toList();
    }

    private static String clean(String text) {
        String s = text.strip().toLowerCase(Locale.ROOT).replace("'", "").replace("’", "");
        if (s.endsWith(".") || s.endsWith("!")) s = s.substring(0, s.length() - 1).strip();
        while (s.contains("  ")) s = s.replace("  ", " ");
        return s;
    }

    static Optional<Fossil> lookup(String riddle) {
        String clue = clean(riddle);
        return ALL.stream().filter(f -> f.riddle().equals(clue)).findFirst();
    }

    static Fossil advance(Fossil fossil, long days) {
        return ALL.get(Math.floorMod(ALL.indexOf(fossil) + days, ALL.size()));
    }
}
