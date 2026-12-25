package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/** Poll cached stack views while the player's inventory is unobstructed. */
public final class InventoryWatch {
    private final SkyblockItem[] slots = new SkyblockItem[SlotNetting.SIZE];
    private final SlotNetting netting = new SlotNetting();
    private boolean failed;
    private boolean worn;

    public void watchWorn(int listeners) {
        worn = listeners > 0;
        netting.wornListeners(listeners);
    }

    public void refreshSnapshot() {
        netting.refreshSnapshot();
    }

    public void tick(Minecraft client, boolean needed, ItemBridge bridge, Prices prices,
                     Consumer<Event> post, boolean snapshots) {
        if (failed) return;
        try {
            if (!needed || client.player == null) {
                netting.reset();
                return;
            }
            if (client.player.containerMenu != client.player.inventoryMenu || client.gui.screen() != null) {
                netting.pause();
                return;
            }
            var inventory = client.player.getInventory();
            for (int i = 0; i < slots.length; i++) {
                slots[i] = bridge.read(inventory.getItem(i)).orElse(null);
            }
            netting.update(client.player, slots, prices::priceKey, snapshots, worn, post);
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").error("Inventory tracking disabled", e);
        }
    }
}
