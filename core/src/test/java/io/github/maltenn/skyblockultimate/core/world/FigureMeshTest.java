package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.FigureModel;
import io.github.maltenn.skyblockultimate.api.world.FigureModel.Cube;
import io.github.maltenn.skyblockultimate.api.world.FigureModel.Part;
import io.github.maltenn.skyblockultimate.api.world.FigurePose;
import io.github.maltenn.skyblockultimate.api.world.FigurePose.Turn;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FigureMeshTest {
    private static final Vec3 ZERO = new Vec3(0, 0, 0);
    private record Corner(float x, float y, float z, int argb, float u, float v) {}

    private static FigurePose at(Vec3 feet, double yaw, Map<String, Turn> turns) {
        return new FigurePose(feet, yaw, 1, 1, turns);
    }

    private static List<Corner> build(FigureModel model, FigurePose from, FigurePose to, double t, Vec3 eye) {
        var all = new ArrayList<Corner>();
        for (boolean rim : new boolean[] {false, true}) {
            new FigureMesh().build(model, from, to, t, eye.x(), eye.y(), eye.z(), rim, (x, y, z, c, u, v) -> all.add(new Corner(x, y, z, c, u, v)));
        }
        return all;
    }

    /** A block with its feet at the origin. */
    private static FigureModel cube(double rim) {
        return FigureModel.plain(rim, List.of(new Part("body", "", ZERO, List.of(
                Cube.plain(new Vec3(-8, 0, -8), new Vec3(16, 16, 16), 0xFF808080)))));
    }

    private static Vec3 middle(List<Corner> all, Vec3 eye) {
        return new Vec3(all.stream().mapToDouble(Corner::x).average().orElseThrow() + eye.x(),
                all.stream().mapToDouble(Corner::y).average().orElseThrow() + eye.y(),
                all.stream().mapToDouble(Corner::z).average().orElseThrow() + eye.z());
    }

    @Test
    void onlyFacesTheCameraSees() {
        var pose = at(ZERO, 0, Map.of());
        var front = build(cube(0), pose, pose, 1, new Vec3(0, .5, 5));
        assertEquals(4, front.size());
        for (Corner c : front) assertEquals(.5 - 5, c.z, 1e-5);
        assertEquals(12, build(cube(0), pose, pose, 1, new Vec3(5, 5, 5)).size(), "three sides from a corner");
        assertEquals(12 + 12, build(cube(1), pose, pose, 1, new Vec3(5, 5, 5)).size(), "the rim shows the other three");
        assertTrue(build(cube(1), new FigurePose(ZERO, 0, 0, 1, Map.of()), new FigurePose(ZERO, 0, 0, 1, Map.of()), 1, ZERO).isEmpty());
    }

    /** Eyes on the front of a head do not show through its back, but do beside it. */
    @Test
    void nothingShowsThroughAGhost() {
        var head = FigureModel.plain(0, List.of(new Part("head", "", ZERO, List.of(
                Cube.plain(new Vec3(-4, 0, -4), new Vec3(8, 8, 8), 0xFFFFFFFF),
                Cube.plain(new Vec3(-3, 3, 4), new Vec3(2, 2, 1), 0xFF000000)))));
        var ghost = new FigurePose(ZERO, 0, .5, 1.5, Map.of());
        assertEquals(4, build(head, ghost, ghost, 1, new Vec3(0, .4, -5)).size());
        assertTrue(build(head, ghost, ghost, 1, new Vec3(0, .4, 5)).stream().anyMatch(c -> (c.argb & 0xFFFFFF) == 0));
        var solid = at(ZERO, 0, Map.of());
        assertTrue(build(head, solid, solid, 1, new Vec3(0, .4, -5)).size() > 4, "solid ones cover it themselves");
    }

    @Test
    void lighterFromAbove() {
        var pose = at(ZERO, 0, Map.of());
        assertEquals(0xFF808080, build(cube(0), pose, pose, 1, new Vec3(0, 9, 0)).getFirst().argb);
        assertEquals(0xFF666666, build(cube(0), pose, pose, 1, new Vec3(0, .5, 9)).getFirst().argb);
    }

    /** A nose shows where the figure looks: the game's yaw, south first and then west. */
    @Test
    void looksWhereThePoseSays() {
        var nose = FigureModel.plain(0, List.of(new Part("nose", "", new Vec3(0, 8, 0), List.of(
                Cube.plain(new Vec3(-1, -1, 15), new Vec3(2, 2, 2), 0xFFFFFFFF)))));
        Vec3 eye = new Vec3(0, 9, 0);
        var south = at(ZERO, 0, Map.of());
        var west = at(ZERO, 90, Map.of());
        assertEquals(1, middle(build(nose, south, south, 1, eye), eye).z(), .1);
        assertEquals(-1, middle(build(nose, west, west, 1, eye), eye).x(), .1);
        // From 350 to 10 degrees it goes through south, not once around.
        var half = middle(build(nose, at(ZERO, 350, Map.of()), at(ZERO, 10, Map.of()), .5, eye), eye);
        assertEquals(0, half.x(), .02);
        assertEquals(1, half.z(), .1);
        var right = at(ZERO, 0, Map.of("nose", Turn.of(0, 90, 0)));
        assertEquals(-1, middle(build(nose, right, right, 1, eye), eye).x(), .1);
        var down = at(ZERO, 0, Map.of("nose", Turn.of(90, 0, 0)));
        assertEquals(-.5, middle(build(nose, down, down, 1, eye), eye).y(), .1);
    }

    @Test
    void aPartMovesWithItsParent() {
        var arm = FigureModel.plain(0, List.of(new Part("body", "", new Vec3(0, 16, 0), List.of()),
                new Part("arm", "body", new Vec3(16, 0, 0), List.of(Cube.plain(new Vec3(-1, -1, -1), new Vec3(2, 2, 2), 0xFFFFFFFF)))));
        Vec3 eye = new Vec3(0, 0, 30);
        var rest = at(ZERO, 0, Map.of());
        assertEquals(1, middle(build(arm, rest, rest, 1, eye), eye).x(), .1);
        // The top leans to the right, so the left arm goes up.
        var leans = at(ZERO, 0, Map.of("body", Turn.of(0, 0, 90)));
        var up = middle(build(arm, leans, leans, 1, eye), eye);
        assertEquals(0, up.x(), .1);
        assertEquals(2, up.y(), .1);
        assertThrows(IllegalArgumentException.class, () -> FigureModel.plain(0, List.of(
                new Part("arm", "body", ZERO, List.of()), new Part("body", "", ZERO, List.of()))));
    }

    /** The front begins one depth in and one depth down, its left edge at the figure's right. */
    @Test
    void pictureAsTheGameLaysItOut() {
        var model = new FigureModel("sbu:textures/figure/a.png", 64, 32, List.of(new Part("head", "", ZERO, List.of(
                new Cube(new Vec3(-4, 0, -4), new Vec3(8, 8, 8), 0, 0, 0xFFFFFFFF, false)))), 0);
        var pose = at(ZERO, 0, Map.of());
        for (Corner c : build(model, pose, pose, 1, new Vec3(0, .25, 5))) {
            assertEquals(c.x < 0 ? 8 / 64f : 16 / 64f, c.u);
            assertEquals(c.y > 0 ? 8 / 32f : 16 / 32f, c.v);
        }
        for (Corner c : build(model, pose, pose, 1, new Vec3(0, .25, -5))) assertEquals(c.x > 0 ? 24 / 64f : 32 / 64f, c.u);
        for (Corner c : build(model, pose, pose, 1, new Vec3(5, .25, 0))) assertEquals(c.z > 0 ? 16 / 64f : 24 / 64f, c.u);
        for (Corner c : build(model, pose, pose, 1, new Vec3(-5, .25, 0))) assertEquals(c.z > 0 ? 8 / 64f : 0, c.u);
    }

    @Test
    void glidesFromPoseToPose() {
        long[] now = {0};
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var figures = new FigureRegistry(thread, () -> now[0]);
        var figure = figures.add(cube(0));
        assertTrue(figures.shown().isEmpty(), "nowhere yet");
        figure.pose(at(ZERO, 0, Map.of()));
        now[0] = 50_000_000;
        figure.pose(at(new Vec3(2, 0, 0), 0, Map.of()));
        var shown = figures.shown().getFirst();
        assertEquals(ZERO, shown.from().feet());
        assertEquals(.5, shown.part(75_000_000));
        assertEquals(1, shown.part(500_000_000));
        figure.pose(at(new Vec3(50, 0, 0), 0, Map.of()));
        assertEquals(50, shown.from().feet().x(), "too far for a step");
        figure.hide();
        assertTrue(figures.shown().isEmpty());
        figure.pose(at(ZERO, 0, Map.of()));
        assertEquals(1, figures.shown().size());
        for (int i = 0; i < 20; i++) figures.add(cube(0)).pose(at(ZERO, 0, Map.of()));
        assertEquals(FigureRegistry.MOST, figures.shown().size());
        figure.close();
        figure.pose(at(ZERO, 0, Map.of()));
        assertFalse(figures.shown().contains(shown));
    }
}
