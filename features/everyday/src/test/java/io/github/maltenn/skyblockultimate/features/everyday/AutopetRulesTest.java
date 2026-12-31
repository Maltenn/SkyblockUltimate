package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The rules of the first tests are the four of the live recording 2026-12-14. */
class AutopetRulesTest {
    private static final String ID = "691d6a3b-23ea-4541-80b5-771facc73b1";
    private static final Path LIVE = Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz");
    private static final String HOOK = "You throw a fishing hook.", QUEST = "You start a slayer quest.";
    private Instant now = Instant.ofEpochMilli(1_800_000_000_000L);
    private ReplayHarness game;
    private int window = 100, servers;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().value().equals("everyday.pet_check")).toList()));
        go("hub");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void go(String island) {
        game.warp("mini" + ++servers + "A", island, "Banana", ID + 1);
    }

    private Tracker saved() {
        return game.kernel().services().get(Trackers.class).tracker(Id.of("everyday.pet_check"));
    }

    private void usually(String activity, String pet) {
        saved().setLabel(activity, String.join("\n", pet, pet, pet));
    }

    private static SlotItem icon(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name), Arrays.stream(lore).map(GameText::of).toList());
    }

    private static SlotItem rule(int number, String when, String pet, String... rest) {
        var lore = new ArrayList<>(List.of("Autopet Rule #" + number, "", "When:", when, "", "Equip: [Lvl 100] " + pet, ""));
        lore.addAll(List.of(rest));
        lore.add("Click to edit rule!");
        return icon(9 + number, "On Something", lore.toArray(String[]::new));
    }

    private static SlotItem off(int number, String when, String pet) {
        return rule(number, when, pet, "RULE IS DISABLED!");
    }

    private void open(String title, List<SlotItem> items) {
        game.accept(new Facts.MenuOpened(++window, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(window, items));
    }

    private String rules(int limit, SlotItem... rules) {
        var items = new ArrayList<>(List.of(rules));
        items.add(icon(4, "Autopet", "Define custom rules to automatically", "equip your pets.", "", "Rules used: " + rules.length + "/" + limit));
        open("Autopet", items);
        return panel();
    }

    /** One page of the Pets menu. */
    private void pets(String title, String order, String... names) {
        var items = new ArrayList<SlotItem>();
        for (int i = 0; i < names.length; i++) items.add(icon(10 + i, "[Lvl 100] " + names[i], "Left-click to summon!"));
        items.add(icon(52, "Sort", "", "▶ " + order, "Click to switch sort!"));
        open(title, items);
        panel();
    }

    private String panel() {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(300, 200);
        panels.drawList().replay(canvas);
        return canvas.toString().strip();
    }

    private static void says(String panel, String... texts) {
        for (String text : texts) assertTrue(panel.contains(text), text + "\n" + panel);
    }

    @Test
    void aRealPage() {
        for (var event : Recording.read(LIVE).facts()) {
            if (event.fact() instanceof Facts.MenuContents page && page.items().stream()
                    .anyMatch(item -> item.lore().stream().anyMatch(line -> line.plain().startsWith("Autopet Rule #")))) {
                open("Autopet", page.items());
                break;
            }
        }
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var read = AutopetRules.read(menu).orElseThrow();
        assertEquals(List.of(new AutopetRules.Rule(1, true, "Flying Fish", HOOK, false, false),
                new AutopetRules.Rule(2, false, "Scatha", "You enter Glacite Tunnels.", false, false),
                new AutopetRules.Rule(3, false, "Ghoul", QUEST, false, false),
                new AutopetRules.Rule(4, false, "Golden Dragon", "Any Slayer Boss spawns.", false, false)), read.rules());
        assertTrue(read.complete() && read.limit() == 4 && read.rules().stream().allMatch(AutopetRules.Rule::known));
        assertEquals(read, AutopetRules.decode(read.encode()).orElseThrow());
        String panel = panel();
        says(panel, "#1 Flying Fish", "Off");
        for (String fine : List.of("#2", "#3", "#4")) assertFalse(panel.contains(fine), panel);
        assertTrue(AutopetRules.decode("4/4\n1\toff").isEmpty() && AutopetRules.decode("").isEmpty());
    }

    @Test
    void nothingWhenAllIsFine() {
        usually("fishing", "Flying Fish");
        usually("slayer", "Ghoul");
        assertEquals("", rules(4, rule(1, HOOK, "Flying Fish"), rule(2, QUEST, "Ghoul")));
        says(rules(2), "Fishing: Flying Fish", "Slayer: Ghoul");
        // The page of one rule has no count.
        open("Autopet", List.of(off(1, HOOK, "Flying Fish")));
        assertEquals("", panel());
    }

    @Test
    void sameTrigger() {
        says(rules(4, rule(1, HOOK, "Flying Fish"), rule(2, QUEST, "Ghoul"), rule(3, HOOK, "Squid")), "#1, #3", "Same trigger");
        assertEquals("", rules(4, rule(1, HOOK, "Flying Fish"), rule(2, HOOK, "Flying Fish")));
        // With exceptions they may take turns, and what we never saw is not judged.
        assertEquals("", rules(4, rule(1, HOOK, "Flying Fish", "Except if:", "You are in the Garden."), rule(2, HOOK, "Squid")));
        assertEquals("", rules(4, rule(1, "You gain Farming XP.", "Bee"), rule(2, "You gain Farming XP.", "Elephant")));
        String one = rules(4, off(1, HOOK, "Flying Fish"), rule(2, HOOK, "Squid"));
        assertFalse(one.contains("Same"), one);
    }

    @Test
    void exceptionsThatLeaveNothing() {
        String[] two = {"Except if:", "You are not in the Garden.", "You are not in Hub."};
        says(rules(4, rule(1, HOOK, "Squid", two)), "#1 Squid", "Exceptions cancel it");
        says(rules(4, rule(1, HOOK, "Squid", "Except if:", "in The Park", "NOT in The Park")), "Exceptions cancel it");
        assertEquals("", rules(4, rule(1, HOOK, "Squid", "Except if:", "You are not in the Garden.", "You are in Hub.")));
        // The tunnels lie in the Dwarven Mines.
        assertEquals("", rules(4, rule(1, HOOK, "Squid", "Except if:", "not in Dwarven Mines", "not in Glacite Tunnels")));
        assertEquals("", rules(4, rule(1, HOOK, "Squid", "Except if:", "Something new", "Something else")));
    }

    @Test
    void aPetThatIsGoneOnlyAfterEveryPage() {
        var fine = new SlotItem[] {rule(1, HOOK, "Squid"), rule(2, QUEST, "Ghoul")};
        pets("(1/2) Pets", "A to Z", "Bee", "Ghoul");
        assertEquals("", rules(4, fine));
        // The items of the first page under the title of the second.
        pets("(2/2) Pets", "A to Z", "Bee", "Ghoul");
        assertEquals("", rules(4, fine));
        pets("(2/2) Pets", "A to Z", "Tiger");
        says(rules(4, fine), "#1 Squid", "Not in your Pets");
        now = now.plusSeconds(601);
        assertEquals("", rules(4, fine));
        // Another order begins anew.
        pets("(1/2) Pets", "A to Z", "Bee", "Ghoul");
        pets("(2/2) Pets", "Rarity", "Tiger");
        assertEquals("", rules(4, fine));
        pets("Pets", "Rarity", "Squid", "Ghoul");
        assertEquals("", rules(4, fine));
    }

    @Test
    void aPetThatIsOutIsNotGone() {
        pets("Pets", "A to Z", "Bee", "Ghoul");
        says(rules(4, rule(1, HOOK, "Squid"), rule(2, QUEST, "Ghoul")), "#1 Squid", "Not in your Pets");
        // Bought and added since.
        chat("You summoned your Squid!");
        assertEquals("", rules(4, rule(1, HOOK, "Squid"), rule(2, QUEST, "Ghoul")));
    }

    @Test
    void aHabitWithoutARule() {
        usually("fishing", "Flying Fish");
        saved().setLabel("mining", "Scatha\nScatha");
        assertEquals("", rules(4, rule(1, QUEST, "Ghoul")), "one pet for everything needs no rule");
        usually("slayer", "Ghoul");
        usually("dungeon", "Flying Fish");
        says(rules(4, rule(1, QUEST, "Ghoul")), "Fishing, Dungeon: Flying Fish", "No rule");
        assertEquals("", rules(1, rule(1, QUEST, "Ghoul")), "no room for another one");
        String off = rules(1, off(1, HOOK, "Flying Fish"));
        assertFalse(off.contains("Fishing"), off);
        says(off, "#1 Flying Fish", "Slayer: Ghoul");
        // A rule we cannot read may be the one.
        assertEquals("", rules(4, icon(10, "On Something", "Autopet Rule #1", "When:", QUEST, "Equip: ???")));
    }

    @Test
    void rulesThatUndoEachOther() {
        for (int i = 0; i < 6; i++) {
            chat("Autopet equipped your [Lvl 100] Squid! VIEW RULE");
            now = now.plusMillis(200);
            chat("Autopet equipped your [Lvl 100] Ghoul! VIEW RULE");
            now = now.plusSeconds(30);
        }
        go("garden");
        says(rules(2, rule(1, HOOK, "Squid"), rule(2, QUEST, "Ghoul")), "Ghoul, Squid", "×6");
        now = now.plusSeconds(1_800);
        // Taking turns is what rules are for.
        for (int i = 0; i < 20; i++) {
            chat("Autopet equipped your [Lvl 100] " + (i % 2 == 0 ? "Squid" : "Ghoul") + "! VIEW RULE");
            now = now.plusSeconds(3);
        }
        assertEquals("", rules(2, rule(1, HOOK, "Squid"), rule(2, QUEST, "Ghoul")));
    }

    @Test
    void theWrongPetLineNamesTheRule() {
        assertEquals("", wrongPet());
        assertEquals("", wrongPet(rule(1, "Any Slayer Boss spawns.", "Tiger")));
        assertEquals(" · Autopet rule #1 is off", wrongPet(off(1, "You enter combat.", "Tiger")));
        assertEquals(" · Autopet rule #2 did not swap", wrongPet(off(1, "You enter combat.", "Tiger"), rule(2, QUEST, "Tiger")));
        assertEquals(" · Autopet rule #1 has exceptions", wrongPet(rule(1, QUEST, "Tiger", "Except if:", "in Hub")));
        assertEquals("", wrongPet(rule(1, QUEST, "Ghoul")));
        game.kernel().settings().set(PetCheck.RULES, false);
        assertEquals("", wrongPet(off(1, QUEST, "Tiger")));
        assertEquals("", panel());
    }

    /** What follows the usual pet in the line at a slayer quest with a Scatha out. */
    private String wrongPet(SlotItem... rules) {
        now = now.plusSeconds(3_600);
        saved().setLabel("slayer", "Tiger");
        if (rules.length > 0) rules(4, rules);
        // The next profile round begins on another server, as after every warp.
        go("hub");
        chat("You summoned your Scatha!");
        chat("  SLAYER QUEST STARTED!");
        for (int i = 0; i < 10; i++) {
            now = now.plusSeconds(1);
            game.ticks(20);
        }
        String line = game.said().getLast();
        assertTrue(line.contains("Scatha is still out · your usual Slayer pet: Tiger"), line);
        return line.substring(line.indexOf("Tiger") + 5);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }
}
