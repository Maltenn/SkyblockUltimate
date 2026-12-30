package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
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
            context.getInput().holdKey(InputConstants.KEY_F9);
            context.waitTicks(30);
            check.accept("goal key makes the hovered shard a goal, also while held", list().startsWith("Cinderbat"));
            context.getInput().releaseKey(InputConstants.KEY_F9);
            context.waitTicks(25);
            check.accept("goal list leaves the item tooltip clear", context.computeOnClient(c -> {
                int[] tip = TooltipStyle.lastShown(200);
                Rect card = mod.menuExtras().panelBounds().orElse(null);
                return tip != null && card != null && !card.intersects(new Rect(tip[0], tip[1], tip[2], tip[3]));
            }));
            context.takeScreenshot("sbu-shard-goals");
            context.getInput().pressKey(InputConstants.KEY_F9);
            context.waitTicks(5);
            check.accept("goal key takes the goal away", list().startsWith("No shard goals"));
            cloak();
        } finally {
            context.runOnClient(c -> {
                mod.services().modCommands().run("shard clear confirm");
                mod.session().accept(previous);
            });
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.waitTicks(5);
        }
    }

    private void cloak() {
        var sort = Setting.choice("foraging.attributes.sort", "next", "next", "max", "level", "name", "cloak");
        var previous = context.computeOnClient(c -> mod.kernel().settings().get(sort));
        try {
            context.runOnClient(c -> {
                chat("You are playing on profile: Orange");
                chat("Profile ID: 00000000-0000-0000-0000-000000001639");
                mod.kernel().settings().set(sort, "cloak");
            });
            var chest = new SimpleContainer(54);
            chest.setItem(11, SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "ATTRIBUTE_SHARD",
                    "Nature Elemental", "Global", "Source: Grove Shard (C1)", "Syphon 1 shard to unlock!"));
            chest.setItem(12, SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "ATTRIBUTE_SHARD",
                    "Almighty Echo V", "Global", "Source: Molthorn Shard (L42)", "Attribute Level: 5"));
            SbuClientGameTest.open(context, world, chest, 6, "Attribute Menu");
            var pos = SbuClientGameTest.slotCentre(context, 11, false);
            context.getInput().setCursorPos(pos[0], pos[1]);
            context.waitTicks(8);
            check.accept("cloak list leaves shard tooltip clear", context.computeOnClient(c -> {
                var tip = TooltipStyle.lastShown(Pace.recent(200));
                var card = mod.menuExtras().panelBounds().orElseThrow();
                return tip != null && !card.intersects(new Rect(tip[0], tip[1], tip[2], tip[3]));
            }));
            context.getInput().setCursorPos(1, 1);
            context.waitTicks(5);
            var at = context.computeOnClient(c -> {
                var card = mod.menuExtras().panelBounds().orElseThrow();
                double scale = c.getWindow().getGuiScale();
                for (int y = 0; y < card.height(); y++) {
                    var part = mod.services().menuPanels().partAt(card.width() / 2, y);
                    if (part.flatMap(p -> p.click()).filter(b -> b.command().equals("bz Grove Shard")).isPresent())
                        return new double[] {(card.x() + card.width() / 2) * scale, (card.y() + y + 3) * scale};
                }
                throw new AssertionError("Missing cloak Bazaar search");
            });
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(5);
            check.accept("cloak search leaves the cursor empty", context.computeOnClient(c ->
                    c.player.containerMenu.getCarried().isEmpty()));
        } finally {
            context.runOnClient(c -> {
                mod.kernel().settings().set(sort, previous);
                chat("You are playing on profile: Apple");
                chat("Profile ID: 00000000-0000-0000-0000-000000000001");
            });
        }
    }

    private void chat(String text) {
        mod.session().accept(new Facts.Chat(GameText.of(text), false, List.of()));
    }

    private String list() {
        return context.computeOnClient(c -> mod.services().modCommands().run("shard list").text());
    }
}
