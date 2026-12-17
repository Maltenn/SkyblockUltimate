package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;

final class BugFilter {
    private BugFilter() {}

    static boolean blocked(Vec3 p, List<Box> bodies, List<Vec3> tags, List<Vec3> heads, Optional<Vec3> self) {
        if (self.isPresent() && self.get().distanceTo(p) <= 2) return true;
        for (var box : bodies) {
            if (p.x() >= box.min().x() - .6 && p.x() <= box.max().x() + .6
                    && p.y() >= box.min().y() - .6 && p.y() <= box.max().y() + .6
                    && p.z() >= box.min().z() - .6 && p.z() <= box.max().z() + .6) return true;
        }
        for (var tag : tags) {
            if (p.y() >= tag.y() - 3 && p.y() <= tag.y() + .5
                    && Math.hypot(p.x() - tag.x(), p.z() - tag.z()) <= .8) return true;
        }
        for (var head : heads) {
            if (head.distanceTo(p) <= 1.5) return true;
        }
        return false;
    }
}
