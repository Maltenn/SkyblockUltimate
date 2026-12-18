package io.github.maltenn.skyblockultimate.features.mining;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class FetchurBook {
    record Request(String key, String name, int amount, List<String> ids, List<String> names, String riddle) {}

    private static final Map<String, Request> KEYS = new LinkedHashMap<>();
    private static final Map<String, Request> CLUES = new HashMap<>();
    private static final Map<Integer, Request> DAYS = new HashMap<>();
    static final ZoneId RESET;
    private static final String REWARD;

    static {
        Map<String, String> metadata = new HashMap<>();
        try (var input = FetchurBook.class.getResourceAsStream("/data/mining/fetchur.csv")) {
            if (input == null) throw new IllegalStateException("Missing fetchur.csv");
            var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            boolean header = false;
            for (String row; (row = reader.readLine()) != null;) {
                if (row.isBlank()) continue;
                if (row.startsWith("#")) {
                    String[] pair = row.substring(1).strip().split("=", 2);
                    if (pair.length == 2) metadata.put(pair[0], pair[1]);
                } else if (!header && row.equals("key;day;amount;name;riddle;ids;names")) {
                    header = true;
                } else if (!header || !add(row.split(";", -1))) {
                    throw new IllegalArgumentException("Invalid Fetchur row " + row);
                }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
        RESET = ZoneId.of(metadata.get("reset"));
        REWARD = metadata.get("reward");
        if (REWARD.isBlank() || DAYS.isEmpty() || DAYS.size() != Integer.parseInt(metadata.get("cycle"))
                || DAYS.keySet().stream().anyMatch(i -> i < 1 || i > DAYS.size())) {
            throw new IllegalStateException("Invalid Fetchur metadata or rotation");
        }
    }

    private FetchurBook() {}

    private static boolean add(String[] f) {
        if (f.length != 7) return false;
        Request r = new Request(f[0], f[3], Integer.parseInt(f[2]), List.of(f[5].split(",", -1)),
                List.of(f[6].split(",", -1)), f[4]);
        return !r.key().isBlank() && !r.name().isBlank() && r.amount() > 0 && !clue(r.riddle()).isBlank()
                && r.ids().stream().noneMatch(String::isBlank) && r.names().stream().noneMatch(String::isBlank)
                && KEYS.put(r.key(), r) == null && CLUES.put(clue(r.riddle()), r) == null
                && (f[1].isEmpty() || DAYS.put(Integer.parseInt(f[1]), r) == null);
    }

    private static String clue(String text) {
        String s = text.toLowerCase(Locale.ROOT).replace("'", "").strip();
        if (s.endsWith(".") || s.endsWith("!")) s = s.substring(0, s.length() - 1).strip();
        while (s.contains("  ")) s = s.replace("  ", " ");
        return s.startsWith("its ") || s.startsWith("theyre ") ? s.substring(s.indexOf(' ') + 1) : s;
    }

    static Optional<Request> lookup(String riddle) {
        return Optional.ofNullable(CLUES.get(clue(riddle)));
    }

    static Optional<Request> byKey(String key) {
        return Optional.ofNullable(KEYS.get(key));
    }

    static Request seeded(LocalDate etDate) {
        return DAYS.get(1 + (etDate.getDayOfMonth() - 1) % DAYS.size());
    }

    static List<Request> all() {
        return List.copyOf(KEYS.values());
    }

    static String reward() {
        return REWARD;
    }
}
