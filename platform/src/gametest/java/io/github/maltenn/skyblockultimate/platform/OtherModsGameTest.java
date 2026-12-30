package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.platform.ui.DoubledScreen;
import io.github.maltenn.skyblockultimate.platform.ui.PackPictures;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The page of doubled features, and our item pictures beside the mods that bring the old item look back. Those mods
 * are only there when the test runs with them (docs/other-mods.md).
 */
record OtherModsGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                         BiConsumer<String, Boolean> check) {
    private static final List<String> SWORDS = List.of("HYPERION", "ASPECT_OF_THE_END", "TERMINATOR");

    void run() {
        try {
            context.runOnClient(client -> client.player.connection.sendCommand("sbu doubles"));
            context.waitTicks(10);
            check.accept("/sbu doubles opens its page", context.computeOnClient(c -> c.gui.screen() instanceof DoubledScreen));
            context.takeScreenshot("other-mods-page");
            context.setScreen(() -> null);

            var loader = FabricLoader.getInstance();
            boolean oldLook = loader.isModLoaded("packdisabler") || loader.isModLoaded("detexturify");
            check.accept("Our pictures carry an id only beside a mod for the old item look",
                    context.computeOnClient(c -> SWORDS.stream().allMatch(
                            id -> PackPictures.tag(hypixels(id), id).has(DataComponents.CUSTOM_DATA) == oldLook)));
            // Upper row: our pictures. Below: without the id, as they were.
            world.getServer().runOnServer(server -> {
                var chest = new SimpleContainer(27);
                for (int i = 0; i < SWORDS.size(); i++) {
                    chest.setItem(i, PackPictures.tag(hypixels(SWORDS.get(i)), SWORDS.get(i)));
                    chest.setItem(i + 9, hypixels(SWORDS.get(i)));
                }
                server.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider(
                        (id, inventory, owner) -> ChestMenu.threeRows(id, inventory, chest), Component.literal("Old look")));
            });
            context.waitTicks(15);
            context.takeScreenshot("other-mods-pictures");
        } finally {
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.setScreen(() -> null);
            context.waitTicks(5);
        }
    }

    /** As Hypixel's item list describes it: any item with their model. */
    private static ItemStack hypixels(String id) {
        var stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.ITEM_MODEL,
                Identifier.fromNamespaceAndPath("hypixel_skyblock", "item/" + id.toLowerCase(java.util.Locale.ROOT)));
        return stack;
    }
}
