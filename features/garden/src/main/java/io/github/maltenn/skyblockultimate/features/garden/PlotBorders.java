package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.garden.PlotBook.Side;
import io.github.maltenn.skyblockultimate.features.garden.PlotBook.Standing;
import io.github.maltenn.skyblockultimate.features.garden.PlotGrid.Cell;
import io.github.maltenn.skyblockultimate.features.garden.PlotShapes.View;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "garden.plots", islands = {"garden"})
public final class PlotBorders implements Feature {
    public static final ValueKey<String> NAME = ValueKey.of("garden.plot_name", String.class);
    public static final ValueKey<Long> NUMBER = ValueKey.of("garden.plot_number", Long.class);
    public static final ValueKey<String> PRESET = ValueKey.of("garden.plot_preset", String.class);
    public static final ValueKey<Long> EDGE = ValueKey.of("garden.plot_edge", Long.class);
    public static final ValueKey<String> SIDE = ValueKey.of("garden.plot_edge_side", String.class);
    public static final ValueKey<String> ACROSS = ValueKey.of("garden.plot_across", String.class);
    public static final ValueKey<Long> UNLOCKED = ValueKey.of("garden.plots_unlocked", Long.class);

    static final ValueKey<PlotBook.Plots> PLOTS = ValueKey.of("garden.plot_book", PlotBook.Plots.class);

    /** The key press outlives a warp: whoever builds with borders on finds them on again. */
    private static final AcrossWarps<boolean[]> PRESSED = new AcrossWarps<>(() -> new boolean[1]);

    private static final int FLOOR_Y = 66; // Unverified until a position recording.
    private static final String PREFIX = "garden.plots.";
    public static final Setting<String> BORDERS = Setting.choice(PREFIX + "borders", "off", "edge", "current", "all", "off");
    public static final Setting<Boolean> SPRAYONATOR = Setting.toggle(PREFIX + "sprayonator", true);
    public static final Setting<Long> EDGE_BLOCKS = Setting.wholeNumber(PREFIX + "edge_blocks", 6, 1, 48);
    public static final Setting<Long> HEIGHT = Setting.wholeNumber(PREFIX + "height", 12, 2, 40);
    public static final Setting<String> LABELS = Setting.choice(PREFIX + "labels", "off", "off", "current", "nearby", "all");
    public static final Setting<Boolean> DETAILS = Setting.toggle(PREFIX + "label_details", true).more().onlyIfNot(LABELS, "off");
    public static final Setting<Boolean> NEIGHBOUR = Setting.toggle(PREFIX + "neighbour_label", true).more();
    public static final Setting<Boolean> BUILD_LIMIT = Setting.toggle(PREFIX + "build_limit", true);
    public static final Setting<Boolean> THROUGH = Setting.toggle(PREFIX + "through_walls", false);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FF5599FF");
    public static final Setting<String> EDGE_COLOR = Setting.color(PREFIX + "edge_color", "FFFFAA00");
    public static final Setting<String> LOCKED_COLOR = Setting.color(PREFIX + "locked_color", "FF777777");

    private Tracker tracker;
    private PlayerPosition position;
    private Mobs mobs;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private ValuePublisher<String> name, preset, side, across;
    private ValuePublisher<PlotBook.Plots> plots;
    private boolean[] pressed;
    private boolean spraying;
    private ValuePublisher<Long> number, edge, unlocked;
    private PlotBook book;
    private View view;
    private long settingsVersion;
    private long sampledSettings, sampledBook = -1, wallKey;
    private List<Shape> drawn = List.of();
    private Vec3 last;
    private Cell current, entered;
    private Standing cached;
    private Box bounds;
    private boolean near;

