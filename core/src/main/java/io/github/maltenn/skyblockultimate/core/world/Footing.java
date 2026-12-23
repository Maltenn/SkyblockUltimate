package io.github.maltenn.skyblockultimate.core.world;

/** How the player moves and what stands in the way, read by the platform for {@link WalkedPathBook}. */
public interface Footing {
    /** HELD is swimming or climbing. CARRIED is flying, gliding, riding or spectating: not the player's own legs. */
    enum Kind { GROUND, HELD, AIR, CARRIED }

    /** Filled in place, so that a read allocates nothing. */
    final class Step {
        public double x, y, z;
        public Kind kind = Kind.CARRIED;
        /** The position changed between two ticks, so the server or another mod put the player here. */
        public boolean placed;
        /** The most blocks legs can cover sideways in one tick right now. */
        public double reach;

        public void set(double x, double y, double z, Kind kind, boolean placed, double reach) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.kind = kind;
            this.placed = placed;
            this.reach = reach;
        }
    }

    /** False without a player or when the read does not work; nothing is learned then. */
    boolean read(Step into);

    /** Whether a player fits along the straight line and has ground under it all the way. False if unsure. */
    boolean walkable(double x, double y, double z, double toX, double toY, double toZ);

    /** Whether a block now closes the straight line. False if unsure. */
    boolean blocked(double x, double y, double z, double toX, double toY, double toZ);
}
