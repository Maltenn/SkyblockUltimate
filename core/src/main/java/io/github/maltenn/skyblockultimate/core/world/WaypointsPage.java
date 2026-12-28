package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoint.Mark;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.page.ListPage;
import io.github.maltenn.skyblockultimate.core.ui.page.TickPanel;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Dropdown;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Group;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The saved waypoints of an island ({@code /sbu waypoint edit}), with everything the {@code /sbu waypoint} commands do:
 * add, move, rename, hide, import after a look at what comes, export and share.
 */
@SuppressWarnings("this-escape")
public final class WaypointsPage extends ListPage {
    /** What the page needs from the game. */
    public interface Host {
        /** The island the player is on, or empty. */
        String here();

        Optional<Vec3> feet();

        /** The name of the area the player is in, or empty. */
        String area();

        /** An island's name for the player. */
        String name(String island);

        IslandNames islands();

        /** Opens the chat with this text in it. The player sends it. */
        void chat(String text);

        /** Starts the guide line to a waypoint of this island. */
        void lead(Waypoint to);
    }

    private final Waypoints waypoints;
    private final Saved saved;
    private final Host host;
    private final Button bringIn = own(new Button("Import", this::openImport));
    private final Button sendOut = own(new Button("Export", this::openExport));
    private final Button share = own(new Button("Share", this::share));
    private final Button lead = own(new Button("Lead", this::lead));
    private Dropdown islands;
    private TickPanel cover;
    /** What is being imported, and whether all of it goes to the island that is shown. */
    private List<Group> read = List.of();
    private boolean allHere;
    private WaypointImport.Plan plan;
    private Button confirm;

    public WaypointsPage(Waypoints waypoints, String island, Host host) {
        this(new Saved(waypoints, island, host));
    }

    private WaypointsPage(Saved saved) {
        super(saved);
        this.saved = saved;
        waypoints = saved.waypoints;
        host = saved.host;
        listIslands();
    }

    /** The chosen waypoint, or null on an island without any. */
    public Waypoint chosen() {
        return entry() == null ? null : saved.point(entry().id());
    }

    public Segmented marks() {
        return (Segmented) control("marker");
    }

    public String island() {
        return saved.island;
    }

    private void listIslands() {
        var all = new LinkedHashSet<String>();
        if (!host.here().isEmpty()) all.add(host.here());
        if (!saved.island.isEmpty()) all.add(saved.island);
        waypoints.islands().stream().sorted((a, b) -> host.name(a).compareToIgnoreCase(host.name(b))).forEach(all::add);
        if (islands != null && islands.options().equals(List.copyOf(all)) && islands.value().equals(saved.island)) return;
        islands = all.isEmpty() ? null : own(new Dropdown("Island", List.copyOf(all), host::name, saved.island, this::visit, true));
        relayout();
    }

    /** Shows another island. */
    private void visit(String island) {
        finish();
        close();
        saved.island = island;
        reload("");
    }

    @Override
    protected List<Component> tools() {
        return islands == null ? List.of() : List.of(islands);
    }

    @Override
    protected List<Button> listActions() {
        return List.of(bringIn, sendOut);
    }

    @Override
    protected boolean searchable() {
        return true;
    }

    @Override
    protected List<Button> actions() {
        return saved.island.equals(host.here()) ? List.of(share, lead) : List.of(share);
    }

    @Override
    protected Component cover() {
        return cover;
    }

    @Override
    protected void uncover() {
        close();
    }

    private void close() {
        var root = uiRoot();
        // What was in use there is gone with it.
        if (cover != null && root != null) root.focus(bringIn);
        cover = null;
        confirm = null;
        plan = null;
        read = List.of();
        relayout();
    }

    private void open(TickPanel panel, Component first) {
        cover = own(panel);
        relayout();
        uiRoot().focus(first);
    }

    private Clipboard clipboard() {
        return uiRoot().context().clipboard();
    }

    // ---- one waypoint ----------------------------------------------------------------------------

    /** In the form that every mod with chat waypoints reads. */
    private void share() {
        if (!finish()) return;
        var point = chosen();
        if (point != null) host.chat("x: " + point.x() + ", y: " + point.y() + ", z: " + point.z() + " | " + point.name());
    }

    private void lead() {
        if (!finish()) return;
        var point = chosen();
        if (point != null) host.lead(point);
    }

    // ---- import ----------------------------------------------------------------------------------

