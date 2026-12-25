package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Kind;
import io.github.maltenn.skyblockultimate.features.world.AreaReach.Reach;
import io.github.maltenn.skyblockultimate.features.world.AreaSearch.Goal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * {@code /sbu area}, or its key: the places of this island as lists, nearest on foot first. Words also find places on
 * other islands. A press starts the line, or names the warp to type. Everything is measured from where the player stood
 * when it opened, so a line never moves under the pointer.
 */
final class AreaList implements ClientMenus.Model {
    /** Lines of one kind at first, and after its last line was pressed. */
    private static final int LINES = 6, ALL_LINES = 100;
    /** Entrances of a place that are measured, and places measured in one tick once a whole kind is asked for. */
    private static final int DOORS = 2, A_TICK = 10;
    private static final int SKIP = 51, BACK = 52, END = 53, ROUND = 90, PAGE = 100, MORE = 200, ISLAND = 300, LINE = 1000;

    /** What a press or closing does. */
    interface Host {
        void lead(Goal goal);
        void end();
        void skip();
        void back();
        void close();
        void closed();
    }

    private record Near(Goal goal, List<AreaAtlas.Point> points, double straight) {}
    private record Row(Goal goal, Reach to) {}

    private final AreaSearch search;
    private AreaReach measure;
    private String island;
    private String here;
    private Vec3 feet;
    private final boolean leading;
    /** The round that is running, or null. */
    private final AreaRound round;
    private final Host host;
    private final Map<Goal, Reach> known = new HashMap<>();
    private final Map<Integer, Goal> targets = new HashMap<>();
    private final Set<Kind> whole = EnumSet.noneOf(Kind.class);
    private Kind measuring;
    private String words = "";
    private ItemPages pages;
    private long version;

    /** @param here the area the player is in, which is no place to go to */
    AreaList(AreaSearch search, AreaReach measure, String island, String here, Vec3 feet, boolean leading, AreaRound round, Host host) {
        this.search = search;
        this.measure = measure;
        this.island = island;
        this.here = here;
        this.feet = feet;
        this.leading = leading;
        this.round = round;
        this.host = host;
        render();
    }

    /** The island became known, or is another one. The words stay. */
    void moved(AreaReach measure, String island, String here, Vec3 feet) {
        this.measure = measure;
        this.island = island;
        this.here = here;
        this.feet = feet;
        known.clear();
        whole.clear();
        measuring = null;
        render();
    }

    @Override public String title() { return "Places"; }
    @Override public int rows() { return 6; }
    @Override public long version() { return version; }
    @Override public List<MenuItem> items() { return List.of(); }
    @Override public Optional<String> searchText() { return Optional.of(words); }
    @Override public Optional<ItemPages> pages() { return Optional.of(pages); }
    @Override public void closed() { host.closed(); }

    @Override
    public void search(String text) {
        words = text.strip();
        whole.clear();
        measuring = null;
        render();
    }

    @Override
    public void click(int slot, int button) {
        if (button != 0) return;
        if (slot == END && leading) {
            host.close();
            host.end();
        } else if (round != null && (slot == SKIP || slot == BACK)) {
            host.close();
            if (slot == SKIP) host.skip();
            else host.back();
        } else if (slot >= LINE && targets.containsKey(slot)) {
            var goal = targets.get(slot);
            host.close();
            host.lead(goal);
        } else if (slot >= MORE && slot < MORE + Kind.values().length && measuring == null) {
            measuring = Kind.values()[slot - MORE];
            render();
        }
    }

    /** A whole kind is measured over a few ticks, then shown at once. */
    @Override
    public void tick() {
        if (measuring == null) return;
        int left = A_TICK;
        for (Near near : near(measuring)) {
            if (known.containsKey(near.goal)) continue;
            if (left-- == 0) return;
            reach(near);
        }
        whole.add(measuring);
        measuring = null;
        render();
    }

    private Reach reach(Near near) {
        return known.computeIfAbsent(near.goal, ignored -> measure.best(feet, near.points, DOORS));
    }

    private List<Near> near(Kind kind) {
        String key = AreaAtlas.fold(words);
        return search.on(island).stream().filter(g -> g.kind() == kind && !g.is(here) && AreaAtlas.fold(g.name()).contains(key))
                .map(g -> {
                    var points = AreaReach.near(feet, search.points(g));
                    return new Near(g, points, points.getFirst().distance(feet));
                }).sorted(Comparator.comparingDouble(Near::straight)).limit(ALL_LINES).toList();
    }

