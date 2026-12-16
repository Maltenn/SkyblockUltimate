package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/** Compare cached stack views, netting slot moves before reporting additions. */
public final class InventoryWatch {
    private final SkyblockItem[] slots = new SkyblockItem[36];
    private final Map<String, Integer> changes = new HashMap<>();
    private final Map<String, SkyblockItem> added = new HashMap<>();
    private Object player;
    private boolean failed;

    public void tick(Minecraft client, boolean needed, ItemBridge bridge, Prices prices, Consumer<ItemGained> post) {
        if (failed) return;
        if (!needed || client.player == null || client.player.containerMenu != client.player.inventoryMenu
                || client.gui.screen() != null) {
            if (player != null) Arrays.fill(slots, null);
            player = null;
            return;
        }
        try {
            var inventory = client.player.getInventory();
            for (int i = 0; i < slots.length; i++) {
                SkyblockItem item = bridge.read(inventory.getItem(i)).orElse(null);
                SkyblockItem old = slots[i];
                if (item == old) continue;
                slots[i] = item;
                if (player != client.player) continue;
                if (old != null) changes.merge(prices.priceKey(old), -old.count(), Integer::sum);
                if (item != null) {
                    String key = prices.priceKey(item);
                    changes.merge(key, item.count(), Integer::sum);
                    added.put(key, item);
                }
            }
            player = client.player;
            if (!changes.isEmpty()) {
                changes.forEach((key, count) -> {
                    if (count > 0) {
                        SkyblockItem item = added.get(key);
                        post.accept(new ItemGained(item.id(), key, item.name(), count));
                    }
                });
                changes.clear();
                added.clear();
            }
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").error("Inventory gain tracking disabled", e);
        }
    }
}
