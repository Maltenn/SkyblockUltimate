package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.core.ui.page.ActivityPage;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.ActivityScreen;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

/** "What are you doing?": the key opens it, one press picks, and the key closes it again. */
record ActivityGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        int scale = context.computeOnClient(c -> c.options.guiScale().get());
        var doing = context.computeOnClient(c -> mod.kernel().services().get(Doing.class));
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "foraging_3", "Torrhus Canyon"));
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
        try {
            for (int gui : new int[] {1, 2, 3, 4}) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                    doing.pick(Optional.empty());
                });
                context.waitTicks(3);
                menu(gui, doing, " at GUI scale " + gui);
            }
        } finally {
            context.runOnClient(c -> {
                if (page(c) != null) c.gui.screen().onClose();
                doing.pick(Optional.empty());
                c.options.guiScale().set(scale);
                c.resizeGui();
                previous.ifPresent(mod.session()::accept);
            });
            context.waitTicks(5);
        }
    }

    private void menu(int gui, Doing doing, String at) {
        context.getInput().setCursorPos(2, 2);
        context.getInput().pressKey(InputConstants.KEY_B);
        context.waitTicks(12);
        context.takeScreenshot("sbu-doing-" + gui);
        boolean open = context.computeOnClient(c -> page(c) != null);
        check.accept("B opens the menu" + at, open);
        if (!open) return;
        check.accept("every tile is on the screen" + at, context.computeOnClient(c -> page(c).children().stream()
                .map(Component::bounds).allMatch(b -> b.x() >= 0 && b.y() >= 0 && b.right() <= c.gui.screen().width
                        && b.bottom() <= c.gui.screen().height)));
        context.getInput().pressKey(InputConstants.KEY_B);
        context.waitTicks(3);
        check.accept("B closes it again and picks nothing" + at, context.computeOnClient(c -> c.gui.screen() == null)
                && context.computeOnClient(c -> doing.picked().isEmpty()));
        context.getInput().pressKey(InputConstants.KEY_B);
        context.waitTicks(5);
        double[] tile = context.computeOnClient(c -> {
            var b = page(c).children().stream().filter(x -> x.label().equals("Honeyhives")).findFirst().orElseThrow().bounds();
            double by = c.getWindow().getScreenWidth() / (double) c.gui.screen().width;
            return new double[] {(b.x() + b.width() / 2) * by, (b.y() + b.height() / 2) * by};
        });
        context.getInput().setCursorPos(tile[0], tile[1]);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        check.accept("a click picks honeyhives and closes" + at, context.computeOnClient(c -> c.gui.screen() == null)
                && context.computeOnClient(c -> doing.picked().equals(Optional.of(Activity.HIVES))));
        context.takeScreenshot("sbu-doing-picked-" + gui);
    }

    private static ActivityPage page(Minecraft client) {
        return client.gui.screen() instanceof ActivityScreen screen ? screen.page() : null;
    }
}
