package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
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

/** The Bingo panel beside its menu: clear of the tooltip, and a click pins a goal without touching the menu. */
record BingoGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                     SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var profile = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE));
        var uuid = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE_ID));
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", null));
                chat("You are playing on profile: Orange");
                chat("Profile ID: 00000000-0000-0000-0000-000000000815");
                sidebar("\u24b7 Bingo");
            });
            var card = new SimpleContainer(54);
            card.setItem(3, SbuClientGameTest.skyblockItem(Items.PAPER, "GOAL_A", "Miner", "Personal Goal", "",
                    "Obtain level 5 in the Mining Skill.", "", "Reward", "1 Bingo Point"));
            card.setItem(4, SbuClientGameTest.skyblockItem(Items.PAPER, "GOAL_B", "Bone Collector", "Personal Goal", "",
                    "Reach 60,000 Bone Collection.", "", "Reward", "1 Bingo Point"));
            SbuClientGameTest.open(context, world, card, 6, "Bingo Card");
            var pos = SbuClientGameTest.slotCentre(context, 4, false);
            context.getInput().setCursorPos(pos[0], pos[1]);
            context.waitTicks(8);
            check.accept("Bingo panel leaves the tooltip clear", context.computeOnClient(c -> {
                var tip = TooltipStyle.lastShown(200);
                var panel = mod.menuExtras().panelBounds().orElseThrow();
                return tip != null && !panel.intersects(new Rect(tip[0], tip[1], tip[2], tip[3]));
            }));
            context.getInput().setCursorPos(1, 1);
            context.waitTicks(5);
            var at = context.computeOnClient(c -> {
                var panel = mod.menuExtras().panelBounds().orElseThrow();
                double scale = c.getWindow().getGuiScale();
                double[] last = null;
                for (int y = 0; y < panel.height(); y++) {
                    var part = mod.services().menuPanels().partAt(panel.width() / 2, y);
                    if (part.flatMap(p -> p.local()).isPresent()) {
                        last = new double[] {(panel.x() + panel.width() / 2) * scale, (panel.y() + y - 2) * scale};
                    }
                }
                if (last == null) throw new AssertionError("No goal to pin");
                return last;
            });
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(5);
            check.accept("A click pins a Bingo goal", context.computeOnClient(c -> mod.session().values()
                    .get(Id.of("everyday.bingo.card"))
                    .filter(shown -> shown.toString().contains("pinned=true")).isPresent()
                    && c.player.containerMenu.getSlot(3).getItem().is(Items.PAPER)
                    && c.player.containerMenu.getCarried().isEmpty()));
        } finally {
            context.runOnClient(c -> {
                c.player.closeContainer();
                sidebar("");
                mod.session().accept(location);
                profile.ifPresent(name -> chat("You are playing on profile: " + name));
                uuid.ifPresent(id -> chat("Profile ID: " + id));
            });
            context.waitTicks(5);
        }
    }

    private void sidebar(String line) {
        mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(line))));
    }

    private void chat(String line) {
        mod.session().accept(new Facts.Chat(GameText.of(line), false));
    }
}
