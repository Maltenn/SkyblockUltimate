package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Map;

class MirrorCatalogTest {
    private static final MirrorCatalog.Result BUNDLED = MirrorCatalog.BUNDLED;

    @Test void bundledRoomsAreWhole() {
        assertEquals(0, BUNDLED.skipped());
        assertEquals(42, BUNDLED.book().size(MirrorRoom.LAVA_MAZE));
        assertEquals(66, BUNDLED.book().size(MirrorRoom.UPSIDE_DOWN));
        assertEquals(33, BUNDLED.book().size(MirrorRoom.TUBULATOR));
        assertEquals(Map.of(1, 8, 12, 29, 30, 33, 35, 41), BUNDLED.layout(MirrorRoom.LAVA_MAZE).shortcuts());
        assertEquals(6, BUNDLED.layout(MirrorRoom.UPSIDE_DOWN).shortcuts().size());
        assertEquals(1, BUNDLED.layout(MirrorRoom.TUBULATOR).size());
    }

    /** The maze is a floor of straight lanes, so every stop is a corner in line with the next. */
    @Test void mazeTurnsAtRightAngles() {
        var stops = BUNDLED.book().route(MirrorRoom.LAVA_MAZE).orElseThrow().stops();
        for (int i = 1; i < stops.size(); i++) {
            var a = stops.get(i - 1).waypoint();
            var b = stops.get(i).waypoint();
            assertEquals(a.y(), b.y());
            assertTrue(a.x() == b.x() ^ a.z() == b.z(), "stop " + i);
        }
    }

    /** Platforms two by two around the source's corner, so its number is their middle. */
    @Test void upsideDownPlatforms() {
        var layout = BUNDLED.layout(MirrorRoom.UPSIDE_DOWN);
        var route = BUNDLED.book().route(MirrorRoom.UPSIDE_DOWN).orElseThrow();
        var way = new MirrorWay(route, layout, false, "");
        assertEquals(0, way.squared(new Vec3(-121, 39, -108),
                route.stops().getFirst()), 1e-9);
    }

    @Test void oneBadRowLeavesOutItsRoom() {
        var result = MirrorCatalog.parse("""
                # Synthetic test
                room,stop,x,y,z,size,shortcut,source,note
                lava_maze,1,0,64,0,1,3,RECORDED,
                lava_maze,2,3,64,0,1,,RECORDED,
                lava_maze,3,6,64,0,1,,SKYHANNI_REPO,
                tubulator,1,4,64,0,1,,RECORDED,
                tubulator,3,4,68,0,1,,RECORDED,
                upside_down,1,4,64,0,2,9,RECORDED,
                upside_down,2,4,68,0,2,,RECORDED,
                bad
                """);
        assertEquals(2, result.skipped());
        assertEquals("lava_maze:0,64,0;3,64,0;6,64,0", result.book().encode());
        assertEquals(Map.of(1, 3), result.layout(MirrorRoom.LAVA_MAZE).shortcuts());
        assertEquals(MirrorCatalog.Layout.PLAIN, result.layout(MirrorRoom.UPSIDE_DOWN));
        assertEquals("", MirrorCatalog.parse("lava_maze,1,0,64,0,1,,WIKI,").book().encode());
        assertEquals("", MirrorCatalog.parse("").book().encode());
    }
}
