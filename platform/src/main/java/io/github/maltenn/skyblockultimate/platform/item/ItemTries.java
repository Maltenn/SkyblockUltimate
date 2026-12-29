package io.github.maltenn.skyblockultimate.platform.item;

import java.util.Locale;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/** Tells a silent recording what the player tried to drop and what our item protection stopped. It decides nothing. */
public final class ItemTries {
    @FunctionalInterface
    public interface Listener {
        /** @param sent whether it goes to the server */
        void tried(String how, int slot, ItemStack stack, boolean sent);
    }

    private static final int OUTSIDE = -999;
    private static Listener listener;

    private ItemTries() {
    }

    /** One listener, or null for none. */
    public static void listen(Listener now) {
        listener = now;
    }

    public static void told(String how, int slot, ItemStack stack, boolean sent) {
        if (listener == null || stack.isEmpty()) return;
        try {
            listener.tried(how, slot, stack, sent);
        } catch (RuntimeException | LinkageError e) {
            listener = null; // a recording must never cost the player a click
        }
    }

    /** Menu clicks that throw something out, and every other one that was stopped. */
    public static void clicked(Player player, int slot, ContainerInput input, boolean sent) {
        if (listener == null) return;
        boolean out = input == ContainerInput.THROW || slot == OUTSIDE && input == ContainerInput.PICKUP;
        if (sent && !out) return;
        var menu = player.containerMenu;
        boolean cell = slot >= 0 && slot < menu.slots.size();
        told(input.name().toLowerCase(Locale.ROOT), slot, cell ? menu.getSlot(slot).getItem() : menu.getCarried(), sent);
    }
}
