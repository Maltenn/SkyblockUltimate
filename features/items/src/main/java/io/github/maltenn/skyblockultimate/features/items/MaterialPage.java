package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.MaterialTrips.Pick;
import io.github.maltenn.skyblockultimate.features.items.MaterialWay.Kind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

/** The page behind {@code /sbu buy sources}: where every missing material comes from, one trip under one heading. */
final class MaterialPage implements RankedPage {
    /** Ticks between two looks at rates and the purse. */
    private static final int LOOK = 20;
    private static final int TOGETHER = 6;

    /** Where the page looks: {@link ShoppingList}. */
    interface Source {
        /** Equal while the list, the player's rates and what they have say the same. */
        Object state();
        /** Null while there is no list. */
        ShoppingListPlan plan();
        MaterialTrips trips();
        /** Our id of the island the player is on, empty when unknown. */
        String island();
        /** With which Magic Find the chances count, empty when none is known. */
        String luck();
    }

    private final Source source;
    private int ticks;
    private long version;
    private Object seen;
    private ShoppingListPlan plan;
    private MaterialTrips trips = new MaterialTrips(List.of());

    MaterialPage(Source source) { this.source = source; }

    @Override public String title() { return "Where to get it"; }

    @Override
    public long version() {
        if (seen == null || source.plan() != plan || ++ticks % LOOK == 0) {
            var now = List.of(source.state());
            if (!now.equals(seen) || source.plan() != plan) {
                seen = now;
                plan = source.plan();
                trips = plan == null ? new MaterialTrips(List.of()) : source.trips();
                version++;
            }
        }
        return version;
    }

    @Override
    public String facts() {
        version();
        long islands = trips.picks().stream().filter(pick -> pick.main() != null && pick.main().trip() && !pick.main().island().isEmpty())
                .map(Pick::group).filter(group -> !group.equals(MaterialTrips.BUY)).distinct().count();
        String luck = source.luck();
        return (islands == 0 ? "" : islands + (islands == 1 ? " island" : " islands")) + (islands > 0 && !luck.isEmpty() ? " · " : "") + luck;
    }

    @Override
    public List<Row> rows(int tab) {
        version();
        var sizes = new HashMap<String, Integer>();
        trips.picks().forEach(pick -> sizes.merge(pick.group(), 1, Integer::sum));
        return trips.picks().stream().map(pick -> row(pick, sizes.get(pick.group()))).toList();
    }

    private Row row(Pick pick, int size) {
        var leaf = pick.leaf();
        var main = pick.main();
        String heading = pick.group() + (size > 1 && main != null && main.trip() ? " · " + size + " in one trip" : "");
        String name = leaf.name() + " ×" + Format.shortNumber(leaf.units());
        if (pick.group().equals(MaterialTrips.BUY)) {
            return new Row(leaf.key(), leaf.key(), name, ThemeTokens.TEXT, pick.ways().isEmpty() ? "" : ways(pick.ways().size()),
                    Format.coins(leaf.total(plan.orders())), switch (leaf.price().route()) {
                        case BAZAAR -> "Bazaar";
                        case AUCTION -> "AH";
                        default -> "";
                    }, State.READY, heading);
        }
        if (main == null) return new Row(leaf.key(), leaf.key(), name, ThemeTokens.TEXT, "", "", "", State.UNKNOWN, heading);
        String gain = main.time(), under = "";
        if (pick.side() != null && pick.side().timed()) {
            under = pick.side().kind() == Kind.MINION ? "minion " + pick.side().time() : pick.side().time() + " by hand";
        } else if (pick.ways().size() > 1) under = ways(pick.ways().size());
        return new Row(leaf.key(), leaf.key(), name, ThemeTokens.TEXT, what(pick), gain, under, main.open() ? State.READY : State.MISSING, heading);
    }

    private static String ways(int count) { return count + (count == 1 ? " source" : " sources"); }

    /** {@code Coal Mine · Mine}, or how many mobs there have it while nothing says which is quickest. */
    private static String what(Pick pick) {
        var way = pick.main();
        if (way.kind() == Kind.MINION) return way.name();
        if (pick.mobs() > 0) return pick.mobs() + " mobs have it";
        return way.name() + " · " + way.how();
    }

    @Override
    public String nothing(int tab) {
        return plan == null ? "Nothing on the shopping list. Add an item with /sbu buy" : "You have everything";
    }

