package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventoryColumn;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.item.InventoryColumnRegistry;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.slf4j.LoggerFactory;

/**
 * Draws the {@link InventoryColumn} between the player and the crafting grid. The fourth slot lies on the off hand's,
 * whose own slot is switched off meanwhile; with something in the off hand the game keeps its slot and there is no
 * column. Client thread only. After a failure the inventory stays as the game draws it.
 */
public final class InventoryColumnHook {
    /** From the inventory's corner to the first slot cell; the off hand's cell is the fourth. */
    public static final int X = 76;
    public static final int Y = 7;
    public static final int CELL = 18;
    /** Below this width the open recipe book lies over the inventory. */
    private static final int BOOK_BESIDE = 379;
    private static final Id COST = Id.of("drawing.inventory_column");

    /** On the inventory screen: its background asks for the column. */
    public interface Applied {
    }

    /** Draws the game's own frame of a slot at a place of the screen. */
    @FunctionalInterface
    public interface Well {
        void draw(int x, int y);
    }

    private static InventoryColumnRegistry registry;
    private static HudHost hud;
    private static List<InventoryColumn.Piece> pieces = List.of();
    private static Screen asked;
    private static int age;
    private static boolean ready;
    private static boolean failed;

    private InventoryColumnHook() {}

    public static void install(InventoryColumnRegistry service, HudHost host) {
        registry = service;
        hud = host;
    }

    public static boolean available() {
        return !failed && Applied.class.isAssignableFrom(InventoryScreen.class)
                && InventoryPartsHook.SlotApplied.class.isAssignableFrom(Slot.class);
    }

    public static void tick(Minecraft client, boolean onSkyblock) {
        if (registry == null) return;
        ready = available() && onSkyblock && client.player != null
                && !client.player.inventoryMenu.getSlot(InventoryMenu.SHIELD_SLOT).hasItem();
        registry.report(ready);
        if (client.gui.screen() instanceof InventoryScreen screen) {
            if (screen == asked && ++age >= 20) ask(screen);
        } else {
            asked = null;
            pieces = List.of();
        }
    }

    private static void ask(Screen screen) {
        asked = screen;
        age = 0;
        pieces = registry.pieces();
    }

    private static boolean shown(Screen screen) {
        if (!ready || registry.isEmpty() || !(screen instanceof InventoryScreen inventory)
                || inventory.getMenu().getSlot(InventoryMenu.SHIELD_SLOT).hasItem()) return false;
        if (screen != asked) ask(screen);
        return !pieces.isEmpty();
    }

    /** The off hand's empty slot, while the column has its place. Asked for every slot in every frame. */
    public static boolean hides(Slot slot) {
        if (!ready || slot.index != InventoryMenu.SHIELD_SLOT) return false;
        Minecraft client = Minecraft.getInstance();
        return client.isSameThread() && client.gui.screen() instanceof InventoryScreen screen
                && screen.getMenu().slots.get(slot.index) == slot && shown(screen);
    }

    /** With the inventory's background drawn: the slots and what is in them. */
    public static void draw(InventoryScreen screen, GuiGraphicsExtractor graphics, boolean ours, Well well) {
        if (!shown(screen)) return;
        Id before = CostMeter.enter(COST);
        try {
            var frame = ContainerStyle.frame(screen);
            if (frame == null) return;
            int left = (int) frame.x() + X;
            int top = (int) frame.y() + Y;
            int hovered = at(screen, graphics.mouseX(), graphics.mouseY()).orElse(-1);
            for (int i = 0; i < pieces.size(); i++) {
                int y = top + i * CELL;
                var piece = pieces.get(i);
                if (ours) ContainerStyle.slot(graphics, left, y, piece.itemId().isEmpty(), i == hovered, piece.rarity());
                else well.draw(left, y);
            }
            var painter = hud.painter().begin(graphics);
            try {
                for (int i = 0; i < pieces.size(); i++) {
                    int y = top + i * CELL;
                    String item = pieces.get(i).itemId();
                    if (!item.isEmpty()) painter.item(item, left + 1, y + 1, 16);
                    if (!ours && i == hovered) painter.fillRect(left + 1, y + 1, 16, 16, 0, 0x50FFFFFF);
                }
            } finally {
                painter.end();
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
            ready = false;
            registry.report(false);
            LoggerFactory.getLogger(InventoryColumnHook.class).warn("No equipment in the inventory after", error);
        } finally {
            CostMeter.leave(before);
        }
    }

    /** Which slot of the column is there, from the top. */
    static OptionalInt at(Screen screen, double x, double y) {
        if (!shown(screen)) return OptionalInt.empty();
        var frame = ContainerStyle.frame(screen);
        if (frame == null || screen.width < BOOK_BESIDE && screen instanceof InventoryPartsHook.ScreenAccess access
                && access.sbu$book().isVisible()) return OptionalInt.empty();
        double left = x - frame.x() - X;
        double down = y - frame.y() - Y;
        return left >= 0 && left < CELL && down >= 0 && down < CELL * pieces.size()
                ? OptionalInt.of((int) (down / CELL)) : OptionalInt.empty();
    }

    static InventoryColumn.Piece piece(int index) {
        return pieces.get(index);
    }

    /** The slot's place on the screen, also for the client game test; null while the column is not there. */
    public static Rect place(Screen screen, int index) {
        var frame = shown(screen) ? ContainerStyle.frame(screen) : null;
        return frame == null ? null : new Rect(frame.x() + X, frame.y() + Y + index * CELL, CELL, CELL);
    }
}
