package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.List;
import org.junit.jupiter.api.Test;

class DescentWayTest {
    private static final List<DescentWay> WAYS = DescentWay.BUNDLED;

    private static Waypoint stop(DescentWay way, int i) { return way.route().stops().get(i).waypoint(); }

    private static int count(DescentWay way) { return way.route().stops().size(); }

    private static void at(int x, int y, int z, Waypoint stop) {
        assertEquals(List.of(x, y, z), List.of(stop.x(), stop.y(), stop.z()));
    }

    @Test
    void bundledWaysLeadThroughTheLayersToRhys() {
        assertEquals(List.of(52, 26, 25), WAYS.stream().map(DescentWayTest::count).toList());
        // The graph says -28 110 -387 and -40 13 -411, measured at the eyes.
        at(-28, 108, -387, stop(WAYS.get(0), 0));
        at(-29, 72, -427, stop(WAYS.get(1), 0));
        at(-29, 40, -427, stop(WAYS.get(2), 0));
        for (int w = 0; w < 3; w++) {
            var way = WAYS.get(w);
            at(-40, 11, -411, stop(way, count(way) - 1));
            assertEquals(List.of(1, 2, 3, 4).subList(w, 4), way.layers().stream().distinct().toList());
            for (int i = 1; i < count(way); i++) {
                double leg = stop(way, i - 1).center().distanceTo(stop(way, i).center());
                assertTrue(leg <= 16.7 && leg >= 4, way.route().name() + " " + i + ": " + leg);
                assertTrue(stop(way, i).y() - stop(way, i - 1).y() <= 2, "a climb at " + i);
            }
        }
    }

    private static DescentWay.Join join(double x, double y, double z, int layer) {
        return DescentWay.join(WAYS, new Vec3(x, y, z), layer);
    }

    @Test
    void joinsAtTheNearestStopWithoutAClimb() {
        assertEquals(new DescentWay.Join(WAYS.get(0), 0), join(-27.5, 109, -386.5, 1));
        // Beside the lifts: Redstone Caverns, Slimehill.
        assertEquals(new DescentWay.Join(WAYS.get(1), 0), join(-28.5, 73, -426.5, 2));
        assertEquals(new DescentWay.Join(WAYS.get(2), 0), join(-28.5, 41, -426.5, 3));
        // Under the first stops of the layer: a later one, at the player's height or lower.
        var fallen = join(-73, 99, -440, 1);
        assertTrue(stop(fallen.way(), fallen.stop()).y() <= 100);
        assertEquals(1, fallen.way().layer(fallen.stop()));
        // Below every stop of the layer: the last one leads out of it.
        var pit = join(-70, 60, -480, 1);
        assertEquals(1, pit.way().layer(pit.stop()));
        assertEquals(2, pit.way().layer(pit.stop() + 1));
        // Any layer: the height decides.
        var any = join(-28.5, 13, -426.5, 0);
        assertEquals(4, any.way().layer(any.stop()));
    }

    @Test
    void ownWayWinsUnlessItIsFromTheOldMap() {
        var own = route(-30, -400, -40, -411);
        assertEquals(List.of(new DescentWay(own, List.of())), DescentWay.of(own));
        assertSame(WAYS, DescentWay.of(route(44, 16, 32, 14)));
        assertSame(WAYS, DescentWay.of(null));
        assertEquals(1, DescentWay.join(DescentWay.of(own), new Vec3(-39, 12, -410), 3).stop());
    }

    private static RouteBook.Route route(int x, int z, int endX, int endZ) {
        return RouteBook.from(List.of(new Waypoint("Deep Caverns Descent 1", x, 100, z, -1),
                new Waypoint("Deep Caverns Descent 2", endX, 11, endZ, -1))).getFirst();
    }

    @Test
    void oneBadRowDropsTheFile() {
        String good = "top,1,3,0,20,0,SKYHANNI_REPO,\ntop,2,4,0,10,0,SKYHANNI_REPO,";
        assertEquals(1, DescentWay.parse(good).size());
        for (String bad : List.of(good.replace("top,2", "top,3"), good.replace("2,4", "2,2"), good.replace("2,4", "2,5"),
                good.replace("1,3", "1,2"), good.replace(",10,", ",x,"), good.replace(",10,", ",999,"),
                good.replaceFirst("SKYHANNI_REPO", "OTHER"), good.replace("2,4", "2,3"), "top,1,4,0,10,0,SKYHANNI_REPO,", "junk"))
            assertEquals(List.of(), DescentWay.parse(bad), bad);
        assertEquals(List.of(), DescentWay.parse(""));
    }
}
