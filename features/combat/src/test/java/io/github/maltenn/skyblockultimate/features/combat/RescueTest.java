package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.Rescue.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RescueTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Instant now = Instant.EPOCH;
    private Vec3 feet = new Vec3(0, 90, 0);
    private int reads;

    @BeforeEach void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("combat.rescue"))).toList());
        game = ReplayHarness.withServices(folder, () -> now, only).showNotices();
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() {
                reads++;
                return Optional.of(feet);
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("crimson_isle");
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    private void visit(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void tab(String... lines) {
        var entries = new ArrayList<GameText>();
        entries.add(GameText.of("Info"));
        for (String line : lines) entries.add(GameText.of(line));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void hear(TextPattern pattern) { chat(pattern.examples().getFirst()); }

    private void menu() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Rescue"), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(7, "minecraft:paper", null, 1, GameText.of("Ⓒ Rescue Mission"), List.of()))));
        game.accept(new Facts.MenuClosed(1));
    }

    private List<Map<String, Object>> events(String name) {
        List<Map<String, Object>> received = new ArrayList<>();
        game.services().triggers().listen(Id.of("combat.rescue_" + name), received::add);
        return received;
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private void clear() {
        for (var key : List.of(ACTIVE, PHASE, FACTION, TIER, STOP, STOPS, CAUGHT, SOURCE, DISTANCE, CARD))
            assertTrue(values.get(key).isEmpty(), key.toString());
        assertTrue(shapes().isEmpty());
    }

    private void walk(int i) {
        feet = new Vec3(10 * i, 90, 0);
        game.ticks(10);
    }

    private Vec3 beam() {
        return shapes().stream().filter(Shape.Beam.class::isInstance).map(s -> ((Shape.Beam) s).base())
                .findFirst().orElse(null);
    }

    @Test void readyMadeRoutePerFactionAndAfterAWarp() {
        for (var side : List.of("Mage", "Barbarian")) {
            tab(side + " Reputation:");
            menu();
            assertTrue(shapes().isEmpty(), "Nothing before the mission");
            hear(RescuePatterns.RECRUITER);
            hear(RescuePatterns.START);
            assertEquals("bundled", values.get(SOURCE).orElseThrow());
            var first = side.equals("Mage") ? new Vec3(-622, 138, -1031) : new Vec3(-8, 114, -897);
            assertEquals(first.add(.5, 0, .5), beam());
            assertTrue(shapes().size() <= 8, "Only the next stops");
            feet = first;
            game.ticks(10);
            assertEquals(2L, values.get(STOP).orElseThrow());
            assertNull(beam());
            hear(RescuePatterns.CAUGHT);
            assertEquals(1L, values.get(STOP).orElseThrow());
            assertNotNull(beam());
            visit("hub");
            clear();
            visit("crimson_isle");
            game.ticks(10);
            clear();
        }
        assertEquals("", settings.get(LEARNED));
    }

    @Test void barbarianSHasTwoLayouts() {
        tab("Barbarian Reputation:");
        game.accept(new Facts.MenuOpened(1, GameText.of("Rescue"), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(22, "minecraft:paper", null, 1, GameText.of("Ⓢ Rescue Mission"), List.of()))));
        hear(RescuePatterns.RECRUITER);
        hear(RescuePatterns.START);
        assertEquals("1", values.get(CARD).orElseThrow().layout());
        assertEquals(new Vec3(-62.5, 114, -931.5), beam());
        settings.set(LAYOUT, "2");
        assertEquals("2", values.get(CARD).orElseThrow().layout());
        assertEquals(new Vec3(-58.5, 114, -992.5), beam());
        settings.set(BUNDLED, false);
        assertEquals("", values.get(CARD).orElseThrow().layout());
        assertTrue(shapes().isEmpty());
    }

    @Test void learnAndFollow() {
        settings.set(BUNDLED, false);
        var learned = events("learned");
        var done = events("done");
        var captures = events("caught");
        var starts = events("start");
        var small = ValueKey.of("sbu.alert.line", String.class);
        tab("Barbarian Reputation:");
        menu();
        clear();
        hear(RescuePatterns.RECRUITER);
        assertEquals("C", values.get(TIER).orElseThrow());
        assertEquals(new Vec3(-15, 93, -845), assertInstanceOf(Shape.Beam.class, shapes().getFirst()).base());
        var label = assertInstanceOf(Shape.Label.class, shapes().getLast());
        assertTrue(label.showDistance() && label.throughWalls());
        settings.set(AGENT, false);
        assertTrue(shapes().isEmpty());
        settings.set(AGENT, true);
        hear(RescuePatterns.START);
        assertTrue(shapes().isEmpty());
        assertEquals("recording", starts.getFirst().get("source"));
        chat(RescuePatterns.DONE.examples().getLast());
        for (int i = 0; i < 6; i++) walk(i);
        now = now.plusSeconds(12);
        hear(RescuePatterns.DONE);
        clear();
        assertEquals("Rescue route saved: 6 stops", values.get(small).orElseThrow());
        assertEquals(1, learned.size());
        assertEquals("run", learned.getFirst().get("how"));
        assertEquals(12L, done.getFirst().get("seconds"));
        hear(RescuePatterns.RECRUITER);
        assertTrue(values.get(TIER).isEmpty());
        menu();
        hear(RescuePatterns.START);
        assertEquals("learned", values.get(SOURCE).orElseThrow());
        assertEquals(1, shapes().size(), "the next stop, the trail does the rest");
        settings.set(AHEAD, 2L);
        assertEquals(3, shapes().size());
        for (Shape shape : shapes()) {
            assertFalse(switch (shape) {
                case Shape.Outline o -> o.throughWalls();
                case Shape.Label l -> l.throughWalls();
                case Shape.Line l -> l.throughWalls();
                case Shape.Beam ignored -> true;
                case Shape.Round ignored -> false;
                case Shape.Arc ignored -> false;
                case Shape.Lead ignored -> false;
                case Shape.Icon ignored -> false;
                case Shape.Guide ignored -> false;
                case Shape.Quad ignored -> false;
                case Shape.Ghost ignored -> false;
                case Shape.GhostHead ignored -> false;
                case Shape.Slide ignored -> false;
                case Shape.Bar ignored -> false;
                case Shape.Tag ignored -> false;
            });
        }
        settings.set(AHEAD, 0L);
        assertEquals(1, shapes().size());
        for (int i = 0; i < 3; i++) {
            walk(i);
            assertEquals(i + 2L, values.get(STOP).orElseThrow());
            assertEquals(10L, values.get(DISTANCE).orElseThrow());
        }
        hear(RescuePatterns.CAUGHT);
        assertEquals(4L, captures.getFirst().get("stop"));
        assertEquals(1L, values.get(STOP).orElseThrow());
        assertEquals(1L, values.get(CAUGHT).orElseThrow());
        settings.set(FORGET, "barbarian_C");
        assertEquals("off", settings.get(FORGET));
        assertEquals("", settings.get(LEARNED));
        assertTrue(shapes().isEmpty());
    }

    @Test void questAndScope() {
        tab("Faction Quests:", " ✖ Rescue Mission");
        assertTrue(values.get(OPEN).orElseThrow());
        clear();
        game.ticks(20);
        assertEquals(0, reads);
        tab("Faction Quests:", " ✔ Rescue Mission");
        assertFalse(values.get(OPEN).orElseThrow());
        tab("Faction Quests:", " ✖ Slugfish x1");
        assertTrue(values.get(OPEN).isEmpty());
        feet = new Vec3(-581.5, 100, -690.5);
        hear(RescuePatterns.RECRUITER);
        assertEquals(new Vec3(-15, 93, -845), assertInstanceOf(Shape.Beam.class, shapes().getFirst()).base());
        visit("hub");
        hear(RescuePatterns.RECRUITER);
        clear();
        visit("crimson_isle");
        tab("Mage Reputation:", "Faction Quests:", " ✖ Rescue Mission");
        hear(RescuePatterns.RECRUITER);
        assertEquals("mage", values.get(FACTION).orElseThrow());
        settings.set(Setting.toggle("combat.rescue.enabled", true), false);
        game.kernel().features().refresh();
        clear();
        assertTrue(values.get(OPEN).isEmpty());
    }

    @Test void manualRecordingAndToggles() {
        settings.set(BUNDLED, false);
        settings.set(LEARN, false);
        settings.set(RECORD, true);
        tab("Mage Reputation:");
        menu();
        hear(RescuePatterns.RECRUITER);
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(HUD, true);
        assertTrue(values.get(CARD).isPresent());
        hear(RescuePatterns.START);
        var saved = events("learned");
        for (int i = 0; i < 4; i++) walk(i);
        hear(RescuePatterns.CAUGHT);
        for (int i = 0; i < 5; i++) walk(i);
        chat("You completed your Rescue quest! Visit the Town Board to claim the rewards.");
        assertEquals("record", saved.getFirst().get("how"));
        assertEquals(5L, saved.getFirst().get("stops"));
        assertFalse(settings.get(RECORD));
        menu();
        hear(RescuePatterns.RECRUITER);
        hear(RescuePatterns.START);
        settings.set(COLOR, "80445566");
        settings.set(AHEAD, 1L);
        assertEquals(0x80445566, assertInstanceOf(Shape.Outline.class, shapes().getFirst()).argb());
        assertEquals(0x40445566, assertInstanceOf(Shape.Outline.class, shapes().get(1)).argb());
        settings.set(ROUTE, false);
        assertTrue(shapes().isEmpty());
        settings.set(ROUTE, true);
        assertFalse(shapes().isEmpty());
        settings.set(FORGET, "all");
        assertTrue(shapes().isEmpty());
        assertEquals("none", values.get(SOURCE).orElseThrow());
        hear(RescuePatterns.LEFT);
        int before = reads;
        game.ticks(30);
        assertEquals(before, reads);
    }

    @Test void failuresAndWorldReset() {
        var failures = events("failed");
        hear(RescuePatterns.START);
        clear();
        for (var fail : List.of(RescuePatterns.AFRAID, RescuePatterns.TIMEOUT, RescuePatterns.LEFT)) {
            hear(RescuePatterns.RECRUITER);
            assertTrue(shapes().isEmpty());
            assertEquals("", values.get(CARD).orElseThrow().faction());
            hear(RescuePatterns.START);
            hear(fail);
            clear();
        }
        assertEquals(List.of("afraid", "timeout", "left"), failures.stream().map(m -> m.get("reason")).toList());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"))));
        hear(RescuePatterns.RECRUITER);
        assertTrue(values.get(ACTIVE).orElseThrow());
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "crimson_isle", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("01/02/27 M24B"))));
        clear();
        assertEquals(3, failures.size());
    }

    @Test void theRouteUnderWayOutlivesTheNewDay() {
        chat("Profile ID: 11111111-1111-1111-1111-111111111111");
        tab("Mage Reputation:");
        menu();
        now = now.plusSeconds(86390);
        hear(RescuePatterns.RECRUITER);
        hear(RescuePatterns.START);
        long stops = values.get(STOPS).orElseThrow();
        now = now.plusSeconds(20);
        game.ticks(10);
        assertEquals("C", values.get(TIER).orElseThrow());
        assertEquals(stops, values.get(STOPS).orElseThrow());
        assertFalse(shapes().isEmpty());
        var done = events("done");
        chat("You completed your rescue quest! Visit the Town Board to claim the rewards.");
        assertEquals("C", done.getFirst().get("tier"));
        hear(RescuePatterns.RECRUITER);
        assertTrue(values.get(TIER).isEmpty(), "today's tier is not known yet");
    }

    @Test void profilesAndDay() {
        chat("You are playing on profile: Apple");
        chat("Profile ID: 11111111-1111-1111-1111-111111111111");
        tab("Mage Reputation:");
        menu();
        assertTrue(settings.get(PROFILES).contains("=mage;C;0"));
        visit("hub");
        visit("crimson_isle");
        chat("You are playing on profile: Apple");
        chat("Profile ID: 11111111-1111-1111-1111-111111111111");
        hear(RescuePatterns.RECRUITER);
        assertEquals("C", values.get(TIER).orElseThrow());
        now = now.plusSeconds(86400);
        game.ticks(10);
        assertTrue(values.get(TIER).isEmpty());
        assertEquals("mage", values.get(FACTION).orElseThrow());
        chat("You are playing on profile: Banana");
        chat("Profile ID: 22222222-2222-2222-2222-222222222222");
        clear();
        hear(RescuePatterns.RECRUITER);
        assertTrue(values.get(FACTION).isEmpty());
    }
}
