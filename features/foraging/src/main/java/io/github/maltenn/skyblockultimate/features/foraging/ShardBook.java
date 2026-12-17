package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.features.foraging.ShardLines.Gain;
import io.github.maltenn.skyblockultimate.features.foraging.ShardLines.Source;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Function;

/** Session arithmetic only. The caller supplies wall time and decides which sources are enabled. */
final class ShardBook {
    static final long DUPLICATE_MILLIS = 1_000;
    enum Sort { VALUE, COUNT, RECENT }

    record Entry(String name, String id, long count, long first, long last, long events) {
        double value(OptionalDouble price) {
            return price.isPresent() ? price.getAsDouble() * count : -1;
        }
    }

    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>();
    private final Map<Source, Long> sources = new EnumMap<>(Source.class);
    private Gain last;
    private long catches;

    boolean add(Gain gain, long now) {
        Source source = gain.source();
        if (source == Source.SENT) {
            sources.merge(source, (long) gain.count(), Long::sum);
            return true;
        }
        String id = ShardIds.productId(gain.name());
        Entry old = entries.get(id);
        if (last != null && source != Source.FUSION && last.source() != Source.FUSION
                && source != last.source() && gain.count() == last.count() && gain.name().equalsIgnoreCase(last.name())
                && now >= old.last() && now - old.last() <= DUPLICATE_MILLIS) return false;

        entries.putFirst(id, old == null ? new Entry(gain.name(), id, gain.count(), now, now, 1)
                : new Entry(gain.name(), id, old.count() + gain.count(), old.first(), now, old.events() + 1));
        sources.merge(source, (long) gain.count(), Long::sum);
        if (source.catchEvent()) catches++;
        last = gain;
        return true;
    }

    Collection<Entry> entries() {
        return entries.values();
    }

    Gain last() {
        return last;
    }

    long count(Source source) {
        return sources.getOrDefault(source, 0L);
    }

    List<Entry> top(int n, Sort sort, Function<String, OptionalDouble> price) {
        Comparator<Entry> count = Comparator.comparingLong(Entry::count).reversed();
        Comparator<Entry> order = switch (sort) {
            case COUNT -> count;
            case RECENT -> Comparator.comparingLong(Entry::last).reversed();
            case VALUE -> Comparator.comparingDouble((Entry e) -> e.value(price.apply(e.id())))
                    .reversed().thenComparing(count);
        };
        // Stable sort preserves arrival order (newest first) even within one millisecond.
        return entries.values().stream().sorted(order).limit(n).toList();
    }

    OptionalDouble averageGapSeconds(String id) {
        Entry entry = entries.get(id);
        if (entry == null || entry.events() < 2) return OptionalDouble.empty();
        return OptionalDouble.of((entry.last() - entry.first()) / (1000.0 * (entry.events() - 1)));
    }

    OptionalDouble perCatch() {
        return catches == 0 ? OptionalDouble.empty()
                : OptionalDouble.of((count(Source.HUNT) + count(Source.CAPTURE)) / (double) catches);
    }

    void restore(Entry entry, Gain newest) {
        if (newest == null) {
            entries.put(entry.id(), entry);
        } else {
            entries.putFirst(entry.id(), entry);
            last = newest;
        }
    }

    void restoreCounts(Map<Source, Long> counts, long catchEvents) {
        sources.putAll(counts);
        catches = catchEvents;
    }

    void clear() {
        entries.clear();
        sources.clear();
        last = null;
        catches = 0;
    }
}
