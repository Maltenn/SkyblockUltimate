package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.core.item.SlotOverlayRegistry;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;

/** Keys that change what a menu shows while they are held. They send nothing. */
public final class ItemViewKeys {
    private final SlotOverlayRegistry overlays;
    private final BooleanSupplier typing;
    private KeyMapping labels;
    private KeyMapping name;
    private KeyMapping compare;
    private KeyMapping original;

    /** @param typing whether one of our own text fields has the keyboard */
    public ItemViewKeys(SlotOverlayRegistry overlays, BooleanSupplier typing) {
        this.overlays = overlays;
        this.typing = typing;
    }

    public void register(KeyMapping.Category category) {
        labels = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.slot_labels",
                InputConstants.UNKNOWN.getValue(), category));
        name = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.tooltip_name",
                InputConstants.UNKNOWN.getValue(), category));
        // Free in Minecraft 26.4 (only F3 + V), and in Iris, REI and JEI. Every other letter near it is taken.
        compare = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.item_compare",
                InputConstants.KEY_V, category));
        // Shift changes our tooltips already. Alt alone does nothing in Minecraft.
        original = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.tooltip_original",
                InputConstants.KEY_LALT, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> overlays.labelKey(onKeyboard(labels), onKeyboard(labels) && PressOnce.down(labels), usable()));
    }

    public boolean nameOnly() {
        return held(name);
    }

    /** Whether tooltips say what an item changes instead of what it is. */
    public boolean comparing() {
        return held(compare);
    }

    /** Whether tooltips show the game's own English words. */
    public boolean original() {
        return held(original);
    }

    /** Whether this press completes Shift and the compare key, in either order: that pins the item. */
    public boolean pins(KeyEvent key) {
        if (compare == null || !ItemKeys.newPress(key)) return false;
        boolean shift = key.key() == InputConstants.KEY_LSHIFT || key.key() == InputConstants.KEY_RSHIFT;
        return shift ? comparing() : key.hasShiftDown() && compare.matches(key) && usable();
    }

    /** A mouse button cannot be asked for while a screen is open, so it counts as no key. */
    private static boolean onKeyboard(KeyMapping key) {
        return key != null && !key.isUnbound()
                && KeyMappingHelper.getBoundKeyOf(key).getType() == InputConstants.Type.KEYBOARD;
    }

    private boolean held(KeyMapping key) {
        return onKeyboard(key) && usable() && PressOnce.down(key);
    }

    /** Over a menu, and not while the player types: a name field, our search, the recipe book, JEI or REI. */
    private boolean usable() {
        return Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen
                && !ItemKeys.typing(screen) && !typing.getAsBoolean();
    }

    /**
     * Leaves the name, the rarity line and what a menu wrote under it (price, seller, clicks).
     *
     * @param rarity finds the rarity line among the lines below the name
     */
    static <T> void keepFoot(List<T> lines, Function<T, String> text, Function<List<String>, OptionalInt> rarity) {
        if (lines.size() < 2) return;
        var below = lines.subList(1, lines.size());
        int end = rarity.apply(below.stream().map(text).toList()).orElse(below.size());
        below.subList(0, end).clear();
    }

    /** Leaves the name and, on an auction, what the menu added below the item: price, seller and time. */
    static <T> void keepName(List<T> lines, Function<T, String> text, Predicate<String> rule) {
        if (lines.size() < 2) return;
        int end = lines.size();
        for (int i = 1; i < lines.size(); i++) {
            if (rule.test(text.apply(lines.get(i)).strip())) {
                end = i;
                break;
            }
        }
        lines.subList(1, end).clear();
    }
}
