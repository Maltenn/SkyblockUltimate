package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.features.garden.PlotGrid.Cell;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;

final class PlotBook {
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), no reference mod; VERIFIED */
    static final TextPattern PRESET = TextPattern.anchored("menu.garden.plot_preset", "Preset: ",
            "Preset: (?<preset>.+)", "Preset: FullInfinite1", "Preset: EMPTY");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni GardenPlotApi.kt (locked when lore has Cost:); VERIFIED */
    static final TextPattern COST = TextPattern.anchored("menu.garden.plot_cost", "Cost:", "Cost:", "Cost:");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni GardenPlotApi.kt (greenhouse); VERIFIED */
    static final TextPattern GREENHOUSE = TextPattern.anchored("menu.garden.plot_greenhouse", "Greenhouse Plot",
            "Greenhouse Plot", "Greenhouse Plot");
    /** Source: SkyHanni GardenPlotApi.kt; OBSERVED */
    static final TextPattern PASTING = TextPattern.anchored("menu.garden.plot_pasting", "Pasting in progress:",
            "Pasting in progress:.*", "Pasting in progress:");

    enum State { OPEN, LOCKED, GREENHOUSE, UNKNOWN }

    enum Side {
        NORTH, SOUTH, WEST, EAST;

        private static final Side[] SIDES = values();
        final String direction = name().toLowerCase(Locale.ROOT);

        static Side nearest(Box box, double x, double z) {
            Side nearest = NORTH;
            for (Side side : SIDES) {
                if (side.distance(box, x, z) < nearest.distance(box, x, z)) nearest = side;
            }
            return nearest;
        }

        double distance(Box box, double x, double z) {
            return switch (this) {
                case NORTH -> z - box.min().z();
                case SOUTH -> box.max().z() - z;
                case WEST -> x - box.min().x();
                case EAST -> box.max().x() - x;
            };
        }

        Cell neighbour(Cell c) {
            return switch (this) {
                case NORTH -> new Cell(c.col(), c.row() - 1);
                case SOUTH -> new Cell(c.col(), c.row() + 1);
                case WEST -> new Cell(c.col() - 1, c.row());
                case EAST -> new Cell(c.col() + 1, c.row());
            };
        }
    }

    /** @param icon the item the player gave the plot in Configure Plots, empty for the game's own pane */
    record PlotInfo(String number, String name, Optional<String> preset, State state, Optional<String> icon) {
        PlotInfo(String number, String name, Optional<String> preset, State state) {
            this(number, name, preset, state, Optional.empty());
        }
    }

    /** What the other plot features may read: every plot by its place on the grid. */
    record Plots(Map<Cell, PlotInfo> byCell) {
        Plots {
            byCell = Map.copyOf(byCell);
        }
    }

    /** Unpicked and locked plots in the 2026-12-14 menus recording, and heads, which need more than an id. */
    private static final Set<String> NO_ICON = Set.of("minecraft:lime_stained_glass_pane", "minecraft:oak_button",
            "minecraft:player_head");
    private static final Pattern ITEM_ID = Pattern.compile("minecraft:[a-z0-9_.-]+");
    record Standing(Cell cell, PlotInfo info, double edge, Side side, Optional<String> across) {}

    private final PlotGrid grid = new PlotGrid();
    private final Map<Cell, PlotInfo> plots = new HashMap<>();
    private long version;

    long version() { return version; }

    boolean readMenu(String title, List<MenuItem> items) {
        if (!PestFinder.CONFIGURE_MENU.test(title)) return false;
        long before = version;
        var plot = new LineMatcher(SprayPatterns.MENU_PLOT);
        var presetLine = new LineMatcher(PRESET);
        var cost = new LineMatcher(COST);
        var greenhouse = new LineMatcher(GREENHOUSE);
        for (var item : items) {
            Cell cell = new Cell(item.slot() % 9 - 2, item.slot() / 9);
            if (PlotGrid.number(cell).isEmpty()) continue;
            var match = plot.of(item.name());
            if (match == null) continue;
            String name = match.group("plot").strip();
            if (!valid(name)) continue;
            Optional<String> preset = Optional.empty();
            State state = State.OPEN;
            for (String line : item.lore()) {
                String text = line.strip();
                var found = presetLine.of(text);
                if (found != null) preset = Optional.of(found.group("preset").strip()).filter(PlotBook::valid);
                if (cost.matches(text)) state = State.LOCKED;
                if (state != State.LOCKED && greenhouse.matches(text)) state = State.GREENHOUSE;
            }
            var old = info(cell);
            grid.learn(name, cell);
            var icon = Optional.of(item.itemId()).filter(PlotBook::icon);
            var next = describe(cell, preset, state, state == State.LOCKED ? Optional.empty() : icon);
            plots.put(cell, next);
            if (!next.equals(old)) version++;
        }
        return before != version;
    }

    void learnHere(String name, double x, double z) {
        if (!valid(name)) return;
        var before = grid.plotAt(x, z);
        grid.learn(name, x, z);
        if (!before.equals(grid.plotAt(x, z))) version++;
    }

    Optional<Standing> at(double x, double z) {
        return PlotGrid.locate(x, z).map(cell -> {
            Box box = PlotGrid.bounds(cell, 0, 0);
            Side nearest = Side.nearest(box, x, z);
            Cell other = nearest.neighbour(cell);
            var across = other.equals(new Cell(2, 2)) ? Optional.of("Barn")
                    : PlotGrid.number(other).map(ignored -> info(other).name());
            return new Standing(cell, info(cell), nearest.distance(box, x, z), nearest, across);
        });
    }

    PlotInfo info(Cell cell) {
        PlotInfo stored = plots.get(cell);
        return stored == null ? describe(cell, Optional.empty(), State.UNKNOWN, Optional.empty())
                : describe(cell, stored.preset(), stored.state(), stored.icon());
    }

    Plots plots() {
        var all = new HashMap<Cell, PlotInfo>();
        for (Cell cell : PlotGrid.cells()) all.put(cell, info(cell));
        return new Plots(all);
    }

    private static boolean icon(String itemId) {
        return !NO_ICON.contains(itemId) && ITEM_ID.matcher(itemId).matches();
    }

    private PlotInfo describe(Cell cell, Optional<String> preset, State state, Optional<String> icon) {
        String table = PlotGrid.number(cell).orElseThrow();
        var centre = PlotGrid.bounds(cell, 0, 0).center();
        String name = grid.plotAt(centre.x(), centre.z()).orElse(table);
        return new PlotInfo(numeric(name) ? name : table, name, preset, state, icon);
    }

    private static boolean numeric(String name) {
        for (int i = 0; i < name.length(); i++) if (!Character.isDigit(name.charAt(i))) return false;
        return true;
    }

    private static boolean valid(String text) {
        if (text.isBlank()) return false;
        for (int i = 0; i < text.length(); i++) if (Character.isISOControl(text.charAt(i))) return false;
        if (!numeric(text)) return true;
        try {
            Long.parseLong(text);
            return true;
        } catch (NumberFormatException overflow) {
            return false;
        }
    }

    long open() {
        if (plots.values().stream().noneMatch(p -> p.state() != State.UNKNOWN)) return -1;
        return plots.values().stream().filter(p -> p.state() == State.OPEN || p.state() == State.GREENHOUSE).count();
    }

    void load(Function<String, Optional<String>> labels) {
        for (Cell cell : PlotGrid.cells()) {
            String n = PlotGrid.number(cell).orElseThrow();
            labels.apply("name_" + n).filter(PlotBook::valid).ifPresent(name -> grid.learn(name, cell));
            var preset = labels.apply("preset_" + n).filter(PlotBook::valid);
            State state = switch (labels.apply("state_" + n).orElse("")) {
                case "open" -> State.OPEN;
                case "locked" -> State.LOCKED;
                case "greenhouse" -> State.GREENHOUSE;
                default -> State.UNKNOWN;
            };
            plots.put(cell, describe(cell, preset, state, labels.apply("icon_" + n).filter(PlotBook::icon)));
        }
        version++;
    }

    void save(BiConsumer<String, String> put, Consumer<String> remove) {
        for (Cell cell : PlotGrid.cells()) {
            String n = PlotGrid.number(cell).orElseThrow();
            PlotInfo plot = info(cell);
            // Never restore a displaced table number over its learned location.
            if (grid.cell(plot.name()).filter(cell::equals).isPresent()) put.accept("name_" + n, plot.name());
            else remove.accept("name_" + n);
            if (plot.preset().isPresent()) put.accept("preset_" + n, plot.preset().get());
            else remove.accept("preset_" + n);
            if (plot.icon().isPresent()) put.accept("icon_" + n, plot.icon().get());
            else remove.accept("icon_" + n);
            if (plot.state() == State.UNKNOWN) remove.accept("state_" + n);
            else put.accept("state_" + n, plot.state().name().toLowerCase(Locale.ROOT));
        }
    }
}
