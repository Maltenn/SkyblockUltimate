package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.StainedGlassPaneBlock;

/** Optional container shortcut. Commands stay usable if the screen hook is unavailable. */
public final class ItemKeys {
    private final ItemBridge bridge;
    private final BooleanSupplier enabled;
    private final Consumer<ItemKeyPressed> post;
    private KeyMapping wiki;
    private boolean available;

    public ItemKeys(ItemBridge bridge, BooleanSupplier enabled, Consumer<ItemKeyPressed> post) {
        this.bridge = bridge;
        this.enabled = enabled;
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
        } catch (RuntimeException | LinkageError missing) {
            available = false;
        }
    }

    private boolean allowKey(Screen screen, KeyEvent key) {
        try {
            if (!available || !wiki.matches(key) || !enabled.getAsBoolean()) return true;
            var hovered = ((AbstractContainerScreenInvoker) screen).sbu$hoveredSlot();
            if (hovered == null || !hovered.slot().hasItem()) return true;
            var stack = hovered.slot().getItem();
            if (stack.getItem() instanceof BlockItem block && block.getBlock() instanceof StainedGlassPaneBlock
                    || stack.is(net.minecraft.world.item.Items.GLASS_PANE)) return false;
            var plain = ItemBridge.plain(stack);
            post.accept(new ItemKeyPressed("wiki", bridge.read(stack), plain.name(), plain.lore(),
                    Optional.of(GameTexts.of(screen.getTitle()).plain())));
            return false;
        } catch (RuntimeException | LinkageError missing) {
            available = false;
            return true;
        }
    }
}
