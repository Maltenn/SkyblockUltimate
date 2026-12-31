package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.item.CatalogItemUpgrades;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NextFloorTest {
    private static final String ONE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String TWO = "791d6a3b-23ea-4541-80b5-771facc73b17";
    private Instant now = Instant.parse("2026-12-25T20:00:00Z");
    private ReplayHarness game;
    private Values values;
    private int servers;
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) throws Exception {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        var catalog = ItemCatalog.parse("""
                {"items":[{"id":"ASPECT_OF_THE_DRAGON","material":"DIAMOND_SWORD","catacombs_requirements":[
                  {"type":"DUNGEON_SKILL","dungeon_type":"CATACOMBS","level":12}]}]}
                """.getBytes(StandardCharsets.UTF_8));
        game.kernel().services().register(ItemUpgrades.class, new CatalogItemUpgrades(() -> catalog));
        values = game.kernel().services().get(Values.class);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        warp("dungeon_hub");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String island) {
        game.warp("mini" + ++servers, island, "Apple", ONE);
    }

    private void side(String floor, String time) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Stream.of("The Catacombs (" + floor + ")",
                "Time Elapsed: " + time, "Cleared: 100% (280)").map(GameText::of).toList()));
        game.ticks(10);
    }

    private void tab(String skill) {
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""),
                Stream.of("Dungeon: Catacombs", skill, "Crypts: 5").map(GameText::of).toList()));
        game.ticks(21);
    }

    private void chat(String line) {
        game.accept(DungeonsTest.chat(line));
    }

    /** A whole won run in a fresh instance. */
    private void run(String floor, String xp) {
        warp("dungeon");
        side(floor, "0s");
        side(floor, "05m 00s");
        chat("                         Team Score: 300 (S+)");
        chat("                     ☠ Defeated Livid in 05m 00s");
        chat("                 +" + xp + " Catacombs Experience");
    }

    private String card() {
        return DungeonRun.content(values).toString();
    }

    private void open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private static SlotItem item(int slot, String id, String name, String... lore) {
        return new SlotItem(slot, "minecraft:diamond_sword", id, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private String beside() {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var panels = game.services().menuPanels();
        // The panels are asked again once a second.
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(160, 80);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private String hover(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var panels = game.services().menuPanels();
        panels.hover(menu, menu.item(slot).orElseThrow(), false, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(160, 80);
        panels.hoverDrawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void ladder() {
        // The totals of the wiki's table (docs/game/guides/dungeons.md).
        int[] levels = {1, 3, 5, 9, 14, 19, 24};
        int[] totals = {50, 235, 625, 3_045, 17_960, 97_640, 488_640};
        for (int i = 0; i < levels.length; i++) {
            assertEquals(totals[i], FloorLadder.total(levels[i]));
            assertEquals(levels[i], FloorLadder.levelAt(totals[i]));
            assertEquals(levels[i] - 1, FloorLadder.levelAt(totals[i] - 1));
            assertEquals(levels[i], FloorLadder.level(i + 1));
        }
        assertEquals(50, FloorLadder.levelAt(1e12));
        assertEquals("F6", FloorLadder.FLOORS.get(FloorLadder.locked(18)));
        assertEquals("M2", FloorLadder.FLOORS.get(FloorLadder.locked(24)));
        assertEquals(-1, FloorLadder.locked(36));
    }

    @Test
    void theSummaryCountsClearsAtYourOwnXp() {
        warp("dungeon");
        side("F5", "0s");
        tab("Skills: Catacombs 18: 0%");
        side("F5", "05m 00s");
        assertFalse(card().contains("needs"), "nothing during the run");
        chat("Team Score: 300 (S+)");
        chat("☠ Defeated Livid in 05m 00s");
        chat("+3,000 Catacombs Experience (Bonus)");
        // Level 18 to 19 costs 27,600; 24,600 are left.
        assertTrue(card().contains("F6 needs") && card().contains("Cata 19 · ~9 F5 clears"), card());
        assertTrue(card().contains("up to 4 left"), card());
        chat("+3,000 Catacombs Experience (Bonus)");
        chat("☠ Defeated Livid in 05m 00s");
        assertTrue(card().contains("~9 F5 clears") && card().contains("up to 4 left"), "a repeated line counts once");

        side("F5", "02s");
        assertTrue(values.get(NextFloor.ROWS).isEmpty(), "gone with the next run");
    }

    @Test
    void theXpLineMayComeFirst() {
        warp("dungeon");
        side("F5", "0s");
        tab("Skills: Catacombs 18: 0%");
        side("F5", "05m 00s");
        chat("+3,000 Catacombs Experience");
        chat("☠ Defeated Livid in 05m 00s");
        chat("Team Score: 300 (S+)");
        assertTrue(card().contains("~9 F5 clears"), card());
    }

    @Test
    void aLostRunUsesNoBonusAndTeachesNoPace() {
        warp("dungeon");
        side("F5", "0s");
        tab("Skills: Catacombs 18: 50%");
        side("F5", "05m 00s");
        chat("Team Score: 100 (D)");
        chat("+500 Catacombs Experience");
        var now = values.get(CataProgress.KEY).orElseThrow();
        assertEquals(5, now.bonus());
        assertEquals(0, now.perClear());
        assertEquals(FloorLadder.at(18, 50) + 500, now.xp());
        assertFalse(card().contains("+40%"), card());
    }

    @Test
    void openedIsSaidOnce() {
        warp("dungeon");
        side("F5", "0s");
        tab("Skills: Catacombs 18: 95%");
        run("F5", "3,000");
        assertTrue(card().contains("F6") && card().contains("Open now"), card());
        run("F5", "3,000");
        assertFalse(card().contains("Open now"), card());
        assertTrue(card().contains("F7 needs") && card().contains("Cata 24 · F6 clear"), card());
    }

    @Test
    void aVeteranIsNotToldWhatHeHas() {
        warp("dungeon");
        side("F5", "0s");
        tab("Skills: Catacombs 42: 12.3%");
        run("F5", "3,000");
        assertFalse(card().contains("needs") || card().contains("Open now"), card());
    }

    @Test
    void theDayIsUtcAndTheProfileCounts() {
        for (int i = 0; i < 6; i++) run("F5", "3,000");
        assertEquals(0, values.get(CataProgress.KEY).orElseThrow().bonus());
        assertFalse(card().contains("+40%"));
        warp("dungeon_hub");
        open("Catacombs Gate");
        assertFalse(beside().contains("+40%"), beside());
        now = Instant.parse("2026-12-26T00:00:01Z");
        open("Catacombs Gate");
        assertTrue(beside().contains("up to 5 left"), beside());
        now = Instant.parse("2026-12-25T21:00:00Z");
        game.warp("mini99", "dungeon_hub", "Banana", TWO);
        assertEquals(5, values.get(CataProgress.KEY).orElseThrow().bonus());
        assertEquals("", values.get(CataProgress.KEY).orElseThrow().floor());
    }

    @Test
    void theGateKnowsALevelFromTheMenu() {
        open("Dungeoneering", item(12, null, "Catacombs XXVII"));
        open("Catacombs Gate");
        assertTrue(beside().contains("M3 needs") && beside().contains("Cata 28 · M2 clear"), beside());
        // Whoever stands on M3's floor has cleared M2.
        warp("dungeon");
        side("M3", "0s");
        warp("dungeon_hub");
        open("Catacombs Gate");
        assertFalse(beside().contains("M2 clear"), beside());
    }

    /** The icon as recorded on 2026-12-14. */
    private static SlotItem mastery(String percent) {
        return item(12, null, "The Catacombs 24", "Complete this dungeon to", "demonstrate your mastery, earning",
                "experience and unlocking new", "rewards!", "", "Progress to Mastery 25: " + percent + "%",
                "                           67,093.7/180k", "", "Current Mastery Reward:",
                "Your Dungeon Items' stats are", "increased by 225% while in The", "Catacombs.", "", "Click to view!");
    }

    @Test
    void theMenuGivesTheXpToo() {
        open("Dungeoneering", mastery("37.3"));
        assertEquals(488_640 + 67_140, values.get(CataProgress.KEY).orElseThrow().xp(), "0.1% of 180,000 is as near as it says");
        run("M1", "10,000");
        assertTrue(card().contains("M2 needs") && card().contains("Cata 26 · ~35 M1 clears"), card());
        warp("dungeon_hub");
        // 77,140 are 42.9% of the level: the menu says the same, only rounder.
        open("Dungeoneering", mastery("42.9"));
        assertEquals(488_640 + 77_140, values.get(CataProgress.KEY).orElseThrow().xp());
        open("Dungeoneering", mastery("60"));
        assertEquals(488_640 + 108_000, values.get(CataProgress.KEY).orElseThrow().xp(), "runs without the mod");
    }

    @Test
    void anIconWithoutANumberIsLevelZero() {
        open("Dungeoneering", item(12, null, "The Catacombs"), item(30, null, "Mage"));
        assertEquals(0, values.get(CataProgress.KEY).orElseThrow().level());
        open("Catacombs Gate");
        assertTrue(beside().contains("F1 needs") && beside().contains("Cata 1 · Entrance clear"), beside());
    }

    @Test
    void malik() {
        open("Convert to Dungeon Item", item(13, "ASPECT_OF_THE_DRAGON", "Aspect of the Dragons"));
        assertTrue(beside().contains("Cata 12") && beside().contains("Not seen yet"), beside());
        open("Dungeoneering", item(12, null, "Catacombs IX"));
        open("Convert to Dungeon Item", item(13, "ASPECT_OF_THE_DRAGON", "Aspect of the Dragons"));
        assertTrue(beside().contains("Cata 12") && beside().contains("Cata 9"), beside());
        open("Convert to Dungeon Item", item(13, "STICK", "Stick"));
        assertFalse(beside().contains("Cata"), beside());
        open("Dungeoneering", item(12, null, "Catacombs 12"));
        open("Convert to Dungeon Item", item(13, "ASPECT_OF_THE_DRAGON", "Aspect of the Dragons"));
        assertFalse(beside().contains("Cata"), beside());
        open("Upgrade Item", item(13, "ASPECT_OF_THE_DRAGON", "Aspect of the Dragons"));
        assertFalse(beside().contains("Cata"), beside());
    }

    private static SkyblockItem gear(String type, String reforge, Map<String, Integer> enchantments) {
        return new SkyblockItem("X", Optional.empty(), "X", List.of(), 1, Optional.empty(), type, false,
                Optional.ofNullable(reforge), 0, 0, false, enchantments, Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void gearBeforeM4() {
        assertEquals("Thorns and Reflection on your armor", GearNotes.of(List.of(),
                List.of(gear("BOOTS", null, Map.of("thorns", 3)), gear("HELMET", null, Map.of("reflection", 1)))).m5());
        var bow = new InventorySnapshot(Map.of(3, gear("DUNGEON BOW", "spiritual", Map.of())));
        var sword = new InventorySnapshot(Map.of(3, gear("DUNGEON SWORD", "spiritual", Map.of())));
        game.kernel().events().post(bow);
        open("Party Finder",
                item(12, null, "Alex's Party", "Dungeon: Master Mode The Catacombs", "Floor: Floor IV", " Alex: Mage (35)"),
                item(13, null, "Kim's Party", "Dungeon: The Catacombs", "Floor: Floor IV", " Kim: Mage (35)"));
        assertTrue(hover(12).contains("Spiritual on your bow"), hover(12));
        assertFalse(hover(13).contains("Spiritual"), hover(13));

        warp("dungeon");
        game.kernel().events().post(sword);
        side("M4", "0s");
        assertEquals(List.of(), spiritual());
        game.kernel().events().post(bow);
        assertEquals(List.of("M4 · Spiritual on your bow"), spiritual());
        warp("dungeon");
        game.kernel().events().post(bow);
        side("M4", "0s");
        assertEquals(1, spiritual().size(), "once");
    }

    private List<String> spiritual() {
        return lines.stream().filter(line -> line.contains("Spiritual")).toList();
    }

    @Test
    void aLockedPartySaysWhatIsMissing() {
        warp("dungeon");
        side("F5", "0s");
        tab("Skills: Catacombs 18: 0%");
        run("F5", "3,000");
        warp("dungeon_hub");
        open("Party Finder",
                item(12, null, "Alex's Party", "Dungeon: The Catacombs", "Floor: Floor VI", " Alex: Mage (35)",
                        "You don't meet the requirement!"),
                item(13, null, "Kim's Party", "Dungeon: Master Mode The Catacombs", "Floor: Floor I", " Kim: Mage (35)",
                        "Complete previous floor first!"),
                item(14, null, "Lee's Party", "Dungeon: The Catacombs", "Floor: Floor VI", " Lee: Mage (35)"));
        assertTrue(hover(12).contains("Cata 19 · ~9 F5 clears"), hover(12));
        assertTrue(hover(13).contains("Needs F7 clear"), hover(13));
        assertFalse(hover(14).contains("F5 clears"), hover(14));
    }
}