    /** Reads the clipboard and shows what it would add. */
    public void openImport() {
        if (cover == null && !finish()) return;
        close();
        var answer = WaypointCodec.read(clipboard().get(), Optional.empty(), host.islands());
        var cancel = new Button("Cancel", this::uncover);
        if (answer instanceof WaypointCodec.Read.Failed failed) {
            var panel = new TickPanel("Import from the clipboard", "", null,
                    List.of(new Button("Import", this::openImport), cancel), () -> { });
            boolean empty = clipboard().get().isBlank();
            panel.line(empty ? "Copy waypoints from SBU, Skyblocker, Skytils, Coleweight or chat first" : failed.reason(), !empty);
            open(panel, cancel);
            return;
        }
        var ok = (WaypointCodec.Read.Ok) answer;
        read = ok.groups().stream().filter(group -> !group.points().isEmpty()).toList();
        allHere = false;
        confirm = new Button("Import", this::takeIn);
        boolean elsewhere = !saved.island.isEmpty() && read.stream().anyMatch(g -> !g.island().orElse(saved.island).equals(saved.island));
        var panel = new TickPanel("Import from " + source(ok.formatLabel()), "All to " + host.name(saved.island),
                elsewhere ? new Toggle("All to " + host.name(saved.island), false, on -> {
                    allHere = on;
                    preview();
                }, true) : null, List.of(confirm, cancel), this::preview);
        open(panel, confirm);
        preview();
        if (!ok.notes().isEmpty()) panel.line(panel.line() + " · " + String.join(" · ", ok.notes()), true);
    }

    /** The reader's own word for a format, written as the player knows it. */
    private static String source(String label) {
        for (var format : WaypointFormat.values())
            if (label.startsWith(format.id())) return format.label() + label.substring(format.id().length());
        return label;
    }

    private Group placed(Group group) {
        return allHere ? new Group(group.name(), Optional.of(saved.island), group.ordered(), group.points()) : group;
    }

    /** Works out what the ticked ones would change. That is what the button then does. */
    private void preview() {
        var groups = read.stream().map(this::placed).toList();
        var ticked = new ArrayList<Group>();
        for (int i = 0; i < groups.size(); i++) if (cover.ticked(i)) ticked.add(groups.get(i));
        String wrong = "";
        try {
            plan = WaypointImport.plan(ticked, saved.island.isEmpty() ? Optional.empty() : Optional.of(saved.island), waypoints::savedOn);
        } catch (IllegalArgumentException refused) {
            plan = null;
            wrong = refused.getMessage();
        }
        var items = new ArrayList<TickPanel.Item>();
        for (Group group : groups) {
            var change = plan == null ? null : plan.changes().stream().filter(c -> c.group() == group).findFirst().orElse(null);
            String island = group.island().orElse(saved.island);
            String detail = count(group) + " · " + (island.isEmpty() ? "island unknown" : host.name(island))
                    + (change != null && change.replaced() > 0 ? " · replaces " + change.replaced() : "");
            items.add(new TickPanel.Item(group.name(), detail, island.isEmpty() || change != null && change.replaced() > 0));
        }
        cover.items(items);
        int points = plan == null ? 0 : plan.changes().stream().mapToInt(c -> c.puts().size()).sum();
        cover.line(!wrong.isEmpty() ? wrong : points == 0 ? "Nothing to import"
                : points == 1 ? "1 waypoint" : points + " waypoints", !wrong.isEmpty());
        confirm.setEnabled(points > 0);
    }

    private static String count(Group group) {
        int points = group.points().size();
        return points + (group.ordered() ? points == 1 ? " stop" : " stops" : points == 1 ? " point" : " points");
    }

    private void takeIn() {
        var doing = plan;
        if (doing == null || doing.changes().isEmpty()) return;
        doing.apply(waypoints);
        var changes = doing.changes();
        close();
        var there = changes.stream().filter(c -> c.island().equals(saved.island)).findFirst().orElse(changes.getFirst());
        saved.island = there.island();
        listIslands();
        reload(saved.id(there.puts().getFirst().name()));
        tell("Imported " + doing.summary(), false);
    }

    // ---- export ----------------------------------------------------------------------------------

