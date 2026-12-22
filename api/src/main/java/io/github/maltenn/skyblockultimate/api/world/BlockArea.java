package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Optional;

/** Immutable block ids in increasing world coordinates, X fastest, then Y, then Z.
 * Repeated ids share string references. Air is minecraft:air. */
@Experimental
public record BlockArea(Vec3 min, int sizeX, int sizeY, int sizeZ, List<String> ids) {
    public BlockArea {
        if (sizeX < 1 || sizeY < 1 || sizeZ < 1 || sizeX > 1024 || sizeY > 1024 || sizeZ > 1024
                || sizeX * sizeY * sizeZ > 1024 || ids.size() != sizeX * sizeY * sizeZ
                || min.x() != (int) min.x() || min.y() != (int) min.y() || min.z() != (int) min.z()) {
            throw new IllegalArgumentException("Invalid block area");
        }
        ids = List.copyOf(ids);
    }

    public boolean contains(int x, int y, int z) {
        return x >= min.x() && x < min.x() + sizeX && y >= min.y() && y < min.y() + sizeY
                && z >= min.z() && z < min.z() + sizeZ;
    }

    public Optional<String> at(int x, int y, int z) {
        if (!contains(x, y, z)) return Optional.empty();
        return Optional.of(ids.get(x - (int) min.x() + sizeX * (y - (int) min.y() + sizeY * (z - (int) min.z()))));
    }
}
