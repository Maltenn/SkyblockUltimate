package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.pack.Pack;
import io.github.maltenn.skyblockultimate.core.pack.PackCode;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.page.ListPage;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.combat.PlayerTags;
import io.github.maltenn.skyblockultimate.features.everyday.MuteSounds;
import io.github.maltenn.skyblockultimate.features.everyday.QuickNav;
import io.github.maltenn.skyblockultimate.features.everyday.Radial;
import io.github.maltenn.skyblockultimate.features.everyday.Reminders;
import io.github.maltenn.skyblockultimate.features.everyday.Todos;
import io.github.maltenn.skyblockultimate.features.everyday.WarpAlias;
import io.github.maltenn.skyblockultimate.platform.chat.AliasHost;
import io.github.maltenn.skyblockultimate.platform.ui.CollectionLogScreen;
import io.github.maltenn.skyblockultimate.platform.ui.FeaturedScreen;
import io.github.maltenn.skyblockultimate.platform.ui.ListScreen;
import io.github.maltenn.skyblockultimate.platform.ui.PackScreen;
import io.github.maltenn.skyblockultimate.platform.ui.PageScreen;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import io.github.maltenn.skyblockultimate.platform.ui.TryScreen;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** The player's own lists in their editor, by keyboard and from the settings, at GUI scale 2 and 4. */
final class ListsGameTest {
    private static final List<Setting<String>> SAVED = List.of(Todos.TASKS, WarpAlias.CUSTOM, WarpAlias.OFF, QuickNav.BUTTONS,
            Radial.SLICES, PlayerTags.ENTRIES, MuteSounds.RULES, Reminders.LIST);
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    ListsGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        int scale = client(() -> Minecraft.getInstance().options.guiScale().get());
        var rules = client(() -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.kernel().features().refresh();
            return mod.services().textRewrites().rules();
        });
        var sent = new CopyOnWriteArrayList<String>();
        var gate = client(() -> {
            var sink = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            return sink;
        });
        Subscription watch = null;
        try {
            byKeyboard();
            for (String command : List.of("todo add runs Dungeon runs", "todo count runs 5", "todo on runs dungeon.run_finished floor=F7",
                    "todo only runs dungeon_hub", "todo add minions Collect minions", "todo reset minions hours 12",
                    "todo chat minions you collected", "alias add zz warp garden", "alias off crypts", "nav label pets My pets",
                    "tag Friend carry, owes 2m", "tag Friend colour aqua", "tag OldGuild sells flowers",
                    "replace add red apple => &aPear", "replace add Superior Dragon => SUP", "replace off 2",
                    "remind 20m Check the Forge", "remind tomorrow 8am Dailies")) command(command);
            watch = client(() -> AliasHost.observeForTest(sent::add));
            sent.clear();
            for (int size : new int[] {4, 2}) {
                scale(size);
                shot("todo", size, 1);
                shot("alias", size, 0);
                shot("nav", size, 10);
                shot("radial", size, 2);
                shot("tag", size, 0);
                shot("replace", size, 0);
                hear();
                shot("mute", size, 0);
                shot("remind", size, 0);
            }
            scale(4);
            muting();
            recent();
            refusal();
            pack();
            featured();
            fromTheSettings();
            theFrame();
            check.accept("the lists send nothing " + sent, sent.stream().allMatch(c -> c.startsWith("sbu ")));
        } finally {
            Subscription open = watch;
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                if (open != null) open.close();
                mod.commandKeys().sender.sink = gate;
                SAVED.forEach(settings()::reset);
                mod.services().textRewrites().save(rules);
            });
            scale(scale);
        }
    }

    /** Nothing but keys: the first task, a change and a move. */
    private void byKeyboard() {
        scale(4);
        context.runOnClient(c -> SAVED.forEach(settings()::reset));
        open("todo");
        check.accept("an empty list asks for the first entry", client(() -> page().adding()));
        context.takeScreenshot("sbu-lists-empty-4");
        type(InputConstants.KEY_D, InputConstants.KEY_I, InputConstants.KEY_G, InputConstants.KEY_RETURN);
        tab("New");
        type(InputConstants.KEY_RETURN, InputConstants.KEY_F, InputConstants.KEY_E, InputConstants.KEY_D, InputConstants.KEY_RETURN);
        check.accept("two tasks by keyboard " + tasks(), tasks().contains("dig") && tasks().contains("fed"));
        tab("Up");
        type(InputConstants.KEY_RETURN);
        check.accept("a task moves up " + tasks(), tasks().indexOf("fed") < tasks().indexOf("dig"));
        tab("Delete");
        type(InputConstants.KEY_RETURN);
        check.accept("delete asks first", tasks().contains("fed"));
        context.takeScreenshot("sbu-lists-sure-4");
        type(InputConstants.KEY_RETURN);
        check.accept("then deletes " + tasks(), !tasks().contains("fed") && tasks().contains("dig"));
        // Half typed when the screen closes.
        tab("Times");
        type(InputConstants.KEY_END, InputConstants.KEY_2, InputConstants.KEY_ESCAPE);
        check.accept("closing keeps the last field " + tasks(), tasks().contains("12") && client(() -> screen() == null));
        context.runOnClient(c -> settings().reset(Todos.TASKS));
    }

    /** Two sounds of the world, the bat last. */
    private void hear() {
        context.runOnClient(c -> {
            for (var sound : List.of(SoundEvents.CHICKEN_EGG, SoundEvents.BAT_AMBIENT)) {
                c.getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.NEUTRAL, 1, 1.5f,
                        RandomSource.create(), c.player.getX(), c.player.getY(), c.player.getZ()));
            }
        });
        context.waitTicks(2);
    }

    /** The sound heard last is on top, and the first control mutes it. */
    private void muting() {
        context.runOnClient(c -> settings().reset(MuteSounds.RULES));
        hear();
        open("mute");
        boolean listed = client(() -> page().adding());
        check.accept("sounds just heard are listed", !listed);
        tab("Volume");
        type(InputConstants.KEY_LEFT, InputConstants.KEY_LEFT, InputConstants.KEY_LEFT, InputConstants.KEY_LEFT);
        String saved = client(() -> settings().get(MuteSounds.RULES));
        check.accept("the last sound is muted " + saved, saved.equals("minecraft:entity.bat.ambient|||0"));
        float gain = client(() -> WorldSignals.playbackVolume(new SimpleSoundInstance(SoundEvents.BAT_AMBIENT,
                SoundSource.NEUTRAL, 1, 1.5f, RandomSource.create(), 0, 0, 0), 1));
        check.accept("a muted sound plays at no volume " + gain, gain == 0);
        type(InputConstants.KEY_ESCAPE);
    }

    /** The whole setup as one code: copied, shown again and, as Escape says, not added. */
    private void pack() {
        String clipboard = client(() -> Minecraft.getInstance().keyboardHandler.getClipboard());
        for (int size : new int[] {2, 4}) {
            scale(size);
            command("pack");
            context.waitTicks(5);
            check.accept("/sbu pack opens at scale " + size, client(() -> screen() instanceof PackScreen));
            context.takeScreenshot("sbu-pack-" + size);
        }
        type(InputConstants.KEY_RETURN);
        String code = client(() -> Minecraft.getInstance().keyboardHandler.getClipboard());
        check.accept("a pack is copied", code.startsWith("SBU-PACK1:"));
        check.accept("without the player's lists", client(() -> PackCode.read(code) instanceof PackCode.Read.Ok ok
                && SAVED.stream().noneMatch(s -> ok.pack().settings().containsKey(s.id().value()))));
        context.runOnClient(c -> c.keyboardHandler.setClipboard("SBU-PACK1:cut"));
        command("pack import");
        context.waitTicks(5);
        check.accept("a damaged pack says so", client(() -> screen() instanceof PackScreen pack && !pack.page().asking()
                && pack.page().message().contains("damaged")));
        String strangers = PackCode.write(new Pack(java.util.Map.of("garden.pests.enabled", new com.google.gson.JsonPrimitive(false),
                "online.account.enabled", new com.google.gson.JsonPrimitive(true)), java.util.Optional.empty(), java.util.Optional.empty(),
                List.of(), List.of(), java.util.Map.of()));
        String before = client(() -> mod.kernel().settings().toJson());
        context.runOnClient(c -> c.keyboardHandler.setClipboard(strangers));
        command("pack import");
        context.waitTicks(5);
        check.accept("a friend's pack asks first", client(() -> screen() instanceof PackScreen pack && pack.page().asking()));
        context.takeScreenshot("sbu-pack-friend-4");
        type(InputConstants.KEY_ESCAPE);
        check.accept("and changes nothing", client(() -> mod.kernel().settings().toJson()).equals(before));
        context.runOnClient(c -> c.keyboardHandler.setClipboard(clipboard));
        context.setScreen(() -> null);
    }

    /** A featured setup from its tile to the game and back: looked at, tried, compared, taken back, kept and undone. */
    private void featured() {
        double[] full = client(ChatStyle::sliders);
        // As a player has them who moved both in Minecraft's own options.
        context.runOnClient(c -> ChatStyle.sliders(0.5, 0.7));
        try {
            tryFeatured();
        } finally {
            context.runOnClient(c -> ChatStyle.sliders(full[0], full[1]));
        }
    }

    private void sliders(String when, double width, double scale) {
        double[] now = client(ChatStyle::sliders);
        check.accept("Minecraft's chat sliders " + when + ", " + java.util.Arrays.toString(now),
                Math.abs(now[0] - width) < 0.01 && Math.abs(now[1] - scale) < 0.01);
    }

    private void tryFeatured() {
        String before = setup();
        command("pack featured");
        context.waitTicks(12);
        check.accept("/sbu pack featured opens", client(() -> screen() instanceof FeaturedScreen f && f.packs().size() >= 3));
        context.takeScreenshot("sbu-pack-featured-4");
        scale(2);
        context.waitTicks(5);
        context.takeScreenshot("sbu-pack-featured-2");
        Rect tile = client(() -> screen() instanceof FeaturedScreen f ? f.tileRect(1) : Rect.EMPTY);
        press(tile.x() + 10, tile.y() + 10);
        check.accept("a tile shows what it changes", client(() -> screen() instanceof PackScreen pack && pack.page().asking()
                && pack.page().label().startsWith("Dungeon run") && pack.page().facts().stream().noneMatch(l -> l.startsWith("Left out"))
                && pack.page().facts().stream().anyMatch(l -> l.contains("Terminal sounds"))));
        context.takeScreenshot("sbu-pack-featured-one-2");
        check.accept("which changes nothing yet", setup().equals(before));
        control("Try it");
        check.accept("trying puts it on", client(() -> screen() instanceof TryScreen) && !setup().equals(before));
        sliders("are taken over by the look", 1, 1);
        context.takeScreenshot("sbu-pack-try-2");
        String theirs = setup();
        Rect hold = client(() -> ((TryScreen) screen()).page().first().bounds());
        double at = client(() -> (double) Minecraft.getInstance().getWindow().getGuiScale());
        context.getInput().setCursorPos((hold.x() + 5) * at, (hold.y() + 5) * at);
        context.waitTicks(2);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        check.accept("held, it shows yours", setup().equals(before));
        sliders("are yours while held", 0.5, 0.7);
        context.takeScreenshot("sbu-pack-try-yours-2");
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        check.accept("let go, theirs again", setup().equals(theirs));
        sliders("are theirs again", 1, 1);
        type(InputConstants.KEY_ESCAPE);
        check.accept("Escape leaves it on", client(() -> screen() == null) && setup().equals(theirs));
        command("pack");
        context.waitTicks(5);
        check.accept("/sbu pack asks again", client(() -> screen() instanceof TryScreen));
        control("Go back");
        check.accept("going back is as before", client(() -> screen() == null) && setup().equals(before));
        sliders("are back", 0.5, 0.7);
        command("pack quiet_screen");
        context.waitTicks(5);
        control("Try it");
        context.takeScreenshot("sbu-pack-try-quiet-2");
        control("Keep it");
        check.accept("kept", client(() -> screen() == null) && !setup().equals(before));
        command("pack");
        context.waitTicks(5);
        control("Undo last");
        check.accept("and undone", setup().equals(before));
        sliders("are back after Undo last", 0.5, 0.7);
        type(InputConstants.KEY_ESCAPE);
        scale(4);
    }

    /** Everything a pack can change, as the player has it: a default that is written down is still the default. */
    private String setup() {
        return client(() -> PackCode.write(mod.packDesk(() -> null).packs().make().pack()));
    }

    /** Clicks a control of the open page. */
    private void control(String label) {
        Rect at = client(() -> ((PageScreen<?>) screen()).page().children().stream().filter(c -> c.label().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError(label)).bounds());
        press(at.x() + 5, at.y() + 5);
    }

    private void press(double x, double y) {
        double scale = client(() -> (double) Minecraft.getInstance().getWindow().getGuiScale());
        context.getInput().setCursorPos(x * scale, y * scale);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
    }

    /** An alert that is gone from the screen stands in the list with its feature's switch. */
    private void recent() {
        context.runOnClient(c -> mod.services().alerts().forFeature(io.github.maltenn.skyblockultimate.api.Id.of("everyday.todos"))
                .notice("minecraft:chest", "Collect minions", 1));
        command("recent");
        context.waitTicks(5);
        check.accept("/sbu recent lists what was said", client(() -> screen() instanceof ListScreen
                && page().entry() != null && page().entry().name().equals("Collect minions")
                && page().control("everyday.todos.enabled") != null));
        context.takeScreenshot("sbu-lists-recent-4");
    }

    private void refusal() {
        open("radial");
        context.runOnClient(c -> page().select(1));
        context.waitTicks(3);
        tab("Name");
        type(InputConstants.KEY_BACKSPACE, InputConstants.KEY_BACKSPACE, InputConstants.KEY_BACKSPACE);
        check.accept("wrong input says why", client(() -> page().message().startsWith("Not saved: ")));
        context.takeScreenshot("sbu-lists-refused-4");
    }

    private void fromTheSettings() {
        context.runOnClient(c -> c.gui.setScreen(new SettingsScreen(mod.kernel(), mod.hud(), "everyday.todos")));
        context.waitTicks(10);
        context.takeScreenshot("sbu-lists-settings-4");
        boolean pressed = client(() -> {
            var root = ((SettingsScreen) screen()).root();
            var edit = find(root.focusOrder());
            if (edit == null) return false;
            var at = new PointerEvent(edit.bounds().centerX(), edit.bounds().centerY(), PointerEvent.LEFT, 0);
            root.pointerDown(at);
            root.pointerUp(at);
            return true;
        });
        context.waitTicks(5);
        check.accept("Edit in the settings opens the list", pressed && client(() -> screen() instanceof ListScreen));
        type(InputConstants.KEY_ESCAPE);
        check.accept("and closing it returns there", client(() -> screen() instanceof SettingsScreen));
    }

    /** Every sheet of ours: the cards leave behind it, and the cross closes it as the mouse button comes up. */
    private void theFrame() {
        for (int size : new int[] {4, 2}) {
            scale(size);
            context.setScreen(() -> new SettingsScreen(mod.kernel(), mod.hud(), ""));
            cross("the settings");
            for (String word : List.of("todo edit", "log", "key edit", "waypoint edit", "widget edit", "pack")) {
                command(word);
                context.waitTicks(6);
                cross("/sbu " + word);
            }
        }
        long before = client(() -> mod.hud().frames());
        context.waitTicks(6);
        check.accept("the cards are back in the game", client(() -> mod.hud().frames()) > before);
    }

    private void cross(String name) {
        context.waitTicks(12);
        long cards = client(() -> mod.hud().frames());
        context.waitTicks(6);
        check.accept(name + ": the cards are gone behind it", client(() -> mod.hud().frames()) == cards);
        Rect at = client(() -> {
            if (screen() instanceof SettingsScreen s) return s.page().closeButton().bounds();
            var page = screen() instanceof CollectionLogScreen log ? log.page() : screen() instanceof PageScreen<?> p ? p.page() : null;
            return page instanceof CloseButton.Host host ? host.closeButton().bounds() : null;
        });
        check.accept(name + ": it has a cross", at != null);
        if (at == null) return;
        double scale = client(() -> (double) Minecraft.getInstance().getWindow().getGuiScale());
        context.getInput().setCursorPos(at.centerX() * scale, at.centerY() * scale);
        context.waitTicks(2);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        check.accept(name + ": still open while the cross is held", client(() -> screen() != null));
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        check.accept(name + ": the cross closes it", client(() -> screen() == null));
        context.setScreen(() -> null);
    }

    private static Component find(List<Component> all) {
        return all.stream().filter(c -> c.label().equals("Edit")).findFirst().orElse(null);
    }

    private void shot(String word, int size, int entry) {
        open(word);
        check.accept("/sbu " + word + " edit opens its list", client(() -> screen() instanceof ListScreen));
        context.runOnClient(c -> page().select(entry));
        context.waitTicks(5);
        context.takeScreenshot("sbu-lists-" + word + "-" + size);
    }

    private void open(String word) {
        command(word + " edit");
        context.waitTicks(5);
    }

    private void command(String text) {
        context.runOnClient(c -> c.getConnection().sendCommand("sbu " + text));
        context.waitTicks(3);
    }

    private void tab(String label) {
        for (int i = 0; i < 25; i++) {
            if (label.equals(client(() -> page().uiRoot().focused() == null ? "" : page().uiRoot().focused().label()))) return;
            type(InputConstants.KEY_TAB);
        }
        check.accept("Tab reaches " + label, false);
    }

    private void type(int... keys) {
        for (int key : keys) {
            context.getInput().pressKey(key);
            context.waitTicks(2);
        }
    }

    private String tasks() {
        return client(() -> settings().get(Todos.TASKS));
    }

    private Settings settings() {
        return mod.kernel().settings();
    }

    private ListPage page() {
        return ((ListScreen) screen()).page();
    }

    private static net.minecraft.client.gui.screens.Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }

    private void scale(int value) {
        context.runOnClient(c -> {
            c.options.guiScale().set(value);
            c.resizeGui();
            if (c.getWindow().getGuiScale() != value && value > 0) c.getWindow().setGuiScale(value);
        });
        context.waitTicks(3);
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }
}
