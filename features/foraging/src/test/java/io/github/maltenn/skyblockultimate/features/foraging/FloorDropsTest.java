package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.FloorDrops.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class FloorDropsTest {
    private ReplayHarness game;
    private Values values;
    private Vec3 feet = new Vec3(.5, 64.5, .5);
    private long now;
    private boolean available = true;
    private int watches;
    private final Set<Integer> strung = new TreeSet<>();
    private final List<Map<String, Object>> seen = new ArrayList<>();
    private final List<Map<String, Object>> found = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("foraging.floor_drops"))).toList())).toList();
        var feature = modules.getFirst().features().getFirst();
        assertEquals(RulesRating.SAFE, feature.rating());
        assertTrue(feature.enabledByDefault());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(FloorDrops.MARK, "name");
        game.services().setParticles(new Particles() {
            public boolean available() { return available; }
            public Subscription watch(Set<String> types) {
                assertEquals(Set.of("minecraft:happy_villager"), types);
                watches++;
                return () -> watches--;
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return feet != null; }
            public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
            public Optional<Look> look() { return Optional.empty(); }
        });
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("foraging.floor_drop_seen"), seen::add);
        game.services().triggers().listen(Id.of("foraging.floor_drop_found"), found::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    /** A sparkle with the three strings of a Floor Drop in it. */
    private void spark(int x) {
        sparkle(x);
        strung.add(x);
        read();
    }

    private void read() {
        var rows = new ArrayList<Facts.SeenEntity>();
        for (int x : strung) {
            for (int i = 0; i < 3; i++) {
                rows.add(new Facts.SeenEntity(x * 10 + i, Facts.SeenEntity.ITEM_DISPLAY, "minecraft:string",
                        x + .3 * i, 64.2, .5, 0, 0));
            }
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private void sparkle(int x) {
        game.kernel().events().post(new ParticleSeen("minecraft:happy_villager", new Vec3(x + .3, 65.2, .3), now));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test void onlyDepthTestedBoxAndDistanceLabel() {
        island("safari");
        assertTrue(values.get(AVAILABLE).orElseThrow());
        game.kernel().events().post(new ParticleSeen("minecraft:happy_villager_extra", feet, now));
        assertTrue(seen.isEmpty());
        feet = new Vec3(.2, 64.5, .5);
        spark(3);
        assertEquals(List.of(new Shape.Outline(Box.block(3, 64, 0).grow(.002), 0x55FFB454, true, false),
                new Shape.Label(new Vec3(3.5, 65.5, .5), "Floor Drop", 0xFFFFB454, false, true)), shapes());
        assertEquals(1L, values.get(NEARBY).orElseThrow());
        assertEquals(3.3, values.get(DISTANCE).orElseThrow());
        spark(3);
        assertEquals(List.of(Map.of("x", 3L, "y", 64L, "z", 0L, "distance", 3.3)), seen);
    }

    @Test void sparklesWithoutStringsStayUnmarked() {
        island("safari");
        assertTrue(game.session().mobs().watchedShown().isEmpty());
        sparkle(3);
        assertEquals(Set.of("minecraft:string"), game.session().mobs().watchedShown());
        read();
        assertTrue(shapes().isEmpty());
        assertTrue(seen.isEmpty());
        spark(3);
        assertEquals(2, shapes().size());
        assertEquals(1, seen.size());
        // No more sparkles, but the drop still lies there.
        now = 60_000;
        read();
        game.ticks(10);
        assertEquals(2, shapes().size());
        strung.clear();
        read();
        assertTrue(shapes().isEmpty());
        assertTrue(game.session().mobs().watchedShown().isEmpty());
        assertFalse(game.session().mobs().wanted());
        game.kernel().settings().set(CONFIRM, false);
        sparkle(5);
        assertEquals(2, shapes().size());
        assertTrue(game.session().mobs().watchedShown().isEmpty());
    }

    @Test void sparklesAloneWithoutTheDisplayReader() {
        island("safari");
        game.session().mobs().shownItemsAvailable(false);
        sparkle(3);
        assertEquals(2, shapes().size());
        assertEquals(1, seen.size());
    }

    @Test void islandScopeAndCleanup() {
        for (String mode : List.of("galatea", "foraging_2", "foraging_3", "torrhus_canyon", "safari")) {
            island(mode);
            assertEquals(1, watches);
            assertTrue(shapes().isEmpty());
            spark(2);
            assertEquals(2, shapes().size());
        }
        island("hub");
        assertEquals(0, watches);
        spark(2);
        assertTrue(shapes().isEmpty());
    }

    @Test void walkingIntoRangeAndChangingRange() {
        island("foraging_2");
        spark(33);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEARBY).isEmpty());
        feet = feet.add(1, 0, 0);
        game.ticks(10);
        assertEquals(2, shapes().size());
        game.kernel().settings().set(RANGE, 31L);
        assertTrue(shapes().isEmpty());
    }

    @Test void missingFeetKeepsSpotWithoutDistance() {
        island("safari");
        feet = null;
        spark(1);
        assertEquals(List.of(Map.of("x", 1L, "y", 64L, "z", 0L)), seen);
        assertTrue(shapes().isEmpty());
        feet = new Vec3(1.5, 64.5, .5);
        game.ticks(10);
        assertEquals(0.0, values.get(DISTANCE).orElseThrow());
    }

    @Test void expiryClearsValuesAndStopsTimer() {
        island("safari");
        int idle = game.kernel().scheduler().pending();
        spark(0);
        assertEquals(idle + 1, game.kernel().scheduler().pending());
        now = 20000;
        game.ticks(10);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEARBY).isEmpty());
        assertTrue(values.get(DISTANCE).isEmpty());
        assertEquals(idle, game.kernel().scheduler().pending());
    }

    @Test void removeOnUseOrBreakAtDrop() {
        island("safari");
        spark(2);
        game.kernel().events().post(new BlockBroken("minecraft:grass_block", new Vec3(3, 64, 0), now));
        assertEquals(2, shapes().size());
        game.kernel().events().post(new BlockUsed("minecraft:grass_block", new Vec3(2, 65, 0), now));
        assertTrue(shapes().isEmpty());
        spark(2);
        game.kernel().events().post(new BlockBroken("minecraft:grass_block", new Vec3(2, 64, 0), now));
        assertTrue(shapes().isEmpty());
    }

    @Test void pickupRemovesClosestAndCountsWithoutSpot() {
        island("safari");
        spark(4);
        spark(1);
        var chat = new Facts.Chat(GameText.of("FLOOR DROP! You found Mossybit Shard on the ground!"), false);
        game.accept(chat);
        assertEquals(4.0, values.get(DISTANCE).orElseThrow());
        assertEquals(1L, values.get(FOUND).orElseThrow());
        assertEquals(List.of(Map.of("shard", "Mossybit")), found);
        game.accept(chat);
        assertTrue(shapes().isEmpty());
        game.accept(chat);
        assertEquals(3L, values.get(FOUND).orElseThrow());
        assertEquals(3, found.size());
    }

    @Test void updateLabelColorAndLingerImmediately() {
        island("safari");
        spark(2);
        var settings = game.kernel().settings();
        settings.set(MARK, "outline");
        settings.set(COLOR, "00FF00");
        assertEquals(List.of(new Shape.Outline(Box.block(2, 64, 0).grow(.002), 0x5500FF00, true, false)), shapes());
        settings.set(COLOR, "invalid");
        assertEquals(0x55FFB454, assertInstanceOf(Shape.Outline.class, shapes().getFirst()).argb());
        now = 5000;
        settings.set(LINGER_SECONDS, 5L);
        assertTrue(shapes().isEmpty());
    }

    @Test void changingThresholdRestartsConfirmation() {
        island("safari");
        spark(1);
        game.kernel().settings().set(MIN_PARTICLES, 3L);
        spark(1);
        spark(1);
        assertTrue(shapes().isEmpty());
        spark(1);
        assertEquals(2, shapes().size());
    }

    @Test void unavailableCapture() {
        available = false;
        island("foraging_2");
        assertFalse(values.get(AVAILABLE).orElseThrow());
        assertEquals(0, watches);
        spark(2);
        assertTrue(shapes().isEmpty());
    }

    /** The server takes the block the player digs, and the client predicts no break. */
    private void serverMined(String block, Vec3 at, String to, long millis) {
        game.session().minedBlocks().digging(at, millis);
        game.session().minedBlocks().changed(block, to, at, millis);
        game.kernel().events().post(new BlockChanged(block, to, at, millis));
    }

    @Test void removeWhenOnlyTheServerTakesTheBlock() {
        island("safari");
        spark(2);
        serverMined("minecraft:grass_block", new Vec3(2, 64, 0), "minecraft:air", now);
        assertTrue(shapes().isEmpty());
    }
}
