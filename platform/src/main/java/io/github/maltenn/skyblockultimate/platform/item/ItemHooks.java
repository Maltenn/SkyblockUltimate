package io.github.maltenn.skyblockultimate.platform.item;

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

    private final ItemBridge bridge = new ItemBridge();
    private final TooltipRegistry tooltips;
    private final SlotOverlayRegistry overlays;
    private final SkyblockState state;
    private final BooleanSupplier onSkyblock;
    private boolean tooltipFailed;
    private boolean overlayFailed;

    public ItemHooks(TooltipRegistry tooltips, SlotOverlayRegistry overlays, SkyblockState state,
                     BooleanSupplier onSkyblock) {
        this.tooltips = tooltips;
        this.overlays = overlays;
        this.state = state;
        this.onSkyblock = onSkyblock;
    }

    public void register() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> addTooltip(stack, lines));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?>) {
                ScreenEvents.afterExtract(screen).register(this::drawSlots);
            }
        });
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
            if (item.isEmpty()) {
                return;
            }
            for (TooltipLine line : tooltips.lines(item.get())) {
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
            for (var child : screen.children()) {
                if (!(child instanceof SlotWidget widget)) {
                    continue;
                }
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
        int x = widget.getX();
        int y = widget.getY();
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
