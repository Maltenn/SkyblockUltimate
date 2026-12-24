package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RaceWaysTest {
    private static final RouteWalker.Rules RULES = new RouteWalker.Rules(3, false, 1, true, false, false);

    private static MirrorPoint stop(String race, int number) {
        var at = RaceWays.of(race).stops().get(number - 1).waypoint();
        return new MirrorPoint(at.x(), at.y(), at.z());
    }

    private static Vec3 on(RouteBook.Route route, int i) { return route.stops().get(i).waypoint().center().add(0, .5, 0); }

    /** Numbers as tools/world/build_places.py writes them from the source's 46, 63 and 50 places. */
    @Test
    void theFileHoldsThreeRacesFromOneStart() {
        assertEquals(Map.of("precursor ruins", 46, "giant mushroom", 63, "crystal core", 50), RaceWays.BUNDLED.entrySet()
                .stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, e -> e.getValue().stops().size())));
        for (String race : RaceWays.BUNDLED.keySet()) assertEquals(new MirrorPoint(-20, 85, 0), stop(race, 1));
        assertEquals(new MirrorPoint(-137, 20, -3), stop("Precursor Ruins", 46));
        assertEquals(new MirrorPoint(-1, 22, 101), stop("Giant Mushroom", 63));
        assertEquals(new MirrorPoint(5, 10, -3), stop("Crystal Core", 50));
        assertNull(RaceWays.of("King's Road"));
        assertEquals("Race Giant Mushroom", RaceWays.of("Giant Mushroom").name());
    }

    @Test
    void legsAreJumpsOrDrops() {
        for (var route : RaceWays.BUNDLED.values()) for (int i = 1; i < route.stops().size(); i++) {
            var step = on(route, i).add(-on(route, i - 1).x(), -on(route, i - 1).y(), -on(route, i - 1).z());
            double flat = Math.hypot(step.x(), step.z());
            assertTrue(flat >= 1 || step.y() != 0, route.name() + " " + i);
            assertTrue(flat <= 17 && step.y() <= 8 && step.y() >= -41, route.name() + " " + i + ": " + step);
        }
    }

    /** Close stops may count together, but nothing below or beside the course does, and nothing goes back. */
    @Test
    void walkingTheCourseNeverJumpsAheadOrBack() {
        for (var route : RaceWays.BUNDLED.values()) {
            var walker = new RouteWalker(route, RULES);
            int samples = 0;
            for (int leg = 0; leg + 1 < route.stops().size(); leg++) {
                Vec3 a = on(route, leg), b = on(route, leg + 1);
                int steps = (int) Math.ceil(a.distanceTo(b) / .5);
                for (int s = 0; s <= steps && !walker.finished(); s++) {
                    double t = (double) s / steps;
                    var feet = new Vec3(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t, a.z() + (b.z() - a.z()) * t);
                    int before = walker.target();
                    if (walker.sample(feet, 0) == RouteWalker.Outcome.NONE && ++samples % 5 == 0 && !walker.atLast(feet))
                        walker.resync(feet, 0);
                    if (walker.finished()) break;
                    assertTrue(walker.target() >= before, route.name() + " back from " + before);
                    assertTrue(walker.behind() >= leg, route.name() + " lags at " + leg);
                    assertTrue(route.stops().get(walker.behind()).waypoint().center().distanceTo(feet) < 5.5 || walker.behind() == leg,
                            route.name() + " far ahead at " + leg);
                    assertTrue(walker.behind() <= leg + 3, route.name() + " " + leg + " to " + walker.behind());
                }
            }
            assertTrue(walker.finished(), route.name());
        }
    }

    @Test
    void oneBadRowDropsTheFile() {
        String good = "a_b,1,0,70,0,SKYHANNI_REPO,\na_b,2,8,70,0,RECORDED,";
        assertEquals("Race A B", RaceWays.parse(good).get("a b").name());
        for (String bad : List.of(good.replace("a_b,2", "a_b,3"), good.replace(",8,", ",x,"), good.replace("RECORDED", "OTHER"),
                good.replace(",70,", ",999,"), good.replace("a_b,2", "c,1"), good.replace("a_b", "__"), "a_b,1,0,70,0,RECORDED,", "junk"))
            assertEquals(Map.of(), RaceWays.parse(bad), bad);
        assertEquals(Map.of(), RaceWays.parse(""));
    }
}
