package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class RescueRoutesTest {
    private List<Vec3> path(int length) {
        return List.of(new Vec3(0, 90, -2), new Vec3(5, 90, -2), new Vec3(10, 90, -2), new Vec3(length, 90, -2));
    }

    /** The shipped file: each route starts and stays in the town of the faction's own agent, the other faction's camp. */
    @Test void bundledRoutes() {
        var routes = new RescueRoutes();
        for (String key : RescueRoutes.KEYS) {
            for (String layout : List.of("1", "2")) {
                var path = routes.get(key, true, layout);
                if (key.equals("mage_S")) {
                    assertEquals(RescueRoutes.Path.EMPTY, path);
                    continue;
                }
                assertEquals("bundled", path.source(), key);
                assertTrue(path.stops().size() >= 4 && path.stops().size() < RescueBook.LIMIT, key);
                var agent = RescuePlaces.agent(key.substring(0, key.indexOf('_'))).point();
                for (var stop : path.stops()) assertTrue(stop.distanceTo(agent) < 220, key + stop);
                for (int i = 1; i < path.stops().size(); i++)
                    assertTrue(path.stops().get(i).distanceTo(path.stops().get(i - 1)) < 26, key + i);
            }
            assertEquals("none", routes.get(key, false).source());
            assertEquals(key.equals("barbarian_S"), RescueRoutes.hasLayouts(key));
        }
        assertEquals(new Vec3(-63, 114, -932), routes.get("barbarian_S", true, "1").stops().getFirst());
        assertEquals(new Vec3(-59, 114, -993), routes.get("barbarian_S", true, "2").stops().getFirst());
        assertEquals(new Vec3(-685, 124, -1049), routes.get("mage_D", true).stops().getLast());
        assertEquals("", routes.encode(), "Bundled routes are not saved as learned");
        // A recording wins, a longer run alone does not replace a ready-made route.
        assertFalse(routes.save("mage_D", path(900), false, true));
        assertTrue(routes.save("mage_D", path(900), true, true));
        assertEquals("learned", routes.get("mage_D", true).source());
    }

    /** An ordinary run of the short Barbarian S layout is no better way, whichever layout is picked. */
    @Test void theOtherLayoutIsNoShorterWay() {
        for (String picked : List.of("1", "2")) {
            for (String ran : List.of("1", "2")) {
                var routes = new RescueRoutes();
                var run = routes.get("barbarian_S", true, ran).stops();
                assertFalse(routes.save("barbarian_S", run, false, true, picked), picked + ran);
                assertEquals("bundled", routes.get("barbarian_S", true, picked).source());
            }
        }
        assertTrue(new RescueRoutes().save("barbarian_S", path(100), false, true, "2"), "Shorter than both is learned");
        assertTrue(new RescueRoutes().save("barbarian_S", path(200), true, true, "2"), "A recording always is");
    }

    /** Walks from the agent along every shipped route: the guide must keep up and never jump ahead. */
    @Test void walkEveryBundledRoute() {
        var routes = new RescueRoutes();
        for (String key : RescueRoutes.KEYS) {
            for (String layout : List.of("1", "2")) {
                var path = routes.get(key, true, layout);
                if (path.stops().isEmpty()) continue;
                var book = new RescueBook();
                book.recruit(0);
                book.start();
                book.follow(path);
                assertTrue(book.toStart());
                var stops = path.stops();
                var from = RescuePlaces.agent(key.substring(0, key.indexOf('_'))).point();
                for (int i = 0; i < stops.size(); i++) {
                    var to = stops.get(i);
                    int steps = (int) Math.ceil(from.distanceTo(to) / 2);
                    for (int s = 1; s <= steps; s++) {
                        double part = (double) s / steps;
                        book.sample(from.add((to.x() - from.x()) * part, (to.y() - from.y()) * part,
                                (to.z() - from.z()) * part), 3, false);
                        double ahead = 0;
                        for (int n = i + 1; n < book.stop(); n++) ahead += stops.get(n).distanceTo(stops.get(n - 1));
                        assertTrue(ahead <= 40, key + layout + " jumped from " + (i + 1) + " to " + book.stop());
                    }
                    assertTrue(book.stop() >= Math.min(i + 2, stops.size()), key + layout + " stuck at " + book.stop());
                    from = to;
                }
                assertEquals(stops.size(), book.stop(), key);
                assertFalse(book.toStart());
            }
        }
    }

    @Test void roundTripAndForget() {
        var routes = new RescueRoutes();
        for (String key : RescueRoutes.KEYS) assertTrue(routes.save(key, path(20), false, false));
        assertFalse(routes.save("mage_X", path(20), true, true));
        assertEquals(10, routes.encode().split("[|]").length);
        var copy = RescueRoutes.parse(routes.encode());
        assertEquals(routes.encode(), copy.encode());
        copy.forget("mage_S");
        assertEquals("none", copy.get("mage_S", false).source());
        assertEquals(path(20), copy.get("barbarian_S", false).stops());
        copy.forget("all");
        assertEquals("", copy.encode());
        for (var bad : List.of("x", "mage_S=0,1", "mage_S=0,1,abc", "mage_C=1,2,3|bad", "mage_Z=1,2,3"))
            assertEquals("", RescueRoutes.parse(bad).encode());
    }

    @Test void lengthAndManual() {
        var routes = new RescueRoutes();
        assertTrue(routes.save("mage_C", path(20), false, false));
        assertFalse(routes.save("mage_C", path(19), false, true));
        assertTrue(routes.save("mage_C", path(18), false, true));
        assertTrue(routes.save("mage_C", path(30), true, true));
        assertEquals(path(30), routes.get("mage_C", false).stops());
    }
}
