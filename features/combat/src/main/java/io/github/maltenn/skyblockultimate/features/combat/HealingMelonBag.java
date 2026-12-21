package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.function.Predicate;

record HealingMelonBag(long count, long heal) {
    static HealingMelonBag read(InventoryQuery inventory) {
        var counter = new Counter();
        inventory.contains(counter);
        return new HealingMelonBag(counter.count, counter.best);
    }

    private static final class Counter implements Predicate<SkyblockItem> {
        private long count;
        private long best;

        @Override
        public boolean test(SkyblockItem item) {
            // Skysoft item_list/items.json. IDs and hearts per bite still need a live check.
            int heal = switch (item.id()) {
                case "HEALING_MELON" -> 7;
                case "JUICY_HEALING_MELON" -> 9;
                case "LUSCIOUS_HEALING_MELON" -> 12;
                default -> 0;
            };
            if (heal > 0 && item.count() > 0) {
                count += item.count();
                best = Math.max(best, heal);
            }
            // contains stops on true. Visit every stack, including those after the best melon.
            return false;
        }
    }
}
