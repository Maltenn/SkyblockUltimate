package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.junit.jupiter.api.Test;

class SolidBoxTest {
    private static final Set<Direction> ALL = EnumSet.allOf(Direction.class);

    private static SolidBox.Maker maker(float depth, boolean mirror) {
        return sides -> new ModelPart.Cube(0, 0, -4, 0, -2, 8, 12, depth, 0.25f, 0.25f, 0.25f, mirror, 64, 64, sides);
    }

    private static SolidBox box(SolidBox.Maker maker, Set<Direction> sides) {
        return SolidBox.of(maker.with(sides).polygons, maker);
    }

    private static ModelPart.Cube seen(SolidBox.Maker maker, ModelPart.Cube all, Matrix4fc pose) {
        return SolidBox.of(all.polygons, maker).seen(pose, all, new Matrix4f(), new Vector3f(), BackFaces.EYE_MOVES);
    }

    @Test
    void onlyClosedBoxesWithRoomInside() {
        assertNotNull(box(maker(4, false), ALL));
        assertNotNull(box(maker(4, true), ALL));
        assertNull(box(maker(4, false), EnumSet.complementOf(EnumSet.of(Direction.UP))));
        assertNull(box(maker(-0.5f, false), ALL));
    }

    @Test
    void aBoxChangedAfterwardsIsLeftAlone() {
        SolidBox.Maker maker = maker(4, false);
        ModelPart.Polygon[] twice = maker.with(ALL).polygons;
        twice[0] = twice[1];
        assertNull(SolidBox.of(twice, maker));
        ModelPart.Polygon[] repainted = maker.with(ALL).polygons;
        ModelPart.Vertex[] corners = repainted[0].vertices().clone();
        corners[0] = corners[0].remap(0.5f, 0.5f);
        repainted[0] = new ModelPart.Polygon(corners, repainted[0].normal());
        assertNull(SolidBox.of(repainted, maker));
    }

    @Test
    void fromACornerThreeSidesAreLeft() {
        SolidBox.Maker maker = maker(4, false);
        assertEquals(3, seen(maker, maker.with(ALL), new Matrix4f().translation(5, 5, -5)).polygons.length);
    }

    @Test
    void insideOrCloseByEverythingIsBuilt() {
        SolidBox.Maker maker = maker(4, false);
        ModelPart.Cube all = maker.with(ALL);
        assertSame(all, seen(maker, all, new Matrix4f()));
        assertSame(all, seen(maker, all, new Matrix4f().translation(0, -0.375f, -0.4f)));
        assertSame(all, seen(maker, all, new Matrix4f().translation(0, 0, -9).scale(1, 0, 1)));
    }

