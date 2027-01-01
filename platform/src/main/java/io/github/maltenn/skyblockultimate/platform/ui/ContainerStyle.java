package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.item.MenuLayout;
import io.github.maltenn.skyblockultimate.core.item.MenuLook;
import io.github.maltenn.skyblockultimate.core.ui.ContainerLook;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import io.github.maltenn.skyblockultimate.platform.item.InventoryPartsHook;
import io.github.maltenn.skyblockultimate.platform.item.ItemBridge;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen;
import io.github.maltenn.skyblockultimate.platform.menu.SkyblockMenus;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ServerArt;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.CartographyTableScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Our look on the player inventory, chests and SkyBlock chest menus (design-language.md sections
 * 9.4 and 9.5; slot states from 6.2). It only draws: every slot keeps its position, every click,
 * key and tooltip goes where vanilla sends it, and nothing is sent to the server.
 *
 * <p>The mixins call in at four places, each optional:
 * <ul>
 *   <li>the container texture's blit ({@link #background}): our panels, wells, rarity floors and
 *       the player model recess are drawn instead; the vanilla texture is skipped only when ours
 *       was drawn;</li>
 *   <li>the labels ({@link #labels}): the title in Oxanium, the "Inventory" label removed;</li>
 *   <li>the slot highlight ({@link #highlight}): the lit hover well behind the item instead of
 *       vanilla's white squares;</li>
 *   <li>a confirmed filler slot ({@link #hidden}): its item, highlight and tooltip are not drawn;
 *       its click still goes to the server as normal.</li>
 * </ul>
 * The last three act only in a frame whose background we drew, so if the texture hook did not
 * apply, the whole screen stays vanilla. Any failure is logged once and switches the look off for
 * the rest of the session. Client thread only.
 */
public final class ContainerStyle {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    /** Implemented by each mixin target, so {@code /sbu status} can tell which hooks applied. */
    public interface Applied {
    }

    /** The vanilla frame of a container screen; added to {@link AbstractContainerScreen} by a mixin. */
    public interface Frame {
        int sbuLeft();

        int sbuTop();

        int sbuWidth();

        int sbuHeight();

        /** Where the game puts the title, from the frame's corner. */
        int sbuTitleX();

        int sbuTitleY();
    }

    /** Where the open menu's panel is on the screen, or {@code null} when that is not known. */
    public static io.github.maltenn.skyblockultimate.api.ui.Rect frame(Screen screen) {
        if (!(screen instanceof Frame f)) {
            return null;
        }
        int cut = instance != null && instance.drawn == screen ? instance.titleShift : 0;
        return new io.github.maltenn.skyblockultimate.api.ui.Rect(f.sbuLeft(), f.sbuTop() + cut, f.sbuWidth(),
                f.sbuHeight() - cut);
    }

    /** Whether the menu drawn last has our panel; else it is the game's light grey one. */
    public static boolean ours() {
        return instance != null && !instance.plan.isEmpty();
    }

    /** The space between the chest panel and the inventory panel under it, in GUI pixels. */
    private static final int PANEL_GAP = 4;
    /** Panel edge to the slot cells next to the gap; vanilla leaves 13 px there in all. */
    private static final int GAP_PAD = 4;
    private static final int CACHE_SIZE = 512;

    private static ContainerStyle instance;
    private static Optional<MenuLayout> forcedLayout = Optional.empty();
    private static boolean forcedSkyblock;

    private final HudHost hud;
    private final Kernel kernel;
    private final SkyblockState state;
    private final BooleanSupplier onSkyblock;
    private final Supplier<List<MenuLayout>> layouts;
    private final ItemBridge bridge;

    /** The screen whose background we drew this frame; the other hooks only act for it. */
    private Screen drawn;
    /** How far the chest panel's top (and its title) moved down this frame (Lite cuts off empty filler rows). */
    private int titleShift;
    private final Map<SlotWidget, Entry> plan = new IdentityHashMap<>();
    private final Map<ItemStack, Info> infos = new IdentityHashMap<>();
    private final List<SlotWidget> widgets = new ArrayList<>();
    private List<MenuLayout> layoutsSeen;
    private Map<String, MenuLayout> byType = Map.of();
    private long panels;
    private java.lang.ref.WeakReference<Screen> risingScreen = new java.lang.ref.WeakReference<>(null);
    private double risingSince;
    /** Whether this frame's pose is pushed for the opening rise; popped when the screen is drawn. */
    private boolean risen;
    private boolean failed;

    /** How one slot draws this frame. */
    private record Entry(MenuLook.Treatment treatment, int rarityRgb) {
    }

    /** What a stack shows, read once per stack instance and checked against its name and count. */
    private record Info(Object customName, int count, String name, String vanillaId, int rarityRgb) {
    }

    private ContainerStyle(HudHost hud, Kernel kernel, SkyblockState state, BooleanSupplier onSkyblock,
            Supplier<List<MenuLayout>> layouts, ItemBridge bridge) {
        this.hud = hud;
        this.kernel = kernel;
        this.state = state;
        this.onSkyblock = onSkyblock;
        this.layouts = layouts;
        this.bridge = bridge;
    }

    /**
     * Turns the look on. Until this runs (and after a failure) every hook leaves the screen vanilla.
     *
     * @param layouts the data repository's confirmed menu layouts, asked once per frame
     */
    public static void install(HudHost hud, Kernel kernel, SkyblockState state, BooleanSupplier onSkyblock,
            Supplier<List<MenuLayout>> layouts, ItemBridge bridge) {
        ContainerStyle style = new ContainerStyle(hud, kernel, state, onSkyblock, layouts, bridge);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?>) {
                ScreenEvents.afterExtract(screen).register((s, graphics) -> style.endFrame(graphics));
            }
        });
        instance = style;
    }

    /**
     * For the game test: treat every chest screen as a SkyBlock menu with this layout (empty: a
     * menu the data repository does not list), until {@link #clearForcedMenu}.
     */
    public static void forceSkyblockMenu(Optional<MenuLayout> layout) {
        forcedLayout = layout;
        forcedSkyblock = true;
    }

    /** Back to the real context: SkyBlock menus only on SkyBlock, layouts from the data repository. */
    public static void clearForcedMenu() {
        forcedSkyblock = false;
        forcedLayout = Optional.empty();
    }

    /** Panels drawn since start, for the game test. */
    public static long panelsDrawn() {
        return instance == null ? 0 : instance.panels;
    }

    /** One line for {@code /sbu status}. */
    public static String status() {
        StringBuilder hooks = new StringBuilder();
        hooks.append(Applied.class.isAssignableFrom(ContainerScreen.class) ? "chest" : "no chest hook");
        hooks.append(", ").append(Applied.class.isAssignableFrom(InventoryScreen.class) ? "inventory" : "no inventory hook");
        hooks.append(", ").append(Applied.class.isAssignableFrom(SlotWidget.class) ? "slots" : "no slot hook");
        hooks.append(", ").append(Frame.class.isAssignableFrom(AbstractContainerScreen.class) ? "labels" : "no label hook");
        if (instance == null) {
            return "off (not started); hooks: " + hooks;
        }
        if (instance.failed) {
            return "off (failed, see the log); hooks: " + hooks;
        }
        return (instance.enabled() ? "on" : "off (Menu look or look)") + ", "
                + instance.layouts.get().size() + " confirmed menu(s); hooks: " + hooks;
    }

    // ---- Hooks (called by the mixins) ------------------------------------------------------------

    /** The container texture is about to draw: draws ours instead and returns {@code true}, or {@code false} for vanilla. */
    public static boolean background(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
        ContainerStyle style = instance;
        if (style == null || style.failed) {
            return false;
        }
        if (style.drawn == screen) {
            return true; // the chest texture comes in two blits; the first one drew everything
        }
        // The plan of the last frame stays readable until now, so overlays drawn after the screen
        // (the menu search) still know which slots are hidden.
        style.plan.clear();
        try {
            return style.drawBackground(screen, graphics);
        } catch (RuntimeException | LinkageError e) {
            style.fail(e);
            return false;
        }
    }

    /** The labels are about to draw (pose at the frame's corner): draws ours and returns {@code true}. */
    public static boolean labels(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
        ContainerStyle style = instance;
        if (style == null || style.failed || style.drawn != screen) {
            return false;
        }
        try {
            style.drawLabels(screen, graphics);
            return true;
        } catch (RuntimeException | LinkageError e) {
            style.fail(e);
            return false;
        }
    }

    /** A slot of ours on the inventory whose background we drew this frame. */
    public static void slot(GuiGraphicsExtractor graphics, int x, int y, boolean empty, boolean hovered, Optional<Rarity> rarity) {
        paint(graphics, (painter, theme) -> {
            ContainerLook.well(painter, theme, (empty ? MenuLook.Treatment.EMPTY : MenuLook.Treatment.FILLED).well(), x, y);
            if (hovered) ContainerLook.hoverWell(painter, theme, x, y);
            if (rarity.isPresent() && instance.kernel.settings().get(Appearance.RARITY_TINT)) {
                ContainerLook.rarityFloor(painter, theme, x, y, instance.rarityColor(rarity.get()));
            }
        });
    }

    /**
     * A slot highlight sprite is about to draw: draws the hover well for the back sprite, nothing
     * for the front one, and returns {@code true}; {@code false} keeps vanilla's sprite.
     */
    public static boolean highlight(SlotWidget widget, GuiGraphicsExtractor graphics, boolean back) {
        ContainerStyle style = instance;
        if (style == null || style.failed) {
            return false;
        }
        Entry entry = style.plan.get(widget);
        if (entry == null) {
            return false;
        }
        if (!back) {
            return true;
        }
        try {
            Theme theme = style.theme();
            MinecraftPainter painter = style.hud.painter().begin(graphics);
            try {
                ContainerLook.hoverWell(painter, theme, widget.getX(), widget.getY());
                if (entry.rarityRgb() != 0) {
                    ContainerLook.rarityFloor(painter, theme, widget.getX(), widget.getY(), entry.rarityRgb());
                }
            } finally {
                painter.end();
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            style.fail(e);
            return false;
        }
    }

    /** Whether this slot is a confirmed filler pane that draws nothing this frame (no item, no tooltip). */
    public static boolean hidden(SlotWidget widget) {
        ContainerStyle style = instance;
        if (style == null || style.failed) {
            return false;
        }
        Entry entry = style.plan.get(widget);
        return entry != null && entry.treatment().hidden();
    }

    /** Whether the windows the game draws itself (furnace, anvil and the like) take our colours now. */
    static boolean tints(Screen screen) {
        ContainerStyle style = instance;
        return style != null && !style.failed && style.enabled()
                && !SkyblockMenus.theirs(screen) && !ServerArt.in(screen.getTitle())
                && style.kernel.settings().get(Appearance.SURFACE_CONTAINERS);
    }

    /** The theme menus are drawn in, for {@link MenuSkin}. */
    static Theme skin() {
        return instance.theme();
    }

    /** One drawing of {@link MenuSkin} on a menu; {@code false}, and the game's look, when it failed. */
    static boolean paint(GuiGraphicsExtractor graphics, java.util.function.BiConsumer<MinecraftPainter, Theme> drawing) {
        ContainerStyle style = instance;
        if (style == null || style.failed) {
            return false;
        }
        try {
            MinecraftPainter painter = style.hud.painter().begin(graphics);
            try {
                drawing.accept(painter, style.theme());
            } finally {
                painter.end();
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            style.fail(e);
            return false;
        }
    }

    /** The game drew a container's window in our colours: our wells go over its slots, once a frame. */
    static void tinted(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
        ContainerStyle style = instance;
        if (style == null || style.failed || style.drawn == screen) {
            return;
        }
        style.plan.clear();
        try {
            style.drawWells(screen, graphics);
        } catch (RuntimeException | LinkageError e) {
            style.fail(e);
        }
    }

    // ---- Drawing ---------------------------------------------------------------------------------

    private boolean enabled() {
        Settings settings = kernel.settings();
        return kernel.features().state(Appearance.FEATURE) == FeatureState.ACTIVE && settings.get(Appearance.MENU_LOOK);
    }

    /** The theme menus are drawn in. */
    private Theme theme() {
        return Appearance.skin(kernel.settings(), Appearance.MENU_SKIN);
    }

    private void endFrame(GuiGraphicsExtractor graphics) {
        drawn = null;
        if (risen) {
            risen = false;
            graphics.pose().popMatrix();
        }
    }

    /**
     * The menu moves its last pixels into place as it opens, in the player's {@link MotionStyle}: the panel and everything the
     * game draws on it move together, the dimmed world stays. SkyBlock sends a new screen for every
     * click in its menus, so the move is short, and the slots react where they will rest.
     */
    private void rise(Screen screen, GuiGraphicsExtractor graphics, Theme theme) {
        double now = hud.clock().now();
        if (risingScreen.get() != screen) {
            risingScreen = new java.lang.ref.WeakReference<>(screen);
            risingSince = now;
        }
        float t = opened(screen);
        if (t >= 1 || risen) {
            return;
        }
        risen = true;
        graphics.pose().pushMatrix();
        graphics.pose().translate(beside(t, theme), below(t, theme));
    }

    /** How far right of its place the open menu still is, in its pixels, for what is drawn on and beside it. */
    public static float openingX(Screen screen) {
        return instance == null ? 0 : instance.beside(instance.opened(screen), instance.hud.runtime().theme());
    }

    /** How far below its place the open menu still is. */
    public static float openingY(Screen screen) {
        return instance == null ? 0 : instance.below(instance.opened(screen), instance.hud.runtime().theme());
    }

    /** How much of its opening the menu has had, 0 to 1. */
    private float opened(Screen screen) {
        if (risingScreen.get() != screen || hud.clock().reducedMotion()) {
            return 1;
        }
        return (float) Math.min(1, (hud.clock().now() - risingSince) / hud.clock().style().ms(Motion.POP_MS));
    }

    private float beside(float t, Theme theme) {
        MotionStyle style = hud.clock().style();
        return t >= 1 ? 0 : Motion.px(style.menuX(style.way(t)), Surfaces.pixel(theme));
    }

    private float below(float t, Theme theme) {
        MotionStyle style = hud.clock().style();
        return t >= 1 ? 0 : Motion.px(style.menuY(style.way(t)), Surfaces.pixel(theme));
    }

    private void fail(Throwable e) {
        failed = true;
        drawn = null;
        plan.clear();
        LOG.error("Skyblock Ultimate could not draw the menu look; menus are vanilla for this session", e);
    }

    private boolean drawBackground(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
        boolean chest = screen instanceof ContainerScreen;
        if (!(chest || screen instanceof InventoryScreen) || !(screen instanceof Frame frame) || !enabled()) {
            return false;
        }
        if (!forcedSkyblock && SkyblockMenus.theirs(screen)) {
            return false;
        }
        widgets.clear();
        widgets.addAll(SlotWidgets.of(screen));
        boolean skyblock = chest && (forcedSkyblock || onSkyblock.getAsBoolean());
        if (!skyblock && !kernel.settings().get(Appearance.SURFACE_CONTAINERS)) {
            return false; // Vanilla: the inventory and plain containers keep their textures
        }
        if (!skyblock && ServerArt.in(screen.getTitle())) {
            return false; // the title is the menu's own picture
        }
        Optional<MenuLayout> layout = skyblock ? layout(screen) : Optional.empty();
        boolean showFiller = kernel.settings().get(Appearance.FILLER_PANES);
        boolean rarityTint = kernel.settings().get(Appearance.RARITY_TINT);
        if (infos.size() > CACHE_SIZE) {
            infos.clear();
        }

        Theme theme = theme();
        boolean pixel = Surfaces.pixel(theme);
        hud.advanceClocks();
        rise(screen, graphics, theme);
        int containerBottom = Integer.MIN_VALUE;
        int inventoryTop = Integer.MAX_VALUE;
        int shownTop = Integer.MAX_VALUE;
        int shownBottom = Integer.MIN_VALUE;
        for (SlotWidget widget : widgets) {
            Slot slot = widget.slot();
            if (!slot.isActive()) {
                continue;
            }
            boolean own = slot.container instanceof Inventory;
            if (own) {
                inventoryTop = Math.min(inventoryTop, widget.getY());
            } else {
                containerBottom = Math.max(containerBottom, widget.getY() + widget.getHeight());
            }
            ItemStack stack = slot.getItem();
            Info info = info(stack);
            MenuLook.SlotView view = new MenuLook.SlotView(slot.getContainerSlot(), own, stack.isEmpty(), info.name(),
                    info.vanillaId());
            MenuLook.Treatment treatment = MenuLook.treat(view, skyblock, layout, showFiller);
            if (pixel && treatment.equals(MenuLook.Treatment.BARE)) {
                // Lite (round 7): a menu button sits in a slot like every item in the game.
                treatment = MenuLook.Treatment.FILLED;
            }
            if (!own && !treatment.hidden()) {
                shownTop = Math.min(shownTop, widget.getY());
                shownBottom = Math.max(shownBottom, widget.getY() + widget.getHeight());
            }
            plan.put(widget, new Entry(treatment, rarityTint && !treatment.hidden() ? info.rarityRgb() : 0));
        }


        MinecraftPainter painter = hud.painter().begin(graphics);
        try {
            int left = frame.sbuLeft();
            int top = frame.sbuTop();
            int width = frame.sbuWidth();
            int height = frame.sbuHeight();
            // SkyBlock menus get the chest sheet over a supporting inventory panel (9.5); a vanilla
            // chest stays one panel, like every other vanilla container (9.4).
            boolean split = skyblock && containerBottom != Integer.MIN_VALUE && inventoryTop != Integer.MAX_VALUE
                    && inventoryTop - containerBottom >= 2 * GAP_PAD + PANEL_GAP;
            titleShift = 0;
            if (split) {
                int chestBottom = containerBottom + GAP_PAD;
                int inventoryPanelTop = chestBottom + PANEL_GAP;
                int chestTop = top;
                if (pixel && shownTop != Integer.MAX_VALUE) {
                    // Lite (round 7, Marc: "alignment fixes for all the dead space"): rows of hidden
                    // filler at the top and the foot are cut off, so the panel hugs its buttons with
                    // the title right above them; the inventory panel keeps its place under it.
                    chestTop = Math.max(top, shownTop - TITLE_BAND);
                    chestBottom = Math.min(chestBottom, shownBottom + GAP_PAD);
                    titleShift = chestTop - top;
                }
                // The supporting panel first: the chest's shadow falls over it.
                ContainerLook.panel(painter, theme, left, inventoryPanelTop, width, top + height - inventoryPanelTop, false);
                ContainerLook.panel(painter, theme, left, chestTop, width, chestBottom - chestTop, true);
            } else {
                ContainerLook.panel(painter, theme, left, top, width, height, true);
            }
            if (screen instanceof InventoryScreen) {
                // Where the vanilla texture framed the player model and the crafting arrow.
                ContainerLook.recess(painter, theme, left + 26, top + 8, 49, 70);
                if (!InventoryPartsHook.gridHidden(screen)) ContainerLook.arrow(painter, theme, left + 135, top + 30, 14, 13);
            }
            for (Map.Entry<SlotWidget, Entry> e : plan.entrySet()) {
                SlotWidget widget = e.getKey();
                Entry entry = e.getValue();
                ContainerLook.well(painter, theme, entry.treatment().well(), widget.getX(), widget.getY());
                if (entry.rarityRgb() != 0) {
                    ContainerLook.rarityFloor(painter, theme, widget.getX(), widget.getY(), entry.rarityRgb());
                }
            }
        } finally {
            painter.end();
        }
        drawn = screen;
        panels++;
        return true;
    }

    private void drawWells(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
        boolean rarityTint = kernel.settings().get(Appearance.RARITY_TINT);
        if (infos.size() > CACHE_SIZE) {
            infos.clear();
        }
        Theme theme = theme();
        int wide = wideResult(screen);
        MinecraftPainter painter = hud.painter().begin(graphics);
        try {
            for (SlotWidget widget : SlotWidgets.of(screen)) {
                if (!widget.slot().isActive()) {
                    continue;
                }
                int rarity = rarityTint ? info(widget.slot().getItem()).rarityRgb() : 0;
                plan.put(widget, new Entry(MenuLook.Treatment.FILLED, rarity));
                if (widget.slot().index == wide) {
                    // The game frames this slot in a 26 px box: one well of that size, not a well in a box.
                    ContainerLook.recess(painter, theme, widget.getX() - 4, widget.getY() - 4, 26, 26);
                } else {
                    ContainerLook.well(painter, theme, MenuLook.Treatment.FILLED.well(), widget.getX(), widget.getY());
                }
                if (rarity != 0) {
                    ContainerLook.rarityFloor(painter, theme, widget.getX(), widget.getY(), rarity);
                }
            }
            // The arrows the game's picture carries turn dark with its window; a light one lies on them.
            float left = ((Frame) screen).sbuLeft();
            float top = ((Frame) screen).sbuTop();
            switch (screen) {
                case CraftingScreen crafting -> ContainerLook.arrow(painter, theme, left + 91, top + 36, 20, 13);
                case AbstractFurnaceScreen<?> furnace -> {
                    ContainerLook.arrow(painter, theme, left + 80, top + 36, 20, 13);
                    cover(painter, theme, left + 57, top + 37, 13, 13);
                    ContainerLook.flames(painter, theme, left + 57, top + 37);
                }
                case SmithingScreen smithing -> {
                    ContainerLook.arrow(painter, theme, left + 68, top + 50, 20, 13);
                    cover(painter, theme, left + 7, top + 7, 30, 31);
                    painter.item("minecraft:smithing_table", left + 6, top + 6, 32);
                }
                case AnvilScreen anvil -> {
                    cover(painter, theme, left + 17, top + 7, 30, 30);
                    painter.item("minecraft:anvil", left + 16, top + 6, 32);
                    ContainerLook.arrow(painter, theme, left + 103, top + 49, 20, 13);
                    int color = theme.color(ThemeTokens.TEXT_MUTED);
                    painter.fillRect(left + 55, top + 55, 7, 1, 0, color);
                    painter.fillRect(left + 58, top + 52, 1, 7, 0, color);
                }
                default -> { }
            }
        } finally {
            painter.end();
        }
        titleShift = 0;
        drawn = screen;
    }

    /** The game's own art on its window, too dark in our colour: the panel goes over it. */
    private static void cover(MinecraftPainter painter, Theme theme, float x, float y, float w, float h) {
        painter.fillRect(x, y, w, h, 0, theme.color(MenuSkin.window(theme)) | 0xFF000000);
    }

    /** The slot the game draws in a larger box on this screen, or -1. */
    private static int wideResult(AbstractContainerScreen<?> screen) {
        return switch (screen) {
            case CraftingScreen crafting -> 0;
            case StonecutterScreen stonecutter -> 1;
            case AbstractFurnaceScreen<?> furnace -> 2;
            case CartographyTableScreen cartography -> 2;
            case LoomScreen loom -> 3;
            default -> -1;
        };
    }

    private Optional<MenuLayout> layout(AbstractContainerScreen<?> screen) {
        if (forcedSkyblock) {
            return forcedLayout;
        }
        List<MenuLayout> current = layouts.get();
        if (current != layoutsSeen) {
            layoutsSeen = current;
            byType = MenuLook.byType(current);
        }
        if (byType.isEmpty()) {
            return Optional.empty();
        }
        // The menu state is published from captured packets; trust it only for the screen it was
        // read from (same title and slot count), never for the next menu while the state catches up.
        String title = GameTexts.title(screen.getTitle());
        long slots = screen.getMenu().slots.stream().filter(slot -> !(slot.container instanceof Inventory)).count();
        return state.menu()
                .filter(menu -> menu.title().equals(title) && menu.slots() == slots)
                .map(Menu::type)
                .map(byType::get);
    }

    private Info info(ItemStack stack) {
        Object customName = stack.get(DataComponents.CUSTOM_NAME);
        Info cached = infos.get(stack);
        if (cached != null && cached.customName() == customName && cached.count() == stack.getCount()) {
            return cached;
        }
        Info info;
        if (stack.isEmpty()) {
            info = new Info(customName, 0, "", "", 0);
        } else {
            int rarity = bridge.read(stack).flatMap(SkyblockItem::rarity).map(this::rarityColor).orElse(0);
            info = new Info(customName, stack.getCount(), stack.getHoverName().getString(),
                    BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), rarity);
        }
        infos.put(stack, info);
        return info;
    }

    private int rarityColor(Rarity rarity) {
        return theme().color(Id.of("rarity_" + rarity.name().toLowerCase(Locale.ROOT))) & 0x00FFFFFF
                | 0xFF000000;
    }

    private void drawLabels(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
        Theme theme = theme();
        MinecraftPainter painter = hud.painter().begin(graphics);
        try {
            if (screen instanceof InventoryScreen) {
                // Density first: the 2 x 2 grid and its arrow already say "Crafting", and the
                // "Inventory" label goes too (9.4), so the player inventory has no text at all.
                return;
            }
            String title = screen.getTitle().getString();
            boolean skyblock = forcedSkyblock || onSkyblock.getAsBoolean();
            if (!skyblock || !(screen instanceof ContainerScreen)) {
                // Beside the anvil's hammer or over the crafting grid the title keeps the game's place.
                boolean chest = screen instanceof ContainerScreen || !(screen instanceof Frame);
                painter.text(title, chest ? LABEL_X : ((Frame) screen).sbuTitleX(),
                        chest ? LABEL_Y : ((Frame) screen).sbuTitleY(), TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY),
                        TextShadow.NONE);
                return;
            }
            // A SkyBlock menu: the title in the title style and accent text, a page indicator at the right.
            // Every style shares the vanilla title's baseline, so a larger title grows upwards into the
            // 17 px header strip and never reaches the first row of slots or crosses the panel edge.
            MenuLook.Title parts = MenuLook.title(title);
            int right = screen instanceof Frame frame ? frame.sbuWidth() - LABEL_X : Integer.MAX_VALUE;
            if (screen instanceof ClientMenuScreen && right != Integer.MAX_VALUE) {
                right -= ClientMenuScreen.CROSS; // our own menus have a cross there
            }
            String page = parts.page().orElse("");
            MinecraftTextMeasurer measure = new MinecraftTextMeasurer();
            float pageWidth = page.isEmpty() ? 0 : measure.width(page, TextStyle.MEDIUM);
            // A placed chest is a container like the anvil: the quiet label, not a menu's heading.
            boolean chest = MenuTypes.isChest(title);
            TextStyle style = chest ? TextStyle.BODY : titleStyle(screen.width);
            float room = right - LABEL_X - (page.isEmpty() ? 0 : pageWidth + 8);
            String text = fit(measure, parts.text(), style, room);
            int labelY = LABEL_Y + titleShift;
            painter.text(text, LABEL_X, labelY, style,
                    theme.color(chest ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
            if (!page.isEmpty() && right != Integer.MAX_VALUE) {
                painter.text(page, right - pageWidth, labelY, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_MUTED),
                        TextShadow.NONE);
            }
        } finally {
            painter.end();
        }
    }

    /** The panel above the first row of slots: the title row (vanilla's 17 px plus the slot's 1 px inset). */
    private static final int TITLE_BAND = 18;

    /** Where vanilla puts a container's title, from the frame's corner; its baseline is 7 px lower. */
    private static final int LABEL_X = 8;
    private static final int LABEL_Y = 6;

    /**
     * Chest titles (sections 3.3 and 9.5): Title style, 14 on screens 640 GUI px wide and up, else 12.
     * In the game font (chosen, or Oxanium missing) the title stays at the game's own size, since a
     * scaled pixel font would grow downwards into the slots.
     */
    private static TextStyle titleStyle(int screenWidth) {
        return UiFonts.smooth() && screenWidth >= 640 ? TextStyle.TITLE : TextStyle.MEDIUM;
    }

    /** The text cut with an ellipsis to fit {@code room}, so a long title never runs under the page indicator. */
    static String fit(MinecraftTextMeasurer measure, String text, TextStyle style, float room) {
        if (measure.width(text, style) <= room) {
            return text;
        }
        String cut = text;
        while (!cut.isEmpty() && measure.width(cut + "…", style) > room) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut.strip() + "…";
    }
}
