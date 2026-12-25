package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Items;

/** A goal set and removed by clicking the card beside a skill's menu, and with the command. */
record SkillGoalGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                         SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var profile = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE));
        var uuid = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE_ID));
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", null));
            chat("You are playing on profile: Orange");
            chat("Profile ID: 00000000-0000-0000-0000-000000000817");
        });
        try {
            var skills = new SimpleContainer(54);
            skills.setItem(20, SbuClientGameTest.skyblockItem(Items.GOLDEN_HOE, "SKILL", "Farming LIV",
                    "Progress to Level LV: 63.8%", "                          3,511,280.1/5.5M"));
            SbuClientGameTest.open(context, world, skills, 6, "Your Skills");
            var farming = new SimpleContainer(54);
            farming.setItem(20, SbuClientGameTest.skyblockItem(Items.GOLDEN_HOE, "SKILL", "Farming Skill",
                    "Farm crops and shear sheep to earn Farming XP!"));
            SbuClientGameTest.open(context, world, farming, 6, "Farming Skill");
            var pos = SbuClientGameTest.slotCentre(context, 20, false);
            context.getInput().setCursorPos(pos[0], pos[1]);
            context.waitTicks(8);
            check.accept("Skill goal leaves tooltip clear", context.computeOnClient(c -> {
                var tip = TooltipStyle.lastShown(200);
                var card = mod.menuExtras().panelBounds().orElseThrow();
                return tip != null && !card.intersects(new Rect(tip[0], tip[1], tip[2], tip[3]));
            }));
            clickPart(false);
            check.accept("Skill goal set by a click", goal().equals("55"));
            clickPart(true);
            check.accept("Skill goal removed by a click", goal().isEmpty());
            check.accept("Skill goal set by the command", context.computeOnClient(c ->
                    mod.services().modCommands().run("skill farming 60").done()) && goal().equals("60"));
        } finally {
            context.runOnClient(c -> {
                mod.services().modCommands().run("skill farming off");
                c.player.closeContainer();
                mod.session().accept(location);
                profile.ifPresent(name -> chat("You are playing on profile: " + name));
                uuid.ifPresent(id -> chat("Profile ID: " + id));
            });
            context.waitTicks(5);
        }
    }

    private String goal() {
        return context.computeOnClient(c -> mod.kernel().services().get(Trackers.class)
                .tracker(Id.of("skill_levels")).label("goal.Farming").orElse(""));
    }

    /** Clicks the first button of the card, or its last one. */
    private void clickPart(boolean last) {
        context.getInput().setCursorPos(1, 1);
        context.waitTicks(5);
        var at = context.computeOnClient(c -> {
            var card = mod.menuExtras().panelBounds().orElseThrow();
            double scale = c.getWindow().getGuiScale();
            int found = -1;
            for (int y = 0; y < card.height() && (last || found < 0); y++) {
                var part = mod.services().menuPanels().partAt(card.width() / 2, y);
                if (part.flatMap(p -> p.local()).isPresent()) found = y;
            }
            if (found < 0) throw new AssertionError("Missing skill goal button");
            return new double[] {(card.x() + card.width() / 2) * scale, (card.y() + found + (last ? -3 : 3)) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
    }

    private void chat(String line) {
        mod.session().accept(new Facts.Chat(GameText.of(line), false));
    }
}
