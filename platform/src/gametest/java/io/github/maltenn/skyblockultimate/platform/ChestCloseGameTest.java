package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.dungeons.ChestClose;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A secret chest closed by key, on the client and on the server, and everything that must leave it open. */
record ChestCloseGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                          SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("dungeons.chest_close.enabled", false);

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var settings = mod.kernel().settings();
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "dungeon", "Dungeon"));
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
            });
            open("Chest");
            press(InputConstants.KEY_W);
            check.accept("Chest close off leaves the chest open", shown());
            context.runOnClient(c -> {
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
            });
            context.waitTicks(2);
            press(InputConstants.KEY_C);
            check.accept("Other keys leave the chest open", shown());
            context.runOnClient(c -> ((ContainerScreen) c.gui.screen()).getMenu().setCarried(new ItemStack(Items.PAPER)));
            press(InputConstants.KEY_W);
            check.accept("An item on the cursor keeps the chest open", shown());
            context.runOnClient(c -> ((ContainerScreen) c.gui.screen()).getMenu().setCarried(ItemStack.EMPTY));
            press(InputConstants.KEY_W);
            check.accept("A movement key closes the chest", !shown());
            check.accept("The server sees the chest closed", world.getServer().computeOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                return player.containerMenu == player.inventoryMenu;
            }));
            open("Wood Chest");
            press(InputConstants.KEY_W);
            check.accept("A reward chest stays open", shown());
            context.runOnClient(c -> settings.override(ChestClose.KEYS, ChestClose.ANY));
            open("Large Chest");
            press(InputConstants.KEY_1);
            check.accept("Hotbar keys stay the game's", shown());
            press(InputConstants.KEY_C);
            check.accept("Any other key closes the chest", !shown());
        } finally {
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                settings.clearOverride(ENABLED);
                settings.clearOverride(ChestClose.KEYS);
                mod.session().accept(previous);
                mod.kernel().features().refresh();
            });
            context.waitTicks(5);
        }
    }

    private void open(String title) {
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            player.closeContainer();
            player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new ChestMenu(MenuType.GENERIC_9x3, id,
                    inventory, new SimpleContainer(27), 3), Component.literal(title)));
        });
        context.waitTicks(12);
    }

    private void press(int key) {
        context.getInput().pressKey(key);
        context.waitTicks(5);
    }

    private boolean shown() {
        return context.computeOnClient(c -> c.gui.screen() instanceof ContainerScreen);
    }
}
