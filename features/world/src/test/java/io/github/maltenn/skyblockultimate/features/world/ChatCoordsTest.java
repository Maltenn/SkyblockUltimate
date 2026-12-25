package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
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

class ChatCoordsTest {
    private ReplayHarness harness;
    private Settings settings;
    private Values values;
    private long now;
    private Vec3 feet = new Vec3(12.5, 70.5, 55.5);
    private final List<Map<String, Object>> added = new ArrayList<>();
    private final List<Map<String, Object>> reached = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = harness.kernel().settings();
        values = harness.kernel().services().get(Values.class);
        Triggers triggers = harness.kernel().services().get(Triggers.class);
        triggers.listen(ChatCoords.ADDED, added::add);
        triggers.listen(ChatCoords.REACHED, reached::add);
        harness.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
    }

    @AfterEach
    void noErrors() {
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private void island(String name) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, name, null));
    }

    private void chat(String line) {
        harness.accept(new Facts.Chat(GameText.of(line), false));
    }

    private List<Shape> shapes() {
        return harness.services().worldShapes().shapes();
    }

    private void emptyHub() {
        assertTrue(shapes().isEmpty());
        assertTrue(harness.services().waypoints().on("hub").isEmpty());
        assertEquals(0L, values.get(ChatCoords.COUNT).orElseThrow());
        assertTrue(values.get(ChatCoords.NEWEST).isEmpty());
        assertTrue(values.get(ChatCoords.DISTANCE).isEmpty());
    }

    @Test
    void partyCreatesLocalShapesAndMergeReplacesTheTemporary() {
        chat("Party > [MVP+] Alice: boss here 12 70 -30");
        int color = Channel.PARTY.color;
        Waypoint w = new Waypoint("Alice: boss here", 12, 70, -30, color);
        assertEquals(List.of(w), harness.services().waypoints().on("hub"));
        assertTrue(harness.services().waypoints().savedOn("hub").isEmpty());
        Shape outline = new Shape.Outline(Box.block(12, 70, -30), color, false, true);
        Shape label = new Shape.Label(w.center().add(0, 1.5, 0), w.name(), color, true, true);
        assertEquals(List.of(outline, new Shape.Beam(w.center(), color), label), shapes());
        assertTrue(harness.services().worldShapes().tagged().stream().anyMatch(group -> "shared".equals(group.category())));
        settings.set(ChatCoords.BEAM, false);
        assertEquals(List.of(outline, label), shapes());
        assertEquals(1L, values.get(ChatCoords.COUNT).orElseThrow());
        assertEquals(w.name(), values.get(ChatCoords.NEWEST).orElseThrow());
        assertEquals(85.0, values.get(ChatCoords.DISTANCE).orElseThrow());
        assertEquals(List.of(Map.of("sender", "Alice", "channel", "party", "x", 12, "y", 70, "z", -30,
                "note", "boss here", "distance", 85.0, "merged", false)), added);
        chat("From Bob: 13 70 -30");
        assertEquals(true, added.getLast().get("merged"));
        assertEquals("private", added.getLast().get("channel"));
        assertEquals(List.of("Alice + Bob: boss here"),
                harness.services().waypoints().on("hub").stream().map(Waypoint::name).toList());
        feet = w.center();
        now = 3000;
        harness.ticks(10);
        assertEquals(List.of(Map.of("sender", "Alice", "x", 12, "y", 70, "z", -30)), reached);
        emptyHub();
    }

    @Test
    void trustAndPublicSubscriptionChangeImmediately() {
        String guild = "Guild > [VIP] Alice [Rank]: 12 70 -30";
        String hub = "[287] ♲ [MVP+] Bob: 32 70 -30";
        chat(guild);
        chat(hub);
        chat("Officer > Dan: 12 70 -30");
        settings.set(ChatCoords.IGNORE, " Eve, carOL ");
        chat("Co-op > Carol: 12 70 -30");
        emptyHub();
        settings.set(ChatCoords.GUILD, true);
        chat(guild);
        assertEquals("guild", added.getFirst().get("channel"));
        settings.set(ChatCoords.PUBLIC, true);
        chat(hub);
        assertEquals("public", added.getLast().get("channel"));
        settings.set(ChatCoords.PUBLIC, false);
        chat(hub);
        assertEquals(2, added.size());
        assertEquals(85.0, values.get(ChatCoords.DISTANCE).orElseThrow());
        settings.set(ChatCoords.MAX_MARKERS, 1L);
        assertEquals("Bob", harness.services().waypoints().on("hub").getFirst().name());
        assertEquals(1L, values.get(ChatCoords.COUNT).orElseThrow());
    }

    @Test
    void theMarkerOfADeadSharedMobGoes() {
        chat("Party > Alice: 12 70 -30 Minos Inquisitor");
        chat("Party > Bob: 42 70 -30");
        java.util.function.Consumer<String> cleared = reason -> harness.services().triggers().fire(DianaShare.CLEARED,
                Map.of("kind", "minos_inquisitor", "sender", "Alice", "reason", reason));
        cleared.accept("expired");
        assertEquals(2, harness.services().waypoints().on("hub").size());
        cleared.accept("dead");
        assertEquals(List.of("Bob"), harness.services().waypoints().on("hub").stream().map(Waypoint::name).toList());
    }

    @Test
    void skipsMiningAndOtherWaypoints() {
        island("crystal_hollows");
        chat("Party > Alice: x: 734, y: 64, z: 712 Jungle Temple");
        assertTrue(harness.services().waypoints().on("crystal_hollows").isEmpty());
        island("hub");
        var store = harness.services().waypoints();
        store.temporary("hub", new Waypoint("Compass", 12, 70, -30, 1));
        store.put("hub", new Waypoint("Bank", 42, 70, -30, 2));
        chat("Party > Alice: 12 70 -32");
        chat("Party > Bob: 42 70 -30");
        assertTrue(added.isEmpty());
        assertEquals(2, store.on("hub").size());
    }

    @Test
    void islandTravelFadeExpiryAndTimerRestart() {
        settings.set(ChatCoords.SECONDS, 15L);
        feet = null;
        chat("Co-op > Alice: 12 70 -30");
        assertEquals(-1.0, added.getFirst().get("distance"));
        assertTrue(values.get(ChatCoords.DISTANCE).isEmpty());
        island("garden");
        assertTrue(shapes().isEmpty());
        assertEquals(1L, values.get(ChatCoords.COUNT).orElseThrow());
        assertTrue(values.get(ChatCoords.NEWEST).isEmpty());
        island("hub");
        now = 10000;
        harness.ticks(10);
        assertEquals(159, ((Shape.Outline) shapes().getFirst()).argb() >>> 24);
        now = 15000;
        harness.ticks(10);
        emptyHub();
        chat("Party > Alice: 12 70 -30");
        now += 15000;
        harness.ticks(10);
        emptyHub();
        assertTrue(reached.isEmpty());
    }

    @Test
    void feedbackIsLocalAndOptIn() {
        Id line = Id.of("sbu.alert.line");
        chat("Party > Alice: 12 70 -30");
        assertTrue(values.get(line).isEmpty());
        assertTrue(harness.alerts().isEmpty());
        settings.set(ChatCoords.NOTIFY, true);
        settings.set(ChatCoords.SOUND, true);
        chat("Party > Alice: 12 70 -30");
        assertEquals("Marker from Alice, 85 m", values.get(line).orElseThrow());
        assertEquals(List.of("sound PING"), harness.alerts());
        feet = null;
        chat("From Bob: 20 70 -30");
        assertEquals("Marker from Bob", values.get(line).orElseThrow());
    }

    @Test
    void disablingClosesAllRegistrations() {
        settings.set(ChatCoords.PUBLIC, true);
        chat("Party > Alice: 12 70 -30");
        island("garden");
        chat("[15] Bob: 32 70 -30");
        assertEquals(2L, values.get(ChatCoords.COUNT).orElseThrow());
        settings.set(Setting.toggle("world.chat_coords.enabled", true), false);
        harness.kernel().features().refresh();
        chat("[15] Bob: 32 70 -30");
        harness.ticks(10);
        assertTrue(shapes().isEmpty());
        assertTrue(harness.services().waypoints().on("hub").isEmpty());
        assertTrue(harness.services().waypoints().on("garden").isEmpty());
        assertTrue(values.get(ChatCoords.COUNT).isEmpty());
        assertEquals(2, added.size());
    }

    @Test
    void markersReappearAfterAWarp() {
        chat("Party > [MVP+] Alice: boss here 12 70 -30");
        now += 10_000;
        harness.warp("mini2B", "dynamic", "Apple", "00000000-0000-0000-0000-000000000001");
        assertTrue(shapes().isEmpty());
        assertEquals(1L, values.get(ChatCoords.COUNT).orElseThrow());
        harness.warp("mini3C", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(1, harness.services().waypoints().on("hub").size());
        assertTrue(!shapes().isEmpty());
        settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("world.chat_coords.enabled", true), false);
        harness.kernel().features().refresh();
        settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("world.chat_coords.enabled", true), true);
        harness.kernel().features().refresh();
        emptyHub();
    }
}
