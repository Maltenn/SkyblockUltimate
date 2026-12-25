package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmLane.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FarmLaneTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private Subscription scan;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> switches = new ArrayList<>();
    private final List<Map<String, Object>> learned = new ArrayList<>();
    private final List<Map<String, Object>> soon = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("garden");
        scan = game.session().mobs().need();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        // Farm start (garden.farm_start) draws its own markers in the same world shapes list.
        settings.set(Setting.toggle("garden.farm_start.enabled", true), false);
        game.kernel().features().refresh();
        held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT", 1000));
        values.observe(ValueKey.of("sbu.alert.line", String.class), line ->
                line.filter(s -> s.startsWith("Lane end")).ifPresent(lines::add));
        var triggers = game.services().triggers();
        triggers.listen(Id.of("garden.lane_switched"), switches::add);
        triggers.listen(Id.of("garden.lane_learned"), learned::add);
        triggers.listen(Id.of("garden.lane_end_soon"), soon::add);
    }

    @AfterEach
    void finish() {
        scan.close();
        assertEquals(List.of(), game.errors());
    }

    private void profile(int n) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + n), false));
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void move(int x, int z, String block) {
        now = now.plusMillis(200);
        game.accept(new Facts.Entities("Me", x, 70, z, List.of()));
        if (block != null) game.kernel().events().post(
                new BlockBroken("minecraft:" + block, new Vec3(x, 70, z), now.toEpochMilli()));
        game.ticks(4);
    }

    private void row(int from, int to, int z) {
        int step = from <= to ? 1 : -1;
        for (int i = from; i != to + step; i += step) move(i, z, "wheat");
    }

    private void learn() {
        profile(1);
        row(0, 40, 80);
        assertEquals(Element.EMPTY, FarmLaneCard.content(values));
        row(39, 0, 82);
        row(1, 2, 84);
        assertEquals(List.of(Map.of("crop", "Wheat", "length", 40L)), learned);
        assertEquals(2L, values.get(PASSES).orElseThrow());
        assertTrue(lines.isEmpty());
    }

    private void clear() {
        for (var key : List.of(HEADING, BLOCKS, SECONDS, LENGTH, PASSES, STATE, ICON)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
        assertEquals(Element.EMPTY, FarmLaneCard.content(values));
        assertTrue(game.services().worldShapes().shapes().isEmpty(), () -> game.services().worldShapes().shapes().toString());
    }

    @Test
    void serpentine() {
        settings.set(LINE, true);
        learn();
        settings.set(SOUND, "ping");
        row(3, 25, 84);
        assertEquals(List.of(Map.of("crop", "Wheat", "heading", "east", "next", "west",
                "blocks", 15L, "seconds", 3L)), soon);
        assertEquals("ending", values.get(STATE).orElseThrow());
        var shapes = game.services().worldShapes().shapes();
        assertEquals(2, shapes.size());
        var outline = assertInstanceOf(Shape.Outline.class, shapes.getFirst());
        assertTrue(outline.throughWalls());
        assertFalse(outline.filled());
        assertEquals(new Vec3(40.5, 70.5, 84.5), outline.box().center());
        assertTrue(assertInstanceOf(Shape.Label.class, shapes.getLast()).showDistance());
        var text = FarmLaneCard.content(values).toString();
        for (String part : List.of("East", "15 blocks", "3.0s", "2 this run")) assertTrue(text.contains(part), text);
        row(26, 40, 84);
        row(39, 38, 86);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertEquals(List.of("Lane end in 3s · then west"), lines);
        assertEquals(1, game.alerts().stream().filter("sound PING"::equals).count());
        assertEquals(1, soon.size());
        assertEquals(1, learned.size());
        assertEquals("turn", switches.getLast().get("reason"));
        row(37, 15, 86);
        assertEquals("east", soon.getLast().get("next"));
        settings.set(Setting.toggle(ID + ".enabled", true), false);
        game.kernel().features().refresh();
        clear();
    }

    @Test
    void rewarpAndAreas() {
        profile(1);
        row(0, 40, 80);
        row(0, 25, 80);
        assertEquals("teleport", switches.getFirst().get("reason"));
        assertEquals(1, soon.size());
        assertFalse(game.alerts().contains("sound PING"));
        row(26, 40, 80);
        row(0, 60, 120);
        row(0, 10, 120);
        assertEquals(50L, values.get(BLOCKS).orElseThrow());
        row(0, 10, 80);
        assertEquals(30L, values.get(BLOCKS).orElseThrow());
    }

    @Test
    void profilesResetAndForget() {
        learn();
        profile(2);
        row(0, 12, 80);
        assertTrue(values.get(BLOCKS).isEmpty());
        profile(1);
        row(0, 12, 80);
        assertEquals(28L, values.get(BLOCKS).orElseThrow());
        var reset = Id.of("garden.lane_reset");
        game.services().triggers().fire(reset, Map.of("crop", "Melon"));
        assertTrue(values.get(BLOCKS).isPresent());
        game.services().triggers().fire(reset, Map.of("crop", "Wheat"));
        clear();
        row(0, 40, 80);
        row(0, 12, 80);
        assertTrue(values.get(BLOCKS).isPresent());
        settings.set(FORGET, true);
        assertFalse(settings.get(FORGET));
        clear();
        row(0, 40, 80);
        row(0, 12, 80);
        held.clear();
        settings.set(FORGET, true);
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT", 1000));
        row(0, 12, 80);
        assertTrue(values.get(BLOCKS).isEmpty());
        game.services().triggers().fire(reset, Map.of());
        clear();
    }

    @Test
    void serverChangeDropsThePass() {
        learn();
        row(3, 26, 84);
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "garden", null));
        clear();
        row(26, 28, 84);
        assertEquals(0L, values.get(PASSES).orElseThrow());
    }

    @Test
    void moonflowerUsesReportedCropForBothToolAndBlock() {
        profile(1);
        // Everything that reads the crop from the tool, as the test says it here.
        for (String id : List.of("farming", "milestone_alert", "sowdust")) {
            settings.set(Setting.toggle("garden." + id + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        try (var reported = values.publish(FarmingRate.CROP)) {
            reported.set("Moonflower");
            held.set(ToolCheckTest.tool("THEORETICAL_HOE_SUNFLOWER", 1000));
            for (int x = 0; x <= 20; x++) move(x, 80, "sunflower");
            move(0, 80, "sunflower");
            assertEquals("Moonflower", switches.getFirst().get("crop"));
        }
    }

    @Test
    void filters() {
        row(0, 30, 80);
        clear();
        profile(1);
        row(0, 30, 0);
        clear();
        for (int i = 0; i <= 30; i++) move(i, 80, "melon");
        clear();
        held.clear();
        row(0, 30, 80);
        clear();
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT", 1000));
        for (String mode : List.of("hub", "farming_1")) {
            island(mode);
            row(0, 30, 80);
            clear();
        }
        assertTrue(switches.isEmpty());
    }

    @Test
    void settingsPauseAndGap() {
        learn();
        settings.set(BEFORE, 2L);
        settings.set(LINE, false);
        settings.set(TITLE, true);
        settings.set(SOUND, "bell");
        settings.set(HUD, false);
        settings.set(THROUGH, false);
        row(3, 29, 84);
        assertEquals(Element.EMPTY, FarmLaneCard.content(values));
        assertTrue(soon.isEmpty());
        move(30, 84, "wheat");
        assertFalse(assertInstanceOf(Shape.Outline.class,
                game.services().worldShapes().shapes().getFirst()).throughWalls());
        assertTrue(lines.isEmpty());
        assertTrue(game.alerts().contains("title Lane end"));
        assertTrue(game.alerts().contains("sound BELL"));
        settings.set(MARKER, false);
        settings.set(HUD, true);
        settings.set(BlocksPerSecond.RUN_GAP, 2L);
        for (int i = 0; i < 6; i++) move(30, 84, null);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(values.get(SECONDS).isEmpty());
        assertFalse(FarmLaneCard.content(values).toString().contains("Time left"));
        for (int i = 0; i < 6; i++) move(30, 84, null);
        clear();
        settings.set(MIN_PASS, 60L);
        row(0, 40, 80);
        row(39, 35, 80);
        assertEquals(2, switches.size());
        assertEquals(1, soon.size());
    }
}
