package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import java.util.Optional;

record PairHistory(Store store) {
    interface Store {
        void add(String key, long count);
        long total(String key);
        Optional<String> label(String key);
        void setLabel(String key, String value);
    }

    void finish(SuperpairsTier tier, long collected, long seen, long clicksUnused) {
        store.add("games." + tier.id(), 1);
        store.add("pairs." + tier.id(), collected);
        store.setLabel("best." + tier.id(), Long.toString(Math.max(best(tier), collected)));
    }

    long games(SuperpairsTier tier) { return store.total("games." + tier.id()); }
    long best(SuperpairsTier tier) {
        return store.label("best." + tier.id()).flatMap(SavedNumbers::whole).orElse(0L);
    }

    double average(SuperpairsTier tier) {
        long games = games(tier);
        return games == 0 ? 0 : (double) store.total("pairs." + tier.id()) / games;
    }
}
