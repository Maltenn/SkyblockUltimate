package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.core.ui.page.RankedListPage;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.ui.PageScreen;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** What a backpack holds, sorted on the page of /sbu clean, and its marks in the backpack. */
final class CleanOutGameTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    CleanOutGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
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
            context.runOnClient(c -> {
                TooltipGameTest.prices(mod, Map.of("ENCHANTED_COAL", new double[] {1_300, 1_250}),
                        Map.of("DAEDALUS_AXE", 21_000_000.0, "ROD_OF_THE_SEA", 24_000_000.0));
                for (var source : PricesUpdated.Source.values()) mod.kernel().events().post(new PricesUpdated(source));
            });
            var axe = tool(Items.GOLDEN_AXE, "DAEDALUS_AXE", "Daedalus Axe", "LEGENDARY SWORD");
            var rod = tool(Items.FISHING_ROD, "ROD_OF_THE_SEA", "Rod of the Sea", "LEGENDARY FISHING ROD");
            var coal = SbuClientGameTest.skyblockItem(Items.COAL, "ENCHANTED_COAL", "Enchanted Coal", "UNCOMMON");
            fill(List.of());
            var backpack = new SimpleContainer(54);
            backpack.setItem(9, rod.copy());
            backpack.setItem(10, axe.copy());
            backpack.setItem(11, coal.copyWithCount(64));
            SbuClientGameTest.open(context, world, backpack, 6, "Jumbo Backpack (Slot #3)");
            context.waitTicks(25); // past the second at which panels ask again
            close();
            command("sbu clean");
            check.accept("the page lists what lies in the backpack", context.computeOnClient(c -> page() != null && !page().shown().isEmpty()));
            shot("page");
            context.setScreen(() -> null);
        } finally {
            close();
            command("sbu clean stop");
            fill(before);
        }
    }

    private static RankedListPage page() {
        return Minecraft.getInstance().gui.screen() instanceof PageScreen<?> screen && screen.page() instanceof RankedListPage list ? list : null;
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
        context.takeScreenshot("sbu-clean-out-" + name);
    }

    private void chat(String line) {
        mod.session().accept(new Facts.Chat(GameText.of(line), false));
    }
}
