package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotBackground;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.item.SlotOverlayRegistry;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TextEffects;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Connects tooltip lines, under-item backgrounds, bars and foreground text to the game.
 * Only active on SkyBlock. Drawing failures are logged once and leave vanilla drawing intact.
 */
public final class ItemHooks {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static ItemHooks installed;

    private final ItemBridge bridge = new ItemBridge();
    private final TooltipRegistry tooltips;
    private final SlotOverlayRegistry overlays;
    private final SkyblockState state;
    private final BooleanSupplier onSkyblock;
    private final Function<TextPattern, Pattern> patterns;
    private boolean tooltipFailed;
    private boolean loreMissing;
    private boolean overlayFailed;
    private boolean barFailed;
    private boolean backgroundFailed;
    private final HudHost hud;
    private boolean rarityTint;
    private boolean overMenuLook;
    private static final Setting<Boolean> OVER_MENU_LOOK =
            Setting.toggle("items.rarity_background.over_menu_look", false);

    /** Mixin markers plus first-use checks, since optional targets can disappear independently. */
    public interface MenuApplied { }
    public interface HotbarApplied { }
    private static boolean menuSeen;
    private static boolean hotbarSeen;
    private static boolean markSeen;
    private static boolean markFailed;

    public static String markStatus() {
        return markFailed ? "failed" : health(HotbarApplied.class.isAssignableFrom(Hud.class), markSeen);
    }

    public static void hotbarMark(GuiGraphicsExtractor graphics, int x, int y, Player player, ItemStack stack) {
        markSeen = true;
        ItemHooks hooks = installed;
        try {
            if (hooks == null || markFailed || stack.isEmpty() || !hooks.overlays.hasPlayerSlotProviders()
                    || !hooks.onSkyblock.getAsBoolean()) return;
            for (int slot = 0; slot < 9; slot++) {
                if (player.getInventory().getItem(slot) == stack) {
                    var mark = hooks.overlays.playerSlotDecoration(slot, hooks.bridge.read(stack), SlotSurface.HOTBAR);
                    if (mark.isPresent()) draw(graphics, Minecraft.getInstance().font, x, y, stack.getCount(), mark.get());
                    return;
                }
            }
        } catch (RuntimeException | LinkageError | AssertionError e) {
            markFailed = true;
            LOG.warn("Hotbar marks are off", e);
        }
    }

    public ItemHooks(TooltipRegistry tooltips, SlotOverlayRegistry overlays, HudHost hud, Settings settings,
                     SkyblockState state, BooleanSupplier onSkyblock, Function<TextPattern, Pattern> patterns) {
        this.patterns = patterns;
        this.hud = hud;
        // Same lifetime as the Fabric callbacks. Avoid decoding settings per visible slot.
        rarityTint = settings.get(Appearance.RARITY_TINT);
        overMenuLook = settings.get(OVER_MENU_LOOK);
        settings.onChange(Appearance.RARITY_TINT, value -> rarityTint = value);
        settings.onChange(OVER_MENU_LOOK, value -> overMenuLook = value);
        this.tooltips = tooltips;
        this.overlays = overlays;
        this.state = state;
        this.onSkyblock = onSkyblock;
    }

    public void register() {
        installed = this;
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> addTooltip(stack, lines));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            // A tooltip taller than the screen scrolls with the wheel; otherwise the screen gets it.
            ScreenMouseEvents.allowMouseScroll(screen).register(
                    (on, x, y, horizontal, vertical) -> !TooltipStyle.wheel(vertical));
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

    public static String backgroundStatus() {
        return "Slot backgrounds: menus " + health(MenuApplied.class.isAssignableFrom(SlotWidget.class), menuSeen)
                + ", hotbar " + health(HotbarApplied.class.isAssignableFrom(Hud.class), hotbarSeen);
    }

    private static String health(boolean applied, boolean seen) {
        return !applied ? "missing" : seen ? "ok" : "missing or not drawn yet";
    }

    /** Called after the hover well, with the exact stack and inset coordinates vanilla will draw. */
    public static void slotBackground(SlotWidget widget, ItemStack stack, GuiGraphicsExtractor graphics, int x, int y) {
        menuSeen = true;
        background(stack, null, graphics, x, y, widget);
    }

    public static void background(ItemStack stack, SlotSurface surface, GuiGraphicsExtractor graphics, int x, int y) {
        hotbarSeen = true;
        background(stack, surface, graphics, x, y, null);
    }

    private static void background(ItemStack stack, SlotSurface surface, GuiGraphicsExtractor graphics,
                                   int x, int y, SlotWidget widget) {
        ItemHooks hooks = installed;
        if (hooks == null || !hooks.overlays.hasBackgroundProviders()) {
            return;
        }
        try {
            if (!Minecraft.getInstance().isSameThread() || !hooks.onSkyblock.getAsBoolean()) {
                return;
            }
            if (widget != null) {
                // The front-highlight path only queries membership in the current style plan.
                if (hooks.rarityTint && !hooks.overMenuLook && ContainerStyle.highlight(widget, graphics, false)) {
                    return;
                }
                surface = widget.slot().container instanceof Inventory ? SlotSurface.INVENTORY : SlotSurface.MENU;
            }
            var item = hooks.bridge.read(stack);
            if (item.isEmpty()) {
                return;
            }
            var answer = hooks.overlays.background(item.get(), surface);
            if (answer.isPresent()) {
                hooks.paint(graphics, x, y, answer.get());
            }
        } catch (RuntimeException | LinkageError | AssertionError e) {
            if (!hooks.backgroundFailed) {
                hooks.backgroundFailed = true;
                LOG.error("Skyblock Ultimate could not draw slot backgrounds", e);
            }
        }
    }

