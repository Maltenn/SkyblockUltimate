package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.collection.CollectionLogPage;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.everyday.CollectionView;
import io.github.maltenn.skyblockultimate.platform.ui.CollectionLogScreen;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import java.util.HashSet;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

/** {@code /sbu log}: tabs, sources, search, wheel and closing by mouse and keyboard, in each look. */
record CollectionLogGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        // The log is closed between two profiles, which is how a section before this one may leave it.
        context.runOnClient(c -> {
            if (mod.session().values().get(SkyblockValues.PROFILE_ID).isEmpty()) {
                mod.session().accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000923"), false));
            }
        });
        context.waitFor(c -> mod.session().values().get(CollectionView.VIEW).isPresent(), 200);
        var settings = mod.kernel().settings();
        String look = context.computeOnClient(c -> Looks.current(settings));
        int scale = context.computeOnClient(c -> c.options.guiScale().get());
        int blur = context.computeOnClient(c -> c.options.menuBackgroundBlurriness().get());
        long kills = context.computeOnClient(c -> revenant().kc());
        boolean had = context.computeOnClient(c -> scythe().obtained());
        try {
            edits(had);
            for (String next : List.of("overhaul", "lite", "classic")) {
                context.runOnClient(c -> Looks.choose(settings, next));
                context.waitTicks(3);
                browse(next);
                context.runOnClient(c -> c.options.menuBackgroundBlurriness().set(0)); // each frame of it is slow here
            }
            everyTab();
            smallScreen();
        } finally {
            context.setScreen(() -> null);
            scale(scale);
            context.runOnClient(c -> {
                c.options.menuBackgroundBlurriness().set(blur);
                Looks.choose(settings, look);
                command("log kc revenant " + kills);
                if (!had) command("log remove Scythe Blade");
            });
            context.waitTicks(3);
        }
    }

    /** What the command changes is in the log, and what it cannot do is said. */
    private void edits(boolean had) {
        check.accept("a kill count is set", CommandsGameTest.says(context, "log kc revenant 1,532", "is now 1,532")
                && context.computeOnClient(c -> revenant().kc() == 1532));
        if (!had) {
            CommandsGameTest.says(context, "log add Scythe Blade", "Marked");
            check.accept("a drop is marked", context.computeOnClient(c -> scythe().count() == 1 && scythe().firstKc() == 1532));
        }
        for (String[] wrong : new String[][] {{"log kc", "needs boss and kills"}, {"log kc revenant many", "whole number"},
                {"log add", "needs an item"}, {"log kc nobody 5", "No boss called"}, {"log add No Such Drop", "No item called"},
                {"log remove No Such Drop", "No item called"}}) {
            check.accept("/sbu " + wrong[0] + " says why not " + CommandsGameTest.answers(context, wrong[0]),
                    CommandsGameTest.says(context, wrong[0], wrong[1]));
        }
        check.accept("none of these opens the log", context.computeOnClient(c -> page(c) == null));
    }

    private void browse(String look) {
        context.getInput().setCursorPos(2, 2);
        open("");
        check.accept(look + ": /sbu log opens every tab", read(p -> p.model().tabs().size() >= 5 && p.query().isEmpty()));
        click(sheet()[0] + 14, sheet()[1] + 33);
        click(sheet()[0] + 60, sheet()[1] + 46 + 2.5f * 20);
        check.accept(look + ": a click opens the first tab and its third source", read(p -> p.tab() == 0 && p.source() == 2));
        press(InputConstants.KEY_UP, 3);
        context.waitTicks(15);
        context.takeScreenshot("sbu-collection-log-" + look);
        check.accept(look + ": the arrow goes up to the first source", read(p -> p.tab() == 0 && p.source() == 0));

        type("scythe blade");
        context.waitTicks(10);
        move(sheet()[0] + 8 + 11, sheet()[1] + 46 + 30 + 11);
        check.accept(look + ": typing finds the drop and hovering names it", read(p -> p.query().equals("scythe blade")
                && p.hoveredSlot() == 0 && p.slots().getFirst().name().equals("Scythe Blade")));
        context.takeScreenshot("sbu-collection-log-search-" + look);
        press(InputConstants.KEY_ESCAPE, 1);
        check.accept(look + ": Escape clears the search first", read(p -> p.query().isEmpty()));
        press(InputConstants.KEY_ESCAPE, 1);
        check.accept(look + ": then closes the log", context.computeOnClient(c -> c.gui.screen() == null));
    }

    /** Everything a look does not change. */
    private void everyTab() {
        open("");
        var reached = new HashSet<Integer>();
        for (float x = 14; x < sheet()[2]; x += 24) {
            click(sheet()[0] + x, sheet()[1] + 33);
            reached.add(read(CollectionLogPage::tab));
        }
        int tabs = read(p -> p.model().tabs().size());
        check.accept("a click opens each of " + tabs + " tabs " + reached, reached.size() == tabs);
        type("s");
        check.accept("one letter finds many", read(p -> p.slots().size() > 200));
        move(sheet()[0] + 8 + 11, sheet()[1] + 46 + 30 + 11);
        int first = read(CollectionLogPage::hoveredSlot);
        context.getInput().scroll(-3);
        context.waitTicks(2);
        check.accept("the wheel moves the results", first == 0 && read(p -> p.hoveredSlot() > 20));
        press(InputConstants.KEY_BACKSPACE, 1);
        check.accept("Backspace ends the search", read(p -> p.query().isEmpty()));
        click(sheet()[0] + 14, sheet()[1] + 33);
        press(InputConstants.KEY_RIGHT, 3);
        press(InputConstants.KEY_DOWN, 1);
        press(InputConstants.KEY_ESCAPE, 1);
        open("necron");
        check.accept("/sbu log necron opens the search, in the place left", read(p -> p.query().equals("necron")
                && !p.slots().isEmpty() && p.tab() == 3 && p.source() == 1));
        press(InputConstants.KEY_ESCAPE, 2);
        check.accept("closed again", context.computeOnClient(c -> c.gui.screen() == null));
    }

    /** A small screen: the list of the Dungeons is longer than the sheet. */
    private void smallScreen() {
        scale(6);
        open("");
        press(InputConstants.KEY_LEFT, 3);
        press(InputConstants.KEY_RIGHT, 1);
        move(sheet()[0] + 60, sheet()[1] + 46 + 30);
        context.getInput().scroll(-2);
        context.waitTicks(2);
        click(sheet()[0] + 60, sheet()[1] + 46 + 30);
        check.accept("the wheel moves the list " + read(CollectionLogPage::source), read(p -> p.tab() == 1 && p.source() == 3));
        press(InputConstants.KEY_DOWN, 4);
        context.waitTicks(10);
        context.takeScreenshot("sbu-collection-log-small");
        check.accept("the keys go to the last one", read(p -> p.source() == p.model().tabs().get(1).sources().size() - 1));
        for (int i = 0; i < 8; i++) click(sheet()[0] + sheet()[2] - 12, sheet()[1] + 33);
        context.waitTicks(10);
        context.takeScreenshot("sbu-collection-log-small-tabs");
        check.accept("the mouse reaches the last tab " + read(CollectionLogPage::tab),
                read(p -> p.tab() == p.model().tabs().size() - 1));
        press(InputConstants.KEY_ESCAPE, 1);
    }

    private void scale(int value) {
        context.runOnClient(c -> {
            c.options.guiScale().set(value);
            c.resizeGui();
            if (value > 0) c.getWindow().setGuiScale(value);
        });
        context.waitTicks(3);
    }

    private void open(String search) {
        context.runOnClient(c -> command(("log " + search).strip()));
        for (int i = 0; i < 40 && context.computeOnClient(c -> page(c) == null); i++) context.waitTick();
        context.waitTicks(3);
    }

    private static void command(String text) {
        Minecraft.getInstance().getConnection().sendCommand("sbu " + text);
    }

    private void press(int key, int times) {
        for (int i = 0; i < times; i++) {
            context.getInput().pressKey(key);
            context.waitTick();
        }
    }

    private void type(String text) {
        for (char letter : text.toCharArray()) press(letter == ' ' ? InputConstants.KEY_SPACE : InputConstants.KEY_A + letter - 'a', 1);
    }

    private void move(float x, float y) {
        double scale = context.computeOnClient(c -> (double) c.getWindow().getGuiScale());
        context.getInput().setCursorPos(x * scale, y * scale);
        context.waitTicks(2);
    }

    private void click(float x, float y) {
        move(x, y);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    /** Left, top, width and height of the sheet in the middle of the screen. */
    private float[] sheet() {
        return context.computeOnClient(c -> {
            float width = c.getWindow().getGuiScaledWidth();
            float height = c.getWindow().getGuiScaledHeight();
            float w = Math.min(560, width - 24);
            float h = Math.min(320, height - 24);
            return new float[] {Math.round((width - w) / 2), Math.round((height - h) / 2), w, h};
        });
    }

    private <T> T read(Function<CollectionLogPage, T> what) {
        return context.computeOnClient(c -> what.apply(page(c)));
    }

    private static CollectionLogPage page(Minecraft client) {
        return client.gui.screen() instanceof CollectionLogScreen screen ? screen.page() : null;
    }

    private CollectionView.Source revenant() {
        return mod.session().values().get(CollectionView.VIEW).orElseThrow().tabs().stream().flatMap(t -> t.sources().stream())
                .filter(s -> s.id().equals("revenant")).findFirst().orElseThrow();
    }

    private CollectionView.Item scythe() {
        return revenant().items().stream().filter(i -> i.id().equals("SCYTHE_BLADE")).findFirst().orElseThrow();
    }
}
