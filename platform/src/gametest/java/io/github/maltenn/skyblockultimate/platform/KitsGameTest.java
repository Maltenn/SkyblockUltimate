package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.core.ui.page.RankedListPage;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.items.Kits;
import io.github.maltenn.skyblockultimate.platform.ui.PageScreen;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** A kit saved from the real inventory, one item put into a backpack, and the way back to it. */
final class KitsGameTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    KitsGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var before = world.getServer().computeOnServer(server -> {
            var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
            var stacks = new ArrayList<ItemStack>();
            for (int i = 0; i < 36; i++) stacks.add(inventory.getItem(i).copy());
            return List.copyOf(stacks);
        });
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", null));
                chat("You are playing on profile: Orange");
                chat("Profile ID: 00000000-0000-0000-0000-000000001696");
            });
            var axe = tool(Items.GOLDEN_AXE, "DAEDALUS_AXE", "Daedalus Axe", "LEGENDARY SWORD");
            var rod = tool(Items.FISHING_ROD, "ROD_OF_THE_SEA", "Rod of the Sea", "LEGENDARY FISHING ROD");
            fill(List.of(axe, rod));
            command("sbu kit save fishing");
            fill(List.of(axe));
            var backpack = new SimpleContainer(54);
            backpack.setItem(9, rod.copy());
            SbuClientGameTest.open(context, world, backpack, 6, "Jumbo Backpack (Slot #3)");
            check.accept("nothing is fetched before a kit is asked for", !fetching());
            close();
            command("sbu kit fishing");
            command("sbu kit");
            check.accept("the page lists the kit's items", context.computeOnClient(c -> c.gui.screen() instanceof PageScreen<?> screen
                    && screen.page() instanceof RankedListPage list && list.shown().size() >= 2));
            shot("page");
            context.setScreen(() -> null);
            SbuClientGameTest.open(context, world, backpack, 6, "Jumbo Backpack (Slot #3)");
            context.waitTicks(25); // past the second at which panels ask again
            check.accept("the kit is still fetched in the backpack", fetching());
            shot("backpack");
            close();
            fill(List.of(axe, rod));
            SbuClientGameTest.open(context, world, new SimpleContainer(54), 6, "Jumbo Backpack (Slot #3)");
            context.waitTicks(25);
            check.accept("with everything at hand it ends", !fetching());
        } finally {
            close();
            command("sbu kit stop");
            fill(before);
        }
    }

    /** A kit is being fetched with something still missing: what the card and the blue slot stand on. */
    private boolean fetching() {
        return context.computeOnClient(c -> mod.session().values().get(Kits.MISSING).isPresent());
    }

    /** Gear has an id of its own on SkyBlock; what has none is taken for a material. */
    private static ItemStack tool(Item item, String id, String name, String lore) {
        var stack = SbuClientGameTest.skyblockItem(item, id, name, lore);
        var data = stack.get(DataComponents.CUSTOM_DATA).copyTag();
        data.putString("uuid", UUID.nameUUIDFromBytes(id.getBytes(StandardCharsets.UTF_8)).toString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }

    private void fill(List<ItemStack> stacks) {
        world.getServer().runOnServer(server -> {
            var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
            for (int i = 0; i < 36; i++) inventory.setItem(i, i < stacks.size() ? stacks.get(i).copy() : ItemStack.EMPTY);
        });
        context.waitTicks(12);
    }

    private void command(String words) {
        context.runOnClient(c -> c.getConnection().sendCommand(words));
        context.waitTicks(8);
    }

    private void close() {
        context.runOnClient(c -> {
            if (c.player != null) c.player.closeContainer();
        });
        context.waitTicks(5);
    }

    private void shot(String name) {
        SbuClientGameTest.clearToasts(context);
        context.takeScreenshot("sbu-kits-" + name);
    }

    private void chat(String line) {
        mod.session().accept(new Facts.Chat(GameText.of(line), false));
    }
}
