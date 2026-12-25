package io.github.maltenn.skyblockultimate.core.world;

/**
 * Tells which marks cannot be on screen, so nothing is built for them. A cone around the whole picture and
 * {@link #SLACK} more: turning the camera around the look leaves it as it is, and the tilt of a hit or of walking,
 * which the game adds only while drawing, stays inside the slack. In doubt a mark counts as seen.
 */
public final class ViewCone {
    /** Degrees around the picture. A hit tilts the view by at most 14, walking by less than one. */
    static final double SLACK = 16;
    /** Long shapes are looked at in pieces of this half length. */
    private static final double PIECE = 12;
    private static final int PIECES = 40;

    private double x, y, z, dx, dy, dz, sin, cos;
    private boolean everything = true;

    /** Until the next {@link #look} every mark counts as seen. */
    public void open() {
        everything = true;
    }

    /**
     * @param dx the look, of length 1
     * @param width tangent of half the picture's horizontal angle
     * @param height tangent of half its vertical angle
     */
    public void look(double x, double y, double z, double dx, double dy, double dz, double width, double height) {
        double half = Math.toDegrees(Math.atan(Math.hypot(width, height))) + SLACK;
        everything = !(width > 0 && height > 0 && half < 88);
        if (everything) return;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
        sin = Math.sin(Math.toRadians(half));
        cos = Math.cos(Math.toRadians(half));
    }

    /** Whether anything within {@code radius} of this point may be on screen. */
    public boolean sees(double px, double py, double pz, double radius) {
        if (everything) return true;
        double vx = px - x, vy = py - y, vz = pz - z;
        double along = vx * dx + vy * dy + vz * dz;
        double beside = Math.sqrt(Math.max(0, vx * vx + vy * vy + vz * vz - along * along));
        // Never more than the real distance to the cone. "Not above" also keeps what is not a number.
        return !(beside * cos - along * sin > radius);
    }

    /** Whether a straight piece, this thick on each side, may be on screen. */
    public boolean sees(double ax, double ay, double az, double bx, double by, double bz, double radius) {
        if (everything) return true;
        double length = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        int pieces = (int) Math.clamp(Math.ceil(length / (2 * PIECE)), 1, PIECES);
        double reach = radius + length / (2 * pieces);
        for (int i = 0; i < pieces; i++) {
            double t = (i + .5) / pieces;
            if (sees(ax + (bx - ax) * t, ay + (by - ay) * t, az + (bz - az) * t, reach)) return true;
        }
        return false;
    }
}
