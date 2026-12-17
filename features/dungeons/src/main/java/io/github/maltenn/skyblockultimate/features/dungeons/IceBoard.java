package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;

record IceBoard(int n, int y, int x, int z, List<Tile> tiles, Cell entry, Cell exit, boolean obstaclesRead) {
    enum Tile { FREE, BLOCKED, WALKED }
    enum Axis {
        X, Z;

        Cell edge(int n, int side) {
            return this == X ? new Cell(side, n / 2) : new Cell(n / 2, side);
        }
    }

    record Cell(int x, int z) {
        int index(int n) { return z * n + x; }
    }

    IceBoard {
        tiles = List.copyOf(tiles);
    }

    int number() { return n / 2; }

    boolean sameSquare(IceBoard other) {
        return other != null && n == other.n && x == other.x && y == other.y && z == other.z;
    }

    Tile tile(Cell c) {
        return c.x < 0 || c.z < 0 || c.x >= n || c.z >= n ? Tile.BLOCKED : tiles.get(c.index(n));
    }

    Vec3 centre(Cell c) {
        return new Vec3(x + c.x + .5, y + 1.02, z + c.z + .5);
    }

    Optional<Cell> cellAt(Vec3 player) {
        double dx = player.x() - x;
        double dz = player.z() - z;
        if (Math.abs(player.y() - y - 1) <= .5 && dx >= 0 && dx < n && dz >= 0 && dz < n) {
            return Optional.of(new Cell((int) dx, (int) dz));
        }
        return Optional.empty();
    }

    double distance(Vec3 feet) {
        return feet.distanceTo(new Vec3(Math.clamp(feet.x(), x, x + n), y + 1,
                Math.clamp(feet.z(), z, z + n)));
    }

    IceBoard oriented(Cell start, Cell end) {
        return new IceBoard(n, y, x, z, tiles, start, end, obstaclesRead);
    }
}