    private void render() {
        version++;
        targets.clear();
        var lists = new ArrayList<ItemPages.Page>();
        if (round != null && words.isEmpty()) {
            var rows = new ArrayList<ItemPages.Row>();
            rows.add(new ItemPages.Row(SKIP, "", "Skip this one", "", "Leads to the next", "", Tone.NEUTRAL, "Skip"));
            if (round.begun()) rows.add(new ItemPages.Row(BACK, "", "Go back", "", "To the last one", "", Tone.NEUTRAL, "Go back"));
            String note = round.visited() + " of " + round.total;
            lists.add(ItemPages.Page.list(ROUND, round.goal.name(), note, Tone.ACCENT, rows, note, ""));
        }
        for (Kind kind : Kind.values()) {
            var near = near(kind);
            if (!near.isEmpty()) lists.add(kind(kind, near));
        }
        if (!words.isEmpty()) elsewhere(lists);
        pages = new ItemPages(title(), "~ straight line, no known way", words.isEmpty() ? "No places known here. Type to search the other islands"
                : "No place with that name", lists,
                leading ? Optional.of(new ItemPages.Action(END, "End line")) : Optional.empty());
    }

    private int line(Goal goal) {
        int slot = LINE + targets.size();
        targets.put(slot, goal);
        return slot;
    }

    private ItemPages.Page kind(Kind kind, List<Near> near) {
        boolean all = whole.contains(kind);
        int shown = all ? near.size() : near.size() <= LINES + 1 ? near.size() : LINES;
        var measured = new ArrayList<Row>();
        // A way is hardly ever shorter than the straight line, so the far ones need no search.
        for (Near place : all ? near : near.subList(0, Math.min(near.size(), 2 * LINES))) {
            if (measured.size() >= shown && measured.get(shown - 1).to.length() <= place.straight) break;
            measured.add(new Row(place.goal, reach(place)));
            measured.sort(Comparator.comparingDouble(row -> row.to.length()));
        }
        var rows = new ArrayList<ItemPages.Row>();
        for (Row row : measured.subList(0, shown)) {
            var p = row.to.point();
            rows.add(new ItemPages.Row(line(row.goal), "", row.goal.name(), AreaReach.metres(row.to),
                    (kind == Kind.ROUND ? search.points(row.goal).size() + " in turn · " : "")
                            + IncomingShares.compass(p.x() + .5 - feet.x(), p.z() + .5 - feet.z()) + (row.goal.own() ? " · visited" : ""),
                    "", Tone.NEUTRAL, "Lead me there"));
        }
        if (near.size() > shown) {
            rows.add(new ItemPages.Row(MORE + kind.ordinal(), "", "+" + (near.size() - shown) + " more", "",
                    measuring == kind ? "Measuring" : "Press to show", "", Tone.NEUTRAL, "Show more"));
        }
        String note = Integer.toString(near.size());
        return ItemPages.Page.list(PAGE + kind.ordinal(), label(kind), note, Tone.NEUTRAL, rows, note, "");
    }

    private void elsewhere(List<ItemPages.Page> lists) {
        String key = AreaAtlas.fold(words);
        int index = 0;
        for (String id : search.islands()) {
            if (id.equals(island)) continue;
            var found = search.on(id).stream().filter(g -> AreaAtlas.fold(g.name()).contains(key))
                    .sorted(Comparator.comparing((Goal g) -> !AreaAtlas.fold(g.name()).startsWith(key)).thenComparing(Goal::name)).toList();
            if (found.isEmpty()) continue;
            int shown = found.size() <= LINES + 1 ? found.size() : LINES;
            var rows = new ArrayList<ItemPages.Row>();
            for (Goal goal : found.subList(0, shown)) {
                rows.add(new ItemPages.Row(line(goal), "", goal.name(), "", one(goal.kind()), "", Tone.NEUTRAL, "Name the warp"));
            }
            if (found.size() > shown) rows.add(new ItemPages.Row(MORE + PAGE - 1, "", "+" + (found.size() - shown) + " more", "",
                    "One more letter finds less", "", Tone.NEUTRAL, ""));
            lists.add(ItemPages.Page.list(ISLAND + index++, island(id), "Other island", Tone.NEUTRAL, rows, "Other island", ""));
        }
    }

    private static String label(Kind kind) {
        return switch (kind) {
            case AREA -> "Areas";
            case INSIDE -> "Houses and caves";
            case NPC -> "NPCs";
            case PLACE -> "Shops and places";
            case ROUND -> "Rounds";
        };
    }

    private static String one(Kind kind) {
        return switch (kind) {
            case AREA -> "Area";
            case INSIDE -> "House or cave";
            case NPC -> "NPC";
            case PLACE -> "Place";
            case ROUND -> "Round";
        };
    }

    /** {@code the_rift} as {@code The Rift}. */
    static String island(String id) {
        var name = new StringBuilder();
        for (String word : id.split("_")) {
            if (word.isEmpty()) continue;
            if (!name.isEmpty()) name.append(' ');
            name.append(Character.toUpperCase(word.charAt(0))).append(word, 1, word.length());
        }
        return name.toString();
    }
}
