package io.github.maltenn.skyblockultimate.platform.menu;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.item.MenuSearchState;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.platform.item.ItemHooks;
import io.github.maltenn.skyblockultimate.platform.item.SearchBox;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.KeyText;
import io.github.maltenn.skyblockultimate.platform.ui.MouseButtons;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import org.slf4j.LoggerFactory;

/** Vanilla chest rendering only. No vanilla inventory input or player menu changes. */
public final class ClientMenuScreen extends ContainerScreen implements ClientOnlyScreen {
    private static final List<MenuType<ChestMenu>> TYPES = List.of(MenuType.GENERIC_9x1, MenuType.GENERIC_9x2,
            MenuType.GENERIC_9x3, MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6);
    /** The room the cross takes of the title row. */
    public static final int CROSS = 16;
    private static final Set<String> UNKNOWN = new HashSet<>();
    private final ClientMenuHost.Handle handle;
    final int rows;
    private final MenuSearchState search;
    private Rect box = Rect.EMPTY;
    private Rect cross = Rect.EMPTY;
    private boolean closing;
    private boolean broken;
    private int lastSlot = -1;
    private int lastButton = -1;

    ClientMenuScreen(ClientMenuHost.Handle handle, Inventory inventory, int rows, String title,
                     MenuSearchState search) {
        super(new ChestMenu(TYPES.get(rows - 1), 0, inventory, new SimpleContainer(rows * 9), rows),
                inventory, Component.literal(title));
        this.handle = handle;
        this.rows = rows;
        this.search = search;
    }

    void fill(List<MenuItem> items) {
        var container = menu.getContainer();
        container.clearContent();
        for (MenuItem item : items) {
            if (item.slot() < 0 || item.slot() >= rows * 9) throw new IllegalArgumentException("Invalid client slot");
            var key = Identifier.tryParse(item.itemId());
            var type = key == null ? null : BuiltInRegistries.ITEM.getOptional(key).orElse(null);
            if (type == null && !item.itemId().equals(ClientMenus.OWN_HEAD) && UNKNOWN.add(item.itemId())) {
                LoggerFactory.getLogger("skyblockultimate").warn("Unknown client item {}", item.itemId());
            }
            var stack = item.skyblockId().map(handle::picture)
                    .filter(icon -> !icon.isEmpty()).orElseGet(() -> new ItemStack(type == null ? Items.BARRIER : type));
            if (item.itemId().equals(ClientMenus.OWN_HEAD)) {
                stack = new ItemStack(Items.PLAYER_HEAD);
                stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(Minecraft.getInstance().getGameProfile()));
            }
            stack.setCount(item.count());
            // As the server writes its own menus: upright, and without the lines about damage and speed.
            stack.remove(DataComponents.ATTRIBUTE_MODIFIERS);
            stack.set(DataComponents.CUSTOM_NAME, line(item.name(), ChatFormatting.WHITE));
            if (item.glint()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            if (!item.lore().isEmpty()) {
                stack.set(DataComponents.LORE, new ItemLore(item.lore().stream()
                        .map(text -> line(text, ChatFormatting.GRAY)).toList()));
            }
            container.setItem(item.slot(), stack);
        }
    }

