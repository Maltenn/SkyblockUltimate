package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Draws your own waypoints on the island you are on (roadmap area 1): a beam to find it from afar,
 * an outline on the block and its name with the distance. Waypoints mark places, not entities, so
 * they show through walls. Added with {@code /sbu waypoint add <name>} where you stand.
 */
@RegisterFeature(id = "world.waypoints")
public final class WaypointMarkers implements Feature {
    public static final Setting<Boolean> BEAMS = Setting.toggle("world.waypoints.beams", true);

    @Override
    public void activate(FeatureContext context) {
        Waypoints waypoints = context.service(Waypoints.class);
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        WorldShapes.Handle shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.PERSONAL);
        Runnable redraw = () -> shapes.set(shapes(place(values), waypoints,
                settings.get(BEAMS), values.get(OrderedRoute.ROUTES).isPresent()));
        redraw.run();
        context.own(waypoints.onChange(redraw));
        context.own(values.observe(OrderedRoute.ROUTES, ignored -> redraw.run()));
        context.own(values.observe(SkyblockValues.ISLAND, island -> redraw.run()));
        context.own(values.observe(SkyblockValues.MINESHAFT_LAYOUT, layout -> redraw.run()));
        context.own(values.observe(SkyblockValues.GUEST, guest -> redraw.run()));
        context.own(settings.onChange(BEAMS, v -> redraw.run()));
    }

    /** Empty on another player's island or Garden: the waypoints kept for it mark places on your own. */
    static Optional<String> place(Values values) {
        return values.get(SkyblockValues.ISLAND).filter(id -> !values.get(SkyblockValues.GUEST).orElse(false));
    }

    static List<Shape> shapes(Optional<String> island, Waypoints waypoints, boolean beams) {
        return shapes(island, waypoints, beams, false);
    }

    static List<Shape> shapes(Optional<String> island, Waypoints waypoints, boolean beams, boolean hideRouteStops) {
        if (island.isEmpty()) {
            return List.of();
        }
        List<Shape> shapes = new ArrayList<>();
        List<Waypoint> saved = waypoints.savedOn(island.get());
        Set<String> hidden = hideRouteStops ? RouteBook.stopNames(RouteBook.from(saved)) : Set.of();
        for (Waypoint w : saved) {
            if (!w.shown()) continue;
            if (RouteBook.parse(w.name()).map(p -> RouteBook.reserved(p.key())).orElse(false)) continue;
            if (!hidden.isEmpty() && hidden.contains(w.name().toLowerCase(Locale.ROOT))) continue;
            if (w.mark().box()) {
                shapes.add(new Shape.Outline(Box.block(w.x(), w.y(), w.z()), w.argb(), w.mark() != Waypoint.Mark.OUTLINE, true));
            }
            if (beams && w.mark().beam()) {
                shapes.add(new Shape.Beam(w.center().add(0, 0.5, 0), w.argb()));
            }
            shapes.add(new Shape.Label(w.center().add(0, 1.5, 0), // The opacity is the marker's. A faint box keeps a name you can read.
                    w.name(), w.argb() | 0xFF000000, true, true));
        }
        return shapes;
    }
}
