package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.api.item.SlotKeyPressed;
import io.github.maltenn.skyblockultimate.features.items.AuctionComparePatterns;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.StainedGlassPaneBlock;

/** Optional container shortcut. Commands stay usable if the screen hook is unavailable. */
public final class ItemKeys {
    private final ItemBridge bridge;
    private final BooleanSupplier wikiEnabled;
    private final Consumer<ItemKeyPressed> post;
    private final BooleanSupplier slotsEnabled;
    private final Consumer<SlotKeyPressed> postSlot;
    private KeyMapping lock;
    private final PressOnce lockOnce = new PressOnce();
    private KeyMapping wiki;
    private KeyMapping history;
    private KeyMapping recipe;
    private BooleanSupplier emptyRecipe = () -> false;

    public void emptyRecipe(BooleanSupplier action) {
        emptyRecipe = action;
    }
    private KeyMapping pin;
    private Supplier<Optional<String>> pinAction = Optional::empty;

    /** What the pin key asks for right now, empty while it does nothing. */
    public void pinning(Supplier<Optional<String>> action) {
        pinAction = action;
    }

    private KeyMapping buy;
    private BooleanSupplier buyEnabled = () -> false;

    /** Whether the key for the buy list does anything right now. */
    public void buying(BooleanSupplier enabled) {
        buyEnabled = enabled;
    }

    private final BooleanSupplier recipeEnabled;
    private final BooleanSupplier historyEnabled;
    private KeyMapping bazaar;
    private final BooleanSupplier bazaarEnabled;
    private final Predicate<ItemKeyPressed> jump;
    /** Set by a press until the key is let go, so a held key never opens a second page. */
    private boolean bazaarHeld;
    private boolean available;

    public ItemKeys(ItemBridge bridge, BooleanSupplier wikiEnabled, BooleanSupplier historyEnabled,
                    BooleanSupplier recipeEnabled, Consumer<ItemKeyPressed> post,
                    BooleanSupplier slotsEnabled, Consumer<SlotKeyPressed> postSlot,
                    BooleanSupplier bazaarEnabled, Predicate<ItemKeyPressed> jump) {
        this.bazaarEnabled = bazaarEnabled;
        this.jump = jump;
        this.slotsEnabled = slotsEnabled;
        this.postSlot = postSlot;
        this.bridge = bridge;
        this.recipeEnabled = recipeEnabled;
        this.historyEnabled = historyEnabled;
        this.wikiEnabled = wikiEnabled;
        this.post = post;
    }

    public boolean available() {
        return available;
    }

