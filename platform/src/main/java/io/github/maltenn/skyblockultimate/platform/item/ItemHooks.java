package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotBackground;
import io.github.maltenn.skyblockultimate.api.item.SlotCorner;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.item.SlotOverlayRegistry;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry;
import io.github.maltenn.skyblockultimate.domain.item.LoreLayout;
import io.github.maltenn.skyblockultimate.domain.item.LorePatterns;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TextEffects;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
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
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import io.github.maltenn.skyblockultimate.platform.capture.GlossaryHook;
import io.github.maltenn.skyblockultimate.platform.capture.TextRewriteHook;
import io.github.maltenn.skyblockultimate.platform.menu.ClientOnlyScreen;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.locale.Language;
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
    private static final Id COST = Id.of("drawing.slot_marks");
    /** Three characters then cover about two thirds of the item's width and leave its picture readable. */
    private static final float CORNER_SCALE = 0.75f;
    /** Whole screen pixels at every even GUI scale. */
    private static final float SMALL_SCALE = 0.5f;
    private static final int BAR_ROWS = 4;
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static ItemHooks installed;

    private final ItemBridge bridge = new ItemBridge();
    private final TooltipRegistry tooltips;
    private final SlotOverlayRegistry overlays;
    private final SkyblockState state;
    private final BooleanSupplier onSkyblock;
    private final Function<TextPattern, Pattern> patterns;
    private boolean tooltipFailed;
    private final VanillaEnchantLines enchantLines = new VanillaEnchantLines();
    private boolean tooltipSeen;
    private boolean enchantFailed;
    private boolean filterSeen;
    private boolean filterFailed;

    public static String filterStatus() {
        if (installed == null || installed.filterFailed) return "unavailable";
        return installed.filterSeen ? "ok" : "waiting for slot tooltip hook";
    }

    public static boolean hideTooltip(SlotWidget widget) {
        ItemHooks hooks = installed;
        if (hooks == null || hooks.filterFailed) return false;
        hooks.filterSeen = true;
        try {
            var slot = widget.slot();
            if (slot.container instanceof Inventory || !slot.hasItem() || !hooks.onSkyblock.getAsBoolean()
                    || Minecraft.getInstance().gui.screen() instanceof ClientOnlyScreen) return false;
            Menu menu = hooks.state.menu().orElse(null);
            if (menu == null) return false;
            // A filler pane has nothing to say: only an empty box would follow the mouse.
            var plain = hooks.bridge.plainOf(slot.getItem());
            if (plain.name().isBlank() && plain.lore().stream().allMatch(String::isBlank) && menu.item(slot.index)
                    .map(item -> hooks.tooltips.menuLines(menu, item).isEmpty()).orElse(true)) return true;
            var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(slot.getItem().getItem());
            return id.getNamespace().equals("minecraft")
                    && hooks.tooltips.hideMenuTooltip(menu, slot.index, id.getPath());
        } catch (RuntimeException | LinkageError e) {
            hooks.filterFailed = true;
            LOG.warn("Menu tooltip filtering unavailable", e);
            return false;
        }
    }

    public static String enchantStatus() {
        if (installed == null || installed.enchantFailed) return "unavailable";
        return installed.tooltipSeen ? "ok" : "unavailable until tooltip callback runs";
    }

    private boolean markingFailed;
    private boolean markLines;
    private boolean showNote;
    private boolean includeAdded;
    private boolean recoloured;
    private Language language;
    private final HashMap<Id, String> names = new HashMap<>();
    private static final String MARK = "items.modified_mark.";
    private static final Setting<Boolean> ENABLED = Setting.toggle(MARK + "enabled", true);
    private static final Setting<Boolean> NOTE = Setting.toggle(MARK + "note", true);
    private static final Setting<Boolean> ADDED = Setting.toggle(MARK + "added", true);
    private static final Setting<Boolean> RECOLOURED = Setting.toggle(MARK + "recoloured", false);
    private boolean loreMissing;
    private MenuExtras extras;
    private boolean overlayFailed;
    private boolean barFailed;
    private boolean backgroundFailed;
    private boolean pictureFailed;
    private long picturesDrawn;
    private long ghostsDrawn;

    public static long ghostsDrawn() {
        return installed == null ? 0 : installed.ghostsDrawn;
    }
    private final SlotPictures pictures = new SlotPictures();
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
                    if (mark.isPresent()) draw(graphics, Minecraft.getInstance().font, x, y, stack, mark.get());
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
        markLines = settings.get(ENABLED);
        showNote = settings.get(NOTE);
        includeAdded = settings.get(ADDED);
        recoloured = settings.get(RECOLOURED);
        settings.onChange(ENABLED, value -> markLines = value);
        settings.onChange(NOTE, value -> showNote = value);
        settings.onChange(ADDED, value -> includeAdded = value);
        settings.onChange(RECOLOURED, value -> recoloured = value);
        settings.onChange(Appearance.RARITY_TINT, value -> rarityTint = value);
        settings.onChange(OVER_MENU_LOOK, value -> overMenuLook = value);
        this.tooltips = tooltips;
        this.overlays = overlays;
        this.state = state;
        this.onSkyblock = onSkyblock;
    }

    public void register() {
        installed = this;
        try {
            ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> addTooltip(stack, lines));
        } catch (RuntimeException | LinkageError e) {
            enchantFailed = true;
            LOG.warn("Item tooltip callback unavailable", e);
        }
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

    /**
     * Draws a bar that moves with time in the game's place and size, but as fine as the screen's own
     * pixels: the game rounds to 13 steps. Returns false when the game should draw the bar, which
     * then shows the same value through {@link #bar}.
     */
    public static boolean movingBar(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        ItemHooks hooks = installed;
        if (hooks == null || hooks.barFailed || !hooks.overlays.hasMovingBars()) {
            return false;
        }
        try {
            if (!Minecraft.getInstance().isSameThread() || !hooks.onSkyblock.getAsBoolean()) {
                return false;
            }
            Optional<SkyblockItem> item = hooks.bridge.read(stack);
            Optional<ItemBar> bar = item.isPresent() ? hooks.overlays.movingBar(item.get()) : Optional.empty();
            if (bar.isEmpty()) {
                return false;
            }
            graphics.fill(x + 2, y + 13, x + 15, y + 15, 0xFF000000);
            if (bar.get().fill() > 0) {
                graphics.pose().pushMatrix();
                try {
                    graphics.pose().translate(x + 2, y + 13);
                    graphics.pose().scale(bar.get().fill(), 1);
                    graphics.fill(0, 0, 13, 1, HudHost.slotColor(0xFF000000 | bar.get().rgb()));
                } finally {
                    graphics.pose().popMatrix();
                }
            }
            return true;
        } catch (RuntimeException | LinkageError | AssertionError e) {
            hooks.barFailed = true;
            LOG.error("Skyblock Ultimate could not draw a moving item bar", e);
            return false;
        }
    }

    public static String backgroundStatus() {
        return "Slot backgrounds: menus " + health(MenuApplied.class.isAssignableFrom(SlotWidget.class), menuSeen)
                + ", hotbar " + health(HotbarApplied.class.isAssignableFrom(Hud.class), hotbarSeen);
    }

    private static String health(boolean applied, boolean seen) {
        return !applied ? "missing" : seen ? "ok" : "missing or not drawn yet";
    }

    /** Remembered pictures drawn since start, for the client game test. */
    public static long picturesDrawn() {
        return installed == null ? 0 : installed.picturesDrawn;
    }

    /**
     * Draws an earlier content of a menu slot instead of its stack ({@code SlotOverlays.addMenuPictures})
     * and returns {@code true}; {@code false} lets the game draw the real stack.
     */
    public static boolean picture(SlotWidget widget, ItemStack stack, GuiGraphicsExtractor graphics, int x, int y,
                                  int seed) {
        ItemHooks hooks = installed;
        if (hooks == null || hooks.pictureFailed) {
            return false;
        }
        if (!hooks.overlays.hasMenuPictures()) {
            hooks.pictures.clear();
            return false;
        }
        try {
            if (widget.slot().container instanceof Inventory || !hooks.onSkyblock.getAsBoolean()) {
                return false;
            }
            Menu menu = hooks.state.menu().orElse(null);
            var item = menu == null ? Optional.<MenuItem>empty() : menu.item(widget.slot().index);
            if (item.isEmpty()) {
                return false;
            }
            var earlier = hooks.overlays.menuPicture(item.get(), menu);
            if (earlier.isEmpty()) {
                hooks.pictures.see(item.get(), menu, stack);
                return false;
            }
            ItemStack drawn = hooks.pictures.of(earlier.get(), hooks.hud.painter()::stack);
            if (drawn.isEmpty()) {
                return false;
            }
            graphics.item(drawn, x, y, seed);
            hooks.picturesDrawn++;
            return true;
        } catch (RuntimeException | LinkageError | AssertionError e) {
            hooks.pictureFailed = true;
            LOG.error("Skyblock Ultimate could not draw remembered slot pictures", e);
            return false;
        }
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

    /** The cards that may lie over a menu, so marks do not show through them. */
    public void extras(MenuExtras cards) {
        extras = cards;
    }

    private BooleanSupplier nameOnly = () -> false;

    /** While this holds, tooltips show the item's name alone. */
    public void nameOnly(BooleanSupplier held) {
        nameOnly = held;
    }

    private BooleanSupplier comparing = () -> false;

    /** While this holds, the tooltip of a piece of gear says what it changes against the one it would replace. */
    public void comparing(BooleanSupplier held) {
        comparing = held;
    }

    /** Puts the comparison in place of the lore. False leaves the tooltip to be written as usual. */
    private boolean compare(ItemStack stack, List<Component> lines) {
        var item = bridge.read(stack);
        if (item.isEmpty()) return false;
        var comparison = tooltips.comparison(item.get());
        if (comparison.isEmpty()) return false;
        boolean styled = VanillaStyle.on(VanillaStyle.Area.TOOLTIPS);
        List<Component> written = new java.util.ArrayList<>(comparison.size() + 1);
        for (var line : comparison) {
            var text = Component.empty();
            for (var span : line.spans()) {
                text.append(Component.literal(span.text()).withStyle(style -> style.withColor(span.rgb())
                        .withBold(span.bold()).withItalic(false).withInsertion(styled ? TooltipStyle.TRAY : null)));
            }
            written.add(text);
        }
        ItemStack display = ItemLookHook.tooltip(stack, lines);
        ItemViewKeys.keepFoot(lines, GameTexts::plain, plain -> LoreLayout.of(plain, i -> false, patterns).rarityLine());
        if (!styled && lines.size() > 1) written.add(Component.empty());
        lines.addAll(1, written);
        if (styled) TooltipStyle.compare(display, item.get(), patterns);
        return true;
    }

    public ItemBridge bridge() {
        return bridge;
    }

    private void addTooltip(ItemStack stack, List<Component> lines) {
        tooltipSeen = true;
        if (nameOnly.getAsBoolean() && onSkyblock.getAsBoolean() && Minecraft.getInstance().isSameThread()) {
            if (VanillaStyle.on(VanillaStyle.Area.TOOLTIPS)) {
                TooltipStyle.describe(stack, bridge.read(stack).orElse(null), null, false, patterns);
            }
            Pattern rule = patterns.apply(LorePatterns.SEPARATOR);
            ItemViewKeys.keepName(lines, GameTexts::plain, line -> rule.matcher(line).matches());
            return;
        }
        if (comparing.getAsBoolean() && !lines.isEmpty() && onSkyblock.getAsBoolean() && Minecraft.getInstance().isSameThread()) {
            try {
                if (compare(stack, lines)) return;
            } catch (RuntimeException | LinkageError e) {
                comparing = () -> false;
                LOG.warn("Item comparison is off for this session", e);
            }
        }
        boolean rewrite = TextRewriteHook.enabled(Place.TOOLTIP);
        if ((!rewrite && !GlossaryHook.enabled() && tooltips.isEmpty() && ItemLookHook.empty()) || !onSkyblock.getAsBoolean() || !Minecraft.getInstance().isSameThread()) {
            return;
        }
        try {
            var client = Minecraft.getInstance();
            var screen = client.gui.screen();
            rewrite &= screen == null || (screen instanceof AbstractContainerScreen<?> && !(screen instanceof ClientOnlyScreen));
            List<Component> beforeEdits = null;
            Optional<SkyblockItem> item = bridge.read(stack);
            boolean shift = client.hasShiftDown();
            LoreMarks marks = shift && markLines && !markingFailed ? new LoreMarks(recoloured, includeAdded) : null;
            if (item.isPresent()) {
                var lore = item.get().lore();
                var dye = stack.get(DataComponents.DYED_COLOR);
                var edits = tooltips.ownedEdits(item.get(), shift,
                        dye == null ? OptionalInt.empty() : OptionalInt.of(dye.rgb() & 0xFFFFFF));
                if (!enchantFailed) {
                    try {
                        enchantLines.filter(tooltips, stack, item.get(), edits, lines);
                    } catch (RuntimeException | LinkageError | AssertionError e) {
                        enchantFailed = true;
                        LOG.warn("Duplicate enchantment filtering unavailable", e);
                    }
                }
                if (!edits.isEmpty()) {
                    int start = lore.isEmpty() && dye != null ? lines.size()
                            : LoreSplice.locate(lines, lore, GameTexts::plain);
                    if (start >= 0) {
                        if (rewrite) beforeEdits = List.copyOf(lines);
                        var originals = List.copyOf(lines.subList(start, start + lore.size()));
                        LoreSplice.apply(lines, start, edits, originals::get, (owned, line) -> {
                            var result = Component.empty();
                            for (var span : line.spans()) {
                                result.append(Component.literal(span.text()).withStyle(style -> style
                                        .withColor(span.rgb()).withBold(span.bold()).withItalic(false)
                                        .withInsertion(TextEffects.mark(span.role()))));
                            }
                            if (marks != null && !markingFailed) {
                                try {
                                    // Keep the final run's role so the enchantment grid retains the suffix.
                                    if (marks.rewrite(owned, line, lore)) {
                                        result.append(suffix(TextEffects.mark(line.spans().getLast().role())));
                                    }
                                } catch (RuntimeException | LinkageError | AssertionError e) {
                                    disableMarks(e);
                                }
                            }
                            return result;
                        });
                    } else if (!loreMissing) {
                        loreMissing = true;
                        LOG.debug("Skipping lore edit because tooltip text differs from item lore");
                    }
                }
            }
            if (screen instanceof AbstractContainerScreenInvoker invoker) {
                var hovered = invoker.sbu$hoveredSlot();
                if (hovered != null && !(hovered.slot().container instanceof Inventory)
                        && hovered.slot().getItem() == stack) {
                    insertMenuLines(hovered.slot().index, lines);
                }
            }
            if (rewrite) {
                boolean menu = client.player == null || client.player.containerMenu != client.player.inventoryMenu
                        || (screen instanceof AbstractContainerScreen<?> && !(screen instanceof InventoryScreen));
                TextRewriteHook.tooltip(lines, beforeEdits, menu);
            }
            boolean styled = VanillaStyle.on(VanillaStyle.Area.TOOLTIPS);
            // Our card is laid out by the English words and translates what it draws.
            if (!styled) GlossaryHook.tooltip(lines, item.isPresent());
            PriceCard price = styled ? item.flatMap(tooltips::priceCard).orElse(null) : null;
            ItemStack display = ItemLookHook.tooltip(stack, lines);
            if (styled) TooltipStyle.describe(display, item.orElse(null), price, shift, patterns);
            var additions = item.isEmpty() ? tooltips.ownedIconLines(bridge.plainOf(stack).lore(), shift)
                    : styled ? tooltips.ownedLinesBesideCard(item.get(), shift) : tooltips.ownedLines(item.get(), shift);
            for (var owned : additions) {
                var line = owned.line();
                if (!shift && line.detail()) continue;
                var component = line(line, styled ? TooltipStyle.TRAY : null);
                lines.add(component);
                if (marks != null && !markingFailed) {
                    try {
                        if (marks.append(owned.owner(), line.text(), styled)) component.append(suffix(null));
                    } catch (RuntimeException | LinkageError | AssertionError e) {
                        disableMarks(e);
                    }
                }
            }
            if (marks != null && !markingFailed && showNote) {
                try {
                    boolean hidden = price != null && price.estimate() && !Minecraft.getInstance().hasControlDown();
                    String note = marks.note(shift, showNote, hidden, this::featureName);
                    if (!note.isEmpty()) lines.add(line(new TooltipLine(note, TooltipLine.GRAY), TooltipStyle.TRAY));
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    disableMarks(e);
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

    private void disableMarks(Throwable error) {
        markingFailed = true;
        LOG.warn("Tooltip change marks are off for this session", error);
    }

    private String featureName(Id owner) {
        if (language != Language.getInstance()) {
            language = Language.getInstance();
            names.clear();
        }
        return names.computeIfAbsent(owner, id ->
                language.getOrDefault("skyblockultimate.feature." + id.value(), id.value()));
    }

    private static Component suffix(String insertion) {
        return Component.literal(LoreMarks.SUFFIX).withStyle(style ->
                style.withColor(LoreMarks.COLOR).withInsertion(insertion).withItalic(false));
    }

    private static net.minecraft.network.chat.MutableComponent line(TooltipLine line, String mark) {
        return Component.literal(line.text()).withStyle(style -> style.withColor(line.rgb()).withInsertion(mark));
    }

    private void insertMenuLines(int slot, List<Component> lines) {
        var menu = state.menu().orElse(null);
        if (menu == null || lines.isEmpty()) return;
        var item = menu.item(slot).orElse(null);
        if (item == null) return;
        var extra = tooltips.menuLines(menu, item);
        var hidden = tooltips.hiddenLore(menu, item);
        if (extra.isEmpty() && hidden.isEmpty()) return;
        LoreSplice.menuLines(lines, item.lore(), extra, hidden, Component::getString, added -> line(added, null));
    }

    private void drawSlots(Screen screen, GuiGraphicsExtractor graphics) {
        Id before = CostMeter.enter(COST);
        try {
            drawSlotsMeasured(screen, graphics);
        } finally {
            CostMeter.leave(before);
        }
    }

    // Fabric's afterExtract runs in menu space. The last card rectangle is in tooltip space.
    private static boolean tooltipCovers(int x, int y, double ratio) {
        if (ratio == 1) return TooltipStyle.covers(x, y, 18, 18);
        int left = (int) Math.floor(x * ratio);
        int top = (int) Math.floor(y * ratio);
        return TooltipStyle.covers(left, top, (int) Math.ceil((x + 18) * ratio) - left,
                (int) Math.ceil((y + 18) * ratio) - top);
    }

    private void drawSlotsMeasured(Screen screen, GuiGraphicsExtractor graphics) {
        if (overlays.isEmpty() || !onSkyblock.getAsBoolean()) {
            return;
        }
        try {
            Optional<Menu> menu = screen instanceof InventoryScreen ? Optional.empty() : state.menu();
            Font font = Minecraft.getInstance().font;
            var player = Minecraft.getInstance().player;
            double toTooltip = MenuScaleHook.frame() / MenuScaleHook.lastTooltipFactor();
            for (SlotWidget widget : SlotWidgets.of(screen)) {
                if (tooltipCovers(widget.getX(), widget.getY(), toTooltip)
                        || extras != null && extras.covers(widget.getX(), widget.getY(), 18, 18)) {
                    continue; // these are drawn after the tooltip and would show through it
                }
                ItemStack stack = widget.slot().getItem();
                if (menu.isPresent() && !(screen instanceof io.github.maltenn.skyblockultimate.platform.menu.ClientOnlyScreen)
                        && !(widget.slot().container instanceof Inventory)) {
                    var guide = overlays.guide(widget.slot().index, menu.get());
                    if (guide.isPresent()) {
                        if (!guide.get().picture().isEmpty()) {
                            int size = stack.isEmpty() ? 16 : 8;
                            int x = widget.getX() + 17 - size, y = widget.getY() + 1;
                            MinecraftPainter painter = hud.painter().begin(graphics);
                            try {
                                painter.item(guide.get().picture(), x, y, size);
                                graphics.fill(x, y, x + size, y + size, 0x70000000);
                                ghostsDrawn++;
                            } finally {
                                painter.end();
                            }
                        }
                        draw(graphics, font, widget, stack, guide.get().mark());
                        continue;
                    }
                }
                if (menu.isPresent() && overlays.hasMenuSlotProviders()
                        && !(widget.slot().container instanceof Inventory)) {
                    var overlay = menu.get().item(widget.slot().index)
                            .flatMap(slot -> overlays.menuSlotDecoration(slot, menu.get()));
                    if (overlay.isPresent()) {
                        draw(graphics, font, widget, stack, overlay.get());
                        if (overlay.get().outline().isEmpty()) continue;
                    }
                }
                Optional<SkyblockItem> item = bridge.read(stack);
                int slot = player != null && widget.slot().container == player.getInventory()
                        ? widget.slot().getContainerSlot() : -1;
                boolean playerSlot = slot >= 0 && slot < 36;
                var mark = playerSlot && overlays.hasPlayerSlotProviders()
                        ? overlays.playerSlotDecoration(slot, item, SlotSurface.INVENTORY)
                        : Optional.<SlotDecoration>empty();
                if (mark.isPresent()) {
                    draw(graphics, font, widget, stack, mark.get());
                } else if (item.isEmpty()) {
                    if (!stack.isEmpty() && menu.isPresent() && overlays.hasIconProviders()) {
                        ItemBridge.Plain plain = bridge.plainOf(stack);
                        overlays.iconDecoration(plain.name(), plain.lore(), menu)
                                .ifPresent(d -> draw(graphics, font, widget, stack, d));
                    }
                } else {
                    Optional<SlotDecoration> decoration = overlays.decoration(item.get(), menu);
                    if (decoration.isPresent()) {
                        draw(graphics, font, widget, stack, decoration.get());
                    }
                }
                if (playerSlot && menu.isPresent() && item.isPresent() && overlays.hasPlayerSlotTints()) {
                    var tint = overlays.playerSlotTint(slot, item.get(), menu.get());
                    if (tint.isPresent()) {
                        int x = widget.getX() + 1, y = widget.getY() + 1;
                        graphics.fill(x, y, x + 16, y + 16, HudHost.slotColor(tint.getAsInt()));
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            if (!overlayFailed) {
                overlayFailed = true;
                LOG.error("Skyblock Ultimate could not draw slot overlays", e);
            }
        }
    }

    /** One mark on a slot of our own menus, which the overlays leave alone. */
    public static void mark(GuiGraphicsExtractor graphics, SlotWidget widget, SlotDecoration decoration) {
        draw(graphics, Minecraft.getInstance().font, widget, widget.slot().getItem(), decoration);
    }

    private static void draw(GuiGraphicsExtractor graphics, Font font, SlotWidget widget, ItemStack stack,
                             SlotDecoration decoration) {
        // The item sits 1 px inside the 18 px slot widget.
        int x = widget.getX() + 1;
        int y = widget.getY() + 1;
        draw(graphics, font, x, y, stack, decoration);
    }

    private static void draw(GuiGraphicsExtractor graphics, Font font, int x, int y, ItemStack stack,
                             SlotDecoration decoration) {
        int count = stack.getCount();
        if (decoration.outline().isPresent()) {
            int color = HudHost.slotColor(decoration.outline().getAsInt());
            graphics.fill(x - 1, y - 1, x + 17, y, color);
            graphics.fill(x - 1, y + 16, x + 17, y + 17, color);
            graphics.fill(x - 1, y, x, y + 16, color);
            graphics.fill(x + 16, y, x + 17, y + 16, color);
        }
        if (decoration.highlight().isPresent()) {
            graphics.fill(x, y, x + 16, y + 16, HudHost.slotColor(decoration.highlight().getAsInt()));
        }
        ItemHooks hooks = installed;
        SlotCorner main = (hooks == null ? SlotCorner.BOTTOM_RIGHT : hooks.overlays.textCorner()).main(count > 1);
        // A bar takes the two rows the letters would stand in, so they move above it.
        int bottom = stack.isBarVisible() ? BAR_ROWS : 0;
        var second = decoration.text().isEmpty() ? Optional.of(SlotCorner.TOP_LEFT) : SlotCorner.second(main, count > 1);
        if (decoration.corner().isPresent() && second.isPresent()) {
            SlotTextFit fit = SlotTextFit.of(decoration.corner().get(), font::width);
            float scale = Math.min(CORNER_SCALE, fit.scale());
            float left = second.get().left() ? x : x + 17 - font.width(fit.text()) * scale;
            float top = second.get().top() ? y : y + 18 - bottom - font.lineHeight * scale;
            graphics.pose().pushMatrix();
            try {
                graphics.pose().translate(left, top);
                graphics.pose().scale(scale, scale);
                graphics.text(font, fit.text(), 0, 0, HudHost.slotColor(0xFF000000 | decoration.cornerRgb()), true);
            } finally {
                graphics.pose().popMatrix();
            }
        }
        if (decoration.text().isPresent()) {
            String text = decoration.text().get();
            int color = HudHost.slotColor(0xFF000000 | decoration.textRgb());
            // Bottom right like the stack count unless the player chose another corner; stacks keep their
            // count there, so ours then goes top left.
            // Never wider than the slot (#505): wide labels shrink, and past half size they are cut.
            SlotTextFit fit = SlotTextFit.of(text, font::width);
            float scale = decoration.small() ? Math.min(SMALL_SCALE, fit.scale()) : fit.scale();
            float left = main.left() ? x : x + 17 - font.width(fit.text()) * scale;
            float top = main.top() ? y : y + 18 - bottom - font.lineHeight * scale;
            if (scale == 1f) {
                graphics.text(font, fit.text(), Math.round(left), Math.round(top), color, true);
            } else {
                graphics.pose().pushMatrix();
                graphics.pose().translate(left, top);
                graphics.pose().scale(scale, scale);
                graphics.text(font, fit.text(), 0, 0, color, true);
                graphics.pose().popMatrix();
            }
        }
    }
}