    /** From wherever the box is looked at, no side is missing that an eye within the margin could see. */
    @Test
    void neverLeavesOutASideTowardsTheEye() {
        Random random = new Random(1022);
        int left = 0;
        for (int i = 0; i < 20_000; i++) {
            SolidBox.Maker maker = maker(4, i % 2 == 0);
            ModelPart.Cube all = maker.with(ALL);
            Matrix4f pose = new Matrix4f()
                    .translation(random.nextFloat() * 8 - 4, random.nextFloat() * 8 - 4, random.nextFloat() * 8 - 4)
                    .rotateXYZ(random.nextFloat() * 7, random.nextFloat() * 7, random.nextFloat() * 7)
                    .scale(0.5f + random.nextFloat(), 0.5f + random.nextFloat(), random.nextFloat() - 1.2f);
            Set<Vector3fc> seen = new HashSet<>();
            for (ModelPart.Polygon side : seen(maker, all, pose).polygons) seen.add(side.normal());
            Vector3f eye = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f)
                    .normalize(BackFaces.EYE_MOVES * random.nextFloat());
            Vector3f middle = pose.transformPosition(new Vector3f(0, 0.375f, 0));
            for (ModelPart.Polygon side : all.polygons) {
                if (seen.contains(side.normal())) continue;
                left++;
                Vector3f[] corners = new Vector3f[4];
                for (int c = 0; c < 4; c++) {
                    ModelPart.Vertex corner = side.vertices()[c];
                    corners[c] = pose.transformPosition(new Vector3f(corner.worldX(), corner.worldY(), corner.worldZ()));
                }
                Vector3f normal = new Vector3f(corners[1]).sub(corners[0])
                        .cross(new Vector3f(corners[2]).sub(corners[0]));
                float inside = normal.dot(new Vector3f(middle).sub(corners[0]));
                float towardsEye = normal.dot(new Vector3f(eye).sub(corners[0]));
                assertTrue(inside * towardsEye > 0, "the eye is on the inner side of a left out side");
            }
            assertFalse(seen.isEmpty());
        }
        assertTrue(left > 20_000);
    }

    /** The game draws nothing nearer than a small distance, and at the screen's corners that is farther from the eye. */
    @Test
    void builtWholeWhereTheNearPlaneMayCutIt() {
        SolidBox.Maker maker = maker(4, false);
        ModelPart.Cube all = maker.with(ALL);
        // Its near side is 0.4 blocks in front of the eye.
        Matrix4f pose = new Matrix4f().translation(0, -0.375f, -0.4f - 2.25f / 16);
        SolidBox box = SolidBox.of(all.polygons, maker);
        ScreenGrid usual = new ScreenGrid();
        usual.set(new Matrix4f(), new Matrix4f().perspective((float) Math.toRadians(70), 16 / 9f, 0.05f, 100), 1920, 1080);
        assertEquals(BackFaces.EYE_MOVES, usual.reach());
        assertTrue(box.seen(pose, all, new Matrix4f(), new Vector3f(), usual.reach()).polygons.length < 6);
        // A field of view of 110, widened by speed as far as the game does.
        ScreenGrid fast = new ScreenGrid();
        Matrix4f turned = new Matrix4f().rotateXYZ(0.3f, 2, 0);
        fast.set(turned, new Matrix4f().perspective((float) Math.toRadians(165), 16 / 9f, 0.05f, 100).mul(turned), 1920, 1080);
        assertTrue(fast.reach() > 0.8f && fast.reach() < 1);
        assertSame(all, box.seen(pose, all, new Matrix4f(), new Vector3f(), fast.reach()));
    }

    /** An edge straight on the screen counts only when it goes through the pixels' centres. */
    @Test
    void findsEdgesAlongPixels() {
        int size = 200;
        Matrix4f projection = new Matrix4f().perspective((float) Math.PI / 2, 1, 0.05f, 100);
        ScreenGrid level = new ScreenGrid();
        level.set(new Matrix4f(), projection, size, size);
        SolidBox.Maker maker = maker(4, false);
        SolidBox box = box(maker, ALL);
        // The near right edge is 4.25 pixels of the model from its middle; ten blocks away a pixel is a tenth of a block.
        float onCentre = 1.05f - 4.25f / 16;
        float near = -10 - 2.25f / 16;
        Matrix4f pose = new Matrix4f().translation(onCentre, 0.02f, near);
        assertTrue(box.alongPixels(pose, level));
        assertFalse(box.alongPixels(new Matrix4f().translation(onCentre + 0.04f, 0.02f, near), level));
        // Leaning a little, the edge crosses the centres instead of following them.
        assertFalse(box.alongPixels(new Matrix4f(pose).rotateZ(0.1f), level));
        Matrix4f down = new Matrix4f().rotateX(0.2f);
        ScreenGrid tilted = new ScreenGrid();
        tilted.set(down, new Matrix4f(projection).mul(down), size, size);
        assertFalse(box.alongPixels(pose, tilted));
    }

    @Test
    void centresAreMetWithinTheCardsPrecision() {
        assertTrue(ScreenGrid.meetsCentre(100.5f, 100.5f));
        assertTrue(ScreenGrid.meetsCentre(100.496f, 100.495f));
        assertTrue(ScreenGrid.meetsCentre(100.51f, 100.49f));
        assertFalse(ScreenGrid.meetsCentre(100.6f, 100.6f));
        assertFalse(ScreenGrid.meetsCentre(100, 101));
        assertFalse(ScreenGrid.meetsCentre(Float.NaN, 100.5f));
    }
}