    public void register(KeyMapping.Category category) {
        try {
            if (!AbstractContainerScreenInvoker.class.isAssignableFrom(AbstractContainerScreen.class)) return;
            wiki = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.item_wiki",
                    InputConstants.KEY_F4, category));
            ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
                if (available && screen instanceof AbstractContainerScreen<?>) {
                    try {
                        ScreenKeyboardEvents.allowKeyPress(screen).register(this::allowKey);
                    } catch (RuntimeException | LinkageError missing) {
                        available = false;
                    }
                }
            });
            available = true;
            registerSlot(category);
            registerBazaar(category);
            recipe = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.item_recipe",
                    InputConstants.UNKNOWN.getValue(), category));
            pin = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.sack_pin",
                    InputConstants.UNKNOWN.getValue(), category));
            buy = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.buy_list",
                    InputConstants.UNKNOWN.getValue(), category));
            try {
                // Vanilla 26.4 uses F6 for debug options.
                history = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.item_history",
                        InputConstants.UNKNOWN.getValue(), category));
            } catch (RuntimeException | LinkageError missing) {
                history = null;
            }
        } catch (RuntimeException | LinkageError missing) {
            available = false;
        }
    }

    public boolean slotAvailable() {
        return available && lock != null;
    }

    private void registerSlot(KeyMapping.Category category) {
        try {
            // Iris turns its shader pack on and off with K, and picks and reloads packs with O and R.
            lock = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.slot_lock",
                    InputConstants.KEY_H, category));
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                try {
                    if (!slotAvailable()) return;
                    boolean clicked = false;
                    while (lock.consumeClick()) clicked = true;
                    if (lockOnce.fresh(clicked, client.gui.screen() != null, () -> PressOnce.down(lock))
                            && client.player != null && slotsEnabled.getAsBoolean()) {
                        var inventory = client.player.getInventory();
                        int slot = inventory.getSelectedSlot();
                        postSlot.accept(new SlotKeyPressed(slot, bridge.read(inventory.getItem(slot)), false));
                    }
                } catch (RuntimeException | LinkageError missing) {
                    lock = null;
                }
            });
        } catch (RuntimeException | LinkageError missing) {
            lock = null;
        }
    }

    public boolean bazaarAvailable() {
        return available && bazaar != null;
    }

    private void registerBazaar(KeyMapping.Category category) {
        try {
            // Vanilla 26.4 binds F1 to F6 and F11.
            bazaar = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.item_bazaar",
                    InputConstants.KEY_F8, category));
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (!bazaarHeld || bazaar == null) return;
                // A screen clears the mapping, so ask the keyboard itself.
                var bound = KeyMappingHelper.getBoundKeyOf(bazaar);
                bazaarHeld = bound.getType() == InputConstants.Type.KEYBOARD && InputConstants.isKeyDown(bound.getValue());
            });
        } catch (RuntimeException | LinkageError missing) {
            bazaar = null;
        }
    }

    /** One physical press asks for at most one jump, also when the command opens the next menu below the pointer. */
    private boolean openBazaar(Screen screen) {
        if (bazaarHeld) return false;
        bazaarHeld = true;
        var hovered = ((AbstractContainerScreenInvoker) screen).sbu$hoveredSlot();
        if (hovered == null || !hovered.slot().hasItem()) return true;
        var stack = hovered.slot().getItem();
        var plain = ItemBridge.plain(stack);
        return !jump.test(new ItemKeyPressed("bazaar", bridge.read(stack), plain.name(), plain.lore(),
                Optional.of(GameTexts.title(screen.getTitle()))));
    }

    /** A held key repeats: each repeat would lock the slot or unlock it again. */
    static boolean newPress(KeyEvent key) {
        return !key.repeat();
    }

    private boolean allowKey(Screen screen, KeyEvent key) {
        if (screen.getFocused() instanceof EditBox) return true; // typing a name, as in an anvil
        try {
            if (slotAvailable() && lock.matches(key) && slotsEnabled.getAsBoolean()) {
                var hovered = ((AbstractContainerScreenInvoker) screen).sbu$hoveredSlot();
                var player = Minecraft.getInstance().player;
                if (hovered == null || player == null || hovered.slot().container != player.getInventory()) return true;
                int slot = hovered.slot().getContainerSlot();
                if (slot < 0 || slot >= 36) return true;
                if (newPress(key)) postSlot.accept(new SlotKeyPressed(slot, bridge.read(hovered.slot().getItem()), true));
                return false;
            }
            if (!available) return true;
            if (recipe != null && recipe.matches(key) && recipeEnabled.getAsBoolean()) return lookup(screen, "recipe");
            if (pin != null && pin.matches(key)) {
                var action = pinAction.get();
                if (action.isPresent()) return lookup(screen, action.get());
            }
            if (buy != null && buy.matches(key) && buyEnabled.getAsBoolean()) return lookup(screen, "buy_list");
            if (wiki.matches(key) && wikiEnabled.getAsBoolean()) return lookup(screen, "wiki");
        } catch (RuntimeException | LinkageError missing) {
            available = false;
            return true;
        }
        try {
            if (bazaar != null && bazaar.matches(key) && bazaarEnabled.getAsBoolean()) return openBazaar(screen);
        } catch (RuntimeException | LinkageError missing) {
            bazaar = null;
            return true;
        }
        try {
            if (history == null || !history.matches(key) || !historyEnabled.getAsBoolean()) return true;
            return lookup(screen, "history");
        } catch (RuntimeException | LinkageError missing) {
            history = null;
            return true;
        }
    }

    private boolean lookup(Screen screen, String action) {
        var hovered = ((AbstractContainerScreenInvoker) screen).sbu$hoveredSlot();
        if (hovered == null || !hovered.slot().hasItem()) {
            if (hovered != null && action.equals("recipe")) return !emptyRecipe.getAsBoolean();
            if (!action.equals("history")) return true;
            String title = GameTexts.title(screen.getTitle());
            if (!AuctionComparePatterns.SEARCH_TITLE.compiled().matcher(title).matches()) return true;
            post.accept(new ItemKeyPressed(action, Optional.empty(), "", List.of(), Optional.of(title)));
            return false;
        }
        var stack = hovered.slot().getItem();
        if (action.equals("recipe")) {
            var item = bridge.read(stack);
            if (item.isEmpty()) return true;
            post.accept(new ItemKeyPressed(action, item, "", List.of(), Optional.empty()));
            return false;
        }
        if (stack.getItem() instanceof BlockItem block && block.getBlock() instanceof StainedGlassPaneBlock
                || stack.is(net.minecraft.world.item.Items.GLASS_PANE)) return false;
        var plain = ItemBridge.plain(stack);
        post.accept(new ItemKeyPressed(action, bridge.read(stack), plain.name(), plain.lore(),
                Optional.of(GameTexts.title(screen.getTitle()))));
        return false;
    }
}
