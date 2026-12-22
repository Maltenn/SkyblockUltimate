package io.github.maltenn.skyblockultimate.platform.render;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Leaves out the faces of an item that point away from the camera. The graphics card throws those away
 * after the client thread has worked out their corners; an item is drawn from many small faces, one per
 * edge pixel, and about half of them always point away.
 */
final class BackFaces {
    /** View bobbing moves the eye by at most 0.12 blocks from where the game places everything around. */
    static final float EYE_MOVES = 0.3f;

    private final Matrix4f inverse = new Matrix4f();
    private final Vector3f eye = new Vector3f();
    private final List<BakedQuad> kept = new ArrayList<>();

    /** The quads that may face an eye near the origin. The list is only good until the next call. */
    List<BakedQuad> facing(Matrix4fc pose, List<BakedQuad> quads, Predicate<BakedQuad> oneSided) {
        // A mirrored item shows its other side; one squeezed flat has no sides to tell apart.
        if (quads.size() < 2 || !(pose.determinant3x3() > 1e-9f)) return quads;
        pose.invert(inverse);
        inverse.transformPosition(eye.zero());
        float margin = EYE_MOVES * stretch(inverse);
        kept.clear();
        for (int i = 0; i < quads.size(); i++) {
            BakedQuad quad = quads.get(i);
            if (!facesAway(quad.position0(), quad.position1(), quad.position2(), quad.position3(), eye, margin)
                    || !oneSided.test(quad)) {
                kept.add(quad);
            }
        }
        return kept.size() == quads.size() ? quads : kept;
    }

    /** At least as long as anything of length 1 becomes. */
    private static float stretch(Matrix4fc m) {
        return (float) Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02() + m.m10() * m.m10()
                + m.m11() * m.m11() + m.m12() * m.m12() + m.m20() * m.m20() + m.m21() * m.m21()
                + m.m22() * m.m22());
    }

    /** Corners run counterclockwise seen from the front. True only when every eye within the margin is behind. */
    static boolean facesAway(Vector3fc a, Vector3fc b, Vector3fc c, Vector3fc d, Vector3fc eye, float margin) {
        float ux = c.x() - a.x();
        float uy = c.y() - a.y();
        float uz = c.z() - a.z();
        float vx = d.x() - b.x();
        float vy = d.y() - b.y();
        float vz = d.z() - b.z();
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float behind = nx * (a.x() - eye.x()) + ny * (a.y() - eye.y()) + nz * (a.z() - eye.z());
        return behind > 0 && behind * behind > margin * margin * (nx * nx + ny * ny + nz * nz);
    }
}
