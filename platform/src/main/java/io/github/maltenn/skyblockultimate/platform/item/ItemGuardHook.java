package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.core.item.ItemGuardRegistry;
import io.github.maltenn.skyblockultimate.core.item.ItemGuardRegistry.Slotted;
import io.github.maltenn.skyblockultimate.domain.menu.GuardMenus;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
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
    private static BiConsumer<Id, String> tell;
    private static boolean failed;
    private static boolean useHook;
    private static final UsePress PRESS = new UsePress();
    private static boolean stoppedDrop;
    /** This press already put something into a frame. */
    private static boolean framed;

    private ItemGuardHook() {
    }

    public static void install(ItemGuardRegistry registry, ItemBridge items, GameSession game,
                               BiConsumer<Id, String> chat) {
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
                    mayUse(player, hand, false) ? InteractionResult.PASS : InteractionResult.FAIL);
            UseBlockCallback.EVENT.register(phase, (player, level, hand, hit) ->
                    mayUse(player, hand, true) ? InteractionResult.PASS : InteractionResult.FAIL);
            UseEntityCallback.EVENT.addPhaseOrdering(phase, Event.DEFAULT_PHASE);
            UseEntityCallback.EVENT.register(phase, (player, level, hand, entity, hit) ->
                    mayFrame(player, hand, entity) ? InteractionResult.PASS : InteractionResult.FAIL);
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (stoppedDrop) {
                    try {
                        // Container screens consume the key before the gameplay mapping sees it.
                        var drop = client.options.keyDrop;
                        var key = InputConstants.getKey(drop.saveString());
                        stoppedDrop = drop.isDown() || key.getType() == InputConstants.Type.KEYBOARD
                                && key.getValue() >= 0 && InputConstants.isKeyDown(key.getValue());
                    } catch (RuntimeException | LinkageError e) {
                        stoppedDrop = false;
                    }
                }
                if (!client.options.keyUse.isDown()) {
                    PRESS.released();
                    framed = false;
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

    private static boolean mayUse(Player player, InteractionHand hand, boolean block) {
        try {
            if (!useHook || !active() || player != Minecraft.getInstance().player) {
                return true;
            }
            ItemStack stack = player.getItemInHand(hand);
            if (stack.isEmpty()) {
                return true;
            }
            BooleanSupplier ask = () -> noted("use", stack, allowed(stack, Action.USE));
            return block ? PRESS.block(player.tickCount, hand.ordinal(), ask)
                    : PRESS.item(player.tickCount, hand.ordinal(), ask);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            return failOpen(e);
        }
    }

    /** One line in a silent recording for a press that was stopped; the clicks themselves write theirs in the mixin. */
    private static boolean noted(String how, ItemStack stack, boolean may) {
        if (!may) ItemTries.told(how, -1, stack, false);
        return may;
    }

    /** An empty item frame takes the held item. One press can ask twice, so its answer holds until the key is up. */
    public static boolean mayFrame(Player player, InteractionHand hand, Entity entity) {
        try {
            if (!useHook || framed || !(entity instanceof ItemFrame frame) || !frame.getItem().isEmpty()
                    || !active() || player != Minecraft.getInstance().player) return true;
            ItemStack stack = player.getItemInHand(hand);
            if (stack.isEmpty()) return true;
            int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : ItemGuard.NO_SLOT;
            framed = PRESS.block(player.tickCount, hand.ordinal(), () -> noted("frame", stack, allowed(stack, Action.FRAME, slot)));
            return framed;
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
            if (!active()) return true;
            var player = Minecraft.getInstance().player;
            return drop(stack, player == null ? ItemGuard.NO_SLOT : player.getInventory().getSelectedSlot());
        } catch (RuntimeException | LinkageError | AssertionError e) {
            return failOpen(e);
        }
    }

    private static boolean drop(ItemStack stack, int slot) {
        if (stoppedDrop) return false;
        boolean pass = allowed(stack, Action.DROP, slot);
        stoppedDrop = !pass && useHook;
        return pass;
    }

    private static int playerSlot(Player player, Slot cell) {
        int slot = cell.getContainerSlot();
        return cell.container == player.getInventory() && slot >= 0 && slot < 36 ? slot : ItemGuard.NO_SLOT;
    }

    private static boolean move(Player player, Slot target, int button, ContainerInput input) {
        int slot = playerSlot(player, target);
        if (input == ContainerInput.SWAP) {
            List<Slotted> moved = new ArrayList<>(2);
            if (slot != ItemGuard.NO_SLOT) {
                bridge.read(target.getItem()).ifPresent(item -> moved.add(new Slotted(item, slot)));
            }
            if (button >= 0 && button < 9 && button != slot) {
                bridge.read(player.getInventory().getItem(button)).ifPresent(item -> moved.add(new Slotted(item, button)));
            }
            return show(guard.checkAll(moved, Action.MOVE), Action.MOVE);
        }
        if (input == ContainerInput.PICKUP_ALL) {
            var cursor = bridge.read(player.containerMenu.getCarried());
            if (cursor.isEmpty()) return true;
            List<Slotted> gathered = new ArrayList<>();
            for (Slot cell : player.containerMenu.slots) {
                int index = playerSlot(player, cell);
                if (cell != target && index != ItemGuard.NO_SLOT && cell.hasItem()) {
                    bridge.read(cell.getItem()).filter(item -> item.id().equals(cursor.get().id()))
                            .ifPresent(item -> gathered.add(new Slotted(item, index)));
                }
            }
            return show(guard.checkAll(gathered, Action.MOVE), Action.MOVE);
        }
        return true;
    }

    /** The player's own key press. A close by the server never comes here. */
    public static boolean mayClose(AbstractContainerScreen<?> screen) {
        try {
            var player = Minecraft.getInstance().player;
            if (player == null || !active() || screen.getMenu() == player.inventoryMenu) return true;
            List<Slotted> items = new ArrayList<>();
            List<Slot> cells = new ArrayList<>();
            for (Slot cell : screen.getMenu().slots) {
                if (cell.container == player.getInventory() || !cell.hasItem()) continue;
                ItemStack stack = cell.getItem();
                items.add(new Slotted(bridge.read(stack).orElseGet(() -> {
                    var plain = ItemBridge.plain(stack);
                    return GuardMenus.iconItem(new GuardMenus.Icon(plain.name(), plain.lore()), stack.getCount());
                }), ItemGuard.NO_SLOT));
                cells.add(cell);
            }
            var kept = guard.checkAll(items, Action.CLOSE);
            for (int i = 0; kept.isPresent() && i < cells.size(); i++) {
                if (items.get(i).item().equals(kept.get().item())) {
                    ItemTries.told("close", cells.get(i).index, cells.get(i).getItem(), false);
                    break;
                }
            }
            return show(kept, Action.CLOSE);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            return failOpen(e);
        }
    }

    public static boolean mayContainerInput(Player player, int slot, ContainerInput input) {
        return mayContainerInput(player, slot, ItemGuard.NO_SLOT, input);
    }

    public static boolean mayContainerInput(Player player, int slot, int button, ContainerInput input) {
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
                return drop(target.getItem(), playerSlot(player, target));
            }
            boolean single = input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE;
            if (!single && Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> container
                    && container.getMenu() == menu && !move(player, target, button, input)) {
                return false;
            }
            if (!single && input != ContainerInput.SWAP
                    || !(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen)
                    || screen.getMenu() != menu) {
                return true;
            }
            if (menu == player.inventoryMenu) {
                return !single || ownItem(player, target, List.of(Action.MOVE));
            }
            boolean inventory = target.container == player.getInventory();
            boolean menuClick = !inventory && target.hasItem() && menu.getCarried().isEmpty();
            if (input == ContainerInput.SWAP && !menuClick) {
                return true;
            }
            List<GuardMenus.Icon> icons = new ArrayList<>();
            for (Slot cell : menu.slots) {
                if (cell.container != player.getInventory() && cell.hasItem()) {
                    var plain = ItemBridge.plain(cell.getItem());
                    icons.add(new GuardMenus.Icon(plain.name(), plain.lore()));
                }
            }
            var patterns = session.patterns();
            String title = GameTexts.title(screen.getTitle());
            var kind = GuardMenus.classify(patterns, session.context().island().orElse(""), title, icons);
            if (inventory && single) {
                boolean takes = input == ContainerInput.QUICK_MOVE || menu.getCarried().isEmpty();
                return ownItem(player, target, GuardMenus.ownItemClick(kind, takes));
            }
            if (kind.isEmpty()) {
                if (!menuClick) {
                    return true;
                }
                ItemStack stack = target.getItem();
                SkyblockItem item = bridge.read(stack).orElseGet(() -> {
                    var plain = ItemBridge.plain(stack);
                    return GuardMenus.iconItem(new GuardMenus.Icon(plain.name(), plain.lore()), stack.getCount());
                });
                return show(guard.warning(item, Action.MENU, ItemGuard.NO_SLOT, press(button, input)),
                        Action.MENU);
            }
            if (input == ContainerInput.SWAP) {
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
                return show(guard.warning(item, action, ItemGuard.NO_SLOT, ItemGuard.Press.LEFT),
                        action);
            }
            if (!target.hasItem() || !GuardMenus.bulk(patterns, action, ItemBridge.plain(target.getItem()).name())) {
                return !placing || allowed(menu.getCarried(), action);
            }
            List<Slotted> items = new ArrayList<>();
            for (Slot cell : menu.slots) {
                boolean playerSlot = cell.container == player.getInventory();
                if (cell != target && playerSlot == (action == Action.SELL) && cell.hasItem()) {
                    bridge.read(cell.getItem()).ifPresent(item -> items.add(new Slotted(item, playerSlot(player, cell))));
                }
            }
            if (placing) {
                bridge.read(menu.getCarried()).ifPresent(item -> items.add(new Slotted(item, ItemGuard.NO_SLOT)));
            }
            return show(guard.checkAll(items, action), action);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            return failOpen(e);
        }
    }

    private static ItemGuard.Press press(int button, ContainerInput input) {
        if (input == ContainerInput.QUICK_MOVE) return ItemGuard.Press.SHIFT;
        if (input != ContainerInput.PICKUP) return ItemGuard.Press.OTHER;
        return button == 1 ? ItemGuard.Press.RIGHT : ItemGuard.Press.LEFT;
    }

    /** Without an inventory slot of its own, such as armor, an item can be handed over but not be moved from one. */
    private static boolean ownItem(Player player, Slot target, List<Action> meanings) {
        int slot = playerSlot(player, target);
        if (slot == ItemGuard.NO_SLOT) {
            meanings = meanings.stream().filter(action -> action != Action.MOVE).toList();
        }
        var item = bridge.read(target.getItem());
        if (item.isEmpty() || meanings.isEmpty()) return true;
        var stopped = guard.checkClick(item.get(), meanings, slot);
        return stopped.isEmpty() || show(Optional.of(stopped.get().warning()), stopped.get().action());
    }

    private static boolean allowed(ItemStack stack, Action action) {
        return allowed(stack, action, ItemGuard.NO_SLOT);
    }

    private static boolean allowed(ItemStack stack, Action action, int slot) {
        return show(bridge.read(stack).flatMap(item -> guard.warning(item, action, slot, ItemGuard.Press.LEFT)), action);
    }

    private static boolean show(Optional<ItemGuardRegistry.Warning> result, Action action) {
        if (result.isEmpty()) {
            return true;
        }
        var warning = result.get();
        String others = warning.protectedStacks() > 1 ? " and " + (warning.protectedStacks() - 1) + " more" : "";
        String repeat = switch (action) {
            case DROP -> "Drop";
            case USE, FRAME -> "Right-click";
            case CLOSE -> "Close";
            case MOVE, SELL, SALVAGE, TRADE, CRAFT, MENU -> "Click";
        };
        String verb = action == Action.MENU ? "click it"
                : action == Action.USE ? "use it" : action == Action.FRAME ? "hang it up"
                : action == Action.CLOSE ? "leave it" : action.name().toLowerCase(Locale.ROOT);
        tell.accept(warning.owner(), "Kept " + warning.item().name() + others + ": " + warning.reason() + ". " + repeat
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
