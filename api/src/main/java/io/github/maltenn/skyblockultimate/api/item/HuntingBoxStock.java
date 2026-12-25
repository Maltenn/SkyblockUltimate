package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.List;

/** The shards in this profile's Hunting Box as far as its pages were read. A shard that is not listed is unknown. */
@Experimental
public record HuntingBoxStock(List<Entry> entries) {
    /** Published by the Hunting Box feature once a page was read. */
    public static final ValueKey<HuntingBoxStock> STOCK = ValueKey.of("foraging.box_stock", HuntingBoxStock.class);

    public HuntingBoxStock {
        entries = List.copyOf(entries);
    }

    /**
     * @param name the shard's name without the word Shard
     * @param itemId its Bazaar product, such as {@code SHARD_CINDER_BAT}
     * @param exact false when shards sent since the last read are counted in
     * @param readMillis when it was read, in epoch ms, or -1
     */
    @Experimental
    public record Entry(String name, String itemId, long amount, boolean exact, long readMillis) {}
}
