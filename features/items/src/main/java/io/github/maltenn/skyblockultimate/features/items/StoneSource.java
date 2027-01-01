package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.ReforgeFees;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;

/** Where a stone is on a profile that has no market: in the sacks, in the storage, or the mob that drops it. */
final class StoneSource {
    private final Prices prices;
    private final ValueReader values;

    StoneSource(Prices prices, ValueReader values) {
        this.prices = prices;
        this.values = values;
    }

    /** Whether coins mean nothing for a stone here. */
    boolean noMarket() {
        return prices.valuation() == Valuation.NPC;
    }

    /** As in {@code 4 in sacks} or {@code from Necron}. Empty when nothing is known. */
    String of(String id, String name) {
        long sacks = values.get(SackStock.STOCK).flatMap(stock -> stock.forItem(id).or(() -> stock.forName(name)))
                .map(SackStock.Entry::amount).orElse(0L);
        if (sacks > 0) return Format.shortNumber(sacks) + " in sacks";
        long stored = values.get(StorageStock.STOCK).stream().flatMap(stock -> stock.pages().stream())
                .flatMap(page -> page.entries().stream()).filter(e -> e.priceKey().equalsIgnoreCase(id))
                .mapToLong(StorageStock.Entry::count).sum();
        if (stored > 0) return Format.shortNumber(stored) + " in storage";
        var sources = ItemSources.bundled();
        // The first one is the best chance. Master Mode is the same boss again.
        return sources.drops(id).stream().map(from -> sources.mobs.get(from.mob()).name())
                .filter(mob -> !mob.contains("(Master Mode)")).findFirst().map(mob -> "from " + mob).orElse("");
    }

    String of(ReforgeTable.Reforge reforge) {
        return ReforgeFees.load().reforge(reforge.name()).map(fee -> of(fee.stoneId(), fee.stone())).orElse("");
    }

    String ofName(String name) {
        return prices.idForName(name).map(id -> of(id, name)).orElse("");
    }
}