    /** Asks what to copy, and for which mod. */
    public void openExport() {
        if (cover == null && !finish()) return;
        close();
        var groups = RouteNames.groupsOf(waypoints.savedOn(saved.island), saved.island);
        var back = new Button("Back", this::uncover);
        var copy = new Button("Copy", () -> copy(groups));
        var format = new Segmented("Format", java.util.Arrays.stream(WaypointFormat.values()).map(WaypointFormat::id).toList(),
                id -> WaypointFormat.fromId(id).label(), WaypointFormat.SBU.id(), id -> {
                    chosenFormat = WaypointFormat.fromId(id);
                    cover.line(chosenFormat.keeps(), false);
                });
        chosenFormat = WaypointFormat.SBU;
        sure = false;
        delete = new Button("Delete", () -> delete(groups));
        var panel = new TickPanel("Export from " + host.name(saved.island), "Format", format, List.of(copy, back, delete), () -> {
            sure = false;
            delete.setText("Delete");
            boolean any = !ticked(groups).isEmpty();
            copy.setEnabled(any);
            delete.setEnabled(any);
        });
        panel.items(groups.stream().map(g -> new TickPanel.Item(g.name(), count(g), false)).toList());
        panel.line(groups.isEmpty() ? "No waypoints here" : chosenFormat.keeps(), false);
        copy.setEnabled(!groups.isEmpty());
        delete.setEnabled(!groups.isEmpty());
        open(panel, groups.isEmpty() ? back : copy);
    }

    private WaypointFormat chosenFormat = WaypointFormat.SBU;
    private Button delete;
    /** Delete was pressed once. */
    private boolean sure;

    private List<Group> ticked(List<Group> groups) {
        var out = new ArrayList<Group>();
        for (int i = 0; i < groups.size(); i++) if (cover.ticked(i)) out.add(groups.get(i));
        return out;
    }

    private void copy(List<Group> groups) {
        var out = ticked(groups);
        try {
            clipboard().set(WaypointCodec.write(chosenFormat, out, host.islands()));
            int points = out.stream().mapToInt(g -> g.points().size()).sum();
            cover.line("Copied " + points + (points == 1 ? " waypoint" : " waypoints") + " for " + chosenFormat.label(), false);
        } catch (IllegalArgumentException refused) {
            cover.line("Not copied: " + refused.getMessage(), true);
        }
    }

    private void delete(List<Group> groups) {
        var gone = ticked(groups);
        int points = gone.stream().mapToInt(g -> g.points().size()).sum();
        if (!sure) {
            sure = true;
            delete.setText("Sure?");
            cover.line("Deletes " + points + (points == 1 ? " waypoint" : " waypoints"), true);
            relayout();
            return;
        }
        gone.forEach(group -> group.points().forEach(point -> waypoints.remove(saved.island, point.name())));
        close();
        reload("");
        tell("Deleted " + points + (points == 1 ? " waypoint" : " waypoints"), false);
    }

    /** The waypoints of one island as a list: single ones first, then each route under its name. */
    private static final class Saved implements EditList {
        private static final List<Option> MARKERS = List.of(new Option("full", "Full"), new Option("box", "Box"),
                new Option("outline", "Edges"), new Option("beam", "Beam"), new Option("name", "Name"));
        private static final Pattern PLACE = Pattern.compile("(-?\\d{1,7})[ ,]+(-?\\d{1,4})[ ,]+(-?\\d{1,7})");
        private static final int USUAL = 0xFF7AA2F7;

        private final Waypoints waypoints;
        private final Host host;
        private String island;
        /** By name in lower case. An entry keeps its id when it gets a new name. */
        private final Map<String, String> ids = new HashMap<>();
        private int last;

        Saved(Waypoints waypoints, String island, Host host) {
            this.waypoints = waypoints;
            this.island = island;
            this.host = host;
        }

        private static String key(String name) {
            return name.toLowerCase(Locale.ROOT);
        }

        String id(String name) {
            return ids.computeIfAbsent(key(name), ignored -> "w" + ++last);
        }

        Waypoint point(String id) {
            return waypoints.savedOn(island).stream().filter(p -> id(p.name()).equals(id)).findFirst().orElse(null);
        }

        @Override
        public String title() {
            return "Waypoints";
        }

        @Override
        public String hint() {
            return island.isEmpty() ? "Join SkyBlock first" : "Saved for " + host.name(island);
        }

        @Override
        public List<Entry> entries() {
            var byName = new HashMap<String, Waypoint>();
            for (var point : waypoints.savedOn(island)) byName.put(point.name(), point);
            var single = new ArrayList<Entry>();
            var routes = new ArrayList<Entry>();
            for (var group : RouteNames.groupsOf(waypoints.savedOn(island), island)) {
                var points = group.points().stream().map(p -> byName.get(p.name())).toList();
                boolean shown = points.stream().anyMatch(Waypoint::shown);
                for (var point : points) (group.ordered() ? routes : single).add(entry(point, group.ordered() ? group.name() : "", shown));
            }
            single.addAll(routes);
            return single;
        }

