package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.core.render.MoveBook;
import io.github.maltenn.skyblockultimate.core.render.MoveBook.Change;
import io.github.maltenn.skyblockultimate.core.render.MoveBook.Point;
import io.github.maltenn.skyblockultimate.core.render.SmoothSwapRegistry;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.render.HeadSizeHook;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/** Observe vanilla prediction and defer only pictures actually encountered in this slot pass. */
public final class SmoothSwapHook {
    private static final MoveBook<ItemStack> BOOK = new MoveBook<>(ItemStack::isSameItemSameComponents);
    private static final List<Picture> pending = new ArrayList<>();
    private static SmoothSwapRegistry service;
    private static PatternCatalog catalog;
    private static AbstractContainerScreen<?> owner;
    private static long revision;
    private static long frame;
    private static long drawn;
    private static SlotWidget replaced;
    private static boolean clickSeen, beginSeen, endSeen, itemSeen, countSeen, failed;

    private record Picture(ItemStack stack, int x, int y, int seed) {}

    private SmoothSwapHook() {}

    public static void install(SmoothSwapRegistry registry, PatternCatalog patterns) {
        service = registry;
        catalog = patterns;
    }

    public static boolean available() {
        return !failed && clickSeen && beginSeen && endSeen && itemSeen && countSeen;
    }

    public static long drawn() { return drawn; }
    public static int active() { return BOOK.size(); }

    public static void tick(Minecraft client, boolean skyblock) {
        service.report(available());
        if (owner != null && (!skyblock || client.player == null || client.gui.screen() != owner
                || revision != service.revision())) clear();
    }

    public static void removed(AbstractContainerScreen<?> screen) {
        if (owner == screen) clear();
    }

    private static void clear() {
        owner = null;
        frame = 0;
        replaced = null;
        BOOK.clear();
        pending.clear();
    }

    private static void fail() {
        failed = true;
        clear();
    }

    private static long now() { return System.nanoTime() / 1_000_000; }

    private static boolean allowed(AbstractContainerScreen<?> screen) {
        if (screen instanceof InventoryScreen) return true;
        if (!(screen instanceof ContainerScreen)) return false;
        String title = CleanText.clean(screen.getTitle().getString()).strip();
        return MenuTypes.isStorage(catalog, title);
    }

    private static boolean moves(ContainerInput input) {
        return input == ContainerInput.QUICK_MOVE || input == ContainerInput.SWAP;
    }

    /** The menu's stacks before the game predicts the click, or null when nothing would glide. */
    public static List<ItemStack> before(AbstractContainerMenu menu, ContainerInput input) {
        clickSeen = true;
        if (service == null || !available() || service.duration() == 0 || !moves(input)) return null;
        try {
            List<ItemStack> stacks = new ArrayList<>(menu.slots.size());
            for (var slot : menu.slots) stacks.add(slot.getItem().copy());
            return stacks;
        } catch (RuntimeException | LinkageError e) {
            fail();
            return null;
        }
    }

    public static void predicted(Player player, ContainerInput input, List<ItemStack> before) {
        if (service == null || !available()) return;
        try {
            if (before == null || service.duration() == 0 || !moves(input)) {
                if (owner != null) clear();
                return;
            }
            var client = Minecraft.getInstance();
            if (player != client.player || !(client.gui.screen() instanceof AbstractContainerScreen<?> screen)
                    || screen.getMenu() != player.containerMenu || !allowed(screen)) {
                clear();
                return;
            }
            if (owner != screen || revision != service.revision()) clear();
            var slots = screen.getMenu().slots;
            if (before.size() != slots.size()) {
                clear();
                return;
            }
            List<Change<ItemStack>> changes = new ArrayList<>();
            for (int i = 0; i < slots.size(); i++) {
                var slot = slots.get(i);
                var old = before.get(i);
                var stack = slot.getItem();
                if (ItemStack.matches(old, stack)) continue;
                if (!slot.isActive() || slot.x < 0 || slot.y < 0 || slot.x + 16 > screen.width
                        || slot.y + 16 > screen.height) {
                    clear();
                    return;
                }
                var at = new Point(slot.x, slot.y);
                boolean same = ItemStack.isSameItemSameComponents(old, stack);
                if (!same && !old.isEmpty())
                    changes.add(new Change<>(i, at, old, -old.getCount(), 0));
                if (!stack.isEmpty())
                    changes.add(new Change<>(i, at, stack.copy(),
                            stack.getCount() - (same ? old.getCount() : 0), stack.getCount()));
            }
            BOOK.transfer(changes, now(), service.duration(), service.curve());
            if (BOOK.size() != 0) {
                owner = screen;
                revision = service.revision();
            }
        } catch (RuntimeException | LinkageError e) {
            fail();
        }
    }

    public static void begin(AbstractContainerScreen<?> screen) {
        if (!beginSeen) beginSeen = true;
        if (owner == null) return;
        if (owner != screen || revision != service.revision()) {
            clear();
            return;
        }
        frame = now();
        BOOK.expire(frame);
        if (BOOK.size() == 0) clear();
    }

    public static boolean defer(SlotWidget widget, ItemStack stack, GuiGraphicsExtractor graphics,
                                int x, int y, int seed) {
        if (!itemSeen) itemSeen = true;
        if (frame == 0) return false;
        try {
            var slot = widget.slot();
            var move = BOOK.at(slot.index);
            if (move == null || stack != slot.getItem() || !ItemStack.matches(stack, move.target().kind()))
                return false;
            var pos = move.position(frame);
            int startX = x - slot.x + Math.round(move.from().x());
            int startY = y - slot.y + Math.round(move.from().y());
            if (!visible(x, y) || !visible(startX, startY)) return false;
            int amount = move.target().delta();
            var moving = stack.copyWithCount(amount);
            if (stack.getCount() > amount) {
                paint(graphics, new Picture(stack.copyWithCount(stack.getCount() - amount), x, y, seed));
            }
            pending.add(new Picture(moving, x - slot.x + Math.round(pos.x()), y - slot.y + Math.round(pos.y()), seed));
            replaced = widget;
            return true;
        } catch (RuntimeException | LinkageError e) {
            fail();
            return false;
        }
    }

    private static boolean visible(int x, int y) {
        return x >= 0 && y >= 0 && x + 16 <= owner.width && y + 16 <= owner.height;
    }

    public static boolean decorations(SlotWidget widget) {
        if (!countSeen) countSeen = true;
        if (replaced != widget) return true;
        replaced = null;
        return false;
    }

    public static void finish(GuiGraphicsExtractor graphics) {
        if (!endSeen) endSeen = true;
        if (frame == 0) return;
        frame = 0;
        try {
            for (var picture : pending) {
                paint(graphics, picture);
                drawn++;
            }
            pending.clear();
        } catch (RuntimeException | LinkageError e) {
            fail();
        }
    }

    private static void paint(GuiGraphicsExtractor graphics, Picture picture) {
        if (!HeadSizeHook.draw(graphics, null, picture.stack, picture.x, picture.y, picture.seed)) {
            graphics.item(picture.stack, picture.x, picture.y, picture.seed);
        }
        graphics.itemDecorations(Minecraft.getInstance().font, picture.stack, picture.x, picture.y);
    }
}
