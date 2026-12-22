package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

final class RaceRecorder {
    record Point(MirrorPoint block, long millis) {}
    private boolean airborne;
    private final LandingDetector detector = new LandingDetector();
    private final List<Point> points = new ArrayList<>();

    void sample(Vec3 feet, long millis, long spacing) {
        if (feet == null || points.size() >= 200) return;
        var landing = detector.sample(feet, millis);
        var block = landing.orElseGet(() -> MirrorPoint.under(feet));
        if (!points.isEmpty()) {
            var previous = points.getLast().block();
            if (previous.equals(block)) return;
            if (previous.center().distanceTo(block.center()) < spacing) {
                // A stable landing is more useful than a nearby airborne breadcrumb.
                if (airborne && landing.isPresent() && points.size() > 1
                        && points.get(points.size() - 2).block().center().distanceTo(block.center()) >= spacing)
                    points.set(points.size() - 1, new Point(block, millis));
                if (landing.isPresent()) airborne = false;
                return;
            }
        }
        airborne = !points.isEmpty() && points.getLast().block().y() != block.y() && landing.isEmpty();
        points.add(new Point(block, millis));
    }

    List<Point> points() { return List.copyOf(points); }
}
