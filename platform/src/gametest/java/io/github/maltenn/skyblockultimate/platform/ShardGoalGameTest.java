package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Items;

/** The key over a shard: one press is a goal, a held key does not take it away again, the next press does. */
record ShardGoalGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                         BiConsumer<String, Boolean> check) {
    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                chat("You are playing on profile: Apple");
                chat("Profile ID: 00000000-0000-0000-0000-000000000001");
            });
            context.waitTicks(5);
            context.runOnClient(c -> mod.services().modCommands().run("shard clear confirm"));
            var chest = new SimpleContainer(54);
            chest.setItem(13, SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "ATTRIBUTE_SHARD", "Cinderbat Shard"));
            SbuClientGameTest.open(context, world, chest, 6, "Hunting Box");
            var pos = SbuClientGameTest.slotCentre(context, 13, false);
            context.getInput().setCursorPos(pos[0], pos[1]);
            context.waitTicks(3);
            context.getInput().holdKey(InputConstants.KEY_F7);
            context.waitTicks(30);
            check.accept("goal key makes the hovered shard a goal, also while held", list().startsWith("Cinderbat"));
            context.getInput().releaseKey(InputConstants.KEY_F7);
            context.waitTicks(25);
            check.accept("goal list leaves the item tooltip clear", context.computeOnClient(c -> {
                int[] tip = TooltipStyle.lastShown(200);
                Rect card = mod.menuExtras().panelBounds().orElse(null);
                return tip != null && card != null && !card.intersects(new Rect(tip[0], tip[1], tip[2], tip[3]));
            }));
            context.takeScreenshot("sbu-shard-goals");
            context.getInput().pressKey(InputConstants.KEY_F7);
            context.waitTicks(5);
            check.accept("goal key takes the goal away", list().startsWith("No shard goals"));
        } finally {
            context.runOnClient(c -> {
                mod.services().modCommands().run("shard clear confirm");
                mod.session().accept(previous);
            });
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.waitTicks(5);
        }
    }

    private void chat(String text) {
        mod.session().accept(new Facts.Chat(GameText.of(text), false, List.of()));
    }

    private String list() {
        return context.computeOnClient(c -> mod.services().modCommands().run("shard list").text());
    }
}
