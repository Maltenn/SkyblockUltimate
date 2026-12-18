package io.github.maltenn.skyblockultimate.features.items;

import java.time.DateTimeException;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalLong;

record GeorgeBook(Store store) {
    interface Store {
        Optional<String> get(String key);
        void put(String key, String value);
    }

    private record Entry(long coins, Instant when) {
    }

    static boolean valid(long coins) {
        return coins > 0 && coins <= 10_000_000_000L;
    }

    void learn(String petKey, long coins, Instant when) {
        if (valid(coins)) {
            store.put("george:" + petKey, coins + "|" + when.getEpochSecond());
        }
    }

    OptionalLong learned(String petKey) {
        return entry(petKey).stream().mapToLong(Entry::coins).findFirst();
    }

    Optional<Instant> when(String petKey) {
        return entry(petKey).map(Entry::when);
    }

    private Optional<Entry> entry(String key) {
        return store.get("george:" + key).flatMap(value -> {
            int split = value.indexOf('|');
            if (split < 1) return Optional.empty();
            try {
                long coins = Long.parseLong(value.substring(0, split));
                Instant when = Instant.ofEpochSecond(Long.parseLong(value.substring(split + 1)));
                return valid(coins) ? Optional.of(new Entry(coins, when)) : Optional.empty();
            } catch (NumberFormatException | DateTimeException ignored) {
                return Optional.empty();
            }
        });
    }
}
