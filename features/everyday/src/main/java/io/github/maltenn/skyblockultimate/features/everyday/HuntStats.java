package io.github.maltenn.skyblockultimate.features.everyday;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Outcome;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Source;
import java.time.Instant;
import java.util.TreeMap;

final class HuntStats {
    private static final Gson CODEC = new Gson();
    final TreeMap<Integer, Year> years = new TreeMap<>();

    static final class Year {
        final TreeMap<Source, Long> eggs = new TreeMap<>();
        final TreeMap<Source, Long> sources = new TreeMap<>();
        final TreeMap<Source, Long> outside = new TreeMap<>();
        final TreeMap<String, Long> outcomes = new TreeMap<>();
        final TreeMap<String, Long> outsideOutcomes = new TreeMap<>();
        long duplicateChocolate, crushedChocolate, outsideDuplicate, outsideCrushed;
        double multiplier, outsideMultiplier;
        Long first, last;
        String latest;

        long count(Outcome outcome) {
            long sum = 0;
            for (var entry : outcomes.entrySet()) {
                if (entry.getKey().endsWith("/" + outcome)) sum += entry.getValue();
            }
            return sum;
        }

        void add(RabbitFind find) {
            boolean hunt = active(find.at());
            (hunt ? sources : outside).merge(find.source(), 1L, Long::sum);
            (hunt ? outcomes : outsideOutcomes).merge(find.rarity() + "/" + find.outcome(), 1L, Long::sum);
            long at = find.at().toEpochMilli();
            if (first == null) first = at;
            last = at;
            if (hunt) {
                latest = find.description();
                if (find.outcome() == Outcome.DUPLICATE) duplicateChocolate += find.chocolate();
                if (find.outcome() == Outcome.CRUSHED) crushedChocolate += find.chocolate();
                if (find.outcome() == Outcome.NEW) multiplier += find.multiplier();
            } else {
                if (find.outcome() == Outcome.DUPLICATE) outsideDuplicate += find.chocolate();
                if (find.outcome() == Outcome.CRUSHED) outsideCrushed += find.chocolate();
                if (find.outcome() == Outcome.NEW) outsideMultiplier += find.multiplier();
            }
        }
    }

    static boolean active(Instant now) {
        return SkyblockEvent.HOPPITYS_HUNT.current(now).isActive(now);
    }

    Year year(Instant at) {
        return years.computeIfAbsent(SkyblockCalendar.at(at).year(), ignored -> new Year());
    }

    void prune(long limit) {
        while (years.size() > limit) years.pollFirstEntry();
    }

    String encode() {
        return CODEC.toJson(this);
    }

    static HuntStats decode(String label) {
        try {
            HuntStats stats = CODEC.fromJson(label, HuntStats.class);
            if (stats != null && stats.years != null) return stats;
        } catch (JsonParseException ignored) {
            // The independent collection label remains usable.
        }
        return new HuntStats();
    }
}
