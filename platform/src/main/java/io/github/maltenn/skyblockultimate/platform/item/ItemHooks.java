package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.core.item.SlotOverlayRegistry;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Connects the item services to the game: extra tooltip lines through Fabric's tooltip event, and
 * slot text and highlights drawn after each container screen. Both only act on SkyBlock items and
 * only while on SkyBlock; a failure here is logged once and never breaks the screen.
 */
public final class ItemHooks {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static ItemHooks installed;

    private final ItemBridge bridge = new ItemBridge();
    private final TooltipRegistry tooltips;
    private final SlotOverlayRegistry overlays;
    private final SkyblockState state;
    private final BooleanSupplier onSkyblock;
    private boolean tooltipFailed;
    private boolean overlayFailed;
    private boolean barFailed;

    public ItemHooks(TooltipRegistry tooltips, SlotOverlayRegistry overlays, SkyblockState state,
                     BooleanSupplier onSkyblock) {
        this.tooltips = tooltips;
        this.overlays = overlays;
        this.state = state;
        this.onSkyblock = onSkyblock;
    }

    public void register() {
        installed = this;
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> addTooltip(stack, lines));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?>) {
                ScreenEvents.afterExtract(screen).register(this::drawSlots);
            }
        });
    }

    /** Called by the optional stack hooks. No snapshot work until an active feature needs bars. */
    public static Optional<ItemBar> bar(ItemStack stack) {
        ItemHooks hooks = installed;
        try {
            if (hooks != null && Minecraft.getInstance().isSameThread() && hooks.overlays.hasBarProviders()
                    && hooks.onSkyblock.getAsBoolean()) {
                Optional<SkyblockItem> item = hooks.bridge.read(stack);
                if (item.isPresent()) {
                    return hooks.overlays.bar(item.get());
                }
            }
        } catch (RuntimeException | LinkageError | AssertionError e) {
            if (hooks != null && !hooks.barFailed) {
                hooks.barFailed = true;
                LOG.error("Skyblock Ultimate could not read item bars", e);
            }
        }
        return Optional.empty();
    }

    public ItemBridge bridge() {
        return bridge;
    }

    private void addTooltip(ItemStack stack, List<Component> lines) {
        if (tooltips.isEmpty() || !onSkyblock.getAsBoolean() || !Minecraft.getInstance().isSameThread()) {
            return;
        }
        try {
            Optional<SkyblockItem> item = bridge.read(stack);
            boolean shift = Minecraft.getInstance().hasShiftDown();
            List<TooltipLine> extra = item.isPresent() ? tooltips.lines(item.get(), shift)
                    : tooltips.iconLines(ItemBridge.plain(stack).lore(), shift);
            for (TooltipLine line : extra) {
                // Marked, so our tooltip draws them in its footer tray (design-language.md 9.6).
                lines.add(Component.literal(line.text()).withStyle(style -> style.withColor(line.rgb())
                        .withInsertion(io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle.TRAY)));
            }
        } catch (RuntimeException | LinkageError e) {
            if (!tooltipFailed) {
                tooltipFailed = true;
                LOG.error("Skyblock Ultimate could not add tooltip lines", e);
            }
        }
    }

    private void drawSlots(Screen screen, GuiGraphicsExtractor graphics) {
        if (overlays.isEmpty() || !onSkyblock.getAsBoolean()) {
            return;
        }
        try {
            Optional<Menu> menu = screen instanceof InventoryScreen ? Optional.empty() : state.menu();
            Font font = Minecraft.getInstance().font;
            for (SlotWidget widget : SlotWidgets.of(screen)) {
                ItemStack stack = widget.slot().getItem();
                Optional<SkyblockItem> item = bridge.read(stack);
                if (item.isEmpty()) {
                    if (!stack.isEmpty() && menu.isPresent() && overlays.hasIconProviders()) {
                        ItemBridge.Plain plain = ItemBridge.plain(stack);
                        overlays.iconDecoration(plain.name(), plain.lore(), menu)
                                .ifPresent(d -> draw(graphics, font, widget, stack.getCount(), d));
                    }
                    continue;
                }
                Optional<SlotDecoration> decoration = overlays.decoration(item.get(), menu);
                if (decoration.isPresent()) {
                    draw(graphics, font, widget, item.get().count(), decoration.get());
                }
            }
        } catch (RuntimeException | LinkageError e) {
            if (!overlayFailed) {
                overlayFailed = true;
                LOG.error("Skyblock Ultimate could not draw slot overlays", e);
            }
        }
    }

    private static void draw(GuiGraphicsExtractor graphics, Font font, SlotWidget widget, int count,
                             SlotDecoration decoration) {
        // The item sits 1 px inside the 18 px slot widget.
        int x = widget.getX() + 1;
        int y = widget.getY() + 1;
        if (decoration.highlight().isPresent()) {
            graphics.fill(x, y, x + 16, y + 16, decoration.highlight().getAsInt());
        }
        if (decoration.text().isPresent()) {
            String text = decoration.text().get();
            int color = 0xFF000000 | decoration.textRgb();
            // Bottom right like the stack count; stacks keep their count there, so ours goes top left.
            if (count > 1) {
                graphics.text(font, text, x, y, color, true);
            } else {
                graphics.text(font, text, x + 17 - font.width(text), y + 9, color, true);
            }
        }
    }
}
