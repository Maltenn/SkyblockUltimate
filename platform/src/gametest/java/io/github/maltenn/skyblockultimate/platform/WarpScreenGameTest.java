package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.core.ui.page.WarpPage;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.WarpMapScreen;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

/** {@code /sbu warps}: the islands as a picture, a search, and one press that sends one warp and closes it. */
record WarpScreenGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        int scale = context.computeOnClient(c -> c.options.guiScale().get());
        List<String> sent = new CopyOnWriteArrayList<>();
        Consumer<String> sink = context.computeOnClient(c -> mod.commandKeys().sender.sink);
        context.runOnClient(c -> {
            mod.commandKeys().sender.sink = sent::add;
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
        try {
            for (int gui : new int[] {1, 2, 3, 4}) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                context.waitTicks(3);
                picture(gui, sent, " at GUI scale " + gui);
            }
        } finally {
            context.runOnClient(c -> {
                if (page(c) != null) c.gui.screen().onClose();
                mod.commandKeys().sender.sink = sink;
                c.options.guiScale().set(scale);
                c.resizeGui();
                previous.ifPresent(mod.session()::accept);
            });
            context.waitTicks(5);
        }
    }

    private void picture(int gui, List<String> sent, String at) {
        sent.clear();
        context.getInput().setCursorPos(2, 2);
        context.runOnClient(c -> c.getConnection().sendCommand("sbu warps"));
        context.waitTicks(12);
        context.takeScreenshot("sbu-warps-" + gui);
        boolean open = context.computeOnClient(c -> page(c) != null);
        check.accept("/sbu warps opens the islands" + at, open);
        if (!open) return;
        check.accept("every button is on the screen" + at, context.computeOnClient(c -> page(c).children().stream()
                .map(Component::bounds).allMatch(b -> b.x() >= 0 && b.y() >= 0 && b.right() <= c.gui.screen().width
                        && b.bottom() <= c.gui.screen().height)));
        for (char letter : "museum".toCharArray()) context.getInput().pressKey(InputConstants.KEY_A + letter - 'a');
        context.waitTicks(4);
        context.takeScreenshot("sbu-warps-search-" + gui);
        check.accept("typing finds a warp" + at, context.computeOnClient(c -> page(c).label().contains("Museum")));
        check.accept("nothing was sent yet" + at, sent.isEmpty());
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(4);
        check.accept("Enter sends one warp and closes the screen" + at, sent.equals(List.of("warp museum"))
                && context.computeOnClient(c -> c.gui.screen() == null));
        // The shared limit between two commands of the player.
        long next = System.currentTimeMillis() + 1_500;
        while (System.currentTimeMillis() < next) context.waitTick();
    }

    private static WarpPage page(Minecraft client) {
        return client.gui.screen() instanceof WarpMapScreen screen ? screen.page() : null;
    }
}
