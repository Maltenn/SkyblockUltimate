package io.github.maltenn.skyblockultimate.platform.item;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.item.ItemSearch;
import io.github.maltenn.skyblockultimate.core.item.MenuPanelRegistry;
import io.github.maltenn.skyblockultimate.core.item.MenuSearchState;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.SizePainter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.Arrival;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen;
import io.github.maltenn.skyblockultimate.platform.menu.ClientOnlyScreen;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.KeyText;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.PackPictures;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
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
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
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
    private static final int BOX_HEIGHT = SearchBox.HEIGHT;
    private static final int BOX_GAP = 4;
    private static final int PANEL_GAP = PanelSpot.FRAME_GAP;
    private static final double TOOLTIP_HOLD_MS = 400;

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
    private Theme solidFrom;
    private Theme solid;
    private boolean boxShown;
    private boolean failed;
    /** Where the cards were drawn this frame, so slot marks do not show through them. */
    private List<Rect> covered = List.of();
    /** The standing panels' place this frame, and the last one while the same menu is open. */
    private Rect panel;
    /** The panels come in from their side of the menu, and glide when they make room or grow. */
    private final Arrival panelArrival = new Arrival();
    private final SizePainter panelSize = new SizePainter();
    private final AlphaPainter panelFade = new AlphaPainter();
    private Mover[] panelAt;
    private Rect lastPanel;
    private final Set<String> noRoomLogged = new HashSet<>();
    private Rect lastHover;
    private Screen lastScreen;
    private int lastGui;
    private Rect tooltip = Rect.EMPTY;
    private ItemTip shownTip;
    private ItemStack tipStack = ItemStack.EMPTY;

    private final MenuButtonsHost buttons;
    private final TakenPress presses = new TakenPress();
    /** How long the server may take to answer a click before the same one counts again. */
    private static final long ANSWER_NANOS = 1_000_000_000L;
    private MenuItem pressed;
    private long pressedAt;

    public MenuExtras(MenuSearchState search, MenuButtonsHost buttons, ItemBridge bridge, MenuPanelRegistry panels, SkyblockState state, BooleanSupplier onSkyblock,
                      BooleanSupplier searchOn, LongSupplier keepSeconds, Supplier<Optional<Prices>> prices, HudHost hud) {
        this.buttons = buttons;
        this.bridge = bridge;
        this.panels = panels;
        this.state = state;
        this.onSkyblock = onSkyblock;
        this.searchOn = searchOn;
        this.keepSeconds = keepSeconds;
        this.prices = prices;
        this.hud = hud;
        this.search = search;
        search.shownWhile(this::searching);
    }

    public void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            // The practice terminals are only the board: no search box and no tabs to hit by mistake.
            if (screen instanceof AbstractContainerScreen<?> && !(screen instanceof ClientOnlyScreen)) {
                search.menuOpen();
                ScreenMouseEvents.allowMouseClick(screen).register(this::allowPress);
                ScreenMouseEvents.allowMouseScroll(screen).register(
                        (current, x, y, horizontal, vertical) -> !wheel(current, x, y, vertical));
                ScreenMouseEvents.allowMouseRelease(screen).register((current, event) -> presses.release(event.button()));
                // 26.4 drains deferred tooltips before afterExtract. Keep every menu extra under them.
                ScreenEvents.afterForeground(screen).register(this::draw);
                ScreenKeyboardEvents.allowKeyPress(screen).register(this::allowKey);
                ScreenKeyboardEvents.allowCharType(screen).register(this::allowChar);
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
        return boxShown && searching() && search.focused()
                || Minecraft.getInstance().gui.screen() instanceof ClientMenuScreen menu && menu.searching();
    }

    /** What the search box holds, for the client game test. */
    public String searchText() {
        return search.text();
    }

    /** Where the search box was last drawn in GUI pixels, if it was, for the client game test. */
    public Optional<Rect> searchBox() {
        return boxShown ? Optional.of(new Rect(boxX, boxY, boxWidth, BOX_HEIGHT)) : Optional.empty();
    }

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

    private boolean allowPress(Screen screen, MouseButtonEvent event) {
        return presses.press(event.button(),
                buttons.allowClick(screen, event) && allowClick(screen, event) && allowColumnClick(screen, event)
                        && allowPanelClick(screen, event));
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

    /** Made once for each theme, so the panels' own caches hold. */
    private Theme solid(Theme theme) {
        if (theme != solidFrom) {
            solidFrom = theme;
            solid = Themes.solidCards(theme);
        }
        return solid;
    }

    private void drawMeasured(Screen screen, GuiGraphicsExtractor graphics) {
        boxShown = false;
        covered = List.of();
        panel = null;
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
            Theme theme = solid(hud.runtime().theme());
            MinecraftPainter painter = hud.painter().begin(graphics);
            try {
                Rect frame = ContainerStyle.frame(screen);
                if (frame == null) {
                    frame = Rect.between(minX - 8, minY - 18, maxX + 8, maxY + 8);
                }
                var rail = buttons.arrange(screen, screen instanceof InventoryScreen ? Optional.empty() : state.menu(),
                        frame, graphics.guiWidth(), graphics.guiHeight());
                // What belongs to the menu comes in with it; clicks land where it will rest.
                painter.pushTransform(ContainerStyle.openingX(screen), ContainerStyle.openingY(screen), 1);
                try {
                    if (wantSearch) {
                        drawSearch(graphics, painter, theme, slots, frame, minX, maxX, rail);
                    }
                    buttons.draw(graphics, painter, theme);
                } finally {
                    painter.popTransform();
                }
                if (rail.side().equals("right")) maxX += (int) rail.occupied().width() + PANEL_GAP;
                if (rail.side().equals("left")) minX -= (int) rail.occupied().width() + PANEL_GAP;
                if (screen != lastScreen || UiFonts.guiScale() != lastGui) {
                    lastScreen = screen;
                    lastGui = UiFonts.guiScale();
                    panels.refresh(); // text is a little wider or narrower at another GUI scale
                    lastPanel = null;
                    TooltipStyle.forget(); // the last screen's tooltip moves nothing here
                }
                tooltip = tooltip();
                List<Rect> taken = new ArrayList<>();
                if (rail.occupied().width() > 0) taken.add(rail.occupied());
                if (boxShown) taken.add(new Rect(boxX, boxY, boxWidth, BOX_HEIGHT));
                Rect hover = wantHover ? drawHover(screen, graphics, painter, theme, frame, taken, rail) : null;
                lastHover = hover;
                if (hover != null) taken.add(hover);
                if (wantPanels) {
                    PanelRoom room = PanelRoom.measure(frame, graphics.guiWidth(), graphics.guiHeight(),
                            rail, searchBox().orElse(Rect.EMPTY), hover);
                    drawPanels(screen, graphics, painter, theme, slots, room, taken, minX);
                }
                if (panel == null) lastPanel = null;
                InventoryColumnHook.at(screen, graphics.mouseX(), graphics.mouseY()).ifPresent(slot -> {
                    var part = InventoryColumnHook.piece(slot).part();
                    part.tip().ifPresent(tip -> showTip(graphics, tip, part.click(), InventoryColumnHook.place(screen, slot)));
                });
                hover = lastHover;
                covered = panel == null ? hover == null ? List.of() : List.of(hover)
                        : hover == null ? List.of(panel) : List.of(panel, hover);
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

    /** Whether a card of ours lies over that part of the menu this frame. */
    boolean covers(int x, int y, int width, int height) {
        for (Rect rect : covered) {
            if (x < rect.right() && x + width > rect.x() && y < rect.bottom() && y + height > rect.y()) {
                return true;
            }
        }
        return false;
    }

    /**
     * What we drew around that menu: search box, buttons and panels. Recipe viewers keep their item list off it. A
     * hovered slot's card is left out, since the list would jump with the pointer.
     */
    public List<Rect> around(Screen screen) {
        if (screen != lastScreen || !onSkyblock.getAsBoolean()) return List.of();
        List<Rect> areas = new ArrayList<>();
        searchBox().ifPresent(areas::add);
        Rect rail = buttons.lastLayout().occupied();
        if (rail.width() > 0) areas.add(rail);
        panelBounds().ifPresent(areas::add);
        return areas;
    }

    /** Where the standing panels were drawn, for the client game test. */
    public Optional<Rect> panelBounds() {
        return Optional.ofNullable(panel);
    }

    /** Where the hovered slot's card was drawn, for the client game test. */
    public Optional<Rect> hoverBounds() {
        return Optional.ofNullable(lastHover);
    }

    /**
     * Where the tooltip lies, in this menu's pixels. It is drawn after us, so this is the last frame's
     * place; it holds a moment after the tooltip went, so panels wait while the pointer crosses an
     * empty slot.
     */
    private static Rect tooltip() {
        int[] at = TooltipStyle.lastShown(TOOLTIP_HOLD_MS);
        if (at == null || at[2] <= 0) {
            return Rect.EMPTY;
        }
        float ratio = (float) (MenuScaleHook.frame() / MenuScaleHook.lastTooltipFactor());
        return new Rect(at[0] / ratio, at[1] / ratio, at[2] / ratio, at[3] / ratio);
    }

    /** Draws the hovered slot's card on the free side of its tooltip and returns its place, if there is one. */
    private Rect drawHover(Screen screen, GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme,
                           Rect frame, List<Rect> taken, MenuButtonsLayout rail) {
        if (!(screen instanceof AbstractContainerScreenInvoker invoker)) return null;
        SlotWidget slot = invoker.sbu$hoveredSlot();
        if (slot == null || slot.slot().container instanceof Inventory || slot.slot().getItem().isEmpty()) return null;
        Menu menu = state.menu().orElse(null);
        if (menu == null) return null;
        var item = menu.item(slot.slot().index);
        if (item.isEmpty()) return null;
        // As wide as the wider side, so it lies on the menu only when the tooltip takes that side.
        PanelRoom room = PanelRoom.measure(frame, graphics.guiWidth(), graphics.guiHeight(), rail,
                searchBox().orElse(Rect.EMPTY), null);
        boolean fits = room.maxWidth() >= PanelRoom.MIN_WIDTH;
        Size size = panels.hover(menu, item.get(), Minecraft.getInstance().hasShiftDown(), theme, layout,
                fits ? room.maxWidth() : Float.POSITIVE_INFINITY,
                fits ? Math.min(room.left().height(), room.right().height()) : graphics.guiHeight() - 2 * PanelSpot.MARGIN);
        if (size.width() <= 0) return null;
        Rect side = room.hoverSide(size.width());
        float x = side == room.left() ? side.right() - size.width() : side.x();
        x = Math.max(PanelSpot.MARGIN, Math.min(x, graphics.guiWidth() - size.width() - PanelSpot.MARGIN));
        List<Rect> keepOff = new ArrayList<>(taken);
        keepOff.add(new Rect(slot.getX(), slot.getY(), slot.getWidth(), slot.getHeight()));
        Rect at = new PanelSpot(new Rect(x, slot.getY() + 1, size.width(), size.height()), frame, tooltip, keepOff, true,
                graphics.guiWidth(), graphics.guiHeight()).place(null);
        if (buttons.lastLayout().occupied().intersects(at)) return null;
        graphics.nextStratum(); // it may lie over the menu's items
        painter.pushTransform(at.x(), at.y(), 1);
        panels.hoverDrawList().replay(painter);
        painter.popTransform();
        return at;
    }

    private void drawPanels(Screen screen, GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme,
                            List<SlotWidget> slots, PanelRoom room, List<Rect> taken, int minX) {
        Optional<Menu> menu = screen instanceof InventoryScreen ? Optional.empty() : state.menu();
        List<SkyblockItem> items = new ArrayList<>();
        for (SlotWidget slot : slots) {
            if (slot.slot().container instanceof Inventory) {
                continue;
            }
            bridge.read(slot.slot().getItem()).ifPresent(items::add);
        }
        Size size = panels.update(new MenuContents(menu, items), theme, layout, room);
        if (panels.naturalWidth() <= 0) return;
        Rect at = room.place(size, panels.naturalWidth(), room.frame().y(), tooltip, taken, lastPanel,
                graphics.mouseX(), graphics.mouseY());
        if (at == null) {
            String title = screen.getTitle().getString();
            if (noRoomLogged.add(title)) {
                LOG.debug("No room for panels beside {}: need {} px, available {} px",
                        title, panels.naturalWidth(), room.maxWidth());
            }
            return;
        }
        panel(painter, theme, size, at, room.frame());
        panel = lastPanel = at;
        if (at.contains(graphics.mouseX(), graphics.mouseY())) {
            panels.partAt(graphics.mouseX() - at.x(), graphics.mouseY() - at.y()).ifPresent(part -> {
                part.tip().ifPresent(tip -> showTip(graphics, tip, part.click(), at));
                if (!part.slots().isEmpty()) outline(graphics, painter, theme, slots, part.slots());
                if (part.card().isPresent()) drawCard(graphics, painter, theme, part, room.frame(), taken, at, minX);
            });
        }
    }

    private void panel(MinecraftPainter painter, Theme theme, Size size, Rect at, Rect frame) {
        float there = panelArrival.time(hud.clock(), Motion.PAGE_MS);
        MotionStyle style = hud.clock().style();
        float[] want = {at.x(), at.y(), size.width(), size.height()};
        if (panelAt == null) {
            panelAt = new Mover[] {new Mover(hud.clock(), at.x()), new Mover(hud.clock(), at.y()),
                    new Mover(hud.clock(), size.width()), new Mover(hud.clock(), size.height())};
        }
        boolean moving = false;
        for (int i = 0; i < want.length; i++) {
            if (there <= 0) {
                panelAt[i].snap(want[i]);
            } else {
                panelAt[i].to(want[i], Motion.SWITCH_MS, 0);
            }
            moving |= panelAt[i].moving();
        }
        if (there >= 1 && !moving) {
            painter.pushTransform(at.x(), at.y(), 1);
            panels.drawList().replay(painter);
            painter.popTransform();
            return;
        }
        boolean pixel = Surfaces.pixel(theme);
        float side = at.x() < frame.x() ? -1 : 1; // out from behind the menu's edge
        float solid = style.solid(there, Easing.EASE_OUT);
        float way = style.way(there);
        Painter target = solid >= 1 ? painter : panelFade.wrap(painter, solid);
        target.pushTransform(at.x() + Motion.px(panelAt[0].value() - at.x(), pixel)
                        + Motion.px(style.x(way, Motion.SLIDE_MENU, -side), pixel),
                at.y() + Motion.px(panelAt[1].value() - at.y(), pixel)
                        + Motion.px(style.y(way, Motion.SLIDE_MENU, 0), pixel), 1);
        if (panelAt[2].moving() || panelAt[3].moving()) {
            panels.drawList().replay(panelSize.begin(target, size.width(), size.height(),
                    Motion.px(panelAt[2].value(), pixel), Motion.px(panelAt[3].value(), pixel)));
            panelSize.end();
        } else {
            panels.drawList().replay(target);
        }
        target.popTransform();
    }

    /** Shows which slots of the menu the row under the pointer is about. */
    private static void outline(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme,
                                List<SlotWidget> slots, List<Integer> about) {
        graphics.nextStratum(); // over the item icons
        for (SlotWidget slot : slots) {
            if (slot.slot().container instanceof Inventory || !about.contains(slot.slot().index)) continue;
            painter.strokeRect(slot.getX(), slot.getY(), SLOT + 2, SLOT + 2, 1, 0, theme.color(ThemeTokens.FOCUS_RING));
        }
    }

    /** The card of the panel row under the pointer, on the other side of the menu like a slot's. */
    private void drawCard(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme, PanelPart part,
                          Rect frame, List<Rect> taken, Rect row, int minX) {
        Size size = panels.card(part, Minecraft.getInstance().hasShiftDown(), theme, layout,
                graphics.guiHeight() - 2 * PanelSpot.MARGIN);
        if (size.width() <= 0) return;
        List<Rect> keepOff = new ArrayList<>(taken);
        keepOff.add(row);
        Rect at = new PanelSpot(new Rect(Math.max(2, minX - 8 - PANEL_GAP - size.width()), frame.y(), size.width(), size.height()),
                frame, Rect.EMPTY, keepOff, true, graphics.guiWidth(), graphics.guiHeight()).place(null);
        if (at.intersects(row)) return;
        graphics.nextStratum(); // it may lie over the menu's items
        painter.pushTransform(at.x(), at.y(), 1);
        panels.hoverDrawList().replay(painter);
        painter.popTransform();
        lastHover = at;
    }

    /** The last tooltip a part of a card showed. */
    public Optional<ItemTip> shownTip() {
        return Optional.ofNullable(shownTip);
    }

    /** The tooltip a remembered item gets: a stand-in stack goes the way of every other tooltip. */
    private void showTip(GuiGraphicsExtractor graphics, ItemTip tip, Optional<MenuButton> click, Rect card) {
        var client = Minecraft.getInstance();
        if (!client.player.containerMenu.getCarried().isEmpty()) return;
        if (!tip.equals(shownTip)) {
            shownTip = tip;
            tipStack = PackPictures.tag(TipStack.of(tip, hud.painter().stack(tip.itemId())), tip.itemId());
        }
        List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(client, tipStack));
        click.ifPresent(button -> lines.add(Component.literal("Click · " + button.label())
                .withStyle(style -> style.withColor(0xAAAAAA).withItalic(false).withInsertion(TooltipStyle.TRAY))));
        float ratio = (float) (MenuScaleHook.frame() / MenuScaleHook.lastTooltipFactor());
        TooltipStyle.remembered(tipStack, new Rect(card.x() * ratio, card.y() * ratio,
                card.width() * ratio, card.height() * ratio));
        graphics.setTooltipForNextFrame(client.font, lines, tipStack.getTooltipImage(), graphics.mouseX(), graphics.mouseY());
    }

    /** Over a card that does not show all its rows the wheel moves them. */
    private boolean wheel(Screen screen, double x, double y, double vertical) {
        return panel != null && screen == lastScreen && vertical != 0 && onSkyblock.getAsBoolean()
                && panel.contains((float) x, (float) y)
                && panels.wheel((float) x - panel.x(), (float) y - panel.y(), vertical > 0 ? -2 : 2);
    }

    /** A click on a picture of worn equipment never reaches the game: nothing can be put there. */
    private boolean allowColumnClick(Screen screen, MouseButtonEvent event) {
        if (!onSkyblock.getAsBoolean()) return true;
        var slot = InventoryColumnHook.at(screen, event.x(), event.y());
        if (slot.isEmpty()) return true;
        var player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu.getCarried().isEmpty()) {
            InventoryColumnHook.piece(slot.getAsInt()).part().click().ifPresent(button -> buttons.press(button, event));
        }
        return false;
    }

    private boolean allowPanelClick(Screen screen, MouseButtonEvent event) {
        if (panel == null || screen != lastScreen || !onSkyblock.getAsBoolean()
                || !panel.contains((float) event.x(), (float) event.y())) {
            return true;
        }
        var player = Minecraft.getInstance().player;
        var part = panels.partAt((float) event.x() - panel.x(), (float) event.y() - panel.y());
        var local = part.flatMap(PanelPart::local);
        if (player == null || !player.containerMenu.getCarried().isEmpty()) {
            // Beside the menu a click throws the carried stack on the ground, so a card never lets one through.
            var frame = ContainerStyle.frame(screen);
            return part.filter(p -> p.click().isPresent() || p.local().isPresent() || p.press().isPresent()).isEmpty()
                    && frame != null && frame.contains((float) event.x(), (float) event.y());
        }
        if (local.isPresent()) {
            if (io.github.maltenn.skyblockultimate.platform.ui.MouseButtons.toolkit(event) == 0) {
                local.get().run();
                panels.refresh();
            }
            return false;
        }
        var press = part.flatMap(PanelPart::press);
        if (press.isPresent()) {
            if (io.github.maltenn.skyblockultimate.platform.ui.MouseButtons.toolkit(event) == 0) press(screen, press.get());
            return false;
        }
        var click = part.flatMap(PanelPart::click);
        if (click.isEmpty()) {
            return true;
        }
        buttons.press(click.get(), event);
        return false;
    }

    /**
     * One click on a panel is one click on the menu's own item. A second one before the menu changed is dropped: on a pet
     * it would undo the first.
     */
    private void press(Screen screen, MenuItem item) {
        long now = System.nanoTime();
        if (item.equals(pressed) && now - pressedAt < ANSWER_NANOS) return;
        if (!(screen instanceof ContainerScreen menu) || !SlotPress.available() || Minecraft.getInstance().player == null
                || menu.getMenu() != Minecraft.getInstance().player.containerMenu
                || !state.menu().flatMap(open -> open.item(item.slot())).equals(Optional.of(item))) return;
        if (SlotPress.click(menu, item)) {
            pressed = item;
            pressedAt = now;
        }
    }

    private void drawSearch(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme,
                            List<SlotWidget> slots, Rect frame, int minX, int maxX, MenuButtonsLayout rail) {
        int frameY = (int) frame.y();
        ItemSearch query = search.search();
        int matches = 0;
        if (!query.isEmpty()) {
            Prices priceService = prices.get().orElse(null);
            graphics.nextStratum(); // over the item icons
            for (SlotWidget slot : slots) {
                if (ContainerStyle.hidden(slot)) {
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
                    painter.strokeRect(x - 1, y - 1, SLOT + 2, SLOT + 2, 1, Surfaces.round(theme, 2),
                            theme.color(ThemeTokens.ACCENT));
                } else {
                    painter.fillRect(x, y, SLOT, SLOT, 0, theme.color(ThemeTokens.DIM));
                }
            }
        }
        // The box sits above the menu's frame, as wide as it. A tall menu (six rows) leaves no
        // room there, so the box moves beside the frame, level with the title, instead of covering it.
        // Tabs standing on the menu push the box up (round 10); a list on the left takes the place beside it.
        int over = rail.tabs().stream().mapToInt(tab -> frameY - (int) tab.y()).max().orElse(0);
        int above = frameY - Math.max(0, over) - BOX_GAP - BOX_HEIGHT;
        int besideWidth = rail.side().equals("left") ? 0 : Math.min(120, minX - 8 - BOX_GAP - 2);
        if (above >= 2) {
            boxWidth = Math.max(80, (int) frame.width());
            boxX = (int) frame.x();
            boxY = above;
        } else if (besideWidth < 80) {
            // No room anywhere (320 x 240, or a list on the left): the end of the title's row, so the title stays readable.
            boxWidth = 80;
            boxX = maxX - boxWidth;
            boxY = 2;
        } else {
            boxWidth = besideWidth;
            boxX = minX - 8 - BOX_GAP - boxWidth;
            boxY = Math.max(2, frameY);
        }
        boxShown = true;
        SearchBox.draw(painter, theme, boxX, boxY, boxWidth, search.text(), search.focused(), "Search", "Ctrl+F",
                Integer.toString(matches));
    }
}
