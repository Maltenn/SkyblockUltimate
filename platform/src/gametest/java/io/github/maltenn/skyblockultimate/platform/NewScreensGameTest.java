package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.page.ListPage;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.everyday.CustomProfit;
import io.github.maltenn.skyblockultimate.features.everyday.ScoreboardLines;
import io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen;
import io.github.maltenn.skyblockultimate.platform.chat.ChatSearchBar;
import io.github.maltenn.skyblockultimate.platform.ui.ListScreen;
import io.github.maltenn.skyblockultimate.platform.ui.PicturesScreen;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatSheet;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.SidebarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** The screens of round 12 by their commands: scoreboard lines, My profit, item look, screenshots, and search in the open chat. */
record NewScreensGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                          BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> PROFIT = Setting.toggle("everyday.custom_profit.enabled", true);
    private static final Setting<Boolean> HISTORY = Setting.toggle("chat.history.enabled", true);
    private static final Setting<Boolean> SEARCH = Setting.toggle("chat.history.search", true);
    private static final Setting<Boolean> STREAMER = Setting.toggle("everyday.streamer_mode.enabled", false);
    private static final String PROBE = "sbu-gallery-probe.png";

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        var sent = new CopyOnWriteArrayList<String>();
        var sink = client(() -> {
            var before = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            var settings = mod.kernel().settings();
            settings.override(PROFIT, true);
            settings.override(HISTORY, true);
            settings.override(SEARCH, true);
            settings.override(VanillaStyle.SCOREBOARD, true);
            mod.kernel().features().refresh();
            return before;
        });
        try {
            scoreboard();
            profit();
            look();
            screenshots();
            chatSearch();
            check.accept("the new screens send nothing " + sent, sent.isEmpty());
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                mod.commandKeys().sender.sink = sink;
                var settings = mod.kernel().settings();
                for (var setting : List.of(PROFIT, HISTORY, SEARCH, VanillaStyle.SCOREBOARD)) settings.clearOverride(setting);
                previous.ifPresent(mod.session()::accept);
                mod.kernel().features().refresh();
            });
            context.waitTicks(5);
        }
    }

    /** Hiding a line in the editor takes it off the scoreboard at once. */
    private void scoreboard() {
        var saved = client(() -> mod.kernel().settings().get(ScoreboardLines.LINES));
        try {
            context.runOnClient(c -> mod.kernel().settings().reset(ScoreboardLines.LINES));
            SbuClientGameTest.sidebar(world, SbuClientGameTest.SIDEBAR_GARDEN);
            context.waitTicks(20);
            check.accept("the scoreboard shows the purse " + client(SidebarStyle::report), client(SidebarStyle::report).contains("Purse"));
            command("scoreboard");
            boolean open = client(() -> screen() instanceof ListScreen list && list.getTitle().getString().equals("Scoreboard lines"));
            check.accept("/sbu scoreboard opens its lines", open);
            if (!open) return;
            check.accept("the editor lists the purse", client(() -> choose("purse")));
            context.waitTicks(5);
            context.takeScreenshot("sbu-scoreboard-lines");
            context.runOnClient(c -> press(list().control("on")));
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(20);
            String now = client(SidebarStyle::report);
            check.accept("a line switched off is gone, its neighbour stays " + now, !now.contains("Purse") && now.contains("Copper"));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> mod.kernel().settings().set(ScoreboardLines.LINES, saved));
            world.getServer().runCommand("scoreboard objectives remove sbu");
            context.waitTicks(3);
        }
    }

    private boolean choose(String entry) {
        for (int i = 0; ; i++) {
            list().select(i);
            var now = list().entry();
            if (now == null) return false;
            if (now.id().equals(entry)) return true;
            if (i > 60) return false;
        }
    }

    private void profit() {
        var saved = client(() -> mod.kernel().settings().get(CustomProfit.TRACKERS));
        try {
            context.runOnClient(c -> mod.kernel().settings().reset(CustomProfit.TRACKERS));
            context.waitTicks(3);
            command("profit edit");
            check.accept("/sbu profit edit opens an empty list that asks for the first entry",
                    client(() -> screen() instanceof ListScreen list && list.getTitle().getString().equals("My profit") && list.page().adding()));
            context.takeScreenshot("sbu-profit-edit");
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> mod.kernel().settings().set(CustomProfit.TRACKERS, saved));
            context.waitTicks(3);
        }
    }

    /** Glint by mouse, in a menu only the client knows. */
    private void look() {
        var server = world.getServer();
        boolean creative = client(() -> Minecraft.getInstance().player.getAbilities().instabuild);
        int slot = client(() -> Minecraft.getInstance().player.getInventory().getSelectedSlot());
        var kept = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().getItem(slot).copy());
        var stack = SbuClientGameTest.skyblockItem(Items.STICK, "LOOK_SCREEN", "Look Rod", "LEGENDARY");
        var tag = new CompoundTag();
        tag.putString("id", "LOOK_SCREEN");
        String uuid = "c3e33642-1d14-4f06-a300-6dbbaa136769";
        tag.putString("uuid", uuid);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        try {
            if (creative) server.runCommand("gamemode survival @a");
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().setItem(slot, stack.copy()));
            context.waitTicks(10);
            command("look");
            boolean open = client(() -> title().startsWith("Item look"));
            check.accept("/sbu look opens the look menu (" + client(NewScreensGameTest::title) + ")", open);
            if (!open) return;
            context.takeScreenshot("sbu-look-name");
            click(11);
            check.accept("a click opens Glint (" + client(NewScreensGameTest::title) + ")", client(() -> title().equals("Item look: Glint")));
            click(30);
            check.accept("Always gives the held item a glint", client(() -> {
                var look = mod.kernel().services().get(ItemLooks.class).saved().get(uuid);
                return look != null && look.glint() == ItemLooks.Glint.ON;
            }));
            context.getInput().setCursorPos(0, 0);
            context.waitTicks(3);
            context.takeScreenshot("sbu-look-glint");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            check.accept("Escape closes the look menu", client(() -> screen() == null));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> mod.services().modCommands().run("look reset"));
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().setItem(slot, kept));
            if (creative) server.runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }

    private void click(int slot) {
        double[] at = SbuClientGameTest.slotCentre(context, slot, false);
        if (at == null) {
            check.accept("the menu has slot " + slot, false);
            return;
        }
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(1);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
    }

    /** Only the probe is ever deleted, and only after the second press. */
    private void screenshots() {
        Path probe = client(() -> Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath().normalize().resolve("screenshots"))
                .resolve(PROBE);
        try {
            context.runOnClient(c -> picture(probe));
            command("screenshots last");
            boolean open = client(() -> screen() instanceof PicturesScreen);
            check.accept("/sbu screenshots last opens the gallery", open);
            if (!open) return;
            check.accept("with the newest picture large", within(() -> gallery().page().large() != null
                    && gallery().page().large().name().equals(PROBE) && gallery().page().largeRect().width() > 1));
            context.waitTicks(3);
            context.takeScreenshot("sbu-pictures-large");
            context.runOnClient(c -> press(button("Delete")));
            context.waitTicks(10);
            check.accept("Delete asks first", Files.exists(probe));
            context.runOnClient(c -> press(button("Sure?")));
            check.accept("the second press deletes that file", within(() -> !Files.exists(probe)));
            context.waitTicks(10);
            context.setScreen(() -> null);
            context.runOnClient(c -> picture(probe));
            command("screenshots");
            check.accept("/sbu screenshots shows the grid, newest first", within(() -> !gallery().page().tiles().isEmpty()
                    && gallery().page().tiles().getFirst().picture().name().equals(PROBE)));
            context.waitTicks(20);
            context.takeScreenshot("sbu-pictures-grid");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            check.accept("Escape closes the gallery", client(() -> screen() == null));
        } finally {
            context.setScreen(() -> null);
            try {
                Files.deleteIfExists(probe);
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        }
    }

    /** Dated ahead, so that it stays the newest among the test's own pictures. */
    private static void picture(Path file) {
        try (var image = new NativeImage(640, 360, false)) {
            for (int y = 0; y < 360; y++) for (int x = 0; x < 640; x++) image.setPixel(x, y, 0xFF000000 | x * 255 / 640 << 16 | y * 255 / 360);
            Files.createDirectories(file.getParent());
            image.writeToFile(file);
            Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis() + 3_600_000));
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private static PicturesScreen gallery() {
        return (PicturesScreen) screen();
    }

    private static Component button(String label) {
        return gallery().page().children().stream().filter(b -> b.label().equals(label)).findFirst().orElseThrow();
    }

    /** Ctrl+F, Enter and Escape by keyboard: the draft comes back and no word of it is ever sent. */
    private void chatSearch() {
        var kept = client(() -> Minecraft.getInstance().gui.hud.getChat().storeState());
        try {
            context.runOnClient(c -> {
                ChatStyle.select(ChatStyle.Tab.ALL);
                var chat = c.gui.hud.getChat();
                chat.clearMessages(false);
                for (int i = 0; i < 60; i++) {
                    chat.addClientSystemMessage(net.minecraft.network.chat.Component.literal(
                            i == 10 ? "A needle lies here" : "Straw number " + "abcdefgh".charAt(i % 8) + i));
                    if (i == 20) chat.addServerSystemMessage(net.minecraft.network.chat.Component.literal("Party > Bob: carry mini70CE"));
                    if (i == 21) chat.addServerSystemMessage(net.minecraft.network.chat.Component.literal("Guild > Bobby: carry me"));
                    if (i == 22) chat.addServerSystemMessage(net.minecraft.network.chat.Component.literal("Warping you to the Garden..."));
                }
            });
            int messages = messages();
            context.setScreen(() -> new ChatScreen("", false));
            context.waitTicks(4);
            context.getInput().typeChars("/sbu l");
            context.waitTicks(3);
            find();
            check.accept("Ctrl+F empties the line for the search (" + field() + ")", field().isEmpty());
            repeat(InputConstants.KEY_F, 2);
            check.accept("holding Ctrl+F keeps the search (" + field() + ")", field().isEmpty());
            context.waitTicks(2);
            context.takeScreenshot("sbu-chat-search-empty");
            context.getInput().typeChars("needle lies");
            context.waitTicks(3);
            check.accept("only the line found stays " + lines(), lines().size() == 1 && lines().getFirst().contains("needle"));
            context.takeScreenshot("sbu-chat-search");
            context.getInput().pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(3);
            check.accept("Enter keeps the chat open with the draft (" + field() + ")", field().equals("/sbu l"));
            check.accept("and shows the line among its neighbours", lines().size() > 50 && inSight("needle"));
            check.accept("and marks it", client(() -> ChatSearchBar.markedMessage() != null));
            context.takeScreenshot("sbu-chat-search-jump");
            repeat(InputConstants.KEY_RETURN, 0);
            check.accept("a held Enter does not send the draft (" + field() + ")", field().equals("/sbu l") && messages() == messages);
            find();
            context.getInput().typeChars("nothing like it");
            context.waitTicks(3);
            check.accept("no line found leaves none", lines().isEmpty());
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            check.accept("Escape ends the search, not the chat (" + field() + ")", field().equals("/sbu l") && lines().size() > 50);
            check.accept("a search is never sent", messages() == messages);
            narrowed(messages);
            context.setScreen(() -> null);
            context.waitTicks(2);
            command("chat find needle");
            check.accept("/sbu chat find opens the chat with the search (" + field() + ") " + lines(),
                    field().equals("needle") && lines().size() == 1);
            context.setScreen(() -> null);
            context.waitTicks(2);
            check.accept("closing the chat ends the search", lines().size() > 50);
            context.setScreen(() -> new ChatScreen("", false));
            context.waitTicks(3);
            check.accept("and leaves no word behind (" + field() + ")", field().isEmpty());
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                var chat = c.gui.hud.getChat();
                chat.discardDraft();
                chat.restoreState(kept);
                chat.resetChatScroll();
            });
            context.waitTicks(2);
        }
    }

    /** By sender, by chat with a real click, to a line another tab holds, and under streamer mode. */
    private void narrowed(int messages) {
        find();
        context.getInput().typeChars("carry from:bob");
        context.waitTicks(3);
        check.accept("from: keeps the lines of one player " + lines(), lines().size() == 2);
        double[] guild = client(() -> ChatSheet.tabCenter("Guild"));
        check.accept("the tab row picks a chat", guild != null && client(() -> ChatSheet.tabCenter("Party")) != null);
        if (guild != null) click(guild[0], guild[1]);
        check.accept("only the guild line stays " + lines(), lines().size() == 1 && lines().getFirst().contains("Bobby"));
        context.takeScreenshot("sbu-chat-search-guild");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        check.accept("the tab chosen before stays", client(ChatStyle::selected) == ChatStyle.Tab.ALL);

        context.runOnClient(c -> ChatStyle.select(ChatStyle.Tab.SYSTEM));
        find();
        context.getInput().typeChars("bob: carry");
        context.waitTicks(3);
        int y = client(() -> Minecraft.getInstance().getWindow().getGuiScaledHeight() - 44);
        click(20, y);
        check.accept("a click goes to the line on a tab that shows it (" + field() + ")", field().equals("/sbu l")
                && client(ChatStyle::selected) == ChatStyle.Tab.ALL && inSight("Bob: carry"));
        find();
        context.getInput().typeChars("warping garden");
        context.waitTicks(3);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(3);
        check.accept("a folded line opens in System", client(ChatStyle::selected) == ChatStyle.Tab.SYSTEM && inSight("Warping you"));
        check.accept("no tab change is sent", messages() == messages);

        context.runOnClient(c -> {
            mod.kernel().settings().override(STREAMER, true);
            mod.kernel().features().refresh();
        });
        try {
            find();
            context.getInput().typeChars("carry mini");
            context.waitTicks(3);
            check.accept("streamer mode covers a line found " + lines(), lines().size() == 1 && !lines().getFirst().contains("70CE"));
            context.getInput().typeChars("70ce"); // the whole id: a made-up one can begin with the same digits
            context.waitTicks(3);
            check.accept("and what it covers cannot be searched " + lines(), lines().isEmpty());
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
        } finally {
            context.runOnClient(c -> {
                mod.kernel().settings().clearOverride(STREAMER);
                mod.kernel().features().refresh();
                ChatStyle.reset();
                ((ChatStyle.View) c.gui.hud.getChat()).sbu$refresh();
            });
        }
    }

    private void click(double x, double y) {
        double scale = client(() -> (double) Minecraft.getInstance().getWindow().getGuiScale());
        context.getInput().setCursorPos(x * scale, y * scale);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
    }

    /** What the keyboard sends while a key stays down; the test input only knows down and up. */
    private void repeat(int key, int modifiers) {
        for (int i = 0; i < 3; i++) {
            context.runOnClient(c -> c.keyboardHandler.keyPress(c.getWindow().handle(), InputConstants.REPEAT,
                    new KeyEvent(key, 0, modifiers, true)));
            context.waitTicks(1);
        }
    }

    private boolean inSight(String text) {
        return client(() -> {
            var view = (ChatStyle.View) Minecraft.getInstance().gui.hud.getChat();
            return view.sbu$lines().stream().skip(ChatSearchBar.scroll(view)).limit(view.sbu$visibleLines())
                    .anyMatch(row -> ChatStyle.plain(row.content()).contains(text));
        });
    }

    /** By event, since the test's own key presses carry no Ctrl. */
    private void find() {
        context.runOnClient(c -> {
            var event = new KeyEvent(InputConstants.KEY_F, 0, InputConstants.MOD_CONTROL, false);
            c.keyboardHandler.keyPress(c.getWindow().handle(), InputConstants.PRESS, event);
            c.keyboardHandler.keyPress(c.getWindow().handle(), InputConstants.RELEASE, event);
        });
        context.waitTicks(3);
    }

    private String field() {
        return client(() -> screen() instanceof ChatScreen chat && chat.getFocused() instanceof EditBox box ? box.getValue() : "<closed>");
    }

    private List<String> lines() {
        return client(() -> ((ChatStyle.View) Minecraft.getInstance().gui.hud.getChat()).sbu$lines().stream()
                .map(row -> ChatStyle.plain(row.content())).toList());
    }

    private int messages() {
        return client(() -> ((ChatStyle.View) Minecraft.getInstance().gui.hud.getChat()).sbu$messages().size());
    }

    private void command(String text) {
        context.runOnClient(c -> c.getConnection().sendCommand("sbu " + text));
        context.waitTicks(6);
    }

    private boolean within(Supplier<Boolean> done) {
        for (int i = 0; i < 100; i++) {
            if (client(done)) return true;
            context.waitTicks(2);
        }
        return false;
    }

    private static void press(Component control) {
        var at = new PointerEvent(control.bounds().centerX(), control.bounds().centerY(), PointerEvent.LEFT, 0);
        var root = control.uiRoot();
        root.pointerDown(at);
        root.pointerUp(at);
    }

    private static ListPage list() {
        return ((ListScreen) screen()).page();
    }

    private static Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }

    private static String title() {
        return screen() instanceof ClientMenuScreen menu ? menu.getTitle().getString() : "";
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }
}
