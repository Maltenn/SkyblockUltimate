package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.item.ItemLookHook;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

record ItemLookGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                        SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var server = world.getServer();
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        int slot = context.computeOnClient(c -> c.player.getInventory().getSelectedSlot());
        var saved = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst()
                .getInventory().getItem(slot).copy());
        var real = SbuClientGameTest.skyblockItem(Items.STICK, "LOOK_TEST", "Real Rod", "LEGENDARY");
        var tag = new CompoundTag();
        tag.putString("id", "LOOK_TEST");
        tag.putString("uuid", "c3e33642-1d14-4f06-a300-6dbbaa136768");
        real.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        try {
            if (creative) server.runCommand("gamemode survival @a");
            context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().setItem(slot, real.copy()));
            context.waitTicks(10);
            context.setScreen(() -> new ChatScreen("", false));
            context.waitTicks(3);
            context.getInput().typeChars("/sbu look glint o");
            context.waitTicks(5);
            check.accept("Look completes both glint choices", context.computeOnClient(c ->
                    mod.services().modCommands().suggest("look glint o").size() == 2));
            context.setScreen(() -> null);
            long hand = context.computeOnClient(c -> ItemLookHook.handDraws());
            long hotbar = context.computeOnClient(c -> ItemLookHook.hotbarDraws());
            context.runOnClient(c -> {
                c.getConnection().sendCommand("sbu look name &bBlue Rod");
                c.getConnection().sendCommand("sbu look glint on");
                c.getConnection().sendCommand("sbu look model minecraft:diamond");
            });
            context.waitTicks(12);
            check.accept("Custom model reached hand and hotbar", context.computeOnClient(c ->
                    ItemLookHook.handDraws() > hand && ItemLookHook.hotbarDraws() > hotbar));
            long inventory = context.computeOnClient(c -> ItemLookHook.inventoryDraws());
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(6);
            check.accept("Custom model, glint and both names leave slot data intact", context.computeOnClient(c -> {
                var stack = c.player.getInventory().getItem(slot);
                var lines = Screen.getTooltipFromItem(c, stack);
                var picture = ItemLookHook.picture(stack, ItemDisplayContext.GUI);
                return ItemLookHook.inventoryDraws() > inventory && picture.is(Items.DIAMOND) && picture.hasFoil()
                        && lines.getFirst().getString().equals("Blue Rod")
                        && lines.get(1).getString().contains("Real Rod")
                        && ItemStack.matches(real, stack) && !stack.hasFoil()
                        && stack.getHoverName().getString().equals("Real Rod");
            }));
            context.setScreen(() -> {
                var inv = Minecraft.getInstance().player.getInventory();
                return new ContainerScreen(ChestMenu.threeRows(1, inv), inv, Component.literal("Auction House"));
            });
            check.accept("Server menus always show real items", context.computeOnClient(c -> {
                var stack = c.player.getMainHandItem();
                return ItemLookHook.picture(stack, ItemDisplayContext.GUI) == stack
                        && Screen.getTooltipFromItem(c, stack).getFirst().getString().equals("Real Rod");
            }));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                mod.services().modCommands().run("look reset");
                mod.session().accept(previous);
            });
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().setItem(slot, saved));
            if (creative) server.runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }
}
