package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.*;
import java.util.stream.Collectors;

import static io.github.maltenn.skyblockultimate.features.garden.VisitorQueue.Outcome;

final class VisitorTally {
    interface Store {
        void add(String key, double amount);
        Optional<String> label(String key);
        void setLabel(String key, String value);
    }

    static Store store(Tracker tracker) {
        return new Store() {
            public void add(String key, double amount) { tracker.add(key, amount); }
            public Optional<String> label(String key) { return tracker.label(key); }
            public void setLabel(String key, String value) { tracker.setLabel(key, value); }
        };
    }

    record History(long accepted, long refused, long left, Outcome outcome, long time) {
        String encode() {
            return "v1," + accepted + "," + refused + "," + left + "," + outcome + "," + time;
        }

        static Optional<History> decode(String text) {
            String[] parts = text.split(",", -1);
            if (parts.length != 6 || !parts[0].equals("v1")) return Optional.empty();
            try {
                var h = new History(Long.parseLong(parts[1]), Long.parseLong(parts[2]),
                        Long.parseLong(parts[3]), Outcome.valueOf(parts[4]), Long.parseLong(parts[5]));
                if (h.accepted >= 0 && h.refused >= 0 && h.left >= 0 && h.time >= 0) return Optional.of(h);
            } catch (IllegalArgumentException ignored) {
                // A damaged label only affects this visitor.
            }
            return Optional.empty();
        }
    }

    record Recent(String name, Outcome outcome, String rarity, OptionalLong profit, long time) {
        String encode() {
            return name + "\t" + outcome + "\t" + rarity + "\t"
                    + (profit.isPresent() ? profit.getAsLong() : "") + "\t" + time;
        }

        static Optional<Recent> decode(String text) {
            String[] p = text.split("\t", -1);
            if (p.length != 5 || p[0].isBlank()) return Optional.empty();
            try {
                return Optional.of(new Recent(p[0], Outcome.valueOf(p[1]), p[2],
                        p[3].isEmpty() ? OptionalLong.empty() : OptionalLong.of(Long.parseLong(p[3])),
                        Long.parseLong(p[4])));
            } catch (IllegalArgumentException ignored) {
                return Optional.empty();
            }
        }
    }

    private static final Set<String> SPECIAL = VisitorRewards.ALL.stream()
            .map(VisitorRewards.Reward::name).collect(Collectors.toUnmodifiableSet());
    private final Store store;
    private final Map<String, Optional<History>> cache = new HashMap<>();
    private final Deque<Recent> recent = new ArrayDeque<>();
    private final Set<String> charmed = new TreeSet<>();

    VisitorTally(Store store) {
        this.store = store;
        store.label("recent").stream().flatMap(String::lines).map(Recent::decode)
                .flatMap(Optional::stream).limit(20).forEach(recent::add);
        store.label("charmed").stream().flatMap(String::lines).map(String::strip)
                .filter(name -> !name.isEmpty()).limit(500).forEach(charmed::add);
    }

    /** Visitors whose last offer said that they are charmed. */
    Set<String> charmed() {
        return Collections.unmodifiableSet(charmed);
    }

    void charmed(String name, boolean now) {
        if (now ? charmed.add(name) : charmed.remove(name)) store.setLabel("charmed", String.join("\n", charmed));
    }

    static String key(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "_");
    }

    Optional<History> history(String name) {
        return cache.computeIfAbsent("visitor." + key(name), k -> store.label(k).flatMap(History::decode));
    }

    Optional<Recent> last() {
        return Optional.ofNullable(recent.peek());
    }

    Recent record(VisitorQueue.Result result, Optional<VisitorQuote> quote, long now) {
        var stay = result.stay();
        var outcome = result.outcome();
        store.add(outcome.name().toLowerCase(Locale.ROOT), 1);
        OptionalLong profit = OptionalLong.empty();
        if (outcome == Outcome.ACCEPTED) {
            store.add("rarity." + result.rarity(), 1);
            stay.offer().ifPresentOrElse(offer -> {
                store.add("brass", offer.brass());
                stay.bonuses().forEach((kind, amount) -> store.add(kind, amount));
                for (var item : offer.rewards()) {
                    VisitorRewards.match(item.name(), SPECIAL)
                            .ifPresent(name -> store.add("reward." + key(name), item.count()));
                }
            }, () -> store.add("unread", 1));
            if (quote.isPresent() && quote.get().profit().isPresent()) {
                var value = quote.get();
                store.add("cost", value.cost().orElseThrow());
                store.add("income", value.rewardValue().orElseThrow());
                store.add("profit", value.profit().orElseThrow());
                profit = OptionalLong.of(Math.round(value.profit().orElseThrow()));
            } else {
                store.add("unpriced", 1);
            }
        }

        var old = history(stay.name).orElse(new History(0, 0, 0, outcome, now));
        var next = new History(old.accepted + (outcome == Outcome.ACCEPTED ? 1 : 0),
                old.refused + (outcome == Outcome.REFUSED ? 1 : 0),
                old.left + (outcome == Outcome.LEFT ? 1 : 0), outcome, now);
        String label = "visitor." + key(stay.name);
        store.setLabel(label, next.encode());
        cache.put(label, Optional.of(next));
        recent.addFirst(new Recent(stay.name, outcome, result.rarity(), profit, now));
        if (recent.size() > 20) recent.removeLast();
        store.setLabel("recent", recent.stream().map(Recent::encode).collect(Collectors.joining("\n")));
        return recent.getFirst();
    }
}
