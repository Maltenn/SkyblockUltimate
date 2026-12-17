package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.item.ItemSearch;
import io.github.maltenn.skyblockultimate.core.item.MenuPanelRegistry;
import io.github.maltenn.skyblockultimate.core.item.MenuSearchState;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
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
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final int KEY_ESCAPE = 256;
    private static final int KEY_ENTER = 257;
    private static final int KEY_TAB = 258;
    private static final int KEY_BACKSPACE = 259;
    private static final int KEY_KP_ENTER = 335;
    private static final int KEY_F = 70;
    private static final int MOD_CONTROL = 2;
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
    private final MenuSearchState search = new MenuSearchState();
    private int boxX;
    private int boxY;
    private int boxWidth;
    private boolean boxShown;
    private boolean failed;

    public MenuExtras(ItemBridge bridge, MenuPanelRegistry panels, SkyblockState state, BooleanSupplier onSkyblock,
                      BooleanSupplier searchOn, LongSupplier keepSeconds, Supplier<Optional<Prices>> prices, HudHost hud) {
        this.bridge = bridge;
        this.panels = panels;
        this.state = state;
        this.onSkyblock = onSkyblock;
        this.searchOn = searchOn;
        this.keepSeconds = keepSeconds;
        this.prices = prices;
        this.hud = hud;
    }

    public void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?>) {
                search.menuOpen();
                ScreenEvents.afterExtract(screen).register(this::draw);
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
            search.menuClosed(System.nanoTime(), keepSeconds.getAsLong());
        }
    }

    public boolean searchFocused() {
        return boxShown && searching() && search.focused();
    }

    private boolean searching() {
        return searchOn.getAsBoolean() && onSkyblock.getAsBoolean();
    }

    // ---- Input -----------------------------------------------------------------------------------

    private boolean allowKey(Screen screen, KeyEvent event) {
        if (!boxShown || !searching()) {
            return true;
        }
        int key = event.key();
        if (!search.focused()) {
            if (key == KEY_F && (event.modifiers() & MOD_CONTROL) != 0) {
                search.focus(true);
                return false;
            }
            return true;
        }
        switch (key) {
            case KEY_ESCAPE -> {
                return true; // closes the menu as always
            }
            case KEY_BACKSPACE -> search.backspace((event.modifiers() & MOD_CONTROL) != 0);
            case KEY_ENTER, KEY_KP_ENTER, KEY_TAB -> search.focus(false);
            default -> {
                // Typing comes from the key itself: in the 2026-12-17 playtest the character events
                // never reached a container screen, so the box stayed empty. Letters, digits, space and
                // a few marks cover item names; everything else is kept from the menu (inventory key,
                // hotbar numbers) as before.
                int typed = typedChar(key);
                if (typed != 0 && (event.modifiers() & MOD_CONTROL) == 0) {
                    search.type(typed);
                }
            }
        }
        return false;
    }

    /** The character a key types in the search box (US layout, lower case), or 0. */
    static int typedChar(int key) {
        if (key >= 65 && key <= 90) {
            return key + 32; // A..Z -> a..z
        }
        if (key >= 48 && key <= 57) {
            return key; // 0..9
        }
        return switch (key) {
            case 32 -> ' ';
            case 39 -> '\'';
            case 45 -> '-';
            case 46 -> '.';
            default -> 0;
        };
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
        boxShown = false;
        if (!onSkyblock.getAsBoolean()) {
            return;
        }
        boolean wantPanels = !panels.isEmpty();
        boolean wantSearch = searching();
        boolean wantHover = panels.hasHoverProviders() && !(screen instanceof InventoryScreen);
        if (!wantPanels && !wantSearch && !wantHover) {
            return;
        }
        try {
            List<SlotWidget> slots = SlotWidgets.of(screen);
            if (slots.isEmpty()) {
                return;
            }
            int minX = Integer.MAX_VALUE;
            int minY = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            for (SlotWidget slot : slots) {
                // The item sits 1 px inside the 18 px slot widget; the layout below is in item corners.
                minX = Math.min(minX, slot.getX() + 1);
                minY = Math.min(minY, slot.getY() + 1);
                maxX = Math.max(maxX, slot.getX() + 1 + SLOT);
            }
            Theme theme = hud.runtime().theme();
            MinecraftPainter painter = hud.painter().begin(graphics);
            try {
                if (wantSearch) {
                    drawSearch(graphics, painter, theme, slots, minX, minY, maxX);
                }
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
        float x = minX - 8 - PANEL_GAP - size.width();
        boolean right = x < 2;
        if (right) x = Math.max(2, Math.min(maxX + 8 + PANEL_GAP, graphics.guiWidth() - size.width() - 2));
        float y = Math.max(2, Math.min(slot.getY() + 1, graphics.guiHeight() - size.height() - 2));
        painter.pushTransform(x, y, 1);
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
        painter.pushTransform(x, y, 1);
        panels.drawList().replay(painter);
        painter.popTransform();
    }

    private void drawSearch(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme,
                            List<SlotWidget> slots, int minX, int minY, int maxX) {
        ItemSearch query = search.search();
        int matches = 0;
        if (!query.isEmpty()) {
            Prices priceService = prices.get().orElse(null);
            graphics.nextStratum(); // over the item icons
            for (SlotWidget slot : slots) {
                if (io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle.hidden(slot)) {
                    continue; // a hidden filler pane stays hidden while searching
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
                    painter.strokeRect(x - 1, y - 1, SLOT + 2, SLOT + 2, 1, 2,
                            theme.color(ThemeTokens.ACCENT));
                } else {
                    graphics.fill(x, y, x + SLOT, y + SLOT, theme.color(ThemeTokens.DIM));
                }
            }
        }
        // The box sits above the menu's frame, as wide as the slots. A tall menu (six rows) leaves no
        // room there, so the box moves beside the frame, level with the title, instead of covering it.
        int above = minY - 18 - BOX_GAP - BOX_HEIGHT;
        int besideWidth = Math.min(120, minX - 8 - BOX_GAP - 2);
        if (above >= 2 || besideWidth < 80) {
            boxWidth = Math.max(80, maxX - minX);
            boxX = minX;
            boxY = Math.max(2, above);
        } else {
            boxWidth = besideWidth;
            boxX = minX - 8 - BOX_GAP - boxWidth;
            boxY = Math.max(2, minY - 18);
        }
        boxShown = true;
        int surface = theme.color(ThemeTokens.SURFACE);
        int border = search.focused() ? theme.color(ThemeTokens.ACCENT) : theme.color(ThemeTokens.BORDER);
        painter.fillRect(boxX, boxY, boxWidth, BOX_HEIGHT, 4, surface);
        painter.strokeRect(boxX, boxY, boxWidth, BOX_HEIGHT, 1, 4, border);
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
