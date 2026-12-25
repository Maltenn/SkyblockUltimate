package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.item.ItemPagesPage;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.ItemPagesScreen;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

/** {@code /sbu area}: the places of the Hub as lists, a search, and a place that starts the line. */
record AreaListGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final ValueKey<Boolean> LINE = ValueKey.of("world.guide_line_active", Boolean.class);

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        int scale = context.computeOnClient(c -> c.options.guiScale().get());
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
        try {
            for (int gui : new int[] {2, 4}) {
                context.runOnClient(c -> {
                    c.options.guiScale().set(gui);
                    c.resizeGui();
                });
                context.waitTicks(3);
                list(gui, " at GUI scale " + gui);
            }
        } finally {
            context.runOnClient(c -> {
                if (page(c) != null) c.gui.screen().onClose();
                mod.services().modCommands().run("area off");
                c.options.guiScale().set(scale);
                c.resizeGui();
                previous.ifPresent(mod.session()::accept);
            });
            context.waitTicks(5);
        }
    }

    private void list(int gui, String at) {
        context.getInput().setCursorPos(2, 2);
        context.runOnClient(c -> c.getConnection().sendCommand("sbu area"));
        context.waitTicks(12);
        context.takeScreenshot("sbu-area-list-" + gui);
        boolean open = context.computeOnClient(c -> page(c) != null && page(c).pages().pages().size() == 5);
        check.accept("/sbu area lists areas, houses, NPCs, shops and rounds" + at, open);
        if (!open) return;
        for (char letter : "museum".toCharArray()) context.getInput().pressKey(InputConstants.KEY_A + letter - 'a');
        context.waitTicks(4);
        context.takeScreenshot("sbu-area-search-" + gui);
        check.accept("typing keeps the places with that name" + at, context.computeOnClient(c ->
                !page(c).pages().pages().isEmpty() && page(c).pages().pages().getFirst().title().equals("Houses and caves")));
        context.getInput().pressKey(InputConstants.KEY_TAB);
        context.waitTicks(20);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(6);
        check.accept("Enter closes the list and starts the line" + at, context.computeOnClient(c -> c.gui.screen() == null
                && mod.session().values().get(LINE).orElse(false)));
        context.runOnClient(c -> mod.services().modCommands().run("area off"));
        context.waitTicks(4);
        check.accept("/sbu area off ends it" + at, context.computeOnClient(c -> !mod.session().values().get(LINE).orElse(false)));
    }

    private static ItemPagesPage page(Minecraft client) {
        return client.gui.screen() instanceof ItemPagesScreen screen ? screen.page() : null;
    }
}
