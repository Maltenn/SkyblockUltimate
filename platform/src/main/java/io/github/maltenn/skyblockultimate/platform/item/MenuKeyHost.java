package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.MenuKeys.Key;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.core.item.MenuKeyRegistry;
import io.github.maltenn.skyblockultimate.platform.menu.ClientOnlyScreen;
import io.github.maltenn.skyblockultimate.platform.mixin.SlotClickInvoker;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.InputType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/**
 * Hears the menu keys and clicks for them: the only place in the mod that clicks a slot of a server's menu, and only from
 * inside the player's key press. One press is one ordinary left click through the screen's own method, so
 * {@link ItemGuardHook} and every other hook on clicks answers as for the mouse.
 */
public final class MenuKeyHost {
    private static final int LEFT_BUTTON = 0;
    /** How long a key waits for the next page to arrive before the game may use it again. */
    private static final long TURNING_NANOS = 1_000_000_000L;

    /** How the player used the screen before this key. The game overwrites it before the screen hears the key. */
    private static InputType before;

    private final MenuKeyRegistry registry;
    private final Supplier<Optional<Menu>> menu;
    private final BooleanSupplier typing;
    private final Map<Key, KeyMapping> keys = new EnumMap<>(Key.class);
    /** The key code of a press that was ours, until it is released: the page it turned may be a new screen by then. */
    private int held = InputConstants.UNKNOWN.getValue();
    private long clicked = System.nanoTime() - TURNING_NANOS;
    private boolean failed;

    /** @param typing whether one of our own text fields has the keyboard */
    public MenuKeyHost(MenuKeyRegistry registry, Supplier<Optional<Menu>> menu, BooleanSupplier typing) {
        this.registry = registry;
        this.menu = menu;
        this.typing = typing;
    }

    public static void before(InputType type) {
        before = type;
    }

    public void register(KeyMapping.Category category) {
        try {
            if (!SlotClickInvoker.class.isAssignableFrom(AbstractContainerScreen.class)) return;
            keys.put(Key.PREVIOUS_PAGE, KeyMappingHelper.registerKeyMapping(new KeyMapping(
                    "key.skyblockultimate.menu_previous_page", InputConstants.KEY_LEFT, category)));
            keys.put(Key.NEXT_PAGE, KeyMappingHelper.registerKeyMapping(new KeyMapping(
                    "key.skyblockultimate.menu_next_page", InputConstants.KEY_RIGHT, category)));
            ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
                if (screen instanceof ContainerScreen && !(screen instanceof ClientOnlyScreen)) {
                    ScreenKeyboardEvents.allowKeyPress(screen).register(this::allowKey);
                    ScreenKeyboardEvents.allowKeyRelease(screen).register(this::allowRelease);
                }
            });
            registry.report(true);
        } catch (RuntimeException | LinkageError missing) {
            fail(missing);
        }
    }

    /** False when the key was ours. */
    private boolean allowKey(Screen screen, KeyEvent event) {
        if (failed || registry.isEmpty()) return true;
        try {
            for (var key : keys.entrySet()) {
                if (!key.getValue().matches(event)) continue;
                boolean ours = press((ContainerScreen) screen, key.getKey(), event);
                if (ours) held = event.key();
                return !ours;
            }
        } catch (RuntimeException | LinkageError error) {
            fail(error);
        }
        return true;
    }

    /** The game counts a released arrow as stepping by keyboard too, and would put the focus on the next page's first slot. */
    private boolean allowRelease(Screen screen, KeyEvent event) {
        if (event.key() == held) {
            held = InputConstants.UNKNOWN.getValue();
            Minecraft.getInstance().setLastInputType(InputType.MOUSE);
        }
        return true;
    }

    private boolean press(ContainerScreen screen, Key key, KeyEvent event) {
        Minecraft client = Minecraft.getInstance();
        if (event.hasShiftDown() || event.hasControlDown() || event.hasAltDown()) return false;
        if (screen.getFocused() instanceof EditBox || ItemKeys.typing(screen) || typing.getAsBoolean()
                || screen.isInputCaptured()) return false;
        // Somebody who steps through the slots by keyboard keeps doing so.
        if (screen.getFocused() != null && (before == null || before.isKeyboard())) return false;
        if (client.player == null || screen.getMenu() != client.player.containerMenu) return false;

        Menu open = menu.get().orElse(null);
        if (open == null || open.items().isEmpty()) {
            // The next page is on its way. The game would start stepping through the slots now.
            boolean turning = System.nanoTime() - clicked < TURNING_NANOS;
            if (turning) client.setLastInputType(InputType.MOUSE);
            return turning;
        }
        var choice = registry.choose(key, open);
        if (!choice.ours()) return false;
        // This key was no step through the slots, so hovering and tooltips stay as they were.
        client.setLastInputType(InputType.MOUSE);
        if (event.repeat() || choice.slot().isEmpty() || !screen.getMenu().getCarried().isEmpty()) return true;

        int index = choice.slot().getAsInt();
        var item = open.item(index).orElse(null);
        SlotWidget widget = SlotWidgets.of(screen).stream().filter(slot -> slot.slot().index == index).findFirst().orElse(null);
        if (item == null || widget == null || !widget.slot().isActive() || widget.slot().container instanceof Inventory) return true;
        ItemStack stack = widget.slot().getItem();
        // What the feature read may be a moment old. The click goes only to that very button.
        if (!item.itemId().equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
                || !item.name().equals(ItemBridge.plain(stack).name())) return true;
        clicked = System.nanoTime();
        ((SlotClickInvoker) screen).sbu$slotClicked(widget, index, LEFT_BUTTON, ContainerInput.PICKUP);
        return true;
    }

    private void fail(Throwable error) {
        failed = true;
        registry.report(false);
        LoggerFactory.getLogger(MenuKeyHost.class).warn("Menu keys are off after an error", error);
    }
}
