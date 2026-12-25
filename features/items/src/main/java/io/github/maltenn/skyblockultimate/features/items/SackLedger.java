package io.github.maltenn.skyblockultimate.features.items;

import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Price each change once, then sum signed values even when unit prices later change. */
final class SackLedger {
    record Item(String name, long delta, double value, boolean priced) {
        Item combine(Item next) {
            return new Item(name, delta + next.delta, value + next.value, priced || next.priced);
        }
    }

    /** The same aggregation for a single line, a chat batch and the rolling HUD. */
    static final class Batch {
        private final Map<String, Item> items = new LinkedHashMap<>();
        long added;
        long removed;
        double addedValue;
        double removedValue;
        long unpriced;
        long omitted;
        boolean priced;
        boolean incomplete;

        void add(SackMessage message) {
            added += message.added();
            removed += message.removed();
            addedValue += message.addedValue();
            removedValue += message.removedValue();
            unpriced += message.unpriced();
            omitted += message.moreAdded() + message.moreRemoved();
            long in = 0;
            long out = 0;
            for (var row : message.rows()) {
                if (row.delta() > 0) in += row.delta();
                else out -= row.delta();
                priced |= row.priced();
                String key = row.id().isEmpty() ? "name:" + row.name() : row.id();
                items.merge(key, new Item(row.name(), row.delta(), row.value(), row.priced()), Item::combine);
            }
            incomplete |= in != message.added() || out != message.removed() || omitted > 0 || unpriced > 0;
        }

        double net() {
            return addedValue - removedValue;
        }

        List<Item> top(int limit) {
            return moved()
                    .sorted(Comparator.comparingDouble((Item item) -> Math.abs(item.value())).reversed())
                    .limit(limit).toList();
        }

        int size() {
            return (int) moved().count();
        }

        /** An item put in and taken out again is no change, and never a "+0" row. */
        private Stream<Item> moved() {
            return items.values().stream().filter(item -> item.delta() != 0);
        }
    }

    private record Entry(Instant time, SackMessage message) {}

    private final InstantSource clock;
    private final ArrayDeque<Entry> entries = new ArrayDeque<>();
    private Batch window = new Batch();

    SackLedger(InstantSource clock) {
        this.clock = clock;
    }

    void add(SackMessage message) {
        entries.addLast(new Entry(clock.instant(), message));
        window.add(message);
    }

    Batch window(long minutes) {
        Instant cutoff = clock.instant().minusSeconds(minutes * 60);
        if (!entries.isEmpty() && !entries.getFirst().time().isAfter(cutoff)) {
            do {
                entries.removeFirst();
            } while (!entries.isEmpty() && !entries.getFirst().time().isAfter(cutoff));
            window = new Batch();
            for (var entry : entries) window.add(entry.message());
        }
        return window;
    }
}
