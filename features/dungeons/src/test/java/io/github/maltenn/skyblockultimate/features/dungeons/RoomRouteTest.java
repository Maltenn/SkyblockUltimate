package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoomRouteTest {
    private static final RoomFrame FRAME = new RoomFrame(-200, 90, -200, 0);
    private final RouteRecorder recorder = new RouteRecorder();
    private long now;

    private static Vec3 at(double x, double y, double z) { return new Vec3(-200 + x, y, -200 + z); }

    private void walk(double x1, double z1, double x2, double z2) {
        double length = Math.hypot(x2 - x1, z2 - z1);
        for (double d = 0; d <= length; d += .5) step(x1 + (x2 - x1) * d / length, z1 + (z2 - z1) * d / length);
    }

    private void step(double x, double z) { recorder.feet(at(x + .5, 70, z + .5), now += 100); }

    private RoomRoute secret(String kind, double x, double y, double z) {
        return recorder.secret("Andesite", FRAME, kind, at(x, y, z), now);
    }

    private static List<String> kinds(RoomRoute route) { return route.steps().stream().map(RoomRoute.Step::kind).toList(); }

    @Test void straightWalkKeepsItsEndsAndASecretSplitsIt() {
        walk(1, 1, 20, 1);
        var route = secret("chest", 20, 70, 3);
        assertEquals(List.of("walk", "walk", "chest"), kinds(route));
        assertEquals(19, route.cost(), 1.1);
        walk(20, 1, 20, 12);
        walk(20, 12, 5, 12);
        route = secret("lever", 4, 71, 12);
        assertEquals(2, route.secrets());
        assertEquals(new Vec3(4, -19, 12), route.steps().getLast().position());
        assertTrue(route.steps().size() <= 8, route.toString());
        assertEquals(route, RoomRoute.read(route.write()));
    }

    @Test void detoursAndFightsDropOut() {
        walk(1, 1, 10, 1);
        walk(10, 1, 10, 20);
        walk(10, 20, 10, 1);
        walk(10, 1, 20, 1);
        var route = secret("chest", 21, 70, 1);
        assertEquals(19, route.cost(), 2);
        assertTrue(route.steps().stream().allMatch(s -> s.z() < 4), route.toString());
    }

    @Test void onlyTheirOwnWarpsJoinTwoPlaces() {
        walk(1, 1, 5, 1);
        recorder.used("ASPECT_OF_THE_VOID", now);
        step(25, 1);
        assertEquals(List.of("walk", "walk", "warp", "chest"), kinds(secret("chest", 26, 70, 1)));
        recorder.used("ENDER_PEARL", now);
        now += 2000;
        step(25, 20);
        assertTrue(kinds(secret("item", 26, 70, 20)).contains("pearl"));
        // A leap to a teammate starts over.
        step(3, 3);
        assertEquals(List.of("walk", "bat"), kinds(secret("bat", 3, 72, 3)));
        recorder.used("ASPECT_OF_THE_VOID", now);
        now += 5000;
        step(25, 20);
        assertEquals(1, secret("chest", 26, 70, 20).secrets(), "an old click is no warp");
    }

    @Test void aWarpRightAfterTheClickLeadsToTheNextSecret() {
        walk(1, 1, 5, 1);
        recorder.used("ASPECT_OF_THE_VOID", now);
        step(25, 1);
        // The game confirms the chest at 6, 1 only now.
        var route = secret("chest", 6, 70, 1);
        assertEquals(List.of("walk", "walk", "chest"), kinds(route));
        assertEquals(4, route.cost(), 1.1);
        walk(25, 1, 25, 10);
        route = secret("chest", 25, 70, 11);
        assertEquals(List.of("walk", "walk", "chest", "warp", "walk", "chest"), kinds(route));
        // The way to the second one begins with the warp, and says so.
        int first = kinds(route).indexOf("chest");
        var shapes = new RouteGuide().draw(route, FRAME, at(5.5, 70, 1.5), Set.of(first), first);
        assertTrue(shapes.stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Warp")
                && l.position().equals(at(25.5, 71.2, 1.5))), shapes.toString());
        shapes = new RouteGuide().draw(route, FRAME, at(25.5, 70, 4.5), Set.of(first), first);
        assertTrue(shapes.stream().noneMatch(s -> s instanceof Shape.Label l && l.text().equals("Warp")), "already there");
    }

    @Test void quickWarpsAndWitherBladesAreTheirOwn() {
        walk(1, 1, 3, 1);
        recorder.used("ASPECT_OF_THE_VOID", now);
        recorder.used("ASPECT_OF_THE_VOID", now + 150);
        now += 100;
        step(14, 1);
        step(25, 1);
        assertEquals(List.of("walk", "walk", "warp", "warp", "chest"), kinds(secret("chest", 26, 70, 1)));
        now += 1000;
        recorder.used("HYPERION", now);
        step(15, 1);
        assertEquals(2, secret("chest", 14, 70, 1).secrets());
    }

    @Test void nothingWithoutAWayAndLongVisitsStillFit() {
        assertNull(secret("chest", 1, 70, 1));
        for (int i = 0; i < 14; i++) {
            walk(1, 1 + 2 * i, 29, 1 + 2 * i);
            walk(29, 2 + 2 * i, 1, 2 + 2 * i);
            var route = secret("chest", 0, 70, 1 + 2 * i);
            assertTrue(route == null || route.steps().size() <= RoomRoute.STEPS);
        }
    }

    @Test void moreSecretsThenClearlyShorterWins() {
        var one = RoomRoute.read(route(false, 20, 1));
        var two = RoomRoute.read(route(false, 20, 2));
        assertTrue(one.beats(null));
        assertTrue(two.beats(one));
        assertFalse(one.beats(two));
        assertFalse(RoomRoute.read(route(false, 18, 1)).beats(one));
        assertTrue(RoomRoute.read(route(false, 10, 1)).beats(one));
        for (String bad : List.of("", "Andesite|own|", "Nowhere" + route(false, 9, 1).substring(8), "Andesite|own|x000000",
                "Andesite|own|.zzzzzz", "Andesite|own|.404040")) {
            assertThrows(IllegalArgumentException.class, () -> RoomRoute.read(bad), bad);
        }
    }

    private static String route(boolean imported, int length, int secrets) {
        var steps = new java.util.ArrayList<>(List.of(new RoomRoute.Step("walk", 1, -20, 1), new RoomRoute.Step("walk", 1 + length, -20, 1)));
        for (int i = 0; i < secrets; i++) steps.add(new RoomRoute.Step("chest", 2 + length, -20, 1 + i * 3));
        return new RoomRoute("Andesite", imported, steps).write();
    }

    @Test void theNextSecretComesAfterTheLastOne() {
        var route = RoomRoute.read(route(false, 9, 3));
        assertEquals(2, route.next(Set.of(), -1));
        assertEquals(4, route.next(Set.of(3), 3));
        assertEquals(2, route.next(Set.of(3, 4), 4), "one that was left out");
        assertEquals(-1, route.next(Set.of(2, 3, 4), 4));
        assertEquals(3, route.secret("chest", new Vec3(11, -20, 4), Set.of()));
        assertEquals(-1, route.secret("chest", new Vec3(11, -20, 4), Set.of(3)));
        assertEquals(-1, route.secret("lever", new Vec3(11, -20, 4), Set.of()));
    }

    @Test void theLineBeginsWhereThePlayerIs() {
        walk(1, 1, 20, 1);
        walk(20, 1, 20, 20);
        var route = secret("chest", 22, 70, 20);
        var guide = new RouteGuide();
        var lines = lines(guide.draw(route, FRAME, at(10.5, 70, 1.5), Set.of(), -1));
        assertTrue(lines.size() == 3 || lines.size() == 4, lines.toString());
        assertEquals(at(10.5, 70.6, 1.5), lines.getFirst().from());
        assertEquals(at(22.5, 70.5, 20.5), lines.getLast().to());
        assertTrue(lines.stream().noneMatch(Shape.Line::throughWalls));
        lines = lines(guide.draw(route, FRAME, at(20.5, 70, 10.5), Set.of(), -1));
        assertEquals(2, lines.size());
        // Off the way: a faint line leads back to it.
        assertEquals(at(12, 70.6, 10), lines(guide.draw(route, FRAME, at(12, 70, 10), Set.of(), -1)).getFirst().from());
        assertEquals("chest", guide.target().kind());
        assertTrue(guide.draw(route, FRAME, at(1, 70, 1), Set.of(route.steps().size() - 1), route.steps().size() - 1).isEmpty());
    }

    private static List<Shape.Line> lines(List<Shape> shapes) {
        return shapes.stream().filter(Shape.Line.class::isInstance).map(Shape.Line.class::cast).toList();
    }

    @Test void aWarpShowsWhereToLand() {
        walk(1, 1, 5, 1);
        recorder.used("ETHERWARP_CONDUIT", now);
        step(25, 1);
        var shapes = new RouteGuide().draw(secret("item", 26, 70, 1), FRAME, at(1.5, 70, 1.5), Set.of(), -1);
        assertTrue(shapes.stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Warp")
                && l.position().equals(at(25.5, 71.2, 1.5))), shapes.toString());
        assertTrue(shapes.stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("1/1 Item")));
    }
}
