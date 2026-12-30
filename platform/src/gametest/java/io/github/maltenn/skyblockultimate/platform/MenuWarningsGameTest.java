package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** What a menu says at the slot itself: a wasted click in a terminal, and how much too much a BIN costs. */
record MenuWarningsGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                            BiConsumer<String, Boolean> check) {
    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        try {
            wastedClick();
            overpriced();
        } finally {
            close();
            context.getInput().setCursorPos(1, 1);
            context.runOnClient(c -> {
                mod.session().accept(location);
                mod.kernel().features().refresh();
            });
            context.waitTicks(3);
        }
    }

    private void go(String mode, String map) {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, map));
            mod.kernel().features().refresh();
        });
        context.waitTicks(3);
    }

    private void wastedClick() {
        go("dungeon", "Dungeon");
        var chest = new SimpleContainer(36);
        for (int slot = 0; slot < 36; slot++) {
            int column = slot % 9;
            int row = slot / 9;
            boolean pane = (row == 1 || row == 2) && column >= 2 && column <= 6;
            var stack = icon(pane ? Items.STAINED_GLASS_PANE.red() : Items.STAINED_GLASS_PANE.black(), pane ? "§aClick!" : " ");
            if (pane) stack.setCount((row - 1) * 5 + column - 1);
            chest.setItem(slot, stack);
        }
        open(chest, MenuType.GENERIC_9x4, "Click in order!");
        check.accept("No slot flashes before a click", !flashes(13));
        click(13);
        check.accept("A click on the wrong number flashes its slot", flashes(13));
        context.takeScreenshot("sbu-wasted-click");
        check.accept("The other slots stay as they are", !flashes(11));
        context.waitTicks(30);
        check.accept("The flash goes by itself", !flashes(13));
        close();
    }

    private boolean flashes(int slot) {
        return context.computeOnClient(c -> mod.kernel().services().get(SkyblockState.class).menu()
                .flatMap(menu -> mod.services().slotOverlays().guide(slot, menu)).isPresent());
    }

    private void overpriced() {
        context.runOnClient(c -> TooltipGameTest.prices(mod, Map.of(), Map.of("ASPECT_OF_THE_DRAGON", 4_000_000d)));
        go("hub", "Hub");
        context.waitTicks(3);
        var page = new SimpleContainer(54);
        page.setItem(13, SbuClientGameTest.skyblockItem(Items.DIAMOND_SWORD, "ASPECT_OF_THE_DRAGON", "§6Aspect of the Dragon",
                "§7Damage: §c+225", "", "§6§lLEGENDARY SWORD", "§8§m-----------------", "§7Buy it now: §69,000,000 coins"));
        page.setItem(31, icon(Items.GOLD_NUGGET, "§6Buy Item Right Now", "", "§7Price: §69,000,000 coins", "", "§eClick to purchase!"));
        open(page, MenuType.GENERIC_9x6, "BIN Auction View");
        hover(31);
        check.accept("The buy button says how much too much", says(31).contains("5M more"));
        context.takeScreenshot("sbu-overpriced-button");
        close();
        var confirm = new SimpleContainer(27);
        confirm.setItem(13, SbuClientGameTest.skyblockItem(Items.DIAMOND_SWORD, "ASPECT_OF_THE_DRAGON", "§6Aspect of the Dragon",
                "§7Damage: §c+225", "", "§6§lLEGENDARY SWORD"));
        confirm.setItem(11, icon(Items.TERRACOTTA, "§aConfirm", "§7Cost: §69,000,000 coins"));
        confirm.setItem(15, icon(Items.BARRIER, "§cCancel"));
        open(confirm, MenuType.GENERIC_9x3, "Confirm Purchase");
        hover(11);
        check.accept("The Confirm button says it too", says(11).contains("5M more"));
        check.accept("Cancel does not", says(15).isEmpty());
        context.takeScreenshot("sbu-overpriced-confirm");
        close();
    }

    private String says(int slot) {
        return context.computeOnClient(c -> {
            var menu = mod.kernel().services().get(SkyblockState.class).menu().orElseThrow();
            MenuItem item = menu.item(slot).orElseThrow();
            var text = new StringBuilder();
            for (var line : mod.services().tooltips().menuLines(menu, item)) text.append(line.line().text()).append('\n');
            return text.toString();
        });
    }

    private static ItemStack icon(Item type, String name, String... lore) {
        var stack = new ItemStack(type);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(DataComponents.LORE, new ItemLore(java.util.Arrays.stream(lore)
                .map(line -> (Component) Component.literal(line)).toList()));
        return stack;
    }

    private void open(SimpleContainer chest, MenuType<ChestMenu> type, String title) {
        context.getInput().setCursorPos(1, 1);
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu(
                new SimpleMenuProvider((id, inventory, player) -> new ChestMenu(type, id, inventory, chest,
                        chest.getContainerSize() / 9), Component.literal(title))));
        context.waitTicks(20);
    }

    private void hover(int slot) {
        double[] at = SbuClientGameTest.slotCentre(context, slot, false);
        check.accept("slot " + slot + " is on screen", at != null);
        if (at == null) return;
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(6);
    }

    private void click(int slot) {
        hover(slot);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private void close() {
        context.runOnClient(c -> {
            if (c.player.containerMenu != c.player.inventoryMenu) c.player.closeContainer();
            c.gui.setScreen(null);
        });
        context.waitTicks(4);
    }
}
