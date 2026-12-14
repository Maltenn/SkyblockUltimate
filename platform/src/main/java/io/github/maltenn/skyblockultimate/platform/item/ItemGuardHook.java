package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.core.item.ItemGuardRegistry;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The bridge between the drop mixin and the {@link ItemGuardRegistry}. Until {@link #install} runs,
 * and whenever anything here fails, every action is allowed: protection must never lock an item.
 */
public final class ItemGuardHook {
    /** Implemented by the mixin target, so {@code /sbu status} can tell whether the hook applied. */
    public interface Applied {
    }

    /** Slot number the game uses for "outside the window". */
    private static final int OUTSIDE = -999;
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private static ItemGuardRegistry guard;
    private static ItemBridge bridge;
    private static BooleanSupplier onSkyblock = () -> false;
    private static Consumer<String> tell = text -> { };
    private static boolean failed;

    private ItemGuardHook() {
    }

    public static void install(ItemGuardRegistry registry, ItemBridge items, BooleanSupplier skyblock,
                               Consumer<String> chat) {
        guard = registry;
        bridge = items;
        onSkyblock = skyblock;
        tell = chat;
    }

    public static boolean applied() {
        return Applied.class.isAssignableFrom(net.minecraft.client.multiplayer.MultiPlayerGameMode.class);
    }

    public static boolean mayDrop(ItemStack stack) {
        return allowed(stack);
    }

    public static boolean mayContainerInput(Player player, int slot, ContainerInput input) {
        try {
            if (input == ContainerInput.THROW && slot >= 0 && slot < player.containerMenu.slots.size()) {
                return allowed(player.containerMenu.getSlot(slot).getItem());
            }
            if (input == ContainerInput.PICKUP && slot == OUTSIDE) {
                return allowed(player.containerMenu.getCarried());
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            return failOpen(e);
        }
    }

    private static boolean allowed(ItemStack stack) {
        try {
            if (guard == null || bridge == null || !onSkyblock.getAsBoolean() || !Minecraft.getInstance().isSameThread()) {
                return true;
            }
            Optional<SkyblockItem> item = bridge.read(stack);
            if (item.isEmpty()) {
                return true;
            }
            Optional<String> reason = guard.check(item.get(), ItemGuard.Action.DROP);
            if (reason.isEmpty()) {
                return true;
            }
            tell.accept("Kept " + item.get().name() + " (" + reason.get() + "). Drop it again within "
                    + ItemGuard.CONFIRM_SECONDS + " seconds to drop it anyway.");
            return false;
        } catch (RuntimeException | LinkageError e) {
            return failOpen(e);
        }
    }

    private static boolean failOpen(Throwable e) {
        if (!failed) {
            failed = true;
            LOG.error("Skyblock Ultimate item protection failed; drops are allowed", e);
        }
        return true;
    }
}
