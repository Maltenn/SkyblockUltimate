package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

/**
 * The room a drawn {@link Shape} may take up, seen from the camera, so a mark behind the player is not built at
 * all. Rather too large than too small: a mark that is wrongly kept costs a little, one wrongly left out is
 * missing. Reused for every shape of a frame, so it allocates nothing. The numbers are relative to the camera.
 */
public final class ShapeBounds {
    /** For line widths, which are pixels, and the sway of the view while walking: a share of the distance. */
    private static final double SWAY = 0.05, EDGE = 0.15;
    /** Blocks one letter of a text of scale 1 takes at most. The game font's widest letters are 9 pixels of a sixteenth. */
    private static final double LETTER = 10 / 16.0;
    /** The game's usual scale of a marker text. */
    private static final double TEXT = 0.32;
    /** " (12345m)" */
    private static final int DISTANCE_LETTERS = 10;
    /** The half width of a beam. */
    private static final double BEAM = 0.25;

    public double minX, minY, minZ, maxX, maxY, maxZ;
    private double camX, camY, camZ, focal = 1;
    private int height;

    /** @param focal screen pixels of one block at a depth of one, and the height of the picture in pixels */
    public void picture(double focal, int height) {
        this.focal = focal;
        this.height = height;
    }

    public void from(double x, double y, double z) {
        camX = x;
        camY = y;
        camZ = z;
    }

    /** False for a shape that is always drawn: it starts at the player, or follows an entity. */
    public boolean of(Shape shape, MarkerLook look) {
        minX = minY = minZ = Double.POSITIVE_INFINITY;
        maxX = maxY = maxZ = Double.NEGATIVE_INFINITY;
        switch (shape) {
            case Shape.Outline o -> add(o.box(), 0, 0, 0);
            case Shape.Slide s -> {
                add(s.from(), 0, 0, 0);
                add(s.to(), 0, 0, 0);
            }
            case Shape.Line l -> {
                add(l.from(), 0);
                add(l.to(), 0);
            }
            case Shape.Round r -> {
                Vec3 c = r.center();
                double up = r.sphere() ? r.radius() : 0;
                add(c.x() - r.radius(), c.y() - up, c.z() - r.radius());
                add(c.x() + r.radius(), c.y() + up, c.z() + r.radius());
            }
            case Shape.Beam b -> {
                add(b.base(), BEAM);
                add(b.base().x(), MarkerMath.beamTop(look, b.base().y()), b.base().z());
            }
            case Shape.Label t -> text(t.position(), t.text().length(), look);
            // The picture above it is drawn elsewhere.
            case Shape.Icon i -> text(i.plain().position(), Math.max(i.mark().length(), i.plain().text().length()), look);
            case Shape.Bar b -> {
                double scale = BarMesh.scale(b.marked(), distance(b.position()));
                add(b.position(), (BarMesh.WIDTH + (b.text().length() + 1) * LETTER * BarMesh.HEIGHT * 2) * scale);
            }
            case Shape.Quad q -> {
                add(q.a(), 0);
                add(q.b(), 0);
                add(q.c(), 0);
                add(q.d(), 0);
            }
            case Shape.Ghost g -> {
                for (Vec3 corner : g.corners()) {
                    for (Box part : g.boxes()) add(part, corner.x(), corner.y(), corner.z());
                }
            }
            case Shape.GhostHead g -> {
                for (Vec3 corner : g.corners()) add(Shape.GhostHead.HEAD, corner.x(), corner.y(), corner.z());
            }
            case Shape.Tag t -> {
                return false; // only the game knows where its entity is
            }
            case Shape.Arc a -> {
                return false;
            }
            case Shape.Guide g -> {
                return false;
            }
            case Shape.Lead l -> {
                return false;
            }
        }
        if (!(minX <= maxX)) return false;
        minX -= camX;
        minY -= camY;
        minZ -= camZ;
        maxX -= camX;
        maxY -= camY;
        maxZ -= camZ;
        double x = Math.max(-minX, maxX), y = Math.max(-minY, maxY), z = Math.max(-minZ, maxZ);
        double room = EDGE + SWAY * Math.sqrt(x * x + y * y + z * z);
        minX -= room;
        minY -= room;
        minZ -= room;
        maxX += room;
        maxY += room;
        maxZ += room;
        return true;
    }

    private void text(Vec3 at, int letters, MarkerLook look) {
        double d = distance(at);
        double scale = TEXT * MarkerMath.labelScale(look, d);
        // Letters are rounded to whole screen pixels, so they can be larger than that.
        if (height > 0) scale = Math.max(scale, 16 * MarkerMath.labelPixels(look, d, focal, height) * d / focal);
        add(at, (letters + DISTANCE_LETTERS) * LETTER * scale / 2 + scale);
    }

    private double distance(Vec3 at) {
        double x = at.x() - camX, y = at.y() - camY, z = at.z() - camZ;
        return Math.sqrt(x * x + y * y + z * z);
    }

    private void add(Box box, double x, double y, double z) {
        add(box.min().x() + x, box.min().y() + y, box.min().z() + z);
        add(box.max().x() + x, box.max().y() + y, box.max().z() + z);
    }

    private void add(Vec3 at, double around) {
        add(at.x() - around, at.y() - around, at.z() - around);
        add(at.x() + around, at.y() + around, at.z() + around);
    }

    private void add(double x, double y, double z) {
        minX = Math.min(minX, x);
        minY = Math.min(minY, y);
        minZ = Math.min(minZ, z);
        maxX = Math.max(maxX, x);
        maxY = Math.max(maxY, y);
        maxZ = Math.max(maxZ, z);
    }
}
