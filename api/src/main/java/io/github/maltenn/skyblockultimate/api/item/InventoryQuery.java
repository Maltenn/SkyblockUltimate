package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.function.Predicate;

/** Client-thread query over cached hotbar and backpack stacks. Unavailable inventories return false. */
@Experimental
@FunctionalInterface
public interface InventoryQuery {
    boolean contains(Predicate<SkyblockItem> match);
}