    private static Component line(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(style -> style.withItalic(false).withColor(color));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (cross.contains((float) event.x(), (float) event.y())) {
            // Closes as the button comes up, so nothing behind the menu gets half a click.
            closing = MouseButtons.toolkit(event) == 0;
            return true;
        }
        if (!box.equals(Rect.EMPTY)) {
            boolean inside = box.contains((float) event.x(), (float) event.y());
            search.focus(inside);
            if (inside) {
                if (MouseButtons.right(event) && !search.text().isEmpty()) {
                    search.clear();
                    handle.search("");
                }
                return true;
            }
        }
        int previous = lastSlot;
        lastSlot = -1;
        int button = MouseButtons.toolkit(event);
        // Some input sources report held keys separately from mouse modifiers.
        if (event.hasShiftDown() || InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT)
                || button < 0 || button > 1) return true;
        for (var widget : SlotWidgets.of(this)) {
            var slot = widget.slot();
            if (slot.container == menu.getContainer() && widget.isMouseOver(event.x(), event.y())) {
                // MouseHandler flags even rapid clicks on different slots as double clicks.
                lastSlot = slot.index;
                if (doubleClick && previous == lastSlot && lastButton == button && !handle.rapidClicks()) return true;
                lastButton = button;
                handle.click(slot.index, button);
                break;
            }
        }
        return true;
    }

    @Override protected void slotClicked(SlotWidget slot, int index, int button, ContainerInput input) {}
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) { return true; }
    @Override public boolean keyReleased(KeyEvent event) { return true; }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        boolean closes = closing && cross.contains((float) event.x(), (float) event.y());
        closing = false;
        if (closes) onClose();
        return true;
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        super.updateNarrationState(output);
        if (over(cross)) {
            output.add(NarratedElementType.HINT, Component.literal("Close"));
        }
    }
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!event.isEscape() && typed(event)) return true;
        if (event.isEscape() || minecraft.options.keyInventory.matches(event)) onClose();
        return true;
    }

    /** Typing goes to the search box. The inventory key still closes the menu until the box has focus. */
    private boolean typed(KeyEvent event) {
        if (box.equals(Rect.EMPTY)) return false;
        boolean ctrl = event.hasControlDown() || event.hasControlDownWithQuirk();
        if (!search.focused()) {
            if (ctrl && Character.toLowerCase(event.keycode()) == 'f') {
                search.focus(true);
                return true;
            }
            int first = KeyText.typed(event);
            if (minecraft.options.keyInventory.matches(event) || !Character.isLetterOrDigit(first)) return false;
            search.focus(true);
        }
        String before = search.text();
        if (event.key() == InputConstants.KEY_BACKSPACE) search.backspace(ctrl);
        else if (event.isConfirmation() || event.isCycleFocus()) search.focus(false);
        else if (KeyText.typed(event) != 0) search.type(KeyText.typed(event));
        if (!search.text().equals(before)) handle.search(search.text());
        return true;
    }

    public boolean searching() { return !box.equals(Rect.EMPTY) && search.focused(); }

    /** Where the search box was last drawn, for the client game test. */
    public Rect searchBox() { return box; }

    void drawHints(GuiGraphicsExtractor graphics) {
        if (broken) return;
        try {
            for (var widget : SlotWidgets.of(this)) {
                if (widget.slot().container != menu.getContainer()) continue;
                var hint = handle.hint(widget.slot().index);
                if (hint.isPresent()) ItemHooks.mark(graphics, widget, hint.get());
            }
        } catch (RuntimeException | LinkageError error) {
            broken = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Menu marks unavailable", error);
        }
    }

    private static boolean over(Rect place) {
        var client = Minecraft.getInstance();
        return place.contains((float) client.mouseHandler.getScaledXPos(client.getWindow()),
                (float) client.mouseHandler.getScaledYPos(client.getWindow()));
    }

    /** The cross at the right of the title row, as on every sheet of ours; the chest keeps its place. */
    void drawCross(GuiGraphicsExtractor graphics, HudHost hud) {
        cross = Rect.EMPTY;
        var frame = broken ? null : ContainerStyle.frame(this);
        if (frame == null) return;
        Rect place = new Rect(frame.right() - CROSS - 3, frame.y() + 1, CROSS, CROSS);
        try {
            var painter = hud.painter().begin(graphics);
            if (ContainerStyle.ours() || over(place)) {
                CloseButton.paint(painter, hud.runtime().theme(), place, over(place));
            } else {
                // On the game's own panel, in the color of its title.
                Marks.cross(painter, Math.round(place.centerX() - 3.5f), Math.round(place.centerY() - 3.5f), 7, 0xFF404040);
            }
            cross = place;
        } catch (RuntimeException | LinkageError error) {
            broken = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Close button unavailable", error);
        } finally {
            hud.painter().end();
        }
    }

    /** Where the cross was last drawn, for the client game test. */
    public Rect cross() { return cross; }

    void drawSearch(GuiGraphicsExtractor graphics, HudHost hud) {
        box = Rect.EMPTY;
        var text = handle.searchText();
        if (broken || text.isEmpty()) return;
        try {
            if (!text.get().equals(search.text())) search.set(text.get());
            var frame = ContainerStyle.frame(this);
            if (frame == null) return;
            // Above the menu, or beside it on a small window where a tall menu leaves no room.
            float y = frame.y() - SearchBox.HEIGHT - 4;
            float width = frame.width();
            float x = frame.x();
            if (y < 2) {
                y = Math.max(2, frame.y());
                width = Math.min(120, frame.x() - 6);
                x = frame.x() - 4 - width;
                if (width < 60) return;
            }
            var painter = hud.painter().begin(graphics);
            try {
                SearchBox.draw(painter, hud.runtime().theme(), (int) x, (int) y, (int) width, search.text(),
                        search.focused(), "Search", "", "");
            } finally {
                painter.end();
            }
            box = new Rect((int) x, (int) y, (int) width, SearchBox.HEIGHT);
        } catch (RuntimeException | LinkageError error) {
            broken = true;
            box = Rect.EMPTY;
            LoggerFactory.getLogger("skyblockultimate").warn("Search box unavailable", error);
        }
    }

    @Override protected void containerTick() { handle.tick(); }
    @Override public void onClose() { handle.close(); }
    @Override public void removed() { handle.removed(this); }
}
