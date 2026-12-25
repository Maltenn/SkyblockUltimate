package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DoorKeys.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.DungeonMaps;
import io.github.maltenn.skyblockultimate.api.world.MapMarker;
import io.github.maltenn.skyblockultimate.api.world.MapPicture;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Door;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Entrance in the first room, a room east of it, then a black door to a room not opened yet. */
class MapDoorsTest {
    private static final Door FAR = new Door(Kind.WITHER, new Box(new Vec3(-138, 69, -186), new Vec3(-135, 73, -183)));

    private final MapFixtures map = new MapFixtures().tile(0, MapColors.GREEN).tile(1, 63).tile(2, 85)
            .fill(21, 11, 4, 5, 63).fill(41, 11, 4, 5, MapColors.BLACK).mark(0, "frame");
    private ReplayHarness game;
    private Values values;
    private MapPicture picture;
    private int watches;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.door_keys"))).toList());
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH), only);
        game.services().setDungeonMaps(new DungeonMaps() {
            @Override public boolean available() { return true; }
            @Override public Optional<MapPicture> latest() { return Optional.ofNullable(picture); }
            @Override public Subscription watch() {
                watches++;
                return () -> watches--;
            }
        });
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        picture = map.picture(1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void run(int seconds) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F7)"), GameText.of("Time Elapsed: " + seconds + "s"))));
        game.ticks(5);
    }

    private void stand(double x, double z, boolean door) {
        var rows = new ArrayList<SeenEntity>();
        for (int i = 0; door && i < 36; i++) {
            rows.add(new SeenEntity(0, SeenEntity.BLOCK, DoorScan.COAL,
                    -138 + i % 3, 69 + i / 9, -186 + i / 3 % 3, 0, 0));
        }
        game.accept(new Facts.Entities("Me", x, 69, z, rows));
        game.ticks(5);
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    @Test
    void onlyLockedDoorsOnTheRoomGrid() {
        assertEquals(List.of(FAR), MapDoors.read(map.decode()));
        var south = new MapFixtures().tile(0, MapColors.GREEN).tile(6, MapColors.RED)
                .fill(11, 21, 5, 4, MapColors.RED);
        assertEquals(List.of(new Door(Kind.BLOOD, new Box(new Vec3(-186, 69, -170), new Vec3(-183, 73, -167)))),
                MapDoors.read(south.decode()));
    }

    @Test
    void theMapPointsUntilTheBlocksDecide() {
        run(5);
        stand(-180, -185, false);
        assertEquals(1L, values.get(DOORS_KNOWN).orElseThrow());
        assertEquals("wither", values.get(NEAREST_DOOR).orElseThrow());
        assertTrue(values.get(NEAREST_DOOR_MAP).orElseThrow());
        assertEquals("find_key", values.get(KEY_STEP).orElseThrow());
        assertEquals(2, shapes().size());
        assertTrue(shapes().toString().contains("Need key · map"));
        game.accept(chat("A Wither Key was picked up!"));
        game.ticks(5);
        assertEquals("open_wither_door", values.get(KEY_STEP).orElseThrow());
        assertInstanceOf(Shape.Line.class, shapes().getLast());

        stand(-142, -185, true);
        assertFalse(values.get(NEAREST_DOOR_MAP).orElseThrow());
        assertEquals(1L, values.get(DOORS_KNOWN).orElseThrow());
        assertFalse(shapes().toString().contains("map"));

        stand(-142, -185, false);
        assertEquals(0L, values.get(DOORS_KNOWN).orElseThrow());
        stand(-185, -185, false);
        assertTrue(shapes().isEmpty(), "a door the blocks disproved stays away while the map still shows it");
    }

    @Test
    void aDoorThatTeammatesOpenedFarAwayIsGone() {
        run(5);
        stand(-142, -185, true);
        assertEquals(1L, values.get(DOORS_KNOWN).orElseThrow());
        stand(-185, -185, false);
        assertFalse(values.get(NEAREST_DOOR_MAP).orElseThrow());
        game.accept(chat("Friend1 opened a WITHER door!"));
        game.ticks(5);
        assertEquals(1L, values.get(DOORS_KNOWN).orElseThrow(), "which one is not known yet");
        picture = map.tile(2, 63).picture(2);
        game.ticks(5);
        assertEquals(0L, values.get(DOORS_KNOWN).orElseThrow(), "someone is behind it");
        assertTrue(shapes().isEmpty());
        picture = map.fill(41, 11, 4, 5, 63).picture(3);
        game.ticks(5);
        assertEquals(0L, values.get(DOORS_KNOWN).orElseThrow());
    }

    @Test
    void theScoreMapHasNoDoors() {
        run(5);
        stand(-185, -185, false);
        assertEquals(1L, values.get(DOORS_KNOWN).orElseThrow());
        picture = map.fill(0, 0, 4, 4, 63).picture(2);
        game.ticks(5);
        assertEquals(0L, values.get(DOORS_KNOWN).orElseThrow());
    }

    @Test
    void aMapThatDoesNotFitMarksNothing() {
        run(5);
        stand(-185 + 64, -185, false);
        assertTrue(shapes().isEmpty());
        stand(-185, -185, false);
        assertTrue(shapes().isEmpty(), "checked again with the next picture only");
        picture = map.picture(2);
        game.ticks(5);
        assertFalse(shapes().isEmpty());
        game.kernel().services().get(Settings.class).set(MAP, false);
        game.ticks(5);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEAREST_DOOR_MAP).isEmpty());
    }

    /** MapLayout finds nothing while the arrow is between two squares: in a doorway and in the middle of a joined room. */
    @Test
    void theDoorStaysWhileTheArrowIsBetweenTwoRooms() {
        run(5);
        stand(-185, -185, false);
        assertEquals(2, shapes().size());
        map.markers.clear();
        map.markers.add(new MapMarker("frame", 23, 13, 0, Optional.empty()));
        picture = map.picture(2);
        stand(-168.5, -185, false);
        assertEquals(2, shapes().size());
        assertEquals(1L, values.get(DOORS_KNOWN).orElseThrow());
        map.markers.clear();
        map.markers.add(new MapMarker("frame", 23, 13, 0, Optional.empty()));
        picture = map.picture(3);
        stand(-185 + 64, -185, false);
        assertTrue(shapes().isEmpty(), "still only where the arrow and the player agree");
    }

    @Test
    void aWarpStartsOver() {
        run(5);
        stand(-185, -185, false);
        assertEquals(2, shapes().size());
        game.warp("hub1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertTrue(shapes().isEmpty());
        assertEquals(0, watches);
        game.warp("m12AB", "dungeon", "Apple", "00000000-0000-0000-0000-000000000001");
        run(9);
        stand(-185, -185, false);
        assertEquals(2, shapes().size());
        assertEquals(1, watches);
    }
}
