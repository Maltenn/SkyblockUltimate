package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;

/** The line along known ground to where the radar points. Nothing where no way is known; blocks in front hide it. */
final class HotspotWay {
    /** A last fall of more than this ends the line above it: below may be lava. */
    private static final double FALL = 4;
    private final WorldShapes.Handle shapes;
    private final WalkedPaths.Trail trail;
    private final GuideLines.Line ground;
    /** What was asked for last, for when another guide ends. */
    private Vec3 player, shore, target;
    private final int argb;
    private Route drawn = Route.NONE;
    private Vec3 end;

    HotspotWay(FeatureContext context, int argb) {
        this.argb = argb;
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.ROUTE);
        trail = context.service(WalkedPaths.class).trail();
        ground = context.own(context.service(GuideLines.class).join(context.featureId(),
                GuideLines.Rank.SEARCH, () -> lead(player, shore, target)));
    }

    /**
     * Ask often, also while the player stands still: ways load in the background, and another guide can go first.
     *
     * @param player null to hide the line
     * @param shore where to stand near the target, or null when only the target is known
     * @param target where the faint last stretch points, or null to hide the line
     */
    void lead(Vec3 player, Vec3 shore, Vec3 target) {
        this.player = player;
        this.shore = shore;
        this.target = target;
        Route way = Route.NONE;
        if (player == null || target == null) ground.rest();
        else if (!ground.waits()) {
            way = trail.to(player, shore == null ? target : shore);
            ground.lead(!way.isEmpty());
        }
        if (way == drawn && (way.isEmpty() || target.equals(end))) return;
        drawn = way;
        end = target;
        if (way.isEmpty()) {
            shapes.set(List.of());
            return;
        }
        Route dry = beforeFall(new Route(way.points(), way.joined(), target, way.ground()));
        List<Shape> lines = new ArrayList<>(dry.lines(argb, false));
        lines.addFirst(new Shape.Guide(dry.first(), false, dry.firm() ? argb : Route.faint(argb), false));
        shapes.set(lines);
    }

    /**
     * Some places in the Crimson lava are only reached by dropping up to 41 blocks. The line then ends at the ledge, and
     * only its faint last stretch points on. Ground the player walked stays as it is.
     */
    static Route beforeFall(Route way) {
        var points = way.points();
        int end = points.size() - 1;
        while (end > 0 && way.ground().get(end) == Ground.MAPPED && steep(points.get(end - 1), points.get(end))) end--;
        if (end < 0 || points.get(end).y() - points.getLast().y() <= FALL) return way;
        return new Route(points.subList(0, end + 1), way.joined(), way.target(), way.ground().subList(0, end + 1));
    }

    private static boolean steep(Vec3 from, Vec3 to) {
        return from.y() - to.y() > Math.hypot(from.x() - to.x(), from.z() - to.z());
    }
}
