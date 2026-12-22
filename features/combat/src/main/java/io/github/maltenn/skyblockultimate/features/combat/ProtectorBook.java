package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import java.time.Instant;
import java.util.Optional;

final class ProtectorBook {
    interface Store {
        long total(String key);
        void add(String key, long amount);
        Optional<String> label(String key);
        void setLabel(String key, String value);
    }

    private final Store store;

    ProtectorBook(Store store) { this.store = store; }

    void record(ProtectorFight.Result result, Instant now) {
        store.add("fights", 1);
        if (result.place() <= 3) store.add("top3", 1);
        store.add("zealots", Math.min(100, result.zealots()));
        if (bestPlace() == 0 || result.place() < bestPlace()) {
            store.setLabel("best_place", Integer.toString(result.place()));
        }
        if (result.weight() > bestWeight()) store.setLabel("best_weight", Long.toString(result.weight()));
        store.setLabel("last", Long.toString(now.getEpochSecond()));
    }

    long fights() { return store.total("fights"); }
    long top3() { return store.total("top3"); }
    long bestPlace() { return store.label("best_place").flatMap(SavedNumbers::whole).orElse(0L); }
    long bestWeight() { return store.label("best_weight").flatMap(SavedNumbers::whole).orElse(0L); }
    double averageZealots() { return fights() == 0 ? 0 : (double) store.total("zealots") / fights(); }
}
