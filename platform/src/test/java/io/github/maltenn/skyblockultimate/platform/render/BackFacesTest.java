package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class BackFacesTest {
    private static final Vector3f A = new Vector3f(0, 0, 0);
    private static final Vector3f B = new Vector3f(1, 0, 0);
    private static final Vector3f C = new Vector3f(1, 1, 0);
    private static final Vector3f D = new Vector3f(0, 1, 0);

    /** Counterclockwise seen from +z. */
    private static BakedQuad front() {
        return new BakedQuad(A, B, C, D, 0, 0, 0, 0, Direction.SOUTH, null);
    }

    private static BakedQuad back() {
        return new BakedQuad(A, D, C, B, 0, 0, 0, 0, Direction.NORTH, null);
    }

    @Test
    void keepsTheSideTowardsTheEye() {
        BakedQuad front = front();
        BakedQuad back = back();
        BackFaces faces = new BackFaces();
        assertEquals(List.of(front), faces.facing(new Matrix4f().translation(0, 0, -5), List.of(front, back), q -> true));
        assertEquals(List.of(back), faces.facing(new Matrix4f().translation(0, 0, 5), List.of(front, back), q -> true));
    }

    @Test
    void keepsBothSidesOfAThingDrawnFromBothSides() {
        List<BakedQuad> quads = List.of(front(), back());
        assertSame(quads, new BackFaces().facing(new Matrix4f().translation(0, 0, -5), quads, q -> false));
    }

    @Test
    void leavesMirroredAndFlattenedItemsAlone() {
        List<BakedQuad> quads = List.of(front(), back());
        BackFaces faces = new BackFaces();
        assertSame(quads, faces.facing(new Matrix4f().translation(0, 0, -5).scale(-1, 1, 1), quads, q -> true));
        assertSame(quads, faces.facing(new Matrix4f().translation(0, 0, -5).scale(1, 1, 0), quads, q -> true));
    }

    @Test
    void keepsBothSidesSeenEdgeOnBecauseTheEyeBobs() {
        List<BakedQuad> quads = List.of(front(), back());
        assertSame(quads, new BackFaces().facing(new Matrix4f().translation(0, -5, -0.2f), quads, q -> true));
    }

    @Test
    void noEyeNearTheOriginEverSeesALeftOutFace() {
        Random random = new Random(987);
        BackFaces faces = new BackFaces();
        int left = 0;
        for (int i = 0; i < 20_000; i++) {
            float size = 0.05f + random.nextFloat() * 2;
            Matrix4f pose = new Matrix4f()
                    .translation(random.nextFloat() * 12 - 6, random.nextFloat() * 6 - 3, random.nextFloat() * 12 - 6)
                    .rotateXYZ(random.nextFloat() * 7, random.nextFloat() * 7, random.nextFloat() * 7)
                    .scale(size, size * (0.5f + random.nextFloat()), size);
            List<BakedQuad> quads = List.of(front(), back());
            List<BakedQuad> gone = new ArrayList<>(quads);
            gone.removeAll(faces.facing(pose, quads, q -> true));
            assertTrue(gone.size() < 2);
            left += gone.size();
            Vector3f eye = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f)
                    .normalize(0.17f);
            for (BakedQuad quad : gone) assertFalse(seen(pose, quad, eye));
        }
        assertTrue(left > 15_000, "left out " + left);
    }

    private static boolean seen(Matrix4f pose, BakedQuad quad, Vector3f eye) {
        Vector3f a = pose.transformPosition(quad.position0(), new Vector3f());
        Vector3f b = pose.transformPosition(quad.position1(), new Vector3f());
        Vector3f c = pose.transformPosition(quad.position2(), new Vector3f());
        Vector3f normal = b.sub(a).cross(c.sub(a));
        return normal.dot(eye.sub(a, new Vector3f())) > 0;
    }
}
