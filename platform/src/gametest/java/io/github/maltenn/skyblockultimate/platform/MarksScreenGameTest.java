package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.core.ui.page.MarksPage;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.foraging.FloorDrops;
import io.github.maltenn.skyblockultimate.platform.ui.MarksScreen;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

/** {@code /sbu marks}: opens at the island the player is on, a click on a picture picks it, and the last button closes it. */
record MarksScreenGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        int scale = context.computeOnClient(c -> c.options.guiScale().get());
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "foraging_3", "Torrhus Canyon"));
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
        try {
            for (int gui : List.of(1, 2, 3, 4)) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                context.waitTicks(3);
                pick(gui, " at GUI scale " + gui);
            }
        } finally {
            context.runOnClient(c -> {
                if (page(c) != null) c.gui.screen().onClose();
                mod.kernel().settings().reset(FloorDrops.MARK);
                c.options.guiScale().set(scale);
                c.resizeGui();
                previous.ifPresent(mod.session()::accept);
            });
            context.waitTicks(5);
        }
    }

    private void pick(int gui, String at) {
        Setting<String> mark = FloorDrops.MARK;
        context.runOnClient(c -> {
            mod.kernel().settings().reset(mark);
            c.getConnection().sendCommand("sbu marks");
        });
        context.waitTicks(12);
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(2);
        context.takeScreenshot("sbu-marks-" + gui);
        check.accept("/sbu marks opens at this island" + at,
                context.computeOnClient(c -> page(c) != null && page(c).label().contains("Torrhus")));
        check.accept("its buttons are on the screen" + at, context.computeOnClient(c -> page(c).uiRoot().focusOrder().stream()
                .map(Component::bounds).allMatch(b -> b.x() >= 0 && b.right() <= c.gui.screen().width)));
        click("Floor Drops: With its name");
        context.takeScreenshot("sbu-marks-picked-" + gui);
        check.accept("a click on a picture picks it" + at,
                context.computeOnClient(c -> mod.kernel().settings().get(mark)).equals(MarkStyle.NAME));
        click("Crystal Hollows");
        context.takeScreenshot("sbu-marks-hollows-" + gui);
        check.accept("an area opens" + at, context.computeOnClient(c -> page(c).label().contains("Hollows")));
        for (int i = 0; i < 20 && context.computeOnClient(c -> page(c) != null); i++) {
            click(context.computeOnClient(c -> find(c, "Done") != null) ? "Done" : "Next area");
        }
        check.accept("the last area closes it" + at, context.computeOnClient(c -> c.gui.screen() == null));
    }

    private void click(String label) {
        double[] spot = context.computeOnClient(c -> {
            Component found = find(c, label);
            if (found == null) return null;
            Rect b = found.bounds();
            double scale = c.getWindow().getGuiScale();
            return new double[] {b.centerX() * scale, b.centerY() * scale};
        });
        check.accept("there is a button " + label, spot != null);
        if (spot == null) return;
        context.getInput().setCursorPos(spot[0], spot[1]);
        context.waitTicks(1);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private static Component find(Minecraft client, String label) {
        return page(client) == null ? null : page(client).uiRoot().focusOrder().stream().filter(c -> c.label().equals(label))
                .findFirst().orElse(null);
    }

    private static MarksPage page(Minecraft client) {
        return client.gui.screen() instanceof MarksScreen screen ? screen.page() : null;
    }
}
