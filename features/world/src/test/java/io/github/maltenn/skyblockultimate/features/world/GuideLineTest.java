package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.GuideLine.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class GuideLineTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private long now;
    private Vec3 feet = new Vec3(.5, 70.5, .5);
    private final List<String> chat = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private final List<Alerts.Sound> sounds = new ArrayList<>();
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> payloads = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        settings = game.kernel().settings();
        settings.set(GuideLine.NOTIFY, true);
        values = game.kernel().services().get(Values.class);
        triggers = game.services().triggers();
        for (var id : List.of(SET, REACHED, CLEARED)) {
            triggers.listen(id, data -> {
                events.add(id == SET ? "set" : id == REACHED ? "reached" : (String) data.get("reason"));
                payloads.add(data);
            });
        }
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.services().setOutput(new ClientOutput() {
            @Override public void chat(String text) { chat.add(text); }
            @Override public void sound(Alerts.Sound sound) { sounds.add(sound); }
        });
        values.observe(ValueKey.of("sbu.alert.line", String.class), text -> text.ifPresent(lines::add));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
    }

    @AfterEach
    void clean() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void command(String text) {
        triggers.fire(COMMAND, Map.of("text", text));
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private Shape.Guide line() {
        return shapes().stream().filter(Shape.Guide.class::isInstance).map(Shape.Guide.class::cast).findFirst().orElseThrow();
    }

    private void move(double x) {
        feet = new Vec3(x + .5, 70.5, .5);
        now += 500;
        game.ticks(10);
    }

    private void empty() {
        assertTrue(shapes().isEmpty());
        for (var key : List.of(TARGET, NAME, DISTANCE, BEARING, ETA)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void guidedArrivalOverridesKeepLine() {
        settings.set(CLEAR, false);
        settings.set(SOUND, true);
        triggers.fire(GUIDE, Map.of("x", 50, "y", 70, "z", 0, "name", "A very long destination name", "quiet", true));
        assertEquals("area", payloads.getFirst().get("source"));
        assertEquals(24, values.get(NAME).orElseThrow().length());
        assertTrue(chat.isEmpty());
        triggers.fire(GUIDE, Map.of("x", 90, "y", 70, "z", 0, "name", "Farm", "quiet", false));
        assertEquals(List.of("[SBU] Line to Farm · 90 m"), chat);
        triggers.fire(GUIDED_ARRIVAL, Map.of());
        assertEquals(List.of("set", "replaced", "set", "reached", "arrived"), events);
        assertEquals(List.of("Arrived · Farm"), lines);
        assertEquals(List.of(Alerts.Sound.PING), sounds);
        empty();
    }

    @Test
    void walk() {
        assertFalse(values.get(ACTIVE).orElseThrow());
        int pending = game.kernel().scheduler().pending();
        command("20 70 0 vein");
        assertEquals(pending + 1, game.kernel().scheduler().pending());
        assertTrue(values.get(ACTIVE).orElseThrow());
        assertEquals("20 70 0", values.get(TARGET).orElseThrow());
        assertEquals("vein", values.get(NAME).orElseThrow());
        assertEquals("E", values.get(BEARING).orElseThrow());
        assertEquals(20L, values.get(DISTANCE).orElseThrow());
        assertTrue(values.get(ETA).isEmpty());
        assertEquals(Map.of("x", 20, "y", 70, "z", 0, "has_y", true, "name", "vein",
                "distance", 20L, "source", "command"), payloads.getFirst());
        assertEquals("[SBU] Line to vein · 20 m", chat.getLast());
        var before = shapes();
        game.ticks(5);
        assertSame(before, shapes());
        feet = feet.add(.01, 0, 0);
        game.ticks(1);
        assertSame(before, shapes());
        move(2);
        assertEquals(18L, values.get(DISTANCE).orElseThrow());
        assertEquals(5L, values.get(ETA).orElseThrow());
        assertSame(before, shapes());
        assertEquals(4, line().start(feet).x());
        settings.set(SOUND, true);
        move(17);
        move(20);
        empty();
        assertFalse(values.get(ACTIVE).orElseThrow());
        assertEquals(List.of("set", "reached", "arrived"), events);
        assertEquals(Map.of("x", 20, "y", 70, "z", 0, "name", "vein", "seconds", 1L), payloads.get(1));
        assertTrue(lines.contains("Arrived · vein"));
        assertEquals(List.of(Alerts.Sound.PING), sounds);
    }

    @Test
    void columnAndRearm() {
        settings.set(WalkedGround.MAPPED, false);
        settings.set(CLEAR, false);
        settings.set(NOTIFY, false);
        command("20 0");
        assertEquals(false, payloads.getFirst().get("has_y"));
        assertEquals(-1, payloads.getFirst().get("y"));
        assertEquals("20 0", values.get(TARGET).orElseThrow());
        feet = feet.add(0, 50, 0);
        game.ticks(1);
        assertEquals(121.5, line().end(feet).y());
        assertEquals(20L, values.get(DISTANCE).orElseThrow());
        move(17);
        move(15);
        move(20);
        move(14);
        move(19);
        assertEquals(List.of("set", "reached", "reached"), events);
        assertTrue(lines.isEmpty());
        assertFalse(shapes().isEmpty());
        settings.set(CLEAR, true);
        empty();
        assertEquals("arrived", events.getLast());
    }

    @Test
    void repliesReplacementAndIsland() {
        command("");
        assertEquals("[SBU] No line yet. Try /sbu line 100 70 -50 or /sbu line and a waypoint's name", chat.getLast());
        command("off");
        assertEquals("[SBU] No line to end", chat.getLast());
        command("0 70 0");
        assertEquals("[SBU] Already there", chat.getLast());
        empty();
        command("40 0");
        command("20 0");
        command("");
        assertEquals("[SBU] Line to 20 0 · 20 m", chat.getLast());
        command("off");
        assertEquals("[SBU] Line ended", chat.getLast());
        command("20 0");
        int replies = chat.size();
        island("dynamic");
        empty();
        assertEquals(replies, chat.size());
        assertEquals(List.of("set", "replaced", "set", "command", "set", "island"), events);
        command("20 0");
        island("mining_3");
        empty();
        command("20 0");
        game.accept(new Facts.Location("mini1B", "LOBBY", null, null, null));
        empty();
        assertEquals("island", events.getLast());
    }

    /** Who waits for this line does not begin and stop again while one replaces another. */
    @Test
    void replacingKeepsTheLineActive() {
        var seen = new ArrayList<Boolean>();
        values.observe(ACTIVE, next -> seen.add(next.orElse(null)));
        command("40 0");
        command("20 0");
        assertEquals(List.of(true), seen);
        // Already there: the old line is gone and no new one came.
        command("0 0");
        assertEquals(List.of(true, false), seen);
        empty();
    }

    /** Whoever hears of the arrival can lead on, and the new line is not cleared for the old one. */
    @Test
    void anArrivalCanLeadOn() {
        triggers.listen(REACHED, data -> {
            if (data.get("x").equals(20)) command("60 70 0 next");
        });
        command("20 70 0");
        move(20);
        assertEquals("next", values.get(NAME).orElseThrow());
        assertTrue(values.get(ACTIVE).orElseThrow());
        move(60);
        empty();
    }

    @Test
    void settingsGapAndDisable() {
        var enabled = Setting.toggle("world.guide_line.enabled", true);
        command("10 0");
        settings.set(BEAM, false);
        settings.set(WALLS, false);
        settings.set(COLOR, "#112233");
        assertEquals(2, shapes().size());
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "shared".equals(group.category())));
        assertFalse(line().throughWalls());
        assertEquals(0xff112233, line().argb());
        settings.set(COLOR, "oops");
        assertEquals(0xff7aa2f7, line().argb());
        feet = null;
        game.ticks(15);
        assertTrue(values.get(ACTIVE).orElseThrow());
        move(2);
        assertTrue(values.get(ETA).isEmpty());
        settings.set(RADIUS, 8L);
        empty();
        // The preceding arrival notification has its own expiry task.
        int pending = game.kernel().scheduler().pending();
        command("30 0");
        assertEquals(pending + 1, game.kernel().scheduler().pending());
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertEquals("off", events.getLast());
        empty();
        assertTrue(values.get(ACTIVE).isEmpty());
        assertEquals(pending, game.kernel().scheduler().pending());
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertFalse(values.get(ACTIVE).orElseThrow());
        empty();
    }

    @Test
    void independentSavedRouteAndShares() {
        var store = game.services().waypoints();
        for (int i = 1; i <= 4; i++) store.put("hub", new Waypoint("gem " + i, i * 10, 70, 0, -1));
        command("GEM 2");
        assertEquals("waypoint", payloads.getFirst().get("source"));
        assertEquals("gem 2", values.get(NAME).orElseThrow());
        assertEquals(1L, values.get(OrderedRoute.ROUTES).orElseThrow());
        command("off");
        assertFalse(shapes().isEmpty());
        game.accept(new Facts.Chat(GameText.of("Party > [MVP+] Alice: boss here 12 70 -30"), false));
        assertFalse(values.get(ACTIVE).orElseThrow());
        settings.set(FOLLOW, true);
        game.accept(new Facts.Chat(GameText.of("Party > Bob: 12 70 -60"), false));
        assertEquals("Bob", values.get(NAME).orElseThrow());
        assertEquals("chat", payloads.getLast().get("source"));
        command("90 0");
        game.accept(new Facts.Chat(GameText.of("Party > Alice: 12 70 -90"), false));
        assertEquals("90 0", values.get(TARGET).orElseThrow());
        assertTrue(values.get(NAME).isEmpty());
        assertEquals(2L, values.get(ChatCoords.COUNT).orElseThrow());
        assertEquals(2L, values.get(CoordShare.INCOMING).orElseThrow()); // newest per sender
        assertEquals(4, store.savedOn("hub").size());
        assertEquals(6, store.on("hub").size());
    }
}
