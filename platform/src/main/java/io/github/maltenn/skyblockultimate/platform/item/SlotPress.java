package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.platform.mixin.SlotClickInvoker;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/**
 * The only place in the mod that clicks a slot of a server's menu. Call it only from inside a key press or mouse click of
 * the player: one press is one ordinary left click through the screen's own method, so {@link ItemGuardHook} and every
 * other hook on clicks answers as for the mouse.
 */
final class SlotPress {
    private static final int LEFT_BUTTON = 0;

    private SlotPress() {}

    static boolean available() {
        return SlotClickInvoker.class.isAssignableFrom(ContainerScreen.class);
    }

    /** Clicks the slot when it still holds that very item: what a feature read may be a moment old. */
    static boolean click(ContainerScreen screen, MenuItem item) {
        SlotWidget widget = SlotWidgets.of(screen).stream().filter(slot -> slot.slot().index == item.slot()).findFirst().orElse(null);
        if (widget == null || !widget.slot().isActive() || widget.slot().container instanceof Inventory) return false;
        ItemStack stack = widget.slot().getItem();
        if (!item.itemId().equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
                || !item.name().equals(ItemBridge.plain(stack).name())) return false;
        ((SlotClickInvoker) screen).sbu$slotClicked(widget, item.slot(), LEFT_BUTTON, ContainerInput.PICKUP);
        return true;
    }
}
