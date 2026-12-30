package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.item.ItemPagesPage;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.platform.ui.ItemPagesScreen;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

/** {@code /sbu quests}: the island chapters as lists, a search, and a task that brings the card with its step. */
record QuestsGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final ValueKey<String> STEP = ValueKey.of("world.quests_step", String.class);
    private static final int[] TASKS = {3, 5, 6, 6, 6, 6, 6};

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        var profile = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE));
        var uuid = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE_ID));
        int scale = context.computeOnClient(c -> c.options.guiScale().get());
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "backwater_bayou", "Backwater Bayou"));
            chat("You are playing on profile: Peach");
            chat("Profile ID: 00000000-0000-0000-0000-000000001687");
            mod.kernel().features().refresh();
            bayou();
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
                mod.services().modCommands().run("quests stop");
                c.options.guiScale().set(scale);
                c.resizeGui();
                previous.ifPresent(mod.session()::accept);
                profile.ifPresent(name -> chat("You are playing on profile: " + name));
                uuid.ifPresent(id -> chat("Profile ID: " + id));
            });
            context.waitTicks(5);
        }
    }

    private void list(int gui, String at) {
        context.getInput().setCursorPos(2, 2);
        context.runOnClient(c -> c.getConnection().sendCommand("sbu quests"));
        context.waitTicks(12);
        context.takeScreenshot("sbu-quests-list-" + gui);
        boolean open = context.computeOnClient(c -> page(c) != null && page(c).pages().pages().stream()
                .anyMatch(list -> list.title().equals("Island chapters") && list.rows().size() == 7));
        check.accept("/sbu quests lists the seven islands with chapters" + at, open);
        if (!open) return;
        for (char letter : "titanoboa".toCharArray()) context.getInput().pressKey(InputConstants.KEY_A + letter - 'a');
        context.waitTicks(4);
        check.accept("typing finds a task" + at, context.computeOnClient(c ->
                !page(c).pages().pages().isEmpty() && page(c).pages().pages().getFirst().title().equals("Tasks")));
        context.getInput().pressKey(InputConstants.KEY_TAB);
        context.waitTicks(20);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(20);
        context.takeScreenshot("sbu-quests-card-" + gui);
        check.accept("Enter closes the list and the task is the step" + at, context.computeOnClient(c -> c.gui.screen() == null
                && mod.session().values().get(STEP).orElse("").contains("Titanoboa")));
        island("hub", "Hub");
        context.takeScreenshot("sbu-quests-away-" + gui);
        island("backwater_bayou", "Backwater Bayou");
        context.runOnClient(c -> mod.services().modCommands().run("quests stop"));
        context.waitTicks(4);
        check.accept("/sbu quests stop ends it" + at, context.computeOnClient(c -> mod.session().values().get(STEP).isEmpty()));
    }

    private void island(String mode, String map) {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, map));
            mod.kernel().features().refresh();
        });
        context.waitTicks(20);
    }

    /** What the menu of the Bayou's chapters says: the first two done, some of the others. */
    private void bayou() {
        var items = new ArrayList<SlotItem>();
        int[] done = {TASKS[0], TASKS[1], 0, 1, 0, 0, 0};
        for (int i = 0; i < done.length; i++) items.add(item(19 + i, "Chapter " + List.of("I", "II", "III", "IV", "V", "VI", "VII").get(i),
                "Backwater Bayou", "", "   " + done[i] + "/" + TASKS[i]));
        mod.session().accept(new Facts.MenuOpened(91, GameText.of("Backwater Bayou"), 54));
        mod.session().accept(new Facts.MenuContents(91, items));
        mod.session().accept(new Facts.MenuClosed(91));
    }

    private static SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:lime_stained_glass_pane", null, 1, GameText.of(name), Arrays.stream(lore).map(GameText::of).toList());
    }

    private void chat(String line) { mod.session().accept(new Facts.Chat(GameText.of(line), false)); }

    private static ItemPagesPage page(Minecraft client) {
        return client.gui.screen() instanceof ItemPagesScreen screen ? screen.page() : null;
    }
}