    private void paint(GuiGraphicsExtractor graphics, int x, int y, SlotBackground background) {
        MinecraftPainter painter = hud.painter().begin(graphics);
        try {
            SlotBackgroundPainter.draw(painter, hud.runtime().theme(), x, y, background);
        } finally {
            painter.end();
        }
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
            if (item.isPresent()) {
                var lore = item.get().lore();
                var edits = tooltips.loreEdits(item.get(), shift);
                if (!edits.isEmpty()) {
                    int start = LoreSplice.locate(lines, lore, Component::getString);
                    if (start >= 0) {
                        var originals = List.copyOf(lines.subList(start, start + lore.size()));
                        LoreSplice.apply(lines, start, edits, originals::get, line -> {
                            var result = Component.empty();
                            for (var span : line.spans()) {
                                result.append(Component.literal(span.text()).withStyle(style -> style
                                        .withColor(span.rgb()).withBold(span.bold()).withItalic(false)
                                        .withInsertion(TextEffects.mark(span.role()))));
                            }
                            return result;
                        });
                    } else if (!loreMissing) {
                        loreMissing = true;
                        LOG.debug("Skipping lore edit because tooltip text differs from item lore");
                    }
                }
            }
            if (!VanillaStyle.on(VanillaStyle.Area.TOOLTIPS)) {
                // The game's own tooltip (Classic): everything as plain lines.
                for (TooltipLine line : item.isPresent() ? tooltips.lines(item.get(), shift)
                        : tooltips.iconLines(ItemBridge.plain(stack).lore(), shift)) {
                    lines.add(line(line, null));
                }
                return;
            }
            PriceCard price = item.flatMap(tooltips::priceCard).orElse(null);
            TooltipStyle.describe(stack, item.orElse(null), price, shift, patterns);
            for (TooltipLine line : item.isPresent() ? tooltips.linesBesideCard(item.get(), shift)
                    : tooltips.iconLines(ItemBridge.plain(stack).lore(), shift)) {
                if (shift || !line.detail()) {
                    // Marked, so the card groups them above the price (design-language.md 9.6).
                    lines.add(line(line, TooltipStyle.TRAY));
                }
            }
            if (price != null) {
                // Read only if something else draws this tooltip.
                lines.add(line(new TooltipLine(price.label() + ": " + String.format(Locale.ROOT, "%,.0f", price.coins()),
                        TooltipLine.GOLD), TooltipStyle.PRICE));
            }
        } catch (RuntimeException | LinkageError e) {
            if (!tooltipFailed) {
                tooltipFailed = true;
                LOG.error("Skyblock Ultimate could not add tooltip lines", e);
            }
        }
    }

    private static Component line(TooltipLine line, String mark) {
        return Component.literal(line.text()).withStyle(style -> style.withColor(line.rgb()).withInsertion(mark));
    }

    private void drawSlots(Screen screen, GuiGraphicsExtractor graphics) {
        if (overlays.isEmpty() || !onSkyblock.getAsBoolean()) {
            return;
        }
        try {
            Optional<Menu> menu = screen instanceof InventoryScreen ? Optional.empty() : state.menu();
            Font font = Minecraft.getInstance().font;
            var player = Minecraft.getInstance().player;
            for (SlotWidget widget : SlotWidgets.of(screen)) {
                if (TooltipStyle.covers(widget.getX(), widget.getY(), 18, 18)) {
                    continue; // these are drawn after the tooltip and would show through it
                }
                ItemStack stack = widget.slot().getItem();
                if (menu.isPresent() && overlays.hasMenuSlotProviders()
                        && !(widget.slot().container instanceof Inventory)) {
                    var overlay = menu.get().item(widget.slot().index)
                            .flatMap(slot -> overlays.menuSlotDecoration(slot, menu.get()));
                    if (overlay.isPresent()) {
                        draw(graphics, font, widget, stack.getCount(), overlay.get());
                        continue;
                    }
                }
                Optional<SkyblockItem> item = bridge.read(stack);
                if (player != null && overlays.hasPlayerSlotProviders() && widget.slot().container == player.getInventory()) {
                    int slot = widget.slot().getContainerSlot();
                    if (slot >= 0 && slot < 36) {
                        var mark = overlays.playerSlotDecoration(slot, item, SlotSurface.INVENTORY);
                        if (mark.isPresent()) {
                            draw(graphics, font, widget, stack.getCount(), mark.get());
                            continue;
                        }
                    }
                }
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
        draw(graphics, font, x, y, count, decoration);
    }

    private static void draw(GuiGraphicsExtractor graphics, Font font, int x, int y, int count,
                             SlotDecoration decoration) {
        if (decoration.highlight().isPresent()) {
            graphics.fill(x, y, x + 16, y + 16, decoration.highlight().getAsInt());
        }
        if (decoration.text().isPresent()) {
            String text = decoration.text().get();
            int color = 0xFF000000 | decoration.textRgb();
            // Bottom right like the stack count; stacks keep their count there, so ours goes top left.
            // Never wider than the slot (#505): wide labels shrink, and past half size they are cut.
            SlotTextFit fit = SlotTextFit.of(text, font::width);
            float left = count > 1 ? x : x + 17 - fit.width(font::width);
            float top = count > 1 ? y : y + 18 - font.lineHeight * fit.scale();
            if (fit.scale() == 1f) {
                graphics.text(font, fit.text(), Math.round(left), Math.round(top), color, true);
            } else {
                graphics.pose().pushMatrix();
                graphics.pose().translate(left, top);
                graphics.pose().scale(fit.scale(), fit.scale());
                graphics.text(font, fit.text(), 0, 0, color, true);
                graphics.pose().popMatrix();
            }
        }
    }
}
