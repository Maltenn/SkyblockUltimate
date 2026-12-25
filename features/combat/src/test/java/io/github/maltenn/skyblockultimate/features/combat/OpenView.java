package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.PathHit;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import java.util.List;
import java.util.Optional;

/** A view with nothing in the way until {@link #wall} is set. */
final class OpenView implements VisibleBlocks {
    boolean wall;

    @Override public boolean available() { return true; }
    @Override public Optional<PathHit> pathHit(List<Vec3> points) {
        return wall ? Optional.of(new PathHit(0, points.getFirst(), points.getFirst())) : Optional.empty();
    }
}
