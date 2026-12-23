package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.world.Footing;

/** A player on foot, one tick per step, so that the mod learns the ground they cover. */
public final class Walker implements Footing {
    private static final double PACE = 0.28;
    private final ReplayHarness game;
    private Vec3 feet;
    private boolean placed = true;

    public Walker(ReplayHarness game, Vec3 start) {
        this.game = game;
        feet = start;
        game.services().setFooting(this);
    }

    public Vec3 feet() {
        return feet;
    }

    /** As a warp does it: there at once, without a step between. */
    public Walker teleport(double x, double y, double z) {
        placed = true;
        feet = new Vec3(x, y, z);
        game.ticks(1);
        return this;
    }

    public Walker walk(double x, double z) {
        Vec3 from = feet;
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(x - from.x(), z - from.z()) / PACE));
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            feet = new Vec3(from.x() + (x - from.x()) * t, from.y(), from.z() + (z - from.z()) * t);
            game.ticks(1);
        }
        return this;
    }

    @Override
    public boolean read(Step into) {
        into.set(feet.x(), feet.y(), feet.z(), Kind.GROUND, placed, 0.75);
        placed = false;
        return true;
    }

    /** Unsure, so only the very same spot is joined. */
    @Override
    public boolean walkable(double x, double y, double z, double toX, double toY, double toZ) {
        return false;
    }

    @Override
    public boolean blocked(double x, double y, double z, double toX, double toY, double toZ) {
        return false;
    }
}
