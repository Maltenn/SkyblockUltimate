package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.IslandChestStock;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.*;

/**
 * The missing fish in the order to get them.
 *
 * @param ready owned fish, then the priced ones from cheap to dear; without a market every fish
 * @param unpriced fish to buy that have no quote
 * @param cost sum of the known quotes
 */
record CoralFishPlan(CoralFishReading reading, List<Row> ready, List<Row> unpriced, double cost, boolean market) {
    /**
     * @param places where the player has it, empty for nowhere
     * @param price lowest BIN, 0 for none
     */
    record Row(CoralFishReading.Fish fish, Optional<String> id, List<String> places, double price) {
        boolean owned() { return !places.isEmpty(); }
    }

    int missing() { return reading.missing().size() + reading.unlisted(); }

    boolean partial() { return !unpriced.isEmpty() || reading.unlisted() > 0; }

    /** The next one to buy. */
    Optional<Row> cheapest() {
        return ready.stream().filter(row -> !row.owned() && row.price() > 0).findFirst();
    }

    /** Where the player's fish are, by id and by name in lower case. */
    static final class Owned {
        private final Map<String, Set<String>> places = new HashMap<>();

        void add(String id, String name, String place) {
            String plain = name.replaceAll("§.", "").strip().toLowerCase(Locale.ROOT);
            if (!id.contains("_THE_FISH") && !plain.endsWith(" the fish")) return;
            places.computeIfAbsent(id, key -> new LinkedHashSet<>()).add(place);
            places.computeIfAbsent(plain, key -> new LinkedHashSet<>()).add(place);
        }

        void add(StorageStock storage) {
            for (var page : storage.pages()) {
                String place = (page.storage().equals("backpack") ? "Backpack " : "Ender Chest ") + page.number();
                for (var entry : page.entries()) add(entry.priceKey(), entry.name(), place);
            }
        }

        void add(IslandChestStock chests) {
            for (var chest : chests.chests()) {
                for (var entry : chest.entries()) add(entry.id(), entry.name(), "Island chest");
            }
        }

        private List<String> of(String name, List<String> ids) {
            var found = new LinkedHashSet<>(places.getOrDefault(name.toLowerCase(Locale.ROOT), Set.of()));
            for (String id : ids) found.addAll(places.getOrDefault(id, Set.of()));
            return List.copyOf(found);
        }
    }

    /** @param ids every item id a fish name (lower case) belongs to; one fish has two editions */
    static CoralFishPlan of(CoralFishReading reading, Owned owned, Map<String, List<String>> ids, Prices prices) {
        boolean market = prices.valuation() != Valuation.NPC;
        var ready = new ArrayList<Row>();
        var unpriced = new ArrayList<Row>();
        double cost = 0;
        for (var fish : reading.missing()) {
            var known = fish.id().map(List::of).orElseGet(() ->
                    ids.getOrDefault(fish.name().toLowerCase(Locale.ROOT), List.of()));
            var places = owned.of(fish.name(), known);
            Optional<String> best = known.stream().findFirst();
            double price = 0;
            if (market && places.isEmpty()) {
                for (String id : known) {
                    double quote = prices.lowestBin(id).orElse(0);
                    if (quote > 0 && Double.isFinite(quote) && (price == 0 || quote < price)) {
                        price = quote;
                        best = Optional.of(id);
                    }
                }
            }
            cost += price;
            var row = new Row(fish, best, places, price);
            (market && places.isEmpty() && price == 0 ? unpriced : ready).add(row);
        }
        var byName = Comparator.comparing((Row row) -> row.fish().label());
        ready.sort(Comparator.comparing((Row row) -> !row.owned()).thenComparingDouble(Row::price).thenComparing(byName));
        unpriced.sort(byName);
        return new CoralFishPlan(reading, List.copyOf(ready), List.copyOf(unpriced), cost, market);
    }
}