    @Override
    public List<Element> details(String id) {
        version();
        var pick = trips.find(id);
        if (pick == null) return List.of();
        var leaf = pick.leaf();
        var body = new ArrayList<Element>();
        body.add(Ui.header(leaf.key(), leaf.name(), Element.EMPTY));
        body.add(Ui.keyRow("Missing", "×" + ShoppingListCard.count(leaf.units())));
        if (leaf.stock().amount() > 0) body.add(Ui.row("You have", leaf.stock().prefix() + ShoppingListCard.count(leaf.stock().amount())));
        if (!leaf.stored().isEmpty()) body.add(Ui.hint(leaf.stored()));
        var wanted = plan.targets().stream().filter(target -> target.plan().rawMissing().containsKey(leaf.key()))
                .map(ShoppingListPlan.Target::name).distinct().toList();
        if (!wanted.isEmpty() && !wanted.equals(List.of(leaf.name()))) body.add(Ui.row("For", String.join(", ", wanted)));
        if (pick.ways().isEmpty()) {
            AccessoryDetails.note(body, "None of our tables says where it comes from. Its wiki page may.");
            return body;
        }
        var timed = pick.ways().stream().filter(way -> way.open() && way.timed()).sorted(Comparator.comparingDouble(MaterialWay::hours)).toList();
        ways(body, timed.size() > 1 ? "Fastest first" : "Time known", timed);
        ways(body, timed.isEmpty() ? "Sources" : "No time known", pick.ways().stream().filter(way -> way.open() && !way.timed()).toList());
        ways(body, "Not yet", pick.ways().stream().filter(way -> !way.open()).toList());
        var together = trips.together(pick);
        if (!together.isEmpty()) {
            AccessoryDetails.section(body, "On the same trip");
            int shown = Ui.shown(together.size(), TOGETHER);
            together.stream().limit(shown).forEach(other -> body.add(Ui.itemRow(other.leaf().key(), other.leaf().name(), what(other))));
            if (together.size() > shown) body.add(Ui.hint("+" + (together.size() - shown) + " more"));
        }
        return body;
    }

    private static void ways(List<Element> body, String title, List<MaterialWay> ways) {
        if (ways.isEmpty()) return;
        AccessoryDetails.section(body, title);
        for (var way : ways) {
            body.add(Ui.row(way.name(), way.time().isEmpty() ? way.how() : way.time(), way.open() ? Tone.NEUTRAL : Tone.WARNING));
            var facts = new ArrayList<String>();
            if (!way.time().isEmpty() && way.kind() != Kind.MINION) facts.add(way.how());
            String island = MaterialWay.title(way.island());
            if (way.trip() && !way.island().isEmpty() && !island.equals(way.name())) facts.add(island);
            facts.addAll(way.facts());
            facts.forEach(fact -> AccessoryDetails.note(body, fact));
        }
    }

    @Override
    public List<Action> actions(String id) {
        version();
        var pick = trips.find(id);
        var actions = new ArrayList<Action>();
        if (pick == null) return actions;
        // A player who buys it has no main way: then the first that leads somewhere.
        var way = pick.main() != null && pick.main().trip() ? pick.main() : pick.main() == null
                ? pick.ways().stream().filter(w -> w.open() && w.trip()).findFirst().orElse(null) : null;
        if (pick.main() != null && !pick.main().trip()) {
            actions.add(Action.command(new MenuButton("source_minion", "Minions", "minecraft:paper", "sbu minions", MenuButtons.State.NORMAL, false)));
        }
        if (way == null) return actions;
        if (!way.place().isEmpty()) actions.add(Action.command(new MenuButton("source_way", "Show the way", "minecraft:compass",
                "sbu area " + way.place(), MenuButtons.State.NORMAL, false)));
        if (!way.island().equals(source.island())) MaterialWay.island(way.island()).filter(island -> !island.warp().isEmpty()).ifPresent(island -> actions.add(Action.command(
                new MenuButton("source_warp", "Warp", "minecraft:ender_pearl", "warp " + island.warp(), MenuButtons.State.NORMAL, false))));
        // On another island the warp comes first, and only then the way.
        if (!actions.isEmpty()) actions.set(actions.size() - 1, actions.getLast().asMain());
        return actions;
    }
}
