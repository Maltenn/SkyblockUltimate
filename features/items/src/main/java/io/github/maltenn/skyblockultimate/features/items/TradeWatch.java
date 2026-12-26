package io.github.maltenn.skyblockultimate.features.items;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.UnaryOperator;
import static io.github.maltenn.skyblockultimate.features.items.TradeSlots.Side;
import io.github.maltenn.skyblockultimate.features.items.TradeQuote.Entry;

/** Keep completion accounting separate from the last nonempty offer, which survives cancellation. */
final class TradeWatch {
    record Change(Side side, List<Entry> added, List<Entry> removed, long coinsDelta, double valueDelta, Instant at) {
        long age(Instant now) { return Math.max(0, Duration.between(at, now).toSeconds()); }
    }
    record Events(List<Change> changes, boolean badDeal) {}
    record Completed(String partner, TradeQuote quote) {}

    private final Map<Side, Change> recent = new EnumMap<>(Side.class);
    private TradeQuote last;
    private String partner = "";
    private record Offer(String partner, TradeQuote.Side side, Instant at) {}
    private record Pending(Completed trade, Instant at, Offer offer) {}
    private final Deque<Pending> pending = new ArrayDeque<>();
    private Offer previous, baseline;
    private TradeQuote.Side nonempty;
    private TradeSwitch switched;
    private boolean fired, alerted, refilling;
    private Change refillChange;
    private List<String> lacking = List.of();
    private Instant opened;
    private String completedBy;
    private Instant line, updated;
    private boolean active, bad;

    void open(String name) {
        open(name, null);
    }

    void open(String name, Instant now) {
        if (active && partner.equals(name)) return;
        clearCurrent();
        opened = now;
        active = true;
        partner = name;
        if (!name.isEmpty() && previous != null && previous.partner.equalsIgnoreCase(name)
                && (now == null || !expired(previous, now))) {
            baseline = previous;
            refilling = true;
        }
    }

    private static boolean expired(Offer offer, Instant now) {
        return now.isAfter(offer.at.plusSeconds(120));
    }

    private void clearCurrent() {
        active = bad = fired = alerted = refilling = false;
        last = null;
        nonempty = null;
        line = updated = null;
        baseline = null;
        switched = null;
        refillChange = null;
        lacking = List.of();
        recent.clear();
    }

    void reset() {
        clearCurrent();
        previous = null;
        pending.clear();
    }

    void cancel() { cancel(updated); }

    void cancel(Instant now) {
        if (active) {
            remember(now);
            clearCurrent();
        } else if (!pending.isEmpty()) {
            pending.removeLast();
        }
    }

    private Offer remember(Instant now) {
        if (nonempty == null || partner.isEmpty()) return null;
        previous = new Offer(partner, nonempty, now);
        return previous;
    }

    Optional<Completed> close(Instant now) {
        if (!active) return Optional.empty();
        prune(now);
        Optional<Completed> result = Optional.empty();
        if (line != null && !now.isAfter(line.plusSeconds(5))) {
            result = Optional.of(new Completed(completedBy, last));
            previous = null;
        } else if (last != null) {
            pending.addLast(new Pending(new Completed(partner, last), now, remember(now)));
        }
        clearCurrent();
        return result;
    }

    private void prune(Instant now) {
        pending.removeIf(p -> now.isAfter(p.at.plusSeconds(5)));
    }

    Optional<Completed> completed(String name, Instant now) {
        prune(now);
        // The chat line may trail the close, even past the next open. Pair oldest first.
        for (var it = pending.iterator(); it.hasNext();) {
            var p = it.next();
            if (!p.trade.partner.isEmpty() && !p.trade.partner.equalsIgnoreCase(name)) continue;
            it.remove();
            if (previous == p.offer) previous = null;
            if (baseline == p.offer) {
                baseline = null;
                refilling = false;
            }
            return Optional.of(new Completed(name, p.trade.quote));
        }
        if (last != null && (partner.isEmpty() || partner.equalsIgnoreCase(name))) {
            completedBy = name;
            line = now;
        }
        return Optional.empty();
    }

    Optional<Change> difference() {
        return Optional.ofNullable(switched).map(TradeSwitch::change);
    }

    boolean hideRecent() {
        return switched != null || refilling || refillChange != null && refillChange == recent.get(Side.THEM);
    }

    /** What their last offer also had, while they are still putting it back. */
    List<String> lacking() { return refilling && switched == null ? lacking : List.of(); }

    boolean firstSwitch() {
        if (switched == null || fired) return false;
        fired = true;
        return true;
    }

    boolean firstAlert() {
        if (switched == null || !switched.alert() || alerted) return false;
        alerted = true;
        return true;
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
        return accept(quote, now, minimum, percent, java.util.function.UnaryOperator.identity());
    }

    Events accept(TradeQuote quote, Instant now, long minimum, long percent,
                  UnaryOperator<TradeQuote.Side> reprice) {
        if (!active || quote.partial() || line != null) return new Events(List.of(), false);
        List<Change> changes = new ArrayList<>();
        if (last != null && !last.equals(quote)) {
            compare(Side.YOU, last.you(), quote.you(), now, changes);
            compare(Side.THEM, last.them(), quote.them(), now, changes);
        }
        if (opened == null && updated == null && baseline != null && expired(baseline, now)) {
            baseline = null;
            refilling = false;
        }
        updated = now;
        if (!quote.them().empty()) nonempty = quote.them();
        prune(now);
        // Refill steps still publish trade.changed. Keep their red marks off the panel, including
        // the last step back to the old offer and any extra items or coins.
        var change = recent.get(Side.THEM);
        if (baseline != null && change != null && (refilling || switched != null
                || change.removed().isEmpty() && change.coinsDelta() >= 0)) refillChange = change;
        if (baseline != null && pending.stream().noneMatch(p -> p.offer == baseline)) {
            var before = reprice.apply(baseline.side);
            switched = TradeSwitch.compare(before, quote.them(), now, minimum);
            lacking = TradeSwitch.lacking(before, quote.them());
            if (switched != null || quote.them().amount() > before.amount() && !before.uncertain()
                    || TradeQuote.signature(before).equals(TradeQuote.signature(quote.them()))) {
                refilling = false;
            }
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
