package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.core.item.SlotOverlayRegistry;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Keys that change what a menu shows while they are held. Both start unbound and send nothing. */
public final class ItemViewKeys {
    private final SlotOverlayRegistry overlays;
    private final BooleanSupplier typing;
    private KeyMapping labels;
    private KeyMapping name;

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
        ClientTickEvents.END_CLIENT_TICK.register(client -> overlays.labelKey(onKeyboard(labels), onKeyboard(labels) && PressOnce.down(labels), usable()));
    }

    public boolean nameOnly() {
        return held(name);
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
