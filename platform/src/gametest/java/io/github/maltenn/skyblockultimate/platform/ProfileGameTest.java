package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileViewer;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen;
import java.util.*;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

record ProfileGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private void hover(String tab) {
        var point = context.computeOnClient(c -> {
            var screen = (ClientMenuScreen) c.gui.screen();
            var slot = SlotWidgets.of(screen).stream()
                    .filter(w -> w.slot().container == screen.getMenu().getContainer())
                    .filter(w -> w.slot().getItem().getHoverName().getString().equals(tab))
                    .findFirst().orElseThrow(() -> new AssertionError("Missing tab " + tab));
            double scale = c.getWindow().getGuiScale();
            return new double[]{(slot.getX() + 9) * scale, (slot.getY() + 9) * scale};
        });
        context.getInput().setCursorPos(point[0], point[1]);
        context.waitTicks(2);
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.session().accept(new Facts.Chat(GameText.of("You are playing on profile: Banana"), false));
        });
        context.waitTicks(2);
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000853"), false));
            mod.kernel().services().get(Trackers.class).tracker(Id.of("everyday.collections")).setLabel("tiers",
                    "SAND\tSand\t7\t14375\t0\t25000\t+25,000 Mining Experience\t0\tfalse\ncategory\tSAND\tMining");
            mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 1,000"))));
            var widget = new TabWidget("Skills", "Skills", List.of(" Mining 14: 22,922/75k"), true);
            mod.kernel().events().post(new TabWidgetChanged("Skills", Optional.of(widget)));
            c.getConnection().sendCommand("sbu pv");
        });
        context.waitTicks(5);
        check.accept("profile opened", context.computeOnClient(c -> c.gui.screen() instanceof ClientMenuScreen screen
                && screen.getTitle().getString().equals("Banana · Overview")));
        hover("Skills");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(1);
        check.accept("profile ignores right click", context.computeOnClient(c -> c.gui.screen() instanceof ClientMenuScreen screen
                && screen.getTitle().getString().equals("Banana · Overview")));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        boolean skills = false;
        for (int tick = 0; tick < 20 && !skills; tick++) {
            context.waitTicks(1);
            skills = context.computeOnClient(c -> c.gui.screen() instanceof ClientMenuScreen screen
                    && screen.getTitle().getString().equals("Banana · Skills"));
        }
        check.accept("profile skills", skills);
        hover("Collections");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        check.accept("profile collections", context.computeOnClient(c -> c.gui.screen() instanceof ClientMenuScreen screen
                && screen.getTitle().getString().equals("Banana · Collections")
                && screen.getMenu().getContainer().getItem(11).getHoverName().getString().equals("Sand · Tier 7")));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        check.accept("profile released", context.computeOnClient(c -> c.gui.screen() == null
                && !mod.session().values().get(ProfileViewer.ACTIVE).orElseThrow()));
        context.runOnClient(c -> mod.session().accept(previous.orElse(new Facts.Location("gametest", "LOBBY", null, null, null))));
    }
}
