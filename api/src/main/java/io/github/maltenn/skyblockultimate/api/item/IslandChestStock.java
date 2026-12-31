package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;

/** Last observations on this profile's private island, separate from numbered storage pages. */
@Experimental
public record IslandChestStock(List<Chest> chests) {
    public static final ValueKey<IslandChestStock> STOCK = ValueKey.of("items.island_chest_stock", IslandChestStock.class);

    public IslandChestStock {
        chests = List.copyOf(chests);
    }

    /** Inclusive block corners, equal for a single. Time in epoch milliseconds. */
    @Experimental
    public record Chest(Vec3 min, Vec3 max, int free, long seenMillis, List<Entry> entries) {
        public Chest {
            entries = List.copyOf(entries);
        }

        public int size() {
            return min.equals(max) ? 27 : 54;
        }

        public boolean includes(Vec3 pos) {
            return min.equals(pos) || max.equals(pos);
        }

        public Vec3 center() {
            return new Vec3((min.x() + max.x() + 1) / 2, min.y() + .5, (min.z() + max.z() + 1) / 2);
        }
    }

    /**
     * Total across stacks with the same SkyBlock id (vanilla id if absent), display name and color.
     *
     * @param color of a leather piece: the low 24 bits are 0xRRGGBB, the others are the reader's own notes. -1 for
     *     anything else, and for a chest that was not opened since colors are noted
     */
    @Experimental
    public record Entry(String id, String name, int count, int color) {
        public Entry(String id, String name, int count) {
            this(id, name, count, -1);
        }
    }
}
