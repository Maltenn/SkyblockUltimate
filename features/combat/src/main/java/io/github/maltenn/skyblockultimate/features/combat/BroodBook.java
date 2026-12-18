package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Instant;
import java.util.Optional;

final class BroodBook {
    interface Store {
        void add(String counter);
        long total(String counter);
        Optional<String> label(String key);
        void setLabel(String key, String value);
    }

    private final Store store;

    BroodBook(Store store) { this.store = store; }

    void spawn(Instant now) { store.add("spawns"); }

    // Negative time means the fight was already underway when we arrived.
    void kill(boolean near, long secondsAlive, Instant now) {
        store.add("kills_seen");
        if (near) store.add("kills_near");
        store.setLabel("last_kill", Long.toString(now.getEpochSecond()));
        if (secondsAlive >= 0 && secondsAlive < fastest().orElse(Long.MAX_VALUE)) {
            store.setLabel("fastest", Long.toString(secondsAlive));
        }
    }

    long spawns() { return store.total("spawns"); }
    long killsSeen() { return store.total("kills_seen"); }
    long killsNear() { return store.total("kills_near"); }
    Optional<Long> fastest() { return number("fastest"); }
    Optional<Long> lastKill() { return number("last_kill"); }

    private Optional<Long> number(String key) {
        try {
            return store.label(key).map(Long::valueOf).filter(n -> n >= 0);
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
    }
}
