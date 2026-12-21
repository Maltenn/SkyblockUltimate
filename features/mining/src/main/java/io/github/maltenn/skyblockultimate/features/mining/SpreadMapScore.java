package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import java.util.Comparator;
import java.util.List;

final class SpreadMapScore {
    enum Tier { BEST, GOOD, REST }
    record Mark(Vec3 position, int score, int useful, Tier tier) {}
    record View(List<Mark> marks, Vec3 pick) {}

    private SpreadMapScore() {}

    static int score(VisibleBlock block, boolean faces) {
        return faces ? block.faces() : block.neighbours();
    }

    static View rank(List<VisibleBlock> blocks, boolean faces, int level, Vec3 eye, Look look,
                     Vec3 previous, int max) {
        if (blocks.isEmpty()) return new View(List.of(), null);
        var scores = blocks.stream().mapToInt(b -> score(b, faces)).summaryStatistics();
        int best = scores.getMax();
        boolean equal = best == scores.getMin();
        int cap = level < 0 ? 26 : level == 0 ? 0 : Math.ceilDiv(3 + 3 * level, 100);
        double yaw = Math.toRadians(look.yaw()), pitch = Math.toRadians(look.pitch());
        Vec3 aim = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        var order = Comparator.comparingInt(Mark::useful).thenComparingInt(Mark::score).reversed()
                .thenComparingDouble(m -> angleCost(m.position(), eye, aim))
                .thenComparingDouble(m -> m.position().add(.5, .5, .5).distanceTo(eye));
        var marks = blocks.stream().map(b -> {
            int n = score(b, faces);
            Tier tier = equal ? Tier.GOOD : n * 10 >= best * 9 ? Tier.BEST
                    : n * 10 >= best * 6 ? Tier.GOOD : Tier.REST;
            return new Mark(b.position(), n, Math.min(n, cap), tier);
        }).sorted(order).limit(max).toList();
        Vec3 pick = equal ? null : marks.stream()
                .filter(m -> m.position().equals(previous) && best - m.score() < 2)
                .findFirst().orElse(marks.getFirst()).position();
        return new View(marks, pick);
    }

    // Smaller angular separation has larger cosine, independently of distance.
    private static double angleCost(Vec3 p, Vec3 eye, Vec3 aim) {
        Vec3 c = p.add(.5, .5, .5);
        double dot = (c.x() - eye.x()) * aim.x() + (c.y() - eye.y()) * aim.y() + (c.z() - eye.z()) * aim.z();
        return -dot / Math.max(1e-9, c.distanceTo(eye));
    }
}
