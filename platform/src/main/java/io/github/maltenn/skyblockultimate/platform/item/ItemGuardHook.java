package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.core.item.ItemGuardRegistry;
import io.github.maltenn.skyblockultimate.domain.menu.GuardMenus;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Optional local input veto. Until installed, and on failure, input passes through. */
public final class ItemGuardHook {
    public interface Applied {
    }

    private static final int OUTSIDE = -999;
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static ItemGuardRegistry guard;
    private static ItemBridge bridge;
    private static GameSession session;
    private static Consumer<String> tell;
    private static boolean failed;
    private static boolean useHook;
    private static boolean stoppedPress;

    private ItemGuardHook() {
    }

    public static void install(ItemGuardRegistry registry, ItemBridge items, GameSession game,
                               Consumer<String> chat) {
        guard = registry;
        bridge = items;
        session = game;
        tell = chat;
        try {
            // Veto before WorldSignals observes a use and starts an ability cooldown.
            Identifier phase = Identifier.fromNamespaceAndPath("skyblockultimate", "item_guard");
            UseItemCallback.EVENT.addPhaseOrdering(phase, Event.DEFAULT_PHASE);
            UseBlockCallback.EVENT.addPhaseOrdering(phase, Event.DEFAULT_PHASE);
            UseItemCallback.EVENT.register(phase, (player, level, hand) ->
                    mayUse(player, hand) ? InteractionResult.PASS : InteractionResult.FAIL);
            UseBlockCallback.EVENT.register(phase, (player, level, hand, hit) ->
                    mayUse(player, hand) ? InteractionResult.PASS : InteractionResult.FAIL);
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (!client.options.keyUse.isDown()) {
                    stoppedPress = false;
                }
            });
            useHook = true;
        } catch (RuntimeException | LinkageError e) {
            useHook = false;
            LOG.warn("Item use guard is off", e);
        }
    }

    public static boolean useHookApplied() {
        return useHook;
    }

    public static boolean mayUse(Player player, InteractionHand hand) {
        try {
            if (!useHook || !active() || player != Minecraft.getInstance().player) {
                return true;
            }
            ItemStack stack = player.getItemInHand(hand);
            if (stack.isEmpty()) {
                return true;
            }
            // Repeats from holding use must never reach the confirmation window.
            if (stoppedPress) {
                return false;
            }
            stoppedPress = !allowed(stack, Action.USE);
            return !stoppedPress;
        } catch (RuntimeException | LinkageError | AssertionError e) {
            return failOpen(e);
        }
    }

    public static boolean applied() {
        return Applied.class.isAssignableFrom(net.minecraft.client.multiplayer.MultiPlayerGameMode.class);
    }

    private static boolean active() {
        return guard != null && Minecraft.getInstance().isSameThread() && !guard.isEmpty()
                && session.context().onSkyblock();
    }

    public static boolean mayDrop(ItemStack stack) {
        try {
            return !active() || allowed(stack, Action.DROP);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            return failOpen(e);
        }
    }

    public static boolean mayContainerInput(Player player, int slot, ContainerInput input) {
        try {
            if (!active()) {
                return true;
            }
            var menu = player.containerMenu;
            if (input == ContainerInput.PICKUP && slot == OUTSIDE) {
                return allowed(menu.getCarried(), Action.DROP);
            }
            if (slot < 0 || slot >= menu.slots.size()) {
                return true;
            }
            Slot target = menu.getSlot(slot);
            if (input == ContainerInput.THROW) {
                return allowed(target.getItem(), Action.DROP);
            }
            if ((input != ContainerInput.PICKUP && input != ContainerInput.QUICK_MOVE)
                    || !(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen)
                    || screen.getMenu() != menu || menu == player.inventoryMenu) {
                return true;
            }
            boolean inventory = target.container == player.getInventory();
            List<GuardMenus.Icon> icons = new ArrayList<>();
            for (Slot cell : menu.slots) {
                if (cell.container != player.getInventory() && cell.hasItem()) {
                    var plain = ItemBridge.plain(cell.getItem());
                    icons.add(new GuardMenus.Icon(plain.name(), plain.lore()));
                }
            }
            var patterns = session.patterns();
            String title = GameTexts.of(screen.getTitle()).plain();
            var kind = GuardMenus.classify(patterns, session.context().island().orElse(""), title, icons);
            if (kind.isEmpty()) {
                return true;
            }
            Action action = kind.get();
            boolean placing = input == ContainerInput.PICKUP && !menu.getCarried().isEmpty();
            if (action == Action.CRAFT) {
                if (inventory || placing || !target.hasItem()) {
                    return true;
                }
                ItemStack stack = target.getItem();
                var plain = ItemBridge.plain(stack);
                var icon = new GuardMenus.Icon(plain.name(), plain.lore());
                if (!GuardMenus.quickCraft(patterns, title, slot, icon)) {
                    return true;
                }
                SkyblockItem item = bridge.read(stack).orElseGet(() -> GuardMenus.iconItem(icon, stack.getCount()));
                return show(guard.check(item, action).map(reason -> new ItemGuardRegistry.Warning(item, reason, 1)),
                        action);
            }
            if (inventory) {
                return input != ContainerInput.QUICK_MOVE || allowed(target.getItem(), action);
            }
            if (!target.hasItem() || !GuardMenus.bulk(patterns, action, ItemBridge.plain(target.getItem()).name())) {
                return !placing || allowed(menu.getCarried(), action);
            }
            List<SkyblockItem> items = new ArrayList<>();
            for (Slot cell : menu.slots) {
                boolean playerSlot = cell.container == player.getInventory();
                if (cell != target && playerSlot == (action == Action.SELL) && cell.hasItem()) {
                    bridge.read(cell.getItem()).ifPresent(items::add);
                }
            }
            if (placing) {
                bridge.read(menu.getCarried()).ifPresent(items::add);
            }
            return show(guard.checkAll(items, action), action);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            return failOpen(e);
        }
    }

    private static boolean allowed(ItemStack stack, Action action) {
        return show(bridge.read(stack).flatMap(item -> guard.check(item, action)
                .map(reason -> new ItemGuardRegistry.Warning(item, reason, 1))), action);
    }

    private static boolean show(Optional<ItemGuardRegistry.Warning> result, Action action) {
        if (result.isEmpty()) {
            return true;
        }
        var warning = result.get();
        String others = warning.protectedStacks() > 1 ? " and " + (warning.protectedStacks() - 1) + " more" : "";
        String repeat = switch (action) {
            case DROP -> "Drop";
            case USE -> "Right-click";
            default -> "Click";
        };
        String verb = action == Action.USE ? "use it" : action.name().toLowerCase(Locale.ROOT);
        tell.accept("Kept " + warning.item().name() + others + ": " + warning.reason() + ". " + repeat
                + " again within " + ItemGuard.CONFIRM_SECONDS + "s to " + verb + ".");
        return false;
    }

    private static boolean failOpen(Throwable e) {
        if (!failed) {
            failed = true;
            LOG.error("Skyblock Ultimate item protection failed; input is allowed", e);
        }
        return true;
    }
}
