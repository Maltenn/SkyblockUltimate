package io.github.maltenn.skyblockultimate.features.items;

import java.time.Instant;
import java.util.*;

final class DryStreak {
    record Ended(String name, long attempts, long xp, SuperpairsTier tier) {}
    private final ExperimentBook.Store store;

    DryStreak(ExperimentBook.Store store) { this.store = store; }

    Optional<Ended> claimed(ExperimentTask task, SuperpairsTier tier, long xp, List<String> won, Instant now) {
        store.add("dry.xp", xp);
        if (task != ExperimentTask.SUPERPAIRS) return Optional.empty();
        store.add("dry.attempts", 1);
        store.add("dry.attempts." + tier.id(), 1);
        store.add("dry.xp." + tier.id(), xp);
        if (won.isEmpty()) return Optional.empty();
        var end = new Ended(won.getFirst(), attempts(), xp(), tier);
        store.setLabel("dry.last", end.name());
        store.replace("dry.last_at", now.getEpochSecond());
        store.replace("dry.best", Math.max(best(), attempts()));
        store.add("dry.ended", 1);
        for (var entry : byTier().entrySet()) {
            String suffix = "." + entry.getKey().id();
            store.replace("dry.best" + suffix, Math.max(store.total("dry.best" + suffix), entry.getValue()));
            store.replace("dry.attempts" + suffix, 0);
            store.replace("dry.xp" + suffix, 0);
        }
        store.replace("dry.attempts", 0);
        store.replace("dry.xp", 0);
        return Optional.of(end);
    }

    void seen(String name) { store.add("dry.seen_missed", 1); }
    long attempts() { return store.total("dry.attempts"); }
    long xp() { return store.total("dry.xp"); }
    long best() { return store.total("dry.best"); }
    long best(SuperpairsTier tier) { return store.total("dry.best." + tier.id()); }
    String last() { return store.label("dry.last").orElse(""); }
    long lastAt() { return store.total("dry.last_at"); }
    long missed() { return store.total("dry.seen_missed"); }
    Map<SuperpairsTier, Long> byTier() {
        var result = new EnumMap<SuperpairsTier, Long>(SuperpairsTier.class);
        for (var tier : SuperpairsTier.values()) result.put(tier, store.total("dry.attempts." + tier.id()));
        return result;
    }
}
