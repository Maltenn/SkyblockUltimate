package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The five lists of this module as the editor sees them. Input the editor passes on, storage as the commands leave it. */
class PlayerListsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().textRewrites().account(new UUID(0, 1));
        game.warp("mini70CE", "hub", "Lime", "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
        settings = game.kernel().settings();
    }

    private static List<String> names(EditList list) { return list.entries().stream().map(EditList.Entry::name).toList(); }

    private static EditList.Entry entry(EditList list, String id) {
        return list.entries().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
    }

    private static List<String> fields(EditList list, String id) {
        return entry(list, id).fields().stream().map(EditList.Field::id).toList();
    }

    private static String value(EditList list, String id, String field) {
        return entry(list, id).fields().stream().filter(f -> f.id().equals(field)).findFirst().orElseThrow().value();
    }

    private static void refused(EditList list, String id, String field, String value, String why) {
        var before = list.entries();
        var wrong = assertThrows(IllegalArgumentException.class, () -> list.set(id, field, value));
        assertTrue(wrong.getMessage().contains(why), wrong.getMessage());
        assertEquals(before, list.entries());
    }

    /** Setting every field to what it is changes nothing and is never refused. */
    private static void steady(EditList list) {
        var before = list.entries();
        for (var e : before) {
            assertTrue(e.fields().size() <= 7);
            for (var f : e.fields()) list.set(e.id(), f.id(), f.value());
        }
        assertEquals(before, list.entries());
    }

    @Test
    void todo() {
        var list = new TodoList(settings);
        assertTrue(list.entries().isEmpty());
        assertEquals("collect_minions", list.add(Map.of("label", "Collect minions!")));
        assertEquals("collect_minions_2", list.add(Map.of("label", "Collect minions")));
        assertEquals("task", list.add(Map.of("label", "猫")));
        assertThrows(IllegalArgumentException.class, () -> list.add(Map.of("label", " ")));
        assertThrows(IllegalArgumentException.class, () -> list.add(Map.of("label", "x".repeat(41))));
        assertEquals(3, list.entries().size());

        String id = "collect_minions";
        assertEquals(List.of("label", "reset", "hour", "count", "counts", "only", "icon"), fields(list, id));
        list.set(id, "hour", "6");
        assertEquals("Every day at 6:00", entry(list, id).detail());
        list.set(id, "reset", "month");
        assertEquals("Every month, day 1, at 6:00", entry(list, id).detail());
        assertTrue(fields(list, id).size() <= 7, "what fits the smallest screen");
        list.set(id, "days", "last, 15 at 17");
        assertEquals("15, last at 17", value(list, id, "days"));
        settings.set(io.github.maltenn.skyblockultimate.api.time.ClockFormat.STYLE, "12h");
        assertEquals("Every month, day 15, last, at 5 PM", entry(list, id).detail());
        assertEquals("15, last at 5 PM", value(list, id, "days"));
        list.set(id, "days", "1, last at 6 PM");
        assertEquals("Every month, day 1, last, at 6 PM", entry(list, id).detail());
        settings.reset(io.github.maltenn.skyblockultimate.api.time.ClockFormat.STYLE);
        list.set(id, "reset", "days");
        list.set(id, "days", "fri, mon at 5");
        assertEquals("mon, fri at 5", value(list, id, "days"));
        assertTrue(fields(list, id).size() <= 7);
        list.set(id, "icon", "minecraft:cake");
        assertEquals("minecraft:cake", entry(list, id).icon());
        refused(list, id, "icon", "a cake", "item");
        list.set(id, "reset", "hours");
        list.set(id, "hours", "12");
        assertEquals("12 hours after it is done", entry(list, id).detail());
        refused(list, id, "hours", "200", "1 to 168");
        list.set(id, "hours", "30 m");
        assertEquals("30 minutes after it is done", entry(list, id).detail());
        list.set(id, "hours", "12h");
        refused(list, id, "count", "many", "whole number");
        refused(list, id, "label", "", "name");
        list.set(id, "reset", "once");
        assertFalse(fields(list, id).contains("hours"));
        list.set(id, "count", "5");
        list.set(id, "only", "hub garden");
        list.set(id, "counts", "you did it");
        assertEquals("you did it", value(list, id, "counts"));
        list.set(id, "counts", "event: dungeon.run_finished floor=F7");
        refused(list, id, "counts", "ab", "3 characters");
        assertEquals("event: dungeon.run_finished floor=F7", value(list, id, "counts"));
        list.set(id, "counts", "");
        assertEquals("", value(list, id, "counts"));
        list.set(id, "label", "Minions");
        steady(list);

        list.move(id, 1);
        assertEquals(List.of("Collect minions", "Minions", "猫"), names(list));
        list.remove("task");
        assertEquals(2, list.entries().size());
        assertTrue(TodoCommand.run(settings.get(Todos.TASKS), "list").message().contains("collect_minions · Minions · once · 5"));
        list.set("gone", "label", "x");
    }

    @Test
    void aliases() {
        var list = new AliasList(settings, c -> c.startsWith("trade") ? Optional.of("can give items away") : Optional.empty(),
                "zz"::equals);
        int ready = list.entries().size();
        assertEquals(AliasDefaults.ROWS.size(), ready);
        assertFalse(list.removable("crypt"));
        assertEquals("own 0", list.add(Map.of("name", "/ZZ", "target", "/warp garden")));
        assertEquals("own 1", list.add(Map.of("name", "crypt", "target", "warp hub")));
        assertEquals(ready + 1, list.entries().size(), "one of the player's own takes the place of a ready-made one");
        assertTrue(entry(list, "own 0").detail().contains("server has its own /zz"));
        for (var wrong : List.of(Map.of("name", "zz", "target", "hub"), Map.of("name", "hub", "target", "is"),
                Map.of("name", "a b", "target", "hub"), Map.of("name", "yy", "target", ""), Map.of("name", "yy", "target", "trade Bob")))
            assertThrows(IllegalArgumentException.class, () -> list.add(wrong), wrong.toString());
        refused(list, "own 0", "target", "trade Bob", "give items away");
        refused(list, "own 0", "name", "crypt", "taken");

        refused(list, "own 0", "target", "visit {name}", "{number} or {text}");
        refused(list, "own 0", "name", "{number}", "where the number goes");
        list.set("own 1", "on", "false");
        assertFalse(entry(list, "own 1").on());
        list.set("own 1", "name", "tomb");
        assertFalse(entry(list, "own 1").on(), "it stays off under its new name");
        assertEquals("/tomb", entry(list, "own 1").name());
        assertFalse(entry(list, "crypt").on(), "the ready-made one was switched off by name");
        list.set("crypt", "on", "true");
        assertTrue(entry(list, "crypt").on());
        steady(list);
        list.remove("own 0");
        assertEquals("/tomb", entry(list, "own 0").name());
        assertTrue(AliasCommand.run(settings.get(WarpAlias.CUSTOM), settings.get(WarpAlias.OFF), "list").message()
                .startsWith("Yours: /tomb runs /warp hub (off)"));
        list.show("Ready-made", false);
        assertFalse(settings.get(WarpAlias.BUILT_IN));
        assertFalse(entry(list, "crypt").shown());

        list.set("crypt", "on", "false");
        String own = list.add(Map.of("name", "crypt", "target", "warp hub"));
        assertTrue(entry(list, own).on(), "a new one works at once");
    }

    @Test
    void navigation() {
        var list = new NavList(settings);
        steady(list);
        settings.set(QuickNav.BUTTONS, "");
        assertEquals(14, list.entries().size());
        String id = list.add(Map.of("label", "Forge", "command", "/warp forge", "icon", "minecraft:lava_bucket"));
        assertEquals("true", value(list, id, "confirm"), "a warp asks for a second click");
        assertFalse(entry(list, id).on(), "past the most that menus show");
        assertTrue(entry(list, id).detail().contains("first 14"));
        list.move(id, -1);
        assertTrue(entry(list, id).on());
        list.set(id, "command", "pets");
        assertEquals("false", value(list, id, "confirm"));
        assertEquals(java.util.Set.of("pets"), new NavBook(settings.get(QuickNav.BUTTONS)).find(id).currentTypes());
        list.set(id, "confirm", "true");
        list.set(id, "command", "sacks");
        assertEquals("true", value(list, id, "confirm"), "the player's own choice stays");
        refused(list, id, "command", "hub; is", "plain command");
        refused(list, id, "icon", "minecraft:Bad Icon", "item");
        refused(list, id, "label", "", "name");
        list.set(id, "only", "hub, garden");
        assertEquals("garden hub", value(list, id, "only"));
        list.remove(id);
        for (var e : list.entries()) list.remove(e.id());
        assertTrue(list.entries().isEmpty(), "an empty list stays empty");
    }

    @Test
    void navigationBesideTheMenuStartsFromWhatIsShown() {
        settings.set(QuickNav.LAYOUT, "side");
        var list = new NavList(settings);
        assertEquals(NavDefaults.SIDE.size(), list.entries().size());
        list.set("pets", "label", "My pets");
        assertEquals(NavDefaults.SIDE.size(), list.entries().size());
    }

    @Test
    void wheel() {
        var list = new RadialList(settings);
        assertEquals(8, list.entries().size());
        var zoom = Map.of("label", "Zoom", "command", "sbu zoom", "icon", "minecraft:spyglass");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> list.add(zoom)).getMessage().contains("full"));
        list.remove("sacks");
        assertEquals("zoom", list.add(zoom));
        list.move("zoom", -1);
        assertEquals("Zoom", names(list).get(6));
        refused(list, "zoom", "command", "", "Command");
        list.set("zoom", "hide", "hub mining_3");
        steady(list);
        assertTrue(RadialCommand.run(settings.get(Radial.SLICES), "list", c -> Optional.empty()).message()
                .contains("zoom (Zoom) /sbu zoom hide [hub"));
    }

    @Test
    void replacements() {
        TextRewrites store = game.services().textRewrites();
        var list = new ReplaceList(store);
        assertEquals("0", list.add(Map.of("find", "red apple", "replace", "&aPear")));
        assertEquals("1", list.add(Map.of("find", "dog", "replace", "cat")));
        assertThrows(IllegalArgumentException.class, () -> list.add(Map.of("find", "", "replace", "cat")));
        refused(list, "0", "find", "x".repeat(65), "64");
        refused(list, "0", "where", "input", "Use chat");
        refused(list, "0", "replace", "&kx", "obfuscation");
        list.set("0", "where", "chat, tab");
        assertEquals("chat, tab", value(list, "0", "where"));
        assertEquals("red apple", store.preview(TextRewrites.Place.TOOLTIP, "red apple"));
        list.set("0", "on", "false");
        assertFalse(entry(list, "0").on());
        steady(list);
        assertEquals("1", list.move("0", 1));
        assertEquals(List.of("dog", "red apple"), names(list));
        assertEquals("2", list.add(Map.of("find", "bird", "replace", "wing")));
        list.set("0", "group", "Animals");
        list.set("2", "group", "Animals");
        assertEquals(List.of("red apple", "dog", "bird"), names(list), "a group stands together");
        assertEquals("1", list.move("1", 1), "a rule stays in its group");
        assertEquals("2", list.move("0", 1));
        assertEquals(List.of("red apple", "bird", "dog"), names(list));
        list.show("Animals", false);
        assertFalse(entry(list, "0").on() || entry(list, "0").shown() || entry(list, "1").on());
        assertEquals("dog", store.preview(TextRewrites.Place.CHAT, "dog"));
        list.set("0", "on", "true");
        assertTrue(entry(list, "2").shown() && !entry(list, "2").on(), "one rule is in use");
        refused(list, "0", "group", "x".repeat(25), "24");
        list.remove("2");
        list.remove("0");
        list.add(Map.of("find", "dog", "replace", "cat"));
        list.move("1", -1);
        list.remove("0");
        assertEquals(List.of("red apple"), names(list));
    }

    @Test
    void replaceEditOpensTheEditor() {
        var opened = new EditList[1];
        game.services().installListEditor(list -> {
            opened[0] = list;
            return true;
        });
        assertTrue(game.services().modCommands().run("replace edit").done());
        assertEquals("Text replacements", opened[0].title());
    }

    /** /sbu nav changes the buttons the player sees, not the longer list behind them. */
    @Test
    void navCommandsStartFromTheButtonsShown() {
        settings.set(QuickNav.LAYOUT, "side");
        var saved = NavCommand.run(NavList.saved(settings), "remove pets", KeyShare::risk).saved();
        settings.set(QuickNav.BUTTONS, saved);
        assertEquals(List.of("Storage", "Wardrobe", "Sacks", "Auction House", "Bazaar", "Island", "Hub"),
                names(new NavList(settings)));
    }
}