        private Entry entry(Waypoint p, String route, boolean any) {
            var feet = island.equals(host.here()) ? host.feet() : Optional.<Vec3>empty();
            String at = p.x() + " " + p.y() + " " + p.z();
            return new Entry(id(p.name()), p.name(), at + feet.map(f -> " · " + Math.round(p.center().distanceTo(f)) + " m").orElse(""),
                    route, route.isEmpty() || any, p.argb(), "", p.shown(), List.of(
                            new Field("name", "Name", Type.LINE, p.name()),
                            new Field("place", "Place", Type.LINE, at, "x y z"),
                            new Field("marker", "Marker", Type.CHOICE, p.mark().name().toLowerCase(Locale.ROOT), MARKERS),
                            new Field("opacity", "Opacity", Type.PERCENT, "" + Math.round((p.argb() >>> 24) / 2.55)),
                            new Field("color", "Colour", Type.COLOR, String.format(Locale.ROOT, "%06X", p.argb() & 0xFFFFFF)),
                            Field.onOff("shown", "Shown", p.shown())));
        }

        @Override
        public void show(String group, boolean shown) {
            for (var entry : entries()) {
                if (!entry.group().equals(group)) continue;
                var point = point(entry.id());
                waypoints.put(island, point.shown(shown));
            }
        }

        @Override
        public List<Field> blank() {
            if (island.isEmpty()) return List.of();
            boolean here = island.equals(host.here());
            return List.of(new Field("name", "Name", Type.TEXT, here ? free(host.area(), waypoints.savedOn(island)) : "", "Name"),
                    new Field("place", "Place", Type.TEXT, here ? host.feet().map(f -> (int) Math.floor(f.x()) + " "
                            + (int) Math.floor(f.y()) + " " + (int) Math.floor(f.z())).orElse("") : "", "x y z"),
                    new Field("color", "Colour", Type.COLOR, String.format(Locale.ROOT, "%06X", USUAL & 0xFFFFFF)));
        }

        @Override
        public String add(Map<String, String> values) {
            String name = values.get("name").strip();
            named(name, null);
            var at = place(values.get("place"));
            int argb = USUAL & 0xFF000000 | ColorCode.of(values.get("color"), USUAL) & 0xFFFFFF;
            waypoints.put(island, new Waypoint(name, at[0], at[1], at[2], argb));
            return id(name);
        }

        private void named(String name, Waypoint own) {
            if (name.isEmpty()) throw new IllegalArgumentException("type a name");
            if (name.length() > 32) throw new IllegalArgumentException("a name has at most 32 characters");
            if (waypoints.savedOn(island).stream().anyMatch(p -> p != own && p.name().equalsIgnoreCase(name)))
                throw new IllegalArgumentException("there is a " + name + " already");
        }

        private static int[] place(String text) {
            var match = PLACE.matcher(text.strip());
            if (!match.matches()) throw new IllegalArgumentException("the place is x y z, such as 12 70 -31");
            return new int[] {Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)), Integer.parseInt(match.group(3))};
        }

        @Override
        public void set(String id, String field, String value) {
            var old = point(id);
            if (old == null) return;
            int argb = old.argb();
            var mark = old.mark();
            String name = old.name();
            int[] at = {old.x(), old.y(), old.z()};
            boolean shown = old.shown();
            switch (field) {
                case "name" -> {
                    name = value.strip();
                    named(name, old);
                }
                case "place" -> at = place(value);
                case "marker" -> mark = Mark.valueOf(value.toUpperCase(Locale.ROOT));
                case "opacity" -> argb = (int) Math.round(Integer.parseInt(value) * 2.55) << 24 | argb & 0xFFFFFF;
                // Takes the colour, keeps the opacity.
                case "color" -> argb = argb & 0xFF000000 | ColorCode.of(value, argb) & 0xFFFFFF;
                case "shown" -> shown = Boolean.parseBoolean(value);
                default -> { }
            }
            var next = new Waypoint(name, at[0], at[1], at[2], argb, mark, shown);
            if (next.equals(old)) return;
            if (!key(name).equals(key(old.name()))) ids.put(key(name), ids.remove(key(old.name())));
            waypoints.replace(island, old.name(), next);
        }

        @Override
        public void remove(String id) {
            var point = point(id);
            if (point == null) return;
            waypoints.remove(island, point.name());
            ids.remove(key(point.name()));
        }
    }

    /**
     * A name nothing here has yet, from the area. Its number stands in brackets, since a bare number at the end would make
     * these places the stops of a route.
     */
    public static String free(String area, List<Waypoint> saved) {
        String base = area.isBlank() ? "Spot" : WaypointSet.cut(area.strip(), 26);
        for (int n = 1; ; n++) {
            String name = n == 1 ? base : base + " (" + n + ")";
            if (saved.stream().noneMatch(p -> p.name().equalsIgnoreCase(name))) return name;
        }
    }
}
