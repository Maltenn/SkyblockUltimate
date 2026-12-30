package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.platform.RecipeAccess;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.api.item.SlotKeyPressed;
import io.github.maltenn.skyblockultimate.features.items.AuctionComparePatterns;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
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

    private Predicate<KeyEvent> pins = key -> false;

    /** Which press pins the hovered item, so that others are compared with it. */
    public void comparing(Predicate<KeyEvent> press) {
        pins = press;
    }

    private KeyMapping buy;
    private BooleanSupplier buyEnabled = () -> false;

    /** Whether the key for the shopping list does anything right now. */
    public void buying(BooleanSupplier enabled) {
        buyEnabled = enabled;
    }

    private final BooleanSupplier recipeEnabled;
    private final BooleanSupplier historyEnabled;
    private final Jump bazaar;
    private final Jump compact;
    private KeyMapping sack;
    private BooleanSupplier sackEnabled = () -> false;
    private BiPredicate<ItemKeyPressed, Boolean> grab = (item, fill) -> false;
    private boolean sackHeld;

    /** @param grab asked once per press, with whether Shift is down; true when the key was used up */
    public void sack(BooleanSupplier enabled, BiPredicate<ItemKeyPressed, Boolean> grab) {
        sackEnabled = enabled;
        this.grab = grab;
    }

    public boolean sackAvailable() {
        return available && sack != null;
    }

    private void registerSack(KeyMapping.Category category) {
        try {
            sack = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.item_sack",
                    InputConstants.KEY_F7, category));
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (sack == null) return;
                try {
                    boolean pressed = false;
                    while (sack.consumeClick()) pressed = true;
                    if (sackHeld) sackHeld = down(sack);
                    else if (pressed && !goalHeld && client.gui.screen() == null && client.player != null && sackEnabled.getAsBoolean()) {
                        sackHeld = true;
                        var stack = client.player.getMainHandItem();
                        if (!stack.isEmpty()) grab(stack, Optional.empty(), InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                                || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT));
                    }
                } catch (RuntimeException | LinkageError missing) {
                    sack = null;
                }
            });
        } catch (RuntimeException | LinkageError missing) {
            sack = null;
        }
    }

    /** A screen clears the mapping, so ask the keyboard itself. */
    private static boolean down(KeyMapping key) {
        var bound = KeyMappingHelper.getBoundKeyOf(key);
        return bound.getType() == InputConstants.Type.KEYBOARD && InputConstants.isKeyDown(bound.getValue());
    }

    private boolean grab(net.minecraft.world.item.ItemStack stack, Optional<String> title, boolean fill) {
        var plain = ItemBridge.plain(stack);
        return grab.test(new ItemKeyPressed("sack", bridge.read(stack), plain.name(), plain.lore(), title), fill);
    }

    /** Any of our keys may be bound to a letter, so all are off while the player types: a name field, the recipe book, JEI or REI. */
    static boolean typing(Screen screen) {
        if (screen.getFocused() instanceof EditBox) return true;
        try {
            return screen instanceof InventoryPartsHook.ScreenAccess book
                    && book.sbu$book() instanceof InventoryPartsHook.BookAccess search && search.sbu$typing()
                    || RecipeAccess.viewerTyping();
        } catch (RuntimeException | LinkageError missing) {
            return false;
        }
    }

    /** One press, at most one command, however long the key is held. */
    private boolean openSack(Screen screen, boolean fill) {
        if (sackHeld) return false;
        sackHeld = true;
        var hovered = ((AbstractContainerScreenInvoker) screen).sbu$hoveredSlot();
        return hovered == null || !hovered.slot().hasItem()
                || !grab(hovered.slot().getItem(), Optional.of(GameTexts.plain(screen.getTitle())), fill);
    }

    private KeyMapping goal;
    private BooleanSupplier goalEnabled = () -> false;
    private Predicate<ItemKeyPressed> goalItem = item -> false;
    private boolean goalHeld;
    /** Whether the press that is still held was for a goal. */
    private boolean goalTook;
    private boolean available;

    /**
     * When the key over a shard may turn it into a goal, or no goal any more.
     *
     * @param shard whether the item is one; over anything else the press is left to the other keys
     */
    public void shardGoals(BooleanSupplier enabled, Predicate<ItemKeyPressed> shard) {
        goalEnabled = enabled;
        goalItem = shard;
    }

    public ItemKeys(ItemBridge bridge, BooleanSupplier wikiEnabled, BooleanSupplier historyEnabled,
                    BooleanSupplier recipeEnabled, Consumer<ItemKeyPressed> post,
                    BooleanSupplier slotsEnabled, Consumer<SlotKeyPressed> postSlot,
                    BooleanSupplier bazaarEnabled, Predicate<ItemKeyPressed> openBazaar,
                    BooleanSupplier compactEnabled, Predicate<ItemKeyPressed> openCompact) {
        bazaar = new Jump("bazaar", bazaarEnabled, openBazaar);
        compact = new Jump("compact", compactEnabled, openCompact);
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
            // Vanilla 26.4 binds F1 to F6 and F11.
            bazaar.register("key.skyblockultimate.item_bazaar", InputConstants.KEY_F8, category);
            compact.register("key.skyblockultimate.item_compact", InputConstants.UNKNOWN.getValue(), category);
            registerSack(category);
            registerGoal(category);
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
        return available && bazaar.key != null;
    }

    /** A key over an item that sends one command. */
    private final class Jump {
        private final String action;
        private final BooleanSupplier enabled;
        private final Predicate<ItemKeyPressed> open;
        private KeyMapping key;
        /** Set by a press until the key is let go, so a held key never opens a second page. */
        private boolean held;

        Jump(String action, BooleanSupplier enabled, Predicate<ItemKeyPressed> open) {
            this.action = action;
            this.enabled = enabled;
            this.open = open;
        }

        void register(String name, int standard, KeyMapping.Category category) {
            try {
                key = KeyMappingHelper.registerKeyMapping(new KeyMapping(name, standard, category));
                ClientTickEvents.END_CLIENT_TICK.register(client -> {
                    if (!held || key == null) return;
                    held = down(key);
                });
            } catch (RuntimeException | LinkageError missing) {
                key = null;
            }
        }

        boolean matches(KeyEvent event) {
            try {
                return key != null && key.matches(event) && enabled.getAsBoolean();
            } catch (RuntimeException | LinkageError missing) {
                key = null;
                return false;
            }
        }

        /** One physical press asks for at most one jump, also when the command opens the next menu below the pointer. */
        boolean allow(Screen screen) {
            try {
                if (held) return false;
                held = true;
                var hovered = ((AbstractContainerScreenInvoker) screen).sbu$hoveredSlot();
                if (hovered == null || !hovered.slot().hasItem()) return true;
                var stack = hovered.slot().getItem();
                var plain = ItemBridge.plain(stack);
                return !open.test(new ItemKeyPressed(action, bridge.read(stack), plain.name(), plain.lore(),
                        Optional.of(GameTexts.title(screen.getTitle()))));
            } catch (RuntimeException | LinkageError missing) {
                key = null;
                return true;
            }
        }
    }

    public boolean goalAvailable() {
        return available && goal != null;
    }

    private void registerGoal(KeyMapping.Category category) {
        try {
            // Vanilla 26.4 binds F1 to F6 and F11, and the sack and Bazaar keys are F7 and F8.
            goal = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.item_shard_goal",
                    InputConstants.KEY_F9, category));
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (!goalHeld || goal == null) return;
                var bound = KeyMappingHelper.getBoundKeyOf(goal);
                goalHeld = bound.getType() == InputConstants.Type.KEYBOARD && InputConstants.isKeyDown(bound.getValue());
            });
        } catch (RuntimeException | LinkageError missing) {
            goal = null;
        }
    }

    /**
     * Whether this press is for a goal. A held key repeats, and a second press takes the goal away again: one
     * physical press counts once, and stays with the key that took it when the pointer moves on.
     */
    private boolean pressGoal(Screen screen) {
        if (goalHeld) return goalTook;
        goalHeld = true;
        goalTook = false;
        var hovered = ((AbstractContainerScreenInvoker) screen).sbu$hoveredSlot();
        if (hovered == null || !hovered.slot().hasItem()) return false;
        var stack = hovered.slot().getItem();
        var plain = ItemBridge.plain(stack);
        var event = new ItemKeyPressed("shard_goal", bridge.read(stack), plain.name(), plain.lore(),
                Optional.of(GameTexts.plain(screen.getTitle())));
        goalTook = goalItem.test(event);
        if (goalTook) post.accept(event);
        return goalTook;
    }

    /** A held key repeats: each repeat would lock the slot or unlock it again. */
    static boolean newPress(KeyEvent key) {
        return !key.repeat();
    }

    private boolean allowKey(Screen screen, KeyEvent key) {
        if (typing(screen)) return true;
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
            if (pins.test(key)) return lookup(screen, "compare_pin");
            if (buy != null && buy.matches(key) && buyEnabled.getAsBoolean()) return lookup(screen, "buy_list");
            if (wiki.matches(key) && wikiEnabled.getAsBoolean()) return lookup(screen, "wiki");
        } catch (RuntimeException | LinkageError missing) {
            available = false;
            return true;
        }
        if (bazaar.matches(key)) return bazaar.allow(screen);
        if (compact.matches(key)) return compact.allow(screen);
        try {
            // Before every other key that may share F7: over a shard only the goal acts, elsewhere only the others.
            if (goal != null && goal.matches(key) && goalEnabled.getAsBoolean() && pressGoal(screen)) return false;
        } catch (RuntimeException | LinkageError missing) {
            goal = null;
            return true;
        }
        try {
            if (sack != null && sack.matches(key) && sackEnabled.getAsBoolean())
                return openSack(screen, key.hasShiftDown() || Minecraft.getInstance().hasShiftDown());
        } catch (RuntimeException | LinkageError missing) {
            sack = null;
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
