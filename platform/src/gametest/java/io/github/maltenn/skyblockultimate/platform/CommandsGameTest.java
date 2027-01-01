package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.platform.ui.RankedScreen;
import io.github.maltenn.skyblockultimate.core.keys.KeyPlan;
import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.everyday.QuickNav;
import io.github.maltenn.skyblockultimate.features.everyday.Radial;
import io.github.maltenn.skyblockultimate.features.everyday.Todos;
import io.github.maltenn.skyblockultimate.features.everyday.WarpAlias;
import io.github.maltenn.skyblockultimate.features.mining.HollowsLocations;
import io.github.maltenn.skyblockultimate.platform.ui.ListScreen;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** {@code /sbu} commands as typed: what they change, what they answer, and that wrong input gets an answer too. */
record CommandsGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final String NAME = "sbutest";
    private static final List<Setting<String>> LISTS = List.of(WarpAlias.CUSTOM, WarpAlias.OFF, QuickNav.BUTTONS,
            Radial.SLICES, Todos.TASKS);

    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var lists = context.computeOnClient(c -> LISTS.stream().map(mod.kernel().settings()::own).toList());
        var plans = context.computeOnClient(c -> plans());
        String clipboard = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
        try {
            context.runOnClient(c -> LISTS.forEach(mod.kernel().settings()::reset));
            status();
            aliases();
            nav();
            radial();
            todo();
            keys();
            waypoints(location);
            values();
            widgetCondition();
            hollows();
            history();
            unknown();
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                for (int i = 0; i < LISTS.size(); i++) mod.kernel().settings().set(LISTS.get(i), lists.get(i));
                plans.forEach(mod.commandKeys().book::put);
                mod.commandKeys().pending.cancel();
                mod.services().custom().removeWidget(NAME);
                mod.services().waypoints().remove("garden", NAME);
                c.keyboardHandler.setClipboard(clipboard);
                mod.session().accept(location);
                mod.kernel().features().refresh();
            });
            context.waitTicks(5);
        }
    }

    private void status() {
        var lines = answers(context, "status");
        for (String part : List.of("Context: ", "Network: ", "Mod API location: ", "Sidebar: ", "Tab list: ", "Hooks: ",
                "Settings: ", "HUD: ", "Data: ", "Items: ", "Prices: ", "Smart skip: ", "Chat filter: ", "Recording: off",
                "Shareable report: ")) {
            check.accept("status tells " + part.strip(), lines.stream().anyMatch(l -> l.startsWith("[SBU] ") && l.contains(part)));
        }
        check.accept("status has no empty part", lines.stream().noneMatch(l -> l.endsWith(": ") || l.endsWith("null")));
    }

    private void aliases() {
        expect("alias add " + NAME + " warp garden", "/" + NAME + " runs /warp garden");
        check.accept("the alias is saved", setting(WarpAlias.CUSTOM).equals(NAME + " warp garden"));
        expect("alias", "Yours: /" + NAME);
        expect("alias off " + NAME, "off");
        check.accept("and off", setting(WarpAlias.OFF).contains(NAME));
        String before = setting(WarpAlias.CUSTOM);
        expect("alias add bad p chat hi", "Not saved: ");
        expect("alias add sbu warp hub", "/sbu cannot be used");
        expect("alias add " + NAME, "/sbu alias");
        expect("alias remove nobody", "You have no short command /nobody");
        expect("alias dance", "See /sbu help alias");
        check.accept("wrong input changes no alias", setting(WarpAlias.CUSTOM).equals(before));
        expect("alias add help warp garden", "Hypixel has /help");
        expect("alias remove " + NAME, "Removed /" + NAME);
        check.accept("the alias is gone", !setting(WarpAlias.CUSTOM).contains(NAME) && !setting(WarpAlias.OFF).contains(NAME));
        expect("alias reset", "/sbu alias reset confirm");
        expect("alias reset confirm", "the built-in ones are on");
        list("alias");
    }

    private void nav() {
        expect("nav add " + NAME + " minecraft:compass warp hub My hub", "Menu buttons saved");
        expect("nav", NAME + " (My hub) /warp hub [confirm]");
        expect("nav label " + NAME + " Home", "Menu buttons saved");
        expect("nav move " + NAME + " 1", "Menu buttons saved");
        String saved = setting(QuickNav.BUTTONS);
        check.accept("the tab is first and renamed", saved.contains("Home") && saved.indexOf(NAME) < 40);
        for (String[] wrong : new String[][] {{"add", "needs a short name"}, {"add x minecraft:compass", "Try /sbu nav add"},
                {"add " + NAME + " minecraft:compass warp hub", "There is already a button"}, {"move " + NAME + " first", "Say which place"},
                {"move " + NAME + " 99", "Use a place from 1 to"}, {"remove nobody", "No button called"},
                {"confirm " + NAME + " maybe", "on or off"}, {"import broken", ""}, {"dance", "See /sbu help nav"}}) {
            expect("nav " + wrong[0], wrong[1]);
        }
        check.accept("wrong input changes no tab", setting(QuickNav.BUTTONS).equals(saved));
        shared("nav", QuickNav.BUTTONS, "Menu buttons saved");
        list("nav");
    }

    private void radial() {
        expect("radial remove bz", "saved");
        expect("radial add " + NAME + " minecraft:compass warp hub My hub", "saved");
        expect("radial", NAME + " (My hub) /warp hub");
        expect("radial move " + NAME + " 1", "saved");
        String saved = setting(Radial.SLICES);
        for (String[] wrong : new String[][] {{"add x", "Try /sbu radial add"}, {"add x minecraft:compass \"warp hub", "Put a second \" after"},
                {"move " + NAME + " up", "1 to 8"}, {"move " + NAME + " 99", "Use a place from 1 to 8"},
                {"label nobody x", "No shortcut called"}, {"import broken", ""}, {"dance", "See /sbu help radial"}}) {
            expect("radial " + wrong[0], wrong[1]);
        }
        check.accept("wrong input changes no slice", setting(Radial.SLICES).equals(saved));
        shared("radial", Radial.SLICES, "saved");
        list("radial");
    }

    private void todo() {
        var marks = new ArrayList<String>();
        var heard = context.computeOnClient(c -> mod.services().triggers().listen(
                io.github.maltenn.skyblockultimate.api.Id.of("everyday.todo_mark"),
                f -> marks.add(f.get("id") + "=" + f.get("done"))));
        try {
            expect("todo add " + NAME + " Water the plants", "Added Water the plants");
            expect("todo", "Water the plants");
            expect("todo done " + NAME, "Marked " + NAME);
            expect("todo undo " + NAME, "Unmarked " + NAME);
            check.accept("done and undo reach the list " + marks, marks.equals(List.of(NAME + "=true", NAME + "=false")));
        } finally {
            context.runOnClient(c -> heard.close());
        }
        String saved = setting(Todos.TASKS);
        for (String[] wrong : new String[][] {{"done nobody", ""}, {"count " + NAME + " many", "whole number"},
                {"count " + NAME, "Say how many times"}, {"on " + NAME + " drop.rare item", "field=value"}, {"clear all", "Too many words"},
                {"template nothing", "No ready-made list"}, {"import broken", ""}, {"dance", "See /sbu help todo"}}) {
            expect("todo " + wrong[0], wrong[1]);
        }
        check.accept("wrong input changes no task", setting(Todos.TASKS).equals(saved));
        shared("todo", Todos.TASKS, "Added 1");
        list("todo");
    }

    /** The chat line of {@code share} copies a code that brings the same list back. */
    private void shared(String word, Setting<String> setting, String done) {
        String saved = setting(setting);
        var code = copies(context, word + " share");
        check.accept("/sbu " + word + " share offers a code", code.isPresent());
        context.runOnClient(c -> {
            mod.kernel().settings().reset(setting);
            c.keyboardHandler.setClipboard(" " + code.orElse("") + "\n");
        });
        expect(word + " import clipboard", done);
        check.accept("and the code brings it back", setting(setting).equals(saved));
        context.runOnClient(c -> c.keyboardHandler.setClipboard("hello there"));
        expect(word + " import clipboard", "");
        check.accept("another clipboard changes nothing", setting(setting).equals(saved));
    }

    private void list(String word) {
        context.runOnClient(c -> command(word + " edit"));
        for (int i = 0; i < 20 && client(() -> screen() == null); i++) context.waitTick();
        check.accept("/sbu " + word + " edit opens the list", client(() -> screen() instanceof ListScreen));
        context.setScreen(() -> null);
        context.waitTick();
    }

    private void keys() {
        context.runOnClient(c -> plans().keySet().forEach(n -> mod.commandKeys().book.put(n, KeyPlan.EMPTY)));
        expect("key set 3 warp hub", "Key 3");
        expect("key when 3 skyblock.island == \"garden\" do warp garden", "→ /warp garden");
        expect("key set 4 p chat hi", "Friends who import your keys do not get this one");
        var shown = answers(context, "key list");
        check.accept("the list shows every key", shown.stream().filter(l -> l.matches("\\[SBU] Key \\d+ \\[.*")).count() == CommandKeys.COUNT);
        check.accept("its condition and its other command", shown.stream().anyMatch(l -> l.contains("1. if") && l.contains("/warp garden"))
                && shown.stream().anyMatch(l -> l.contains("otherwise /warp hub")));

        String plan = plan(3);
        String code = copies(context, "key share").orElse("");
        check.accept("sharing offers a code", code.startsWith(KeyShare.PREFIX));
        check.accept("one key shares less", copies(context, "key share 3").orElse(code).length() < code.length());
        expect("key share three", "1 to 10");
        expect("key share 99", "1 to 10");
        context.runOnClient(c -> {
            mod.commandKeys().book.put(3, KeyPlan.EMPTY);
            mod.commandKeys().book.put(4, KeyPlan.EMPTY);
            c.keyboardHandler.setClipboard(code);
        });
        var preview = answers(context, "key import clipboard");
        check.accept("import shows what it would do " + preview, has(preview, "These keys would be replaced") && has(preview, "otherwise /warp hub")
                && has(preview, "Skipped key 4") && has(preview, "import confirm"));
        check.accept("and changes nothing yet", client(() -> mod.commandKeys().book.plan(3).isEmpty()));
        expect("key import cancel", "Keys not taken over");
        expect("key import confirm", "Nothing to take over");
        check.accept("a cancelled import stays out", client(() -> mod.commandKeys().book.plan(3).isEmpty()));
        answers(context, "key import clipboard");
        expect("key import confirm", "Replaced 1 key");
        check.accept("a confirmed one is there, without the chat message", plan(3).equals(plan)
                && client(() -> mod.commandKeys().book.plan(4).isEmpty()));
        expect("key import hello", "This is no keys code");
        expect("key import " + code.substring(0, code.length() - 12), "damaged");
        expect("key when 3 nonsense", "do <command>");
        expect("key remove 3 5", "");
        check.accept("wrong input changes no key", plan(3).equals(plan));
        expect("key set 99 warp hub", "");
    }

    private void waypoints(Facts.Location garden) {
        int before = client(() -> mod.services().waypoints().on("garden").size());
        expect("waypoint add " + NAME, "Added " + NAME + " at");
        var feet = client(() -> Minecraft.getInstance().player.blockPosition());
        check.accept("the waypoint is where the player stands", client(() -> mod.services().waypoints().on("garden").stream()
                .anyMatch(w -> w.name().equals(NAME) && w.x() == feet.getX() && w.y() == feet.getY() && w.z() == feet.getZ())));
        expect("waypoint list", NAME + " at " + feet.getX());
        expect("waypoint add " + NAME, "Added " + NAME + " at");
        check.accept("the same name moves it", client(() -> mod.services().waypoints().on("garden").size() == before + 1));
        expect("waypoint add " + "x".repeat(200), "");
        check.accept("a name that long is refused", client(() -> mod.services().waypoints().on("garden").size() == before + 1));
        expect("waypoint remove nobody", "No waypoint called \"nobody\"");
        expect("waypoint remove " + NAME, "Removed " + NAME);
        at(new Facts.Location("gametest", "BEDWARS", null, null, null));
        expect("waypoint add " + NAME, "Join SkyBlock first");
        // Off SkyBlock it shows what is saved, if anything is.
        if (client(() -> mod.services().waypoints().islands().isEmpty())) expect("waypoint edit", "Join SkyBlock first");
        at(garden);
        check.accept("nothing was added off SkyBlock", client(() -> mod.services().waypoints().on("garden").size() == before));
    }

    private void values() {
        var all = answers(context, "values");
        check.accept("values lists them " + all.size(), all.size() > 5 && all.stream().allMatch(l -> l.matches("(?s)\\[SBU] \\{[a-z0-9_.-]+} = .*")));
        check.accept("none fills the chat by itself", all.stream().allMatch(l -> l.length() < 300));
        var some = answers(context, "values skyblock.island");
        check.accept("a filter keeps the ones it names " + some, has(some, "{skyblock.island} = garden") && some.stream().allMatch(l -> l.contains("skyblock.island")));
        expect("values nosuchvalue", "No values with \"nosuchvalue\"");
    }

    private void widgetCondition() {
        expect("widget set " + NAME + " Hello", "Added " + NAME);
        expect("widget if " + NAME + " skyblock.island == \"garden\"", "shows only while");
        check.accept("the condition is saved", client(() -> mod.services().custom().widget(NAME).orElseThrow().showIf().isPresent()));
        expect("widget list", "(if skyblock.island");
        expect("widget if " + NAME + " ((", "");
        check.accept("a broken one keeps it", client(() -> mod.services().custom().widget(NAME).orElseThrow().showIf().isPresent()));
        expect("widget if nobody always", "No widget called \"nobody\"");
        expect("widget if " + NAME + " always", "always shows");
        check.accept("always takes it away", client(() -> mod.services().custom().widget(NAME).orElseThrow().showIf().isEmpty()));
        expect("widget remove " + NAME, "Removed " + NAME);
        expect("widget remove " + NAME, "No widget called");
    }

    private void hollows() {
        expect("hollows", "works in the Crystal Hollows");
        context.runOnClient(c -> mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m9Z"), GameText.of("⏣ Mithril Deposits")))));
        at(new Facts.Location("mini9Z", "SKYBLOCK", null, "crystal_hollows", null));
        try {
            expect("hollows add Fairy Grotto 512 70 512", "Marked Fairy Grotto");
            check.accept("the place is known", client(() -> mod.session().values().get(HollowsLocations.DETAILS).orElse("").contains("Fairy Grotto")));
            expect("hollows", "Fairy Grotto");
            expect("hollows add Nowhere", "No place called");
            expect("hollows add Fairy Grotto 1 2", "No place called");
            expect("hollows add Fairy Grotto 9000 70 9000", "outside");
            expect("hollows dance", "See /sbu help hollows");
            context.runOnClient(c -> command("hollows share Fairy Grotto"));
            for (int i = 0; i < 20 && client(() -> screen() == null); i++) context.waitTick();
            check.accept("share opens a draft and sends nothing " + client(CommandsGameTest::draft),
                    client(() -> draft().contains("Fairy Grotto")));
            context.setScreen(() -> null);
            context.waitTicks(2);
            expect("hollows remove Fairy Grotto", "Removed Fairy Grotto");
            check.accept("and is gone", client(() -> !mod.session().values().get(HollowsLocations.DETAILS).orElse("").contains("Fairy Grotto")));
            expect("hollows reset", "Forgot every place");
        } finally {
            context.setScreen(() -> null);
            context.waitTick();
        }
    }

    private void history() {
        context.runOnClient(c -> {
            mod.services().triggers().fire(Id.of("dungeon.run_finished"), java.util.Map.of(
                    "floor", "F7", "rank", "S+", "score", 305, "seconds", 372));
            command("runs f7");
        });
        context.waitTicks(8);
        check.accept("run history opens on F7 and cycles the floor filter", context.computeOnClient(c -> {
            if (!(screen() instanceof RankedScreen screen) || screen.page().shown().isEmpty()) return false;
            var button = screen.page().optionButtons().getFirst();
            if (!button.label().equals("F7")) return false;
            button.onKey(new KeyEvent(Key.ENTER, 0));
            return !screen.page().optionButtons().getFirst().label().equals("F7");
        }));
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    private void unknown() {
        expect("nosuchword", "No command /sbu nosuchword");
        expect("tracker reset nobody/..", "");
    }

    private void at(Facts.Location where) {
        context.runOnClient(c -> {
            mod.session().accept(where);
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
    }

    private void expect(String command, String part) {
        var said = answers(context, command);
        check.accept("/sbu " + (command.length() > 60 ? command.substring(0, 60) + "..." : command) + " answers \"" + part + "\" " + said,
                !said.isEmpty() && has(said, part) && said.stream().noneMatch(CommandsGameTest::broken));
    }

    /** An answer no player can use: a Java message, or the game's own word for a command that threw. */
    private static boolean broken(String line) {
        return line.contains("Exception") || line.contains("For input string") || line.contains("unexpected error")
                || line.contains(" failed") || line.contains("null") || line.strip().equals("[SBU]");
    }

    private static boolean has(List<String> lines, String part) {
        return lines.stream().anyMatch(l -> l.contains(part));
    }

    /** Whether the command's answer holds {@code part}. */
    static boolean says(ClientGameTestContext context, String command, String part) {
        return has(answers(context, command), part);
    }

    /** Runs the command as the player would and gives the chat lines it wrote, oldest first. */
    static List<String> answers(ClientGameTestContext context, String command) {
        return lines(context, command).stream().map(Component::getString).toList();
    }

    private static Optional<String> copies(ClientGameTestContext context, String command) {
        return lines(context, command).stream().flatMap(line -> line.<String>visitUnbounded((style, text) ->
                style.getClickEvent() instanceof ClickEvent.CopyToClipboard copy ? Optional.of(copy.value()) : Optional.empty(),
                Style.EMPTY).stream()).findFirst();
    }

    private static List<Component> lines(ClientGameTestContext context, String command) {
        context.runOnClient(c -> {
            c.gui.hud.getChat().clearMessages(false);
            command(command);
        });
        context.waitTick();
        return context.computeOnClient(c -> ((ChatStyle.View) c.gui.hud.getChat()).sbu$messages().reversed().stream()
                .map(m -> m.content()).toList());
    }

    private static void command(String text) {
        Minecraft.getInstance().getConnection().sendCommand("sbu " + text);
    }

    private static net.minecraft.client.gui.screens.Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }

    private static String draft() {
        return screen() instanceof ChatScreen chat && chat.getFocused() instanceof EditBox field ? field.getValue() : "";
    }

    private TreeMap<Integer, KeyPlan> plans() {
        var plans = new TreeMap<Integer, KeyPlan>();
        for (int n = 1; n <= CommandKeys.COUNT; n++) plans.put(n, mod.commandKeys().book.plan(n));
        return plans;
    }

    /** A key's conditions and commands as text: two plans read from the same text are not equal. */
    private String plan(int n) {
        return client(() -> {
            var plan = mod.commandKeys().book.plan(n);
            return plan.variants().stream().map(v -> v.condition().source() + " do " + v.command()).toList() + " " + plan.otherwise();
        });
    }

    private String setting(Setting<String> setting) {
        return client(() -> mod.kernel().settings().get(setting));
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }
}
