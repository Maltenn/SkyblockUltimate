package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class TrevorTest {
    private static final String START = "[NPC] Trevor: You can find your ELUSIVE animal near the Mushroom Gorge.";
    private static final String PREFIX = "combat.trevor_";
    private final List<String> lines = new ArrayList<>();
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();
    private Instant now = Instant.parse("2026-12-22T12:00:00Z");
    private boolean blind;
    private Vec3 feet = new Vec3(0, 60, 0);
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().stream().findFirst().orElseThrow();
        var only = module.features().stream().filter(f -> f.id().equals(Id.of("combat.trevor"))).toList();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(), only)).showNotices();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public boolean blinded() { return blind; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(Trevor.SEEN_LINE, true);
        game.services().triggers().listenAll((id, data) -> {
            if (id.value().startsWith(PREFIX)) {
                events.add(id.value().substring(PREFIX.length()));
                fields.add(data);
            }
        });
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(text -> lines.add(text.toString())));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "farming_1");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void sidebar(String... rows) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(rows).map(GameText::of).toList()));
    }

    private void tab(String... rows) {
        game.kernel().events().post(new TabWidgetChanged("Trapper",
                Optional.of(new TabWidget("Trapper", "Trapper:", List.of(rows), true))));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private Object value(String suffix) {
        return values.get(Id.of(PREFIX + suffix)).orElse(null);
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private Mob mob(int id, String name) {
        Vec3 at = feet.add(id, 0, 0);
        return new Mob(id, name, OptionalInt.of(1), OptionalLong.empty(), OptionalLong.empty(), false,
                Optional.empty(), false, List.of(), at, Optional.of(Box.around(at, 1, 2)));
    }

    private void scan(Mob... mobs) {
        game.kernel().events().post(new MobsUpdated(List.of(mobs)));
    }

    @Test
    void startTrackRewardAndReadyOnce() {
        settings.set(Trevor.BUNDLED, false);
        assertFalse(game.session().mobs().wanted());
        assertNull(value("card"));
        chat(START);
        assertTrue(game.session().mobs().wanted());
        assertEquals(true, value("active"));
        assertEquals("Elusive", value("rarity"));
        assertEquals("Mushroom Gorge", value("zone"));
        assertNotNull(value("card"));
        assertTrue(shapes().isEmpty());
        var cow = mob(1, "Undetected Cow");
        var horse = mob(12, "Elusive Horse");
        scan(cow);
        assertTrue(shapes().isEmpty());
        scan(cow, horse);
        assertEquals("Horse", value("animal"));
        assertEquals(12L, value("distance"));
        assertEquals(2, shapes().size());
        assertEquals(new Shape.Outline(horse.box().orElseThrow(), 0xFFC8915A, false, false), shapes().getFirst());
        assertFalse(((Shape.Label) shapes().getLast()).throughWalls());
        var pig = mob(3, "Elusive Pig");
        scan(pig, horse);
        assertEquals("Horse", value("animal"));
        scan(pig);
        assertTrue(shapes().isEmpty());
        scan(pig);
        assertNull(value("animal"));
        scan(pig);
        assertEquals("Pig", value("animal"));
        assertEquals(List.of("Elusive Horse in sight"), lines);
        assertEquals(List.of("start", "seen"), events);
        assertEquals(12L, fields.getLast().get("distance"));
        now = now.plusSeconds(8);
        chat("Killing the animal rewarded you 3 pelts.");
        chat("Return to the Trapper soon to get a new animal to hunt!");
        assertEquals("killed", fields.getLast().get("how"));
        assertEquals(3L, value("session_pelts"));
        assertNull(value("pelts_per_hour"));
        assertEquals(12L, value("ready_in"));
        assertFalse(game.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
        assertNull(value("card"));
        now = now.plusSeconds(12);
        game.ticks(60);
        assertNull(value("ready_in"));
        assertEquals(List.of("start", "seen", "end", "ready"), events);
        assertEquals(List.of("Elusive Horse in sight", "Trevor is ready"), lines);
    }

    private Vec3 beam() {
        return shapes().stream().filter(Shape.Beam.class::isInstance).map(s -> ((Shape.Beam) s).base())
                .findFirst().orElse(null);
    }

    @Test
    void readyMadeZonePointsFromTheFirstHunt() {
        game.ticks(41);
        assertTrue(shapes().isEmpty(), "Nothing before a hunt");
        chat(START);
        assertEquals(new Vec3(289.5, 56, -490.5), beam());
        location("mini2B", "hub");
        assertTrue(shapes().isEmpty());
        location("mini3C", "farming_1");
        game.ticks(41);
        assertTrue(shapes().isEmpty(), "A warp ends the pointer");
        sidebar("12/22/26 mini3C", "⏣ Oasis");
        chat(START);
        assertNotNull(beam());
        sidebar("12/22/26 mini3C", "⏣ Mushroom Gorge");
        assertNull(beam());
        assertEquals(true, value("in_zone"));
        feet = new Vec3(300, 70, -480);
        game.ticks(41);
        sidebar("12/22/26 mini3C", "⏣ Oasis");
        assertEquals(feet, beam(), "The player's own reading wins");
        assertTrue(lines.isEmpty());
    }

    @Test
    void learnThenNavigateAndForget() {
        sidebar("12/22/26 mini1A", "⏣ Mushroom Gorge", "Pelts: 1,711");
        game.ticks(41);
        assertEquals(1711L, value("pelts"));
        assertNull(value("session_pelts"));
        assertTrue(settings.get(Trevor.ZONES).contains("Mushroom Gorge="));
        sidebar("12/22/26 mini1A", "⏣ Oasis");
        feet = feet.add(84, 0, 0);
        chat(START);
        assertEquals(84L, value("distance"));
        assertTrue(shapes().stream().anyMatch(Shape.Beam.class::isInstance));
        settings.set(Trevor.ZONE, false);
        assertTrue(shapes().isEmpty());
        settings.set(Trevor.ZONE, true);
        sidebar("12/22/26 mini1A", "⏣ Mushroom Gorge");
        assertTrue(shapes().isEmpty());
        assertEquals(true, value("in_zone"));
        settings.set(Trevor.FORGET, "all");
        assertEquals("", settings.get(Trevor.ZONES));
        assertEquals("off", settings.get(Trevor.FORGET));
    }

    @Test
    void blindnessHidesFarAnimals() {
        settings.set(Trevor.BUNDLED, false);
        blind = true;
        chat(START);
        scan(mob(12, "Elusive Horse"));
        assertNull(value("animal"));
        assertTrue(shapes().isEmpty());
        assertTrue(lines.isEmpty());
        scan(mob(4, "Elusive Pig"));
        assertEquals("Pig", value("animal"));
        blind = false;
        scan(mob(12, "Elusive Horse"));
        scan(mob(12, "Elusive Horse"));
        scan(mob(12, "Elusive Horse"));
        assertEquals("Horse", value("animal"));
    }

    private void trevor(double x) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(
                new Facts.SeenEntity(7, Facts.SeenEntity.BODY, "minecraft:player", x, 104, -543, .6, 1.8, "npc", 9L))));
    }

    private Shape.Label post() {
        return shapes().stream().filter(Shape.Label.class::isInstance).map(Shape.Label.class::cast)
                .reduce((a, b) -> b).orElse(null);
    }

    @Test
    void trevorShowsWhatHeOffers() {
        game.ticks(20);
        assertFalse(game.session().mobs().wanted());
        feet = TrevorPost.PLACE.add(5, 0, 0);
        game.ticks(20);
        assertTrue(game.session().mobs().wanted());
        trevor(281.5);
        assertEquals("Ready", post().text());
        assertEquals(TrevorPost.READY, post().argb());
        assertFalse(post().throughWalls());
        trevor(290);
        assertNull(post());
        chat(START);
        trevor(281.5);
        assertEquals("Hunt running", post().text());
        now = now.plusSeconds(8);
        chat("Killing the animal rewarded you 3 pelts.");
        trevor(281.5);
        assertEquals("Ready in 12s", post().text());
        location("mini2B", "hub");
        assertNull(post());
        assertFalse(game.session().mobs().wanted());
        location("mini3C", "farming_1");
        now = now.plusSeconds(4);
        game.ticks(20);
        trevor(281.5);
        assertEquals("Ready in 8s", post().text());
        now = now.plusSeconds(8);
        game.ticks(20);
        assertEquals("Ready", post().text());
        settings.set(Trevor.NPC, false);
        assertNull(post());
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void solveAndDisable() {
        settings.set(Trevor.BUNDLED, false);
        chat(START);
        chat("The target is around 40 blocks above, at a 45 degrees angle!");
        assertEquals(100L, value("height"));
        assertEquals(48, shapes().size());
        feet = new Vec3(30, 115, 0);
        chat("The target is around 15 blocks below, at a 30 degrees angle!");
        assertEquals(48, shapes().stream().filter(Shape.Line.class::isInstance).count());
        assertTrue(shapes().stream().anyMatch(Shape.Beam.class::isInstance));
        settings.set(Trevor.RINGS, false);
        assertEquals(2, shapes().size());
        settings.set(Trevor.HUD, false);
        assertNull(value("card"));
        settings.set(Setting.toggle("combat.trevor.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.published().stream().noneMatch(id -> id.value().startsWith(PREFIX)));
    }

    @Test
    void timedOutAndMissingTabEndSilently() {
        chat(START);
        sidebar("12/22/26 m1A", "Pelts: 160");
        tab("Time Left: 1m", "Oasis");
        tab("Oasis");
        now = now.plusSeconds(10);
        game.ticks(10);
        assertEquals("gone", fields.getLast().get("how"));
        assertFalse(game.session().mobs().wanted());
        location("mini2B", "hub");
        now = now.plusSeconds(20);
        game.ticks(41);
        assertTrue(lines.isEmpty());
        location("mini3C", "farming_1");
        chat(START);
        chat("You ran out of time and the animal disappeared!");
        assertEquals("timeout", fields.getLast().get("how"));
        assertNull(value("card"));
    }

    @Test
    void measuredPeltsAndQuietSettings() {
        settings.set(Trevor.SEEN_LINE, false);
        settings.set(Trevor.READY_LINE, false);
        chat(START);
        scan(mob(1, "Elusive Chicken"));
        now = now.plusSeconds(8);
        chat("Your mob died randomly, you are rewarded 3 pelts.");
        now = now.plusSeconds(13);
        game.ticks(21);
        assertEquals("ready", events.getLast());
        assertTrue(lines.isEmpty());
        chat(START);
        assertTrue((Long) value("pelts_per_hour") > 0);
        assertEquals(3, values.get(Trevor.CARD).orElseThrow().pelts());
        chat("Return to the Trapper soon to get a new animal to hunt!");
        assertEquals("returned", fields.getLast().get("how"));
    }

    @Test
    void travelAndSilentRecovery() {
        chat(START);
        chat("The target is around 40 blocks above, at a 45 degrees angle!");
        location("mini2B", "hub");
        chat(START);
        assertNull(value("card"));
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
        location("mini3C", "farming_1");
        sidebar("12/22/26 m3C");
        tab("Time Left: 3m 12s", "Location: Mushroom Gorge");
        assertNotNull(value("card"));
        assertEquals(192L, value("time_left"));
        assertEquals("Mushroom Gorge", value("zone"));
        assertNull(value("rarity"));
        location("mini4D", "farming_1");
        sidebar("12/22/26 m4D");
        assertNull(value("card"));
        sidebar("Tracker Mob Location:", "Oasis");
        assertEquals("Oasis", value("zone"));
        assertEquals(List.of("start"), events);
        assertTrue(lines.isEmpty());
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("combat.trevor"));
        assertEquals(1, tracker.session("hunts"));
        chat("Your mob died randomly, you are rewarded 3 pelts.");
        assertEquals("died", fields.getLast().get("how"));
        assertNull(value("ready_in"));
        now = now.plusSeconds(30);
        game.ticks(41);
        assertTrue(lines.isEmpty());
    }
}
