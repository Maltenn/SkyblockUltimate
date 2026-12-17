package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Set;

/** World coordinates. Missing floor inside the rectangle also counts as wall. */
record SilverfishBoard(int x, int z, int width, int depth, int y, Set<Cell> free,
                       boolean obstaclesRead, Set<Cell> exits, boolean exact) {
    SilverfishBoard {
        free = Set.copyOf(free);
        exits = Set.copyOf(exits);
    }

    record Cell(int x, int z) {
        Cell step(Dir dir) {
            return new Cell(x + dir.dx, z + dir.dz);
        }
    }

    enum Dir {
        NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);
        final int dx, dz;

        Dir(int dx, int dz) {
            this.dx = dx;
            this.dz = dz;
        }

        Dir opposite() {
            return values()[(ordinal() + 2) % 4];
        }
    }

    Vec3 centre(Cell c) {
        return new Vec3(c.x + .5, y + 1.02, c.z + .5);
    }

    static Cell cellAt(Vec3 p) {
        return new Cell((int) Math.floor(p.x()), (int) Math.floor(p.z()));
    }

    boolean inside(Cell c) {
        return c.x >= x && c.z >= z && c.x < x + width && c.z < z + depth;
    }

    boolean open(Cell c) {
        return inside(c) && free.contains(c);
    }

    boolean certain() {
        return exact && obstaclesRead;
    }
}
