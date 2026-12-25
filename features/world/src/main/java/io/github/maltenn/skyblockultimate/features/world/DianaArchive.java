package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;

/** Newest first. The chart window never limits the comparison population. */
record DianaArchive(List<DianaEvent> events, boolean historical, long minimumMillis) {
    private static final Map<String, Set<String>> KEYS = creatureKeys();

    private static Map<String, Set<String>> creatureKeys() {
        var catalog = new CreatureCatalog(Set.of());
        var keys = new HashMap<String, Set<String>>();
        for (var species : catalog.all()) keys.put(species.key(), Set.copyOf(catalog.keys(species)));
        return Map.copyOf(keys);
    }

    /** The names of one term's entries. Two hundred years are asked for on every warp and price update. */
    private record YearKeys(String prefix, String all, String loot) {
        static YearKeys of(int year) {
            String prefix = StreakBook.prefix(year);
            return new YearKeys(prefix, prefix + "all", prefix + "loot");
        }
    }

    /** Newest first, as far back as events are looked for. */
    private record Years(int newest, List<YearKeys> keys) {
        private static volatile Years last = new Years(0, List.of());

        static Years upTo(int newest) {
            Years known = last;
            if (known.newest == newest) return known;
            var keys = new ArrayList<YearKeys>();
            for (int year = newest; year >= 1 && year >= newest - 200; year--) keys.add(YearKeys.of(year));
            return last = new Years(newest, List.copyOf(keys));
        }
    }

    record Reader(Function<String, Optional<String>> label, ToLongFunction<String> total,
                  Function<String, OptionalDouble> price, boolean crown, Set<Integer> hidden) {
        Reader(Function<String, Optional<String>> label, ToLongFunction<String> total,
               Function<String, OptionalDouble> price, boolean crown) {
            this(label, total, price, crown, Set.of());
        }

        DianaArchive read(Instant now, boolean historical, long minutes) {
            int current = MythTerm.termYear(now);
            var events = new ArrayList<DianaEvent>();
            var keys = Years.upTo(current).keys();
            for (int i = 0; i < keys.size(); i++) {
                var event = event(keys.get(i), current - i, i == 0);
                if (event.isPresent()) events.add(event.get());
            }
            return new DianaArchive(List.copyOf(events), historical, minutes * 60_000);
        }

        Optional<DianaEvent> event(int year, boolean running) {
            return event(YearKeys.of(year), year, running);
        }

        private Optional<DianaEvent> event(YearKeys keys, int year, boolean running) {
            if (!hidden.isEmpty() && hidden.contains(year)) return Optional.empty();
            String key = keys.prefix;
            long creatures = Math.max(0, total.applyAsLong(keys.all));
            var text = label.apply(keys.loot);
            if (text.isEmpty() && creatures == 0) return Optional.empty();
            var book = text.map(DianaLootBook::decode).orElseGet(DianaLootBook::new);
            // Only accept complete labels written by the v1 encoder (including the last count).
            boolean loot = text.isPresent() && !text.get().contains(",,") && !text.get().contains(",+,")
                    && book.encode().equals(text.get());
            if (!loot) book = new DianaLootBook();
            if (book.burrows == 0 && creatures == 0) return Optional.empty();
            var summary = book.summary(price, crown);
            return Optional.of(new DianaEvent(year, running, book.burrows, book.millis, creatures,
                    count(key, "minos_inquisitor"), count(key, "sphinx"), count(key, "manticore"), count(key, "king_minos"),
                    loot ? OptionalLong.of(summary.profit()) : OptionalLong.empty(), summary.unknown(),
                    loot ? worth(label.apply(key + "worth").orElse(""), crown ? book.crown : 0) : Optional.empty(),
                    summary.rows()));
        }

        long count(String prefix, String speciesKey) {
            long result = 0;
            for (String key : KEYS.getOrDefault(speciesKey, Set.of()))
                result += Math.max(0, total.applyAsLong(prefix + key));
            return result;
        }
    }

    private static Optional<DianaEvent.Worth> worth(String value, long crown) {
        String[] fields = value.split(",", -1);
        if (fields.length != 4 || !fields[0].equals("v1")) return Optional.empty();
        try {
            long profit = Long.parseLong(fields[1]);
            long unknown = Long.parseLong(fields[3]);
            if (profit < 0 || unknown < 0 || profit > Long.MAX_VALUE - crown) return Optional.empty();
            var valuation = Valuation.valueOf(fields[2].toUpperCase(Locale.ROOT));
            return Optional.of(new DianaEvent.Worth(profit + crown, valuation, unknown));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }

    Stream<DianaEvent> finished() {
        return events.stream().filter(e -> !e.running());
    }

    Stream<DianaEvent> eligible(String metric) {
        return finished().filter(e -> e.millis() >= minimumMillis && value(e, metric).isPresent());
    }

    OptionalLong value(DianaEvent event, String metric) {
        return event.metric(metric, historical);
    }

    Optional<DianaEvent> best(String metric) {
        return eligible(metric).max(Comparator.comparingLong(e -> value(e, metric).orElseThrow()));
    }

    OptionalLong average(String metric) {
        var mean = eligible(metric).mapToDouble(e -> value(e, metric).orElseThrow()).average();
        return mean.isPresent() ? OptionalLong.of(Math.round(mean.getAsDouble())) : OptionalLong.empty();
    }

    OptionalLong rank(DianaEvent event, String metric) {
        if (event.running() || event.millis() < minimumMillis || value(event, metric).isEmpty())
            return OptionalLong.empty();
        long score = value(event, metric).orElseThrow();
        return OptionalLong.of(1 + eligible(metric).filter(e -> value(e, metric).orElseThrow() > score).count());
    }
}
