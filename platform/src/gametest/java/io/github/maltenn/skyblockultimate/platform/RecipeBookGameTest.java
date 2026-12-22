package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Items;

record RecipeBookGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                          BiConsumer<String, Boolean> check) {
    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var mapping = context.computeOnClient(c -> KeyMapping.get("key.skyblockultimate.item_recipe"));
        var original = context.computeOnClient(c -> KeyMappingHelper.getBoundKeyOf(mapping));
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                mapping.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_F6));
                c.getConnection().sendCommand("sbu recipe hyper");
            });
            context.waitTicks(5);
            int result = context.computeOnClient(c -> {
                var menu = ((ClientMenuScreen) c.gui.screen()).getMenu();
                return IntStream.range(0, 45).filter(i -> menu.getSlot(i).getItem().getHoverName()
                        .getString().equalsIgnoreCase("Hyperion")).findFirst().orElseThrow();
            });
            click(result);
            check.accept("recipe output and catalogue icon", context.computeOnClient(c -> {
                var stack = ((ClientMenuScreen) c.gui.screen()).getMenu().getSlot(25).getItem();
                return stack.getHoverName().getString().equalsIgnoreCase("Hyperion")
                        && mod.items().catalog().appearance("HYPERION").map(icon ->
                        stack.is(MinecraftPainter.build(icon).getItem())).orElseGet(() -> stack.is(Items.PAPER));
            }));
            click(20);
            check.accept("ingredient opens its recipe", !hyperion());
            click(51);
            check.accept("recipe history", hyperion());
            click(52);
            check.accept("recipe closed", context.computeOnClient(c -> c.gui.screen() == null));

            var chest = new SimpleContainer(27);
            chest.setItem(13, SbuClientGameTest.skyblockItem(Items.IRON_SWORD, "HYPERION", "Sword"));
            SbuClientGameTest.open(context, world, chest, 3, "Chest");
            var parent = context.computeOnClient(c -> c.gui.screen());
            point(13);
            context.getInput().pressKey(InputConstants.KEY_F6);
            context.waitTicks(4);
            check.accept("recipe key reads custom id", hyperion());
            click(52);
            check.accept("recipe returns to same chest", context.computeOnClient(c -> c.gui.screen() == parent));
        } finally {
            context.runOnClient(c -> {
                if (c.gui.screen() instanceof ClientMenuScreen book) book.onClose();
                mapping.setKey(original);
                mod.session().accept(previous);
            });
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.waitTicks(5);
        }
    }

    private boolean hyperion() {
        return context.computeOnClient(c -> c.gui.screen() instanceof ClientMenuScreen book
                && book.getMenu().getSlot(25).getItem().getHoverName().getString().equalsIgnoreCase("Hyperion"));
    }

    private void point(int slot) {
        var pos = SbuClientGameTest.slotCentre(context, slot, false);
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTicks(2);
    }

    private void click(int slot) {
        point(slot);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }
}
