package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.InventoryParts.Part;
import io.github.maltenn.skyblockultimate.core.item.InventoryPartRegistry;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.Slot;
import org.slf4j.LoggerFactory;

/** Client thread only. The book must see the same preference at init and on every tick. */
public final class InventoryPartsHook {
    public interface ScreenAccess {
        RecipeBookComponent<?> sbu$book();
    }

    public interface BookAccess {
        void sbu$snapshot(Snapshot snapshot);
        Snapshot sbu$snapshot();
        /** Whether the search field of the open book has the keyboard. */
        boolean sbu$typing();
    }

    /** On the game's slots: they can be switched off. */
    public interface SlotApplied {
    }

    public static final class Snapshot {
        private final Set<Part> parts;
        private boolean masked;

        private Snapshot(Set<Part> parts) {
            this.parts = parts;
        }
    }

    /** The player's own menu holds the result in slot 0 and the grid in slots 1 to 4. */
    private static final int RESULT_AND_GRID = 4;

    private static InventoryPartRegistry registry;
    private static Set<Part> current = Set.of();
    /** Asked for every slot in every frame, so it is one field. */
    private static boolean grid;
    /** Something lay in the grid, and the cursor has not been empty since. */
    private static boolean inUse;
    private static boolean failed;

    private InventoryPartsHook() {}

    public static boolean available() {
        try {
            return !failed && ScreenAccess.class.isAssignableFrom(AbstractRecipeBookScreen.class)
                    && BookAccess.class.isAssignableFrom(RecipeBookComponent.class);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
            return false;
        }
    }

    public static void tick(Minecraft client, InventoryPartRegistry service, boolean onSkyblock) {
        if (failed) return;
        registry = service;
        try {
            boolean ready = available();
            service.report(Part.RECIPE_BOOK, ready);
            boolean slots = ready && SlotApplied.class.isAssignableFrom(Slot.class);
            service.report(Part.CRAFTING_GRID, slots);
            current = ready && onSkyblock && client.level != null ? service.current() : Set.of();
            grid = slots && current.contains(Part.CRAFTING_GRID);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    public static void begin(ScreenAccess screen) {
        try {
            if (screen instanceof InventoryScreen && screen.sbu$book() instanceof BookAccess book) {
                book.sbu$snapshot(current.contains(Part.RECIPE_BOOK) ? new Snapshot(current) : null);
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    public static boolean hide(Snapshot snapshot, RecipeBookMenu menu) {
        try {
            if (snapshot == null || !(menu instanceof InventoryMenu)) return false;
            // Keep a committed mask even if a later hook fails. Dropping it mid-screen
            // would make vanilla tick call setVisible and send a settings update.
            if (!failed && snapshot.parts.contains(Part.RECIPE_BOOK)) snapshot.masked = true;
            return snapshot.masked;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
            return false;
        }
    }

    public static boolean omitButton(ScreenAccess screen) {
        try {
            if (failed || !(screen instanceof InventoryScreen)) return false;
            var component = screen.sbu$book();
            if (!(component instanceof BookAccess book)) return false;
            var snapshot = book.sbu$snapshot();
            if (snapshot == null) return false;
            if (!snapshot.masked || component.isVisible()) {
                // If another hook kept the book open, its ticks must also stay vanilla.
                book.sbu$snapshot(null);
                fail(new IllegalStateException("Recipe book visibility override did not apply"));
                return false;
            }
            return true;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
            return false;
        }
    }

    /**
     * Whether this slot belongs to a crafting grid that is hidden right now. Read from the slots themselves each time,
     * so nothing that lands in the grid stays out of reach for even a frame.
     */
    public static boolean hides(Slot slot) {
        if (!grid || slot.index > RESULT_AND_GRID) return false;
        try {
            Minecraft client = Minecraft.getInstance();
            if (!client.isSameThread() || !(client.gui.screen() instanceof InventoryScreen screen)) return false;
            var slots = screen.getMenu().slots;
            if (slots.get(slot.index) != slot || ((ScreenAccess) screen).sbu$book().isVisible()) return false;
            for (int i = 0; i <= RESULT_AND_GRID; i++) {
                if (slots.get(i).hasItem()) {
                    inUse = true;
                    return false;
                }
            }
            // With a full inventory the grid may be the only place left for what was just taken out of it.
            if (inUse && screen.getMenu().getCarried().isEmpty()) inUse = false;
            return !inUse;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
            return false;
        }
    }

    /** Whether the grid's frame, arrow and title go too: only when its slots really are switched off. */
    public static boolean gridHidden(Screen screen) {
        return grid && screen instanceof InventoryScreen inventory && !inventory.getMenu().slots.get(1).isActive();
    }

    private static void fail(Throwable error) {
        if (failed) return;
        failed = true;
        current = Set.of();
        grid = false;
        LoggerFactory.getLogger(InventoryPartsHook.class).warn("Using vanilla inventory after {}", error.toString());
        if (registry != null) for (Part part : Part.values()) registry.report(part, false);
    }
}
