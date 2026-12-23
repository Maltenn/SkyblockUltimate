package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.List;
import java.util.Optional;

/** Immutable profile snapshot. An absent entry means unknown, even for a known sack. */
@Experimental
public record SackStock(List<Entry> entries) {
    /** Published by Sack Contents while stock is known. */
    public static final ValueKey<SackStock> STOCK = ValueKey.of("items.sack_stock", SackStock.class);

    public SackStock {
        entries = List.copyOf(entries);
    }

    /**
     * Exact includes reliably tracked deltas. readMillis is the sack read time in epoch ms, or -1.
     *
     * @param sack the name of the sack it lies in, empty when it is not known
     */
    @Experimental
    public record Entry(String name, Optional<String> itemId, long amount, boolean exact, long readMillis, String sack) {
        public Entry(String name, Optional<String> itemId, long amount, boolean exact, long readMillis) {
            this(name, itemId, amount, exact, readMillis, "");
        }
    }

    /** Looks up a SkyBlock id ignoring case. */
    public Optional<Entry> forItem(String itemId) {
        return entries.stream().filter(e -> e.itemId().filter(itemId::equalsIgnoreCase).isPresent()).findFirst();
    }

    /** Looks up a display name ignoring case, including entries with no resolved id. */
    public Optional<Entry> forName(String name) {
        return entries.stream().filter(e -> e.name().equalsIgnoreCase(name)).findFirst();
    }
}
