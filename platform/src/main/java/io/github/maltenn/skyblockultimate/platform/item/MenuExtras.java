package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.item.ItemSearch;
import io.github.maltenn.skyblockultimate.core.item.MenuPanelRegistry;
import io.github.maltenn.skyblockultimate.core.item.MenuSearchState;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.KeyText;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What the mod adds around an open menu: the panels beside it ({@code MenuPanels}, such as the
 * menu's value) and the search box above it, which fades out every slot that does not match.
 * Both are drawn with the HUD's painter and theme. The search box is our own drawing, not a vanilla
 * text field, so it looks like the rest of the mod; while it has focus it takes the keyboard (so
 * typing "e" does not close the menu). Ctrl+F focuses it. Any failure is logged once and the menu
 * keeps working.
 */
public final class MenuExtras {
    private static final Id COST = Id.of("drawing.menu_extras");
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final int SLOT = 16;
    private static final int BOX_HEIGHT = 14;
    private static final int BOX_GAP = 4;
    private static final int PANEL_GAP = 6;

    private final ItemBridge bridge;
    private final MenuPanelRegistry panels;
    private final SkyblockState state;
    private final BooleanSupplier onSkyblock;
    private final BooleanSupplier searchOn;
    private final LongSupplier keepSeconds;
    private final Supplier<Optional<Prices>> prices;
    private final HudHost hud;
    private final ElementLayout layout = new ElementLayout(new MinecraftTextMeasurer());
    private final MenuSearchState search;
    private int boxX;
    private int boxY;
    private int boxWidth;
    private boolean boxShown;
    private boolean failed;

    private final MenuButtonsHost buttons;

    public MenuExtras(MenuSearchState search, MenuButtonsHost buttons, ItemBridge bridge, MenuPanelRegistry panels, SkyblockState state, BooleanSupplier onSkyblock,
                      BooleanSupplier searchOn, LongSupplier keepSeconds, Supplier<Optional<Prices>> prices, HudHost hud) {
        this.search = search;
        this.buttons = buttons;
        this.bridge = bridge;
        this.panels = panels;
        this.state = state;
        this.onSkyblock = onSkyblock;
        this.searchOn = searchOn;
        search.bind(this::searching, () -> {
            panels.invalidate();
            buttons.invalidate();
        });
        this.keepSeconds = keepSeconds;
        this.prices = prices;
        this.hud = hud;
    }

    public void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?>) {
                search.menuOpen();
                ScreenMouseEvents.allowMouseClick(screen).register(buttons::allowClick);
                // 26.4 drains deferred tooltips before afterExtract. Keep every menu extra under them.
                ScreenEvents.afterForeground(screen).register(this::draw);
                ScreenKeyboardEvents.allowKeyPress(screen).register(this::allowKey);
                ScreenKeyboardEvents.allowCharType(screen).register(this::allowChar);
                ScreenMouseEvents.allowMouseClick(screen).register(this::allowClick);
            }
        });
    }

    /** Call once per client tick: clears the search a while after the last menu closed. */
    public void tick(Minecraft client) {
        if (client.gui.screen() instanceof AbstractContainerScreen<?>) {
            search.menuOpen();
        } else {
            buttons.close();
            search.menuClosed(System.nanoTime(), keepSeconds.getAsLong());
        }
    }

    public boolean searchFocused() {
        return boxShown && searching() && search.focused();
    }

    /** What the search box holds, for the client game test. */
    public String searchText() {
        return search.text();
    }

    /** Where the search box was last drawn in GUI pixels, if it was, for the client game test. */
    public Optional<Rect> searchBox() {
        return boxShown ? Optional.of(new Rect(boxX, boxY, boxWidth, BOX_HEIGHT)) : Optional.empty();
    }

    private Rect panelBounds = Rect.EMPTY;
    private Rect previewBounds = Rect.EMPTY;

    public Rect panelBounds() { return panelBounds; }
    public Rect previewBounds() { return previewBounds; }

    private boolean searching() {
        return searchOn.getAsBoolean() && onSkyblock.getAsBoolean();
    }

    // ---- Input -----------------------------------------------------------------------------------

    private boolean allowKey(Screen screen, KeyEvent event) {
        if (!boxShown || !searching()) {
            return true;
        }
        boolean ctrl = event.hasControlDown() || event.hasControlDownWithQuirk();
        if (!search.focused()) {
            // Ctrl+F by the letter the key makes, so it follows the keyboard layout.
            if (ctrl && Character.toLowerCase(event.keycode()) == 'f') {
                search.focus(true);
                return false;
            }
            return true;
        }
        if (event.isEscape()) {
            return true; // closes the menu as always
        }
        if (event.key() == InputConstants.KEY_BACKSPACE) {
            search.backspace(ctrl);
        } else if (event.isConfirmation() || event.isCycleFocus()) {
            search.focus(false);
        } else {
            // Minecraft 26.4 (SDL3) sends no character events to a menu, so the box types from the
            // key itself (KeyText). Everything else is kept from the menu while typing: the
            // inventory key, hotbar numbers and drop key must not act on the menu.
            int typed = KeyText.typed(event);
            if (typed != 0) {
                search.type(typed);
            }
        }
        return false;
    }

    private boolean allowChar(Screen screen, CharacterEvent event) {
        if (!boxShown || !searching() || !search.focused()) {
            return true;
        }
        return false; // typed from the key press (allowKey), so a character event must not add it twice
    }

    private boolean allowClick(Screen screen, MouseButtonEvent event) {
        if (!boxShown || !searching()) {
            return true;
        }
        boolean inside = event.x() >= boxX && event.x() < boxX + boxWidth && event.y() >= boxY
                && event.y() < boxY + BOX_HEIGHT;
        if (inside) {
            search.focus(true);
            if (io.github.maltenn.skyblockultimate.platform.ui.MouseButtons.right(event)) {
                search.clear(); // right-click clears, like the creative search
            }
            return false;
        }
        search.focus(false);
        return true;
    }

    // ---- Drawing ---------------------------------------------------------------------------------

    private void draw(Screen screen, GuiGraphicsExtractor graphics) {
        Id before = CostMeter.enter(COST);
        try {
            drawMeasured(screen, graphics);
        } finally {
            CostMeter.leave(before);
        }
    }

    private void drawMeasured(Screen screen, GuiGraphicsExtractor graphics) {
        panelBounds = previewBounds = Rect.EMPTY;
        boxShown = false;
        if (!onSkyblock.getAsBoolean()) {
            return;
        }
        boolean wantPanels = !panels.isEmpty();
        boolean wantSearch = searching();
        boolean wantHover = panels.hasHoverProviders() && !(screen instanceof InventoryScreen);
        try {
            List<SlotWidget> slots = SlotWidgets.of(screen);
            if (slots.isEmpty()) {
                return;
            }
            int minX = Integer.MAX_VALUE;
            int minY = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxY = Integer.MIN_VALUE;
            for (SlotWidget slot : slots) {
                // The item sits 1 px inside the 18 px slot widget; the layout below is in item corners.
                minX = Math.min(minX, slot.getX() + 1);
                minY = Math.min(minY, slot.getY() + 1);
                maxX = Math.max(maxX, slot.getX() + 1 + SLOT);
                maxY = Math.max(maxY, slot.getY() + 1 + SLOT);
            }
            Theme theme = hud.runtime().theme();
            MinecraftPainter painter = hud.painter().begin(graphics);
            try {
                Rect frame = io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle.frame(screen);
                if (frame == null) {
                    frame = Rect.between(minX - 8, minY - 18, maxX + 8, maxY + 8);
                }
                var rail = buttons.arrange(screen, screen instanceof InventoryScreen ? Optional.empty() : state.menu(),
                        frame, graphics.guiWidth(), graphics.guiHeight());
                if (wantSearch) {
                    boolean filtered = screen instanceof io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen local
                            && local.owner().value().equals("items.storage");
                    drawSearch(filtered, graphics, painter, theme, slots, minX, (int) frame.y(), maxX, rail);
                }
                buttons.draw(graphics, painter, theme);
                if (rail.side().equals("right")) maxX += (int) rail.occupied().width() + PANEL_GAP;
                if (rail.side().equals("left")) minX -= (int) rail.occupied().width() + PANEL_GAP;
                boolean usingRight = wantHover && drawHover(screen, graphics, painter, theme, minX, maxX);
                if (wantPanels && !usingRight) {
                    drawPanels(screen, graphics, painter, theme, slots, minY, maxX, minX);
                }
            } finally {
                painter.end();
            }
        } catch (RuntimeException | LinkageError e) {
            if (!failed) {
                failed = true;
                LOG.error("Skyblock Ultimate could not draw the menu search or panels", e);
            }
        }
    }

    /** Returns true when the hover card occupies the ordinary panels' side. */
    private boolean drawHover(Screen screen, GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme,
                              int minX, int maxX) {
        if (!(screen instanceof AbstractContainerScreenInvoker invoker)) return false;
        SlotWidget slot = invoker.sbu$hoveredSlot();
        if (slot == null || slot.slot().container instanceof Inventory || slot.slot().getItem().isEmpty()) return false;
        Menu menu = state.menu().orElse(null);
        if (menu == null) return false;
        var item = menu.item(slot.slot().index);
        if (item.isEmpty()) return false;
        Size size = panels.hover(menu, item.get(), Minecraft.getInstance().hasShiftDown(), theme, layout);
        if (size.width() <= 0) return false;
        // At GUI scale 4 the nine-column preview is wider than the left margin.
        // Keep the right rail clickable and reserve the space below the preview for results.
        if (buttons.lastLayout().side().equals("right") && minX - 8 - PANEL_GAP - size.width() < 2) {
            float top = boxShown && boxX < minX ? boxY + BOX_HEIGHT + PANEL_GAP : 2;
            previewBounds = MenuButtonsLayout.leftCard(minX - 8 - PANEL_GAP, top, graphics.guiHeight(), size);
            if (previewBounds.width() == 0) return false;
            painter.pushTransform(previewBounds.x(), previewBounds.y(), previewBounds.width() / size.width());
            panels.hoverDrawList().replay(painter);
            painter.popTransform();
            return false;
        }
        float x = minX - 8 - PANEL_GAP - size.width();
        boolean right = x < 2;
        if (right) x = Math.max(2, Math.min(maxX + 8 + PANEL_GAP, graphics.guiWidth() - size.width() - 2));
        float y = Math.max(2, Math.min(slot.getY() + 1, graphics.guiHeight() - size.height() - 2));
        if (buttons.lastLayout().occupied().intersects(new Rect(x, y, size.width(), size.height()))) return false;
        painter.pushTransform(x, y, 1);
        previewBounds = new Rect(x, y, size.width(), size.height());
        panels.hoverDrawList().replay(painter);
        painter.popTransform();
        return right;
    }

    private void drawPanels(Screen screen, GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme,
                            List<SlotWidget> slots, int minY, int maxX, int minX) {
        Optional<Menu> menu = screen instanceof InventoryScreen ? Optional.empty() : state.menu();
        List<SkyblockItem> items = new ArrayList<>();
        for (SlotWidget slot : slots) {
            if (slot.slot().container instanceof Inventory) {
                continue;
            }
            bridge.read(slot.slot().getItem()).ifPresent(items::add);
        }
        Size size = panels.update(new MenuContents(menu, items), theme, layout);
        if (size.width() <= 0) {
            return;
        }
        // Right of the menu's frame (slots sit 8 pixels inside it), or left when there is no room.
        float x = maxX + 8 + PANEL_GAP;
        if (x + size.width() > graphics.guiWidth() - 2) {
            x = Math.max(2, minX - 8 - PANEL_GAP - size.width());
        }
        float y = Math.max(2, minY - 18);
        var candidate = new Rect(x, y, size.width(), size.height());
        if (x < minX && buttons.lastLayout().side().equals("right")) {
            float top = Math.max(y, previewBounds.bottom() + PANEL_GAP);
            if (boxShown && boxX < minX) top = Math.max(top, boxY + BOX_HEIGHT + PANEL_GAP);
            candidate = MenuButtonsLayout.leftCard(minX - 8 - PANEL_GAP, top, graphics.guiHeight(), size);
            if (candidate.width() == 0) return;
        }
        if (buttons.lastLayout().occupied().intersects(candidate) || previewBounds.intersects(candidate)
                || x < minX && candidate.right() > minX - 8) return;
        panelBounds = candidate;
        painter.pushTransform(candidate.x(), candidate.y(), candidate.width() / size.width());
        panels.drawList().replay(painter);
        painter.popTransform();
    }

    private void drawSearch(boolean filtered, GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme,
                            List<SlotWidget> slots, int minX, int frameY, int maxX, MenuButtonsLayout rail) {
        ItemSearch query = search.search();
        int matches = 0;
        if (!query.isEmpty()) {
            Prices priceService = prices.get().orElse(null);
            graphics.nextStratum(); // over the item icons
            for (SlotWidget slot : slots) {
                if (io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle.hidden(slot)) {
                    continue; // a hidden filler pane stays hidden while searching
                }
                // The browser already filtered before merging. Rechecking rendered names loses
                // lore-only matches and applies price thresholds to the wrong stack size.
                if (filtered && !(slot.slot().container instanceof Inventory)) {
                    if (slot.slot().index >= 9 && !slot.slot().getItem().isEmpty()) matches++;
                    continue;
                }
                ItemStack stack = slot.slot().getItem();
                int x = slot.getX() + 1;
                int y = slot.getY() + 1;
                boolean match;
                if (stack.isEmpty()) {
                    match = false;
                } else {
                    Optional<SkyblockItem> item = bridge.read(stack);
                    match = item.isPresent()
                            ? query.matches(item.get(), i -> priceService == null ? OptionalDouble.empty() : priceService.value(i))
                            : query.matchesPlain(stack.getHoverName().getString(), List.of());
                }
                if (match) {
                    matches++;
                    painter.strokeRect(x - 1, y - 1, SLOT + 2, SLOT + 2, 1, Surfaces.round(theme, 2),
                            theme.color(ThemeTokens.ACCENT));
                } else {
                    painter.fillRect(x, y, SLOT, SLOT, 0, theme.color(ThemeTokens.DIM));
                }
            }
        }
        // The box sits above the menu's frame, as wide as the slots. A tall menu (six rows) leaves no
        // room there, so the box moves beside the frame, level with the title, instead of covering it.
        // Tabs standing on the menu push the box up (round 10); a list on the left takes the place beside it.
        int over = buttons.topLayout().tabs().stream().mapToInt(tab -> frameY - (int) tab.y()).max().orElse(0);
        int above = frameY - Math.max(0, over) - BOX_GAP - BOX_HEIGHT;
        int besideWidth = rail.side().equals("left") ? 0 : Math.min(120, minX - 8 - BOX_GAP - 2);
        if (above >= 2 || besideWidth < 80) {
            boxWidth = Math.max(80, maxX - minX);
            boxX = minX;
            boxY = Math.max(2, above);
        } else {
            boxWidth = besideWidth;
            boxX = minX - 8 - BOX_GAP - boxWidth;
            boxY = Math.max(2, frameY);
        }
        boxShown = true;
        int surface = theme.color(ThemeTokens.SURFACE);
        int border = search.focused() ? theme.color(ThemeTokens.ACCENT) : theme.color(ThemeTokens.BORDER);
        if (Surfaces.blocky(theme)) {
            Surfaces.fill(painter, theme, Surfaces.Kind.SUNKEN, boxX, boxY, boxWidth, BOX_HEIGHT, 0,
                    theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
            painter.strokeRect(boxX - 1, boxY - 1, boxWidth + 2, BOX_HEIGHT + 2, 1, 0,
                    search.focused() ? border : theme.color(ThemeTokens.PIXEL_OUTLINE));
        } else {
            painter.fillRect(boxX, boxY, boxWidth, BOX_HEIGHT, 4, surface);
            painter.strokeRect(boxX, boxY, boxWidth, BOX_HEIGHT, 1, 4, border);
        }
        String text = search.text();
        float textY = boxY + 3;
        if (text.isEmpty()) {
            painter.text(search.focused() ? "" : "Search  (Ctrl+F)", boxX + 5, textY, 1,
                    theme.color(ThemeTokens.TEXT_MUTED), false, TextShadow.NONE);
        } else {
            painter.text(text, boxX + 5, textY, 1, theme.color(ThemeTokens.TEXT), false, TextShadow.NONE);
            String count = Integer.toString(matches);
            float countWidth = Minecraft.getInstance().font.width(count);
            painter.text(count, boxX + boxWidth - 5 - countWidth, textY, 1, theme.color(ThemeTokens.ACCENT_TEXT), false,
                    TextShadow.NONE);
        }
        if (search.focused() && (System.currentTimeMillis() / 500) % 2 == 0) {
            float caretX = boxX + 5 + Minecraft.getInstance().font.width(text) + 1;
            painter.fillRect(caretX, boxY + 3, 1, 8, 0, theme.color(ThemeTokens.ACCENT));
        }
    }
}
