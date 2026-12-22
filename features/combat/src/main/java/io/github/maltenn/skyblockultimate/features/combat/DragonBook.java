package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class DragonBook {
    interface Store {
        long total(String key);
        void add(String key, long amount);
        Optional<String> label(String key);
        void setLabel(String key, String value);
    }

    private final Store store;

    DragonBook(Store store) {
        this.store = store;
    }

    void record(Altar.Fight fight, Instant now) {
        store.add("dragons", 1);
        store.add("kind." + fight.kind().id(), 1);
        if (!fight.late() && fight.mine() > 0) {
            store.add("with_eyes", 1);
            store.add("my_eyes", fight.mine());
        }
        if (fight.kind() == DragonKind.SUPERIOR) {
            store.add("since_superior", -sinceSuperior());
            store.setLabel("last_superior", Long.toString(now.getEpochSecond()));
        } else {
            store.add("since_superior", 1);
        }
        var kinds = new ArrayList<>(recent());
        kinds.addFirst(fight.kind().id());
        store.setLabel("recent", String.join(",", kinds.subList(0, Math.min(10, kinds.size()))));
    }

    long total() { return store.total("dragons"); }
    long count(DragonKind kind) { return store.total("kind." + kind.id()); }
    long sinceSuperior() { return store.total("since_superior"); }
    long withEyes() { return store.total("with_eyes"); }

    double superiorShare() {
        return total() == 0 ? 0 : (double) count(DragonKind.SUPERIOR) / total();
    }

    List<String> recent() {
        return store.label("recent").map(ids -> List.of(ids.split(","))).orElse(List.of());
    }

    Optional<Instant> lastSuperior() {
        return store.label("last_superior").flatMap(SavedNumbers::whole).map(Instant::ofEpochSecond);
    }
}
