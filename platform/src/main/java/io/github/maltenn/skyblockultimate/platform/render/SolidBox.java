package io.github.maltenn.skyblockultimate.platform.render;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/**
 * A closed box without holes: whoever stands outside it sees at most three of its sides, and those cover the
 * other three. The game builds all six and has the graphics card draw them.
 */
public final class SolidBox {
    /** Makes a box again with only some of its sides. */
    @FunctionalInterface
    public interface Maker {
        ModelPart.Cube with(Set<Direction> sides);
    }

    /** A box that knows its maker, which does not hold on to the box. */
    public interface Made {
        Maker sbu$maker();
    }

    private final float[] low;
    private final float[] high;
    /** Which direction the game calls each side; two for each of x, y and z: the low one, then the high one. */
    private final Direction[] sides;
    private final Maker maker;
    /** The box to build, by the bits of the sides left out. */
    private final ModelPart.Cube[] kept = new ModelPart.Cube[64];

    private SolidBox(float[] low, float[] high, Direction[] sides, Maker maker) {
        this.low = low;
        this.high = high;
        this.sides = sides;
        this.maker = maker;
    }

    /** Null for anything but six flat sides that close a box with room inside. */
    static SolidBox of(ModelPart.Polygon[] polygons, Maker maker) {
        if (polygons.length != 6) return null;
        float[] low = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
        float[] high = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (ModelPart.Polygon polygon : polygons) {
            for (ModelPart.Vertex corner : polygon.vertices()) {
                for (int axis = 0; axis < 3; axis++) {
                    low[axis] = Math.min(low[axis], at(corner, axis));
                    high[axis] = Math.max(high[axis], at(corner, axis));
                }
            }
        }
        ModelPart.Polygon[] sides = new ModelPart.Polygon[6];
        for (int axis = 0; axis < 3; axis++) {
            if (!(low[axis] < high[axis])) return null;
            for (ModelPart.Polygon polygon : polygons) {
                if (covers(polygon, axis, low[axis], low, high)) sides[axis * 2] = polygon;
                if (covers(polygon, axis, high[axis], low, high)) sides[axis * 2 + 1] = polygon;
            }
        }
        for (ModelPart.Polygon side : sides) if (side == null) return null;
        Direction[] names = new Direction[6];
        for (Direction direction : Direction.values()) {
            ModelPart.Polygon[] made = maker.with(EnumSet.of(direction)).polygons;
            // A box that another mod changed after it was made is built as it is.
            int side = made.length == 1 ? indexOf(made[0], sides) : -1;
            if (side < 0 || names[side] != null) return null;
            names[side] = direction;
        }
        return new SolidBox(low, high, names, maker);
    }

    private static int indexOf(ModelPart.Polygon polygon, ModelPart.Polygon[] sides) {
        for (int i = 0; i < sides.length; i++) {
            if (polygon.normal().equals(sides[i].normal())
                    && Arrays.equals(polygon.vertices(), sides[i].vertices())) {
                return i;
            }
        }
        return -1;
    }

    /** Four corners at {@code place} on this axis, one in each corner of the box's outline there. */
    private static boolean covers(ModelPart.Polygon polygon, int axis, float place, float[] low, float[] high) {
        if (polygon.vertices().length != 4) return false;
        int corners = 0;
        for (ModelPart.Vertex corner : polygon.vertices()) {
            if (at(corner, axis) != place) return false;
            int which = 0;
            for (int other = 0; other < 3; other++) {
                if (other == axis) continue;
                float value = at(corner, other);
                if (value != low[other] && value != high[other]) return false;
                which = which * 2 + (value == high[other] ? 1 : 0);
            }
            corners |= 1 << which;
        }
        return corners == 15;
    }

    private static float at(ModelPart.Vertex corner, int axis) {
        return axis == 0 ? corner.worldX() : axis == 1 ? corner.worldY() : corner.worldZ();
    }

    /**
     * Whether an edge of the box runs exactly along a row or column of pixels, through their centres. The near and
     * the far side both cover those pixels, equally far away, and the game shows the one it draws last: a line in the
     * colour of the far side. It takes an edge that is straight on the screen, as when looking exactly level.
     */
    boolean alongPixels(Matrix4fc pose, ScreenGrid screen) {
        for (int axis = 0; axis < 3; axis++) {
            int straight = screen.straight(pose.get(axis, 0), pose.get(axis, 1), pose.get(axis, 2));
            if (straight < 0) continue;
            int second = (axis + 1) % 3;
            int third = (axis + 2) % 3;
            float[] corner = new float[3];
            for (int edge = 0; edge < 4; edge++) {
                corner[second] = (edge & 1) == 0 ? low[second] : high[second];
                corner[third] = (edge & 2) == 0 ? low[third] : high[third];
                corner[axis] = low[axis];
                float from = screen.pixel(pose, corner, straight);
                corner[axis] = high[axis];
                if (ScreenGrid.meetsCentre(from, screen.pixel(pose, corner, straight))) return true;
            }
        }
        return false;
    }

    /**
     * The box with the sides that an eye near the origin may see. All of them when the eye may be inside or closer than
     * {@code reach}, where the game cuts off what is too near and shows the far sides through the gap.
     */
    ModelPart.Cube seen(Matrix4fc pose, ModelPart.Cube all, Matrix4f inverse, Vector3f eye, float reach) {
        if (!(Math.abs(pose.determinant3x3()) > 1e-9f)) return all;
        pose.invert(inverse);
        inverse.transformPosition(eye.zero());
        int away = 0;
        boolean outside = false;
        for (int axis = 0; axis < 3; axis++) {
            float place = eye.get(axis);
            // How far the eye's movement can carry it along this axis of the box.
            float stretch = (float) Math.sqrt(inverse.get(0, axis) * inverse.get(0, axis)
                    + inverse.get(1, axis) * inverse.get(1, axis) + inverse.get(2, axis) * inverse.get(2, axis));
            float margin = BackFaces.EYE_MOVES * stretch;
            float close = reach * stretch;
            if (place > low[axis] + margin) away |= 1 << axis * 2;
            if (place < high[axis] - margin) away |= 1 << axis * 2 + 1;
            outside |= place > high[axis] + close || place < low[axis] - close;
        }
        if (!outside || away == 0) return all;
        ModelPart.Cube seen = kept[away];
        if (seen == null) {
            Set<Direction> left = EnumSet.noneOf(Direction.class);
            for (int side = 0; side < 6; side++) if ((away & 1 << side) == 0) left.add(sides[side]);
            seen = kept[away] = maker.with(left);
        }
        return seen;
    }
}