    @Override
    public void activate(FeatureContext ctx) {
        var values = ctx.service(Values.class);
        var settings = ctx.service(Settings.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        position = ctx.service(PlayerPosition.class);
        mobs = ctx.service(Mobs.class);
        triggers = ctx.service(Triggers.class);
        shapes = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0xFF5555, Tone.DANGER);
        shapes.meaning(0xFFAA00, Tone.WARNING);
        name = ctx.own(values.publish(NAME));
        number = ctx.own(values.publish(NUMBER));
        preset = ctx.own(values.publish(PRESET));
        edge = ctx.own(values.publish(EDGE));
        side = ctx.own(values.publish(SIDE));
        across = ctx.own(values.publish(ACROSS));
        unlocked = ctx.own(values.publish(UNLOCKED));
        plots = ctx.own(values.publish(PLOTS));
        pressed = PRESSED.of(values);
        var alerts = ctx.service(Alerts.class);
        ctx.on(FeatureKeyPressed.class, e -> {
            if (!e.feature().equals(ctx.featureId())) return;
            pressed[0] = !pressed[0];
            configure(settings);
            alerts.urgent("Plot borders: " + label(view.borders()), 1.5);
        });
        // It can be in hand on arrival already.
        spraying = sprays(values.get(SkyblockValues.HELD_ITEM));
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, item -> {
            boolean holding = sprays(item);
            if (holding == spraying) return;
            spraying = holding;
            configure(settings);
        }));
        configure(settings);
        ctx.own(settings.onChange(BORDERS, ignored -> pressed[0] = false)); // a new choice counts as chosen
        for (Setting<?> setting : List.of(BORDERS, SPRAYONATOR, EDGE_BLOCKS, HEIGHT, LABELS, DETAILS, NEIGHBOUR,
                BUILD_LIMIT, THROUGH, COLOR, EDGE_COLOR, LOCKED_COLOR)) {
            ctx.own(settings.onChange(setting, ignored -> configure(settings)));
        }
        profile();
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> profile()));
        ctx.on(MenuChanged.class, e -> e.menu().ifPresent(menu -> {
            if (book.readMenu(menu.title(), menu.items())) save();
        }));
        ctx.on(SidebarChanged.class, e -> {
            // On another player's Garden the sidebar has that player's plot names.
            if (values.get(SkyblockValues.GUEST).orElse(false)) return;
            var match = SprayPatterns.PLOT.compiled().matcher(values.get(SkyblockValues.AREA).orElse(""));
            if (!match.matches()) return;
            Vec3 player = feet();
            if (player == null) return;
            long before = book.version();
            book.learnHere(match.group("plot").strip(), player.x(), player.z());
            if (book.version() != before) save();
        });
        ctx.scheduler().every(4, this::sample);
    }

    private static boolean sprays(Optional<SkyblockItem> held) {
        return held.filter(item -> SprayTable.isSprayonator(item.id())).isPresent();
    }

    private void configure(Settings s) {
        String borders = borders(s.get(BORDERS), pressed[0]);
        // A spray covers the whole plot you stand in, so that is what the tool shows.
        if (spraying && s.get(SPRAYONATOR) && !borders.equals("all")) borders = "current";
        view = new View(borders, s.get(EDGE_BLOCKS), s.get(HEIGHT), s.get(LABELS),
                s.get(DETAILS), s.get(NEIGHBOUR), s.get(THROUGH), ColorCode.of(s.get(COLOR), COLOR),
                ColorCode.of(s.get(EDGE_COLOR), EDGE_COLOR), ColorCode.of(s.get(LOCKED_COLOR), LOCKED_COLOR),
                s.get(BUILD_LIMIT));
        settingsVersion++;
    }

    /** The words of the setting's choices. */
    private static String label(String borders) {
        return switch (borders) {
            case "edge" -> "nearby edge";
            case "current" -> "the plot I am on";
            case "all" -> "all plots";
            default -> "off";
        };
    }

    /** The key swaps between the chosen setting and a full outline of the plot you stand in, or none. */
    static String borders(String chosen, boolean pressed) {
        if (!pressed) return chosen;
        return chosen.equals("edge") || chosen.equals("off") ? "current" : "off";
    }

    private void profile() {
        book = new PlotBook();
        book.load(tracker::label);
        sampledBook = -1;
        entered = current = null;
        near = false;
        clear();
        display(List.of(), List.of());
        updateCount();
        plots.set(book.plots());
    }

    private void save() {
        book.save(tracker::setLabel, tracker::removeLabel);
        updateCount();
        plots.set(book.plots());
    }

    private void updateCount() {
        long count = book.open();
        if (count < 0) unlocked.clear();
        else unlocked.set(count);
    }

    private Vec3 feet() {
        var feet = position.feet();
        return feet.isPresent() ? feet.get() : mobs.player().orElse(null);
    }

    private void sample() {
        Vec3 p = feet();
        boolean changed = sampledBook != book.version() || sampledSettings != settingsVersion;
        if (!changed && (p == last || p != null && last != null && Math.floor(p.x()) == Math.floor(last.x())
                && Math.floor(p.z()) == Math.floor(last.z()))) return;
        last = p;
        sampledBook = book.version();
        sampledSettings = settingsVersion;
        if (p == null) {
            current = entered = null;
            near = false;
            clear();
            display(List.of(), List.of());
            return;
        }
        // Within the same cell and facing the same nearest side, all metadata is still valid.
        // Only distance, trigger thresholds and the snapped wall geometry can change.
        if (!changed && current != null && p.x() >= bounds.min().x() && p.x() < bounds.max().x()
                && p.z() >= bounds.min().z() && p.z() < bounds.max().z()
                && cached.side() == Side.nearest(bounds, p.x(), p.z())) {
            long key = PlotShapes.wallKey(cached, bounds, view, p.x(), p.z());
            if (key == wallKey) {
                movement(cached, cached.side().distance(bounds, p.x(), p.z()));
                return;
            }
        }
        var standing = book.at(p.x(), p.z());
        if (standing.isEmpty()) {
            if (current != null) clear();
            if (entered != null && entered.distance(p) >= 1) entered = null;
            changed |= current != null;
            current = null;
            near = false;
        } else {
            var here = standing.get();
            if (!here.cell().equals(current)) {
                current = here.cell();
                bounds = PlotGrid.bounds(current, FLOOR_Y, view.height());
                near = false;
                changed = true;
            }
            cached = here;
            publish(here);
            long key = PlotShapes.wallKey(here, bounds, view, p.x(), p.z());
            changed |= key != wallKey;
            wallKey = key;
        }
        if (changed) display(PlotShapes.draw(book, standing, view, FLOOR_Y, p.x(), p.z()),
                PlotShapes.words(standing, view, FLOOR_Y));
    }

    private void display(List<Shape> next, List<Shape.Label> words) {
        if (drawn.equals(next)) return;
        shapes.set(next, words);
        drawn = next;
    }

    private void clear() {
        name.clear();
        number.clear();
        preset.clear();
        edge.clear();
        side.clear();
        across.clear();
    }

    private void publish(Standing here) {
        name.set(here.info().name());
        number.set(Long.parseLong(here.info().number()));
        here.info().preset().ifPresentOrElse(preset::set, preset::clear);
        side.set(here.side().direction);
        here.across().ifPresentOrElse(across::set, across::clear);
        movement(here, here.edge());
    }

    private void movement(Standing here, double distance) {
        long blocks = (long) distance;
        edge.set(blocks);
        String plot = here.info().name();
        if (distance >= 1 && !current.equals(entered)) {
            String from = entered == null ? "" : book.info(entered).name();
            entered = current;
            long n = Long.parseLong(here.info().number());
            triggers.fire(Id.of("garden.plot_entered"), Map.of("plot", plot, "number", n, "from", from));
        }
        if (blocks > view.edgeBlocks() + 2) near = false;
        if (!near && blocks <= view.edgeBlocks()) {
            near = true;
            triggers.fire(Id.of("garden.plot_edge"), Map.of("plot", plot, "side", here.side().direction, "blocks", blocks));
        }
    }
}
