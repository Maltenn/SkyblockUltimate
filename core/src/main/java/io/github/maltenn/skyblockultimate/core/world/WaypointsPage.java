package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.core.ui.page.ListPage;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoint.Mark;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.Swatch;
import java.util.List;
import java.util.Locale;

/**
 * The waypoints of one island ({@code /sbu waypoint edit}). Places themselves are set with
 * {@code /sbu waypoint add}.
 */
public final class WaypointsPage extends ListPage {
    private final Waypoints waypoints;
    private final String island;

    public WaypointsPage(Waypoints waypoints, String island) {
        super(new Saved(waypoints, island));
        this.waypoints = waypoints;
        this.island = island;
    }

    /** The chosen waypoint, or null on an island without any. */
    public Waypoint chosen() {
        return entry() == null ? null : waypoints.savedOn(island).stream()
                .filter(p -> p.name().equals(entry().id())).findFirst().orElse(null);
    }

    public Segmented marks() {
        return (Segmented) control("marker");
    }

    private record Saved(Waypoints waypoints, String island) implements EditList {
        private static final List<Option> MARKERS = List.of(new Option("full", "Full"), new Option("box", "Box"),
                new Option("outline", "Edges"), new Option("beam", "Beam"), new Option("name", "Name"));

        @Override
        public String title() {
            return "Waypoints";
        }

        @Override
        public String hint() {
            return "Add one with /sbu waypoint add <name>";
        }

        @Override
        public List<Entry> entries() {
            return waypoints.savedOn(island).stream().map(p -> new Entry(p.name(), p.name(),
                    p.x() + " " + p.y() + " " + p.z(), "", true, p.argb(), List.of(
                            new Field("marker", "Marker", Type.CHOICE, p.mark().name().toLowerCase(Locale.ROOT), MARKERS),
                            new Field("opacity", "Opacity", Type.PERCENT, "" + Math.round((p.argb() >>> 24) / 2.55)),
                            new Field("color", "Colour", Type.COLOR,
                                    String.format(Locale.ROOT, "%06X", p.argb() & 0xFFFFFF))))).toList();
        }

        @Override
        public void set(String id, String field, String value) {
            var old = waypoints.savedOn(island).stream().filter(p -> p.name().equals(id)).findFirst().orElse(null);
            if (old == null) return;
            int argb = old.argb();
            var mark = old.mark();
            switch (field) {
                case "marker" -> mark = Mark.valueOf(value.toUpperCase(Locale.ROOT));
                case "opacity" -> argb = (int) Math.round(Integer.parseInt(value) * 2.55) << 24 | argb & 0xFFFFFF;
                // Takes the colour, keeps the opacity.
                case "color" -> argb = argb & 0xFF000000 | Swatch.parse(value).orElse(argb) & 0xFFFFFF;
                default -> { }
            }
            if (argb != old.argb() || mark != old.mark())
                waypoints.put(island, new Waypoint(old.name(), old.x(), old.y(), old.z(), argb, mark));
        }

        @Override
        public void remove(String id) {
            waypoints.remove(island, id);
        }
    }
}
