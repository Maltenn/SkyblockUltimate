package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.features.items.RecipeViewer;
import io.github.maltenn.skyblockultimate.platform.item.ItemBridge;
import net.fabricmc.loader.api.FabricLoader;

/** Narrow client bridge. It has no dependency on either viewer. */
public final class RecipeAccess {
    private static volatile SkyblockUltimateClient client;

    private RecipeAccess() {}

    static void connect(SkyblockUltimateClient mod) { client = mod; }

    static String viewer() {
        var loader = FabricLoader.getInstance();
        return loader.isModLoaded("roughlyenoughitems") ? "REI" : loader.isModLoaded("jei") ? "JEI" : "none";
    }

    public static boolean visible() {
        return client != null && client.session().context().onSkyblock() && recipes().size() > 0;
    }

    public static Recipes recipes() { return client.services().recipes(); }
    public static Prices prices() { return client.prices(); }
    public static boolean cost() { return client.kernel().settings().get(RecipeViewer.COST); }
    public static ItemCatalog catalog() { return client.items().catalog(); }
    public static ItemBridge bridge() { return client.itemHooks().bridge(); }
}
