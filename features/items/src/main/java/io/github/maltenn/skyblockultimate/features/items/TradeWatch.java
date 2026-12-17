package io.github.maltenn.skyblockultimate.features.items;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.TradeSlots.Side;
import io.github.maltenn.skyblockultimate.features.items.TradeQuote.Entry;

/** One open trade, with a short window to pair its close and completion in either order. */
final class TradeWatch {
    record Change(Side side, List<Entry> added, List<Entry> removed, long coinsDelta, double valueDelta, Instant at) {
        long age(Instant now) { return Math.max(0, Duration.between(at, now).toSeconds()); }
    }
    record Events(List<Change> changes, boolean badDeal) {}
    record Completed(String partner, TradeQuote quote) {}

    private final Map<Side, Change> recent = new EnumMap<>(Side.class);
    private TradeQuote last;
    private String partner = "";
    private String completedBy;
    private Instant line, closed;
    private boolean active, bad;

    void open(String name) {
        if (active && partner.equals(name)) return;
        cancel();
        active = true;
        partner = name;
    }

    void cancel() {
        active = bad = false;
        last = null;
        line = closed = null;
        recent.clear();
    }

    Optional<Completed> close(Instant now) {
        if (!active) return Optional.empty();
        active = false;
        closed = now;
        return finish();
    }

    Optional<Completed> completed(String name, Instant now) {
        if (last == null || (!partner.isEmpty() && !partner.equalsIgnoreCase(name))) return Optional.empty();
        completedBy = name;
        line = now;
        return finish();
    }

    private Optional<Completed> finish() {
        if (line == null || closed == null) return Optional.empty();
        var result = Duration.between(line, closed).abs().compareTo(Duration.ofSeconds(5)) <= 0
                ? Optional.of(new Completed(completedBy, last)) : Optional.<Completed>empty();
        cancel();
        return result;
    }

    Optional<Change> recent(Side side, Instant now, long seconds) {
        return Optional.ofNullable(recent.get(side)).filter(c -> c.age(now) < seconds);
    }

    OptionalLong changedSeconds(Instant now) {
        Change change = recent.get(Side.THEM);
        return change == null ? OptionalLong.empty() : OptionalLong.of(change.age(now));
    }

    Events accept(TradeQuote quote, Instant now) {
        return accept(quote, now, 1_000_000, 10);
    }

    Events accept(TradeQuote quote, Instant now, long minimum, long percent) {
        if (!active || quote.partial() || line != null) return new Events(List.of(), false);
        List<Change> changes = new ArrayList<>();
        if (last != null && !last.equals(quote)) {
            compare(Side.YOU, last.you(), quote.you(), now, changes);
            compare(Side.THEM, last.them(), quote.them(), now, changes);
        }
        boolean wasBad = bad;
        bad = quote.bad(minimum, percent);
        last = quote;
        return new Events(List.copyOf(changes), bad && !wasBad);
    }

    private void compare(Side side, TradeQuote.Side before, TradeQuote.Side after, Instant now, List<Change> changes) {
        if (TradeQuote.signature(before).equals(TradeQuote.signature(after))) return;
        var removed = new ArrayList<>(before.entries());
        var added = new ArrayList<Entry>();
        // Match copies one at a time, ignoring slot moves and price refreshes.
        for (Entry item : after.entries()) {
            var old = removed.stream().filter(e -> e.id().equals(item.id()) && e.count() == item.count()).findFirst();
            if (old.isPresent()) removed.remove(old.get());
            else added.add(item);
        }
        long coins = after.coins() - before.coins();
        double delta = coins + added.stream().mapToDouble(Entry::value).sum()
                - removed.stream().mapToDouble(Entry::value).sum();
        var change = new Change(side, List.copyOf(added), List.copyOf(removed), coins, delta, now);
        recent.put(side, change);
        changes.add(change);
    }
}
