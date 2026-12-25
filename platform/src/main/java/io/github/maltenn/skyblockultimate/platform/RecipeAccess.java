package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.features.items.RecipeViewer;
import io.github.maltenn.skyblockultimate.platform.item.ItemBridge;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

/** Narrow client bridge. It has no dependency on either viewer. */
public final class RecipeAccess {
    private static volatile SkyblockUltimateClient client;
    private static volatile BooleanSupplier viewerSearch = () -> false;

    private RecipeAccess() {}

    static void connect(SkyblockUltimateClient mod) { client = mod; }

    static String viewer() {
        var loader = FabricLoader.getInstance();
        return loader.isModLoaded("roughlyenoughitems") ? "REI" : loader.isModLoaded("jei") ? "JEI" : "none";
    }

    public static boolean visible() {
        return client != null && client.session().context().onSkyblock() && recipes().size() > 0;
    }

    /** Where our own search box, buttons and panels lie around an open menu; the viewers' item lists make room. */
    public static List<Rect> around(Screen screen) {
        return client == null || client.menuExtras() == null ? List.of() : client.menuExtras().around(screen);
    }

    /** Set by the viewer's plugin: whether its search field has the keyboard. */
    public static void viewerSearch(BooleanSupplier focused) { viewerSearch = focused; }

    public static boolean viewerTyping() {
        try {
            return viewerSearch.getAsBoolean();
        } catch (RuntimeException | LinkageError changed) {
            viewerSearch = () -> false;
            return false;
        }
    }

    public static Recipes recipes() { return client.services().recipes(); }
    public static Prices prices() { return client.prices(); }
    public static boolean cost() { return client.kernel().settings().get(RecipeViewer.COST); }
    public static ItemCatalog catalog() { return client.items().catalog(); }
    public static ItemBridge bridge() { return client.itemHooks().bridge(); }
}
