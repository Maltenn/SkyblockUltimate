package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.InventoryParts.Part;
import io.github.maltenn.skyblockultimate.core.item.InventoryPartRegistry;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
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

    public static final class Snapshot {
        private final Set<Part> parts;
        private boolean masked;

        private Snapshot(Set<Part> parts) {
            this.parts = parts;
        }
    }

    private static InventoryPartRegistry registry;
    private static Set<Part> current = Set.of();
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
            current = ready && onSkyblock && client.level != null ? service.current() : Set.of();
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    public static void begin(ScreenAccess screen) {
        try {
            if (screen instanceof InventoryScreen && screen.sbu$book() instanceof BookAccess book) {
                book.sbu$snapshot(current.isEmpty() ? null : new Snapshot(current));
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

    private static void fail(Throwable error) {
        if (failed) return;
        failed = true;
        current = Set.of();
        LoggerFactory.getLogger(InventoryPartsHook.class).warn("Using vanilla inventory after {}", error.toString());
        if (registry != null) registry.report(Part.RECIPE_BOOK, false);
    }
}
