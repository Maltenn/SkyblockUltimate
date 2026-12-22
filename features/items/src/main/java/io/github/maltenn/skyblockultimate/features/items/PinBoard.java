package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.PinList.Pin;
import io.github.maltenn.skyblockultimate.features.items.SackBook.Entry;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

final class PinBoard {
    enum State { NORMAL, GOAL, LOW, UNRESOLVED }
    record Row(Pin pin, Optional<Entry> entry, long flashDelta, OptionalDouble perHour,
               OptionalLong secondsToGoal, double value, State state, boolean filled) {}
    private record Move(long delta, long time) {}
    private record Slot(Pin pin, Optional<Entry> entry, boolean filled) {}

    private final LinkedHashMap<String, ArrayDeque<Move>> history = new LinkedHashMap<>();
    private final List<Slot> slots = new ArrayList<>();
    private Map<String, Double> prices = Map.of();
    private long flashMillis;
    private long windowMillis;
    private long nextExpiry = Long.MAX_VALUE;

    void forget() {
        history.clear();
        slots.clear();
    }

    void changed(Map<String, Long> deltas, long now) {
        deltas.forEach((key, delta) -> {
            if (delta == 0) return;
            var moves = history.computeIfAbsent(key, ignored -> new ArrayDeque<>());
            moves.addLast(new Move(delta, now));
            history.putFirst(key, moves);
        });
        // Retain the longest selectable window so changing the setting can recover earlier samples.
        for (var moves : history.values()) {
            while (!moves.isEmpty() && now - moves.getFirst().time > 3_600_000) moves.removeFirst();
        }
        history.values().removeIf(ArrayDeque::isEmpty);
    }

    void resolve(List<Pin> pins, SackBook book, Map<String, Double> stacks, boolean recent,
                 long limit, long minutes, long seconds, long now) {
        prices = stacks;
        windowMillis = minutes * 60_000;
        flashMillis = seconds * 1000;
        slots.clear();
        var used = new HashSet<String>();
        var entries = pins.isEmpty() ? List.<Entry>of() : book.entries("", "name", Map.of());
        for (Pin pin : pins) {
            var entry = match(pin.query(), book, entries);
            entry.ifPresent(e -> used.add(e.key()));
            slots.add(new Slot(pin, entry, false));
        }
        if (!recent) return;
        for (var pair : history.entrySet()) {
            if (slots.size() >= limit) break;
            if (now - pair.getValue().getLast().time > 3_600_000 || used.contains(pair.getKey())) continue;
            book.find(pair.getKey()).ifPresent(e -> slots.add(new Slot(
                    new Pin(e.name(), OptionalLong.empty(), OptionalLong.empty()), Optional.of(e), true)));
        }
    }

    private static Optional<Entry> match(String query, SackBook book, List<Entry> entries) {
        for (Entry e : entries) if (e.id().filter(query::equalsIgnoreCase).isPresent()) return Optional.of(e);
        var exact = book.find(query).or(() -> book.findName(query));
        if (exact.isPresent()) return exact;
        String needle = query.toLowerCase(Locale.ROOT);
        Entry found = null;
        for (Entry e : entries) {
            if (!e.name().toLowerCase(Locale.ROOT).contains(needle)) continue;
            if (found != null) return Optional.empty();
            found = e;
        }
        return Optional.ofNullable(found);
    }

    boolean due(long now) {
        return now >= nextExpiry;
    }

    List<Row> rows(long now) {
        nextExpiry = Long.MAX_VALUE;
        return slots.stream().map(slot -> row(slot, now)).toList();
    }

    private Row row(Slot slot, long now) {
        Pin pin = slot.pin;
        if (slot.entry.isEmpty()) return new Row(pin, slot.entry, 0, OptionalDouble.empty(),
                OptionalLong.empty(), Double.NaN, State.UNRESOLVED, false);
        Entry e = slot.entry.get();
        long flash = 0;
        OptionalDouble rate = OptionalDouble.empty();
        var moves = history.get(e.key());
        if (moves != null) {
            Move last = moves.getLast();
            if (now < last.time + flashMillis) {
                flash = last.delta;
                nextExpiry = Math.min(nextExpiry, last.time + flashMillis);
            }
            long first = last.time;
            double net = 0;
            for (Move move : moves.reversed()) {
                if (now - move.time > windowMillis) break;
                first = move.time;
                net += move.delta;
            }
            if (last.time - first >= 60_000) {
                rate = OptionalDouble.of(net * 3_600_000 / (last.time - first));
                nextExpiry = Math.min(nextExpiry, first + windowMillis + 1);
            }
        }
        boolean reached = pin.goal().isPresent() && e.amount() >= pin.goal().getAsLong();
        boolean low = e.amount() < pin.low().orElse(0);
        var eta = OptionalLong.empty();
        if (!reached && pin.goal().isPresent() && rate.orElse(0) > 0) {
            eta = OptionalLong.of((long) Math.ceil((pin.goal().getAsLong() - e.amount()) * 3600.0 / rate.getAsDouble()));
        }
        return new Row(pin, slot.entry, flash, rate, eta, prices.getOrDefault(e.key(), Double.NaN),
                low ? State.LOW : reached ? State.GOAL : State.NORMAL, slot.filled);
    }
}
