package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.collect.LeadLine;
import java.util.List;

/**
 * The mark and the line to the place of the step to do now, for whatever has steps: a guide, an island chapter, a quest.
 * A place can have several doors, and the best one on foot is taken.
 */
final class StepWay {
    /** Close enough to count as having been there, and entrances compared by the way to them. */
    static final double THERE = 5;
    private static final int DOORS = 3;

    private final Values values;
    private final Settings settings;
    private final Setting<Boolean> shown;
    private final int color;
    private final Waypoints waypoints;
    private final WalkedPaths paths;
    private final GuideLines.Line ground;
    private final LeadLine line;
    private WalkedPaths.Trail trail;
    private AreaReach reach;
    private Subscription marker;
    private List<Point> places = List.of();
    private String name = "";
    /** Which of the places the line goes to, and the one that has the mark. */
    private Point target, marked;

    /**
     * @param shown the player's switch for mark and line
     * @param walk called when the line's turn changes
     */
    StepWay(FeatureContext context, Setting<Boolean> shown, int color, Runnable walk) {
        this.shown = shown;
        this.color = color;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        waypoints = context.service(Waypoints.class);
        paths = context.service(WalkedPaths.class);
        line = new LeadLine(context);
        ground = context.own(context.service(GuideLines.class).join(context.featureId(), GuideLines.Rank.STARTED, walk));
    }

    /** Where a bundled place can be entered, or nothing on another island. */
    static List<Point> doors(Values values, String here, String island, AreaPlaces.Kind kind, String name) {
        // The Alpha network can have a newer map.
        if (!here.equals(island) || values.get(SkyblockValues.ALPHA).orElse(false)) return List.of();
        return AreaPlaces.on(island).stream().filter(place -> place.kind() == kind && place.name().equals(name))
                .findFirst().map(AreaPlaces.Place::points).orElse(List.of());
    }

    /** Where the step can be done on this island: empty for one that is done elsewhere or anywhere. */
    void go(String name, List<Point> places) {
        this.places = places;
        if (target != null && !places.contains(target) || !this.name.equals(name)) rest();
        this.name = name;
    }

    /** Blocks to the nearest of them, or null without one. */
    Double away(Vec3 feet) {
        return feet == null || places.isEmpty() ? null
                : places.stream().mapToDouble(place -> place.distance(feet)).min().orElseThrow();
    }

    /** Also while the player stands still: ways load in the background, and another guide can go first. */
    void lead(Vec3 feet) {
        if (!settings.get(shown)) {
            rest();
            return;
        }
        if (trail == null) {
            trail = paths.trail();
            reach = new AreaReach(paths);
        }
        boolean waits = ground.waits();
        if (target == null) target = waits ? AreaReach.near(feet, places).getFirst() : reach.best(feet, places, DOORS).point();
        else if (!waits && places.size() > 1) {
            // Ways load late and doors are on all sides: another one can turn out nearer.
            var best = reach.best(feet, places, DOORS);
            if (best.beats(reach.to(feet, target))) target = best.point();
        }
        if (!target.equals(marked)) {
            if (marker != null) marker.close();
            marked = target;
            marker = waypoints.temporary(values.get(SkyblockValues.ISLAND).orElseThrow(),
                    new Waypoint(name, target.x(), target.y(), target.z(), color));
        }
        Route way = waits ? Route.NONE : trail.to(feet, new Vec3(target.x() + .5, target.y() + .5, target.z() + .5));
        if (!waits) ground.lead(!way.isEmpty());
        line.show(way, color);
    }

    void rest() {
        if (marker != null) marker.close();
        marker = null;
        target = marked = null;
        line.show(Route.NONE, color);
        ground.rest();
    }
}
