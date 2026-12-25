package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Kind;
import io.github.maltenn.skyblockultimate.features.world.AreaSearch.Goal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/** Names of areas the player has not been to, where they begin. */
final class AreaSigns {
    static final double RANGE = 40;
    private static final int SHOWN = 3;
    /** Lines of sight looked along at a time. */
    private static final int TRIED = 8;
    private static final double EYES = 1.62, ABOVE = 2.2, CLEAR = 12;
    private static final int COLOR = 0xD8E2FF, FAINT = 0x50;

    /**
     * @param here the sidebar's area, "" while unknown
     * @param led the place a line leads to, or null: it has a mark of its own
     * @param search over the player's own and the bundled areas
     */
    record Situation(String island, String here, Goal led, AreaSearch search) {}

    private record Area(Goal goal, List<Point> points) {}
    private record Sign(String name, Vec3 at, double distance) {}

    private final FeatureContext context;
    private final Settings settings;
    private final PlayerPosition player;
    private final VisibleBlocks sight;
    private final Supplier<Situation> now;
    /** Entered while the game runs, also with learning off. */
    private final Set<String> been;
    private final WorldShapes.Handle shapes;
    private Subscription timer;
    private List<Area> areas;
    private List<Shape> drawn = List.of();

    AreaSigns(FeatureContext context, Set<String> been, Supplier<Situation> now) {
        this.context = context;
        this.been = been;
        this.now = now;
        settings = context.service(Settings.class);
        player = context.service(PlayerPosition.class);
        sight = context.service(VisibleBlocks.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(settings.onChange(AreaGuide.SIGNS, ignored -> toggle()));
        context.own(settings.onChange(AreaGuide.SIGNS_SMALL, ignored -> changed()));
        toggle();
    }

    private void toggle() {
        if (timer != null) timer.close();
        timer = settings.get(AreaGuide.SIGNS) ? context.scheduler().every(10, this::step) : null;
        changed();
    }

    /** Other areas count from now on. */
    void changed() {
        areas = null;
        if (timer == null) show(List.of());
    }

    /** Another island or server: what is drawn belongs to the last one. */
    void moved() {
        areas = null;
        show(List.of());
    }

    private static String key(String island, String name) { return island + "|" + AreaAtlas.fold(name); }

    private void step() {
        var at = now.get();
        if (!at.here.isEmpty() && been.add(key(at.island, at.here))) areas = null;
        Vec3 feet = player.feet().orElse(null);
        // Right after a warp nobody knows yet where the player stands.
        if (feet == null || at.here.isEmpty() || player.blinded()) {
            show(List.of());
            return;
        }
        if (areas == null) areas = areas(at);
        var near = new ArrayList<Sign>();
        for (Area area : areas) {
            if (area.goal.equals(at.led)) continue;
            Point point = area.points.stream().min(Comparator.comparingDouble(p -> p.distance(feet))).orElseThrow();
            double distance = point.distance(feet);
            if (distance <= RANGE) near.add(new Sign(area.goal.name(), new Vec3(point.x() + .5, point.y() + ABOVE, point.z() + .5), distance));
        }
        near.sort(Comparator.comparingDouble(Sign::distance));
        var signs = new ArrayList<Shape>();
        Vec3 eyes = feet.add(0, EYES, 0);
        for (Sign sign : near.subList(0, Math.min(TRIED, near.size()))) {
            if (sight.pathHit(List.of(eyes, sign.at)).isPresent()) continue;
            signs.add(new Shape.Label(sign.at, sign.name, alpha(sign.distance) << 24 | COLOR, false, false));
            if (signs.size() == SHOWN) break;
        }
        show(signs);
    }

    private List<Area> areas(Situation at) {
        boolean small = settings.get(AreaGuide.SIGNS_SMALL);
        return at.search.on(at.island).stream()
                .filter(goal -> !goal.own() && (goal.kind() == Kind.AREA || small && goal.kind() == Kind.INSIDE))
                .filter(goal -> !been.contains(key(at.island, goal.name())))
                .map(goal -> new Area(goal, at.search.points(goal))).toList();
    }

    /** Solid close by and faint at the end of the range. */
    static int alpha(double distance) {
        double far = Math.clamp((distance - CLEAR) / (RANGE - CLEAR), 0, 1);
        return (int) Math.round(0xFF - far * (0xFF - FAINT));
    }

    private void show(List<Shape> next) {
        if (next.equals(drawn)) return;
        drawn = List.copyOf(next);
        shapes.set(drawn);
    }
}
