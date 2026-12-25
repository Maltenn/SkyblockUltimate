package io.github.maltenn.skyblockultimate.features.mining;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

record FetchurDay(LocalDate date, String key, String riddle, Source source, boolean done) {
    enum Source { ASKED, LEARNED, PREDICTED }

    static FetchurDay start(LocalDate date, Map<Integer, String> learned) {
        String known = learned.get(date.getDayOfMonth());
        return known == null
                ? new FetchurDay(date, FetchurBook.seeded(date).key(), "", Source.PREDICTED, false)
                : new FetchurDay(date, known, "", Source.LEARNED, false);
    }

    static LocalDate etDate(Instant now) {
        return LocalDate.ofInstant(now, FetchurBook.RESET);
    }

    static Instant nextReset(Instant now) {
        return etDate(now).plusDays(1).atStartOfDay(FetchurBook.RESET).toInstant();
    }

    static long secondsToReset(Instant now) {
        return nextReset(now).getEpochSecond() - now.getEpochSecond();
    }

    String save() {
        return date + "|" + key + "|" + source + "|" + done + "|" + riddle;
    }

    /** The text read last and what it says. Every island change reads the same one, and a date takes long. */
    private record Read(String saved, Optional<FetchurDay> day) {}
    private static volatile Read last = new Read("", Optional.empty());

    static Optional<FetchurDay> restore(String saved) {
        if (saved == null) return Optional.empty();
        var known = last;
        if (!known.saved.equals(saved)) last = known = new Read(saved, parse(saved));
        return known.day;
    }

    private static Optional<FetchurDay> parse(String saved) {
        String[] f = saved.split("\\|", 5);
        if (f.length != 5) return Optional.empty();
        try {
            var day = new FetchurDay(LocalDate.parse(f[0]), f[1], f[4], Source.valueOf(f[2]), Boolean.parseBoolean(f[3]));
            if (!day.save().equals(saved) || (day.source == Source.ASKED) == day.riddle.isBlank()
                    || (day.key.isEmpty() ? day.source != Source.ASKED : FetchurBook.byKey(day.key).isEmpty())) {
                return Optional.empty();
            }
            return Optional.of(day);
        } catch (IllegalArgumentException | DateTimeException invalid) {
            return Optional.empty();
        }
    }

    static String saveLearned(Map<Integer, String> learned) {
        return learned.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining(";"));
    }

    static Map<Integer, String> restoreLearned(String saved) {
        Map<Integer, String> learned = new HashMap<>();
        if (saved == null || saved.isEmpty()) return learned;
        for (String entry : saved.split(";")) {
            String[] pair = entry.split("=", 2);
            if (pair.length != 2 || FetchurBook.byKey(pair[1]).isEmpty()) continue;
            try {
                int day = Integer.parseInt(pair[0]);
                if (day >= 1 && day <= 31) learned.put(day, pair[1]);
            } catch (NumberFormatException invalid) {
                // Keep other days if one entry was damaged.
            }
        }
        return learned;
    }
}
