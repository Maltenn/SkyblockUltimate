package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.function.Supplier;

/** Where the shopping list's materials come from, for this player: their rates, minions, purse and Magic Find. */
final class MaterialSources implements MaterialPage.Source {
    private static final Id WOOD = Id.of("foraging_wood"), GEMS = Id.of("mining_gem"), CROPS = Id.of("garden.milestones");
    private static final List<String> GEMSTONES = GatherPlaces.all().values().stream().flatMap(List::stream).map(GatherPlaces.Place::rate)
            .filter(rate -> rate.startsWith("gem:")).map(rate -> rate.substring(4)).toList();
    /** Below this many of one kind, or while others are most of it, the hourly number says nothing about it. */
    private static final double ENOUGH = 640, MOSTLY = 0.8;

    private final Settings settings;
    private final Values values;
    private final Trackers trackers;
    private final Prices prices;
    private final Recipes recipes;
    private final RankedPages pages;
    private final RecipeBookOdds odds;
    private final Supplier<ShoppingListPlan> plan;

    MaterialSources(FeatureContext context, Recipes recipes, Supplier<ShoppingListPlan> plan) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        trackers = context.service(Trackers.class);
        prices = context.service(Prices.class);
        pages = context.service(RankedPages.class);
        this.recipes = recipes;
        this.plan = plan;
        odds = new RecipeBookOdds(settings, values, trackers);
    }

    /** Only shows: nothing is bought, crafted or walked by it. */
    String open() { return pages.open(new MaterialPage(this)) ? "" : "Can't open it right now"; }

    @Override
    public ShoppingListPlan plan() {
        var now = plan.get();
        return now == null || now.targets().isEmpty() ? null : now;
    }

    @Override public MaterialTrips trips() { return trips(plan()); }

    MaterialTrips trips(ShoppingListPlan list) {
        var ways = new MaterialWays(recipes, prices, ItemSources.bundled(), player());
        var crafted = new HashSet<String>();
        for (var target : list.targets()) {
            crafted.add(target.goal().key());
            target.steps().forEach(step -> crafted.add(step.key()));
        }
        return MaterialTrips.of(list.leaves(), !list.npc(), list.orders(), leaf -> ways.of(leaf.key(), leaf.units(), crafted));
    }

    /** The list with the place each material comes from, where there is no market to buy it. */
    ShoppingListPlan placed(ShoppingListPlan list) {
        if (!list.npc() || list.leaves().isEmpty()) return list;
        var trips = trips(list);
        return list.withPlaces(key -> {
            var pick = trips.find(key);
            return pick == null || pick.main() == null ? "" : pick.place();
        });
    }

    private boolean stranded() { return values.get(SkyblockValues.PROFILE_MODE).orElse("").equals("Stranded"); }

    private OptionalDouble purse() {
        return values.get(SkyblockValues.PURSE).map(coins -> OptionalDouble.of(coins)).orElseGet(OptionalDouble::empty);
    }

    private CraftedMinions crafted() {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return CraftedMinions.EMPTY;
        return new MinionBook(trackers.tracker(Id.of("items.minion_helper"))).crafted();
    }

    private boolean compactor(PlayerProgress progress) {
        String set = settings.get(MinionPlanner.UPGRADES);
        if (!set.equals("auto")) return !set.equals("none");
        return recipes.producing(MinionYield.COMPACTOR).stream().findFirst()
                .map(recipe -> CraftNeeds.of(recipe, progress, OptionalLong.empty()))
                .filter(needs -> !needs.isEmpty() && needs.stream().allMatch(need -> need.state() == AccessoryNeed.State.MET)).isPresent();
    }

    private MaterialWays.Player player() {
        var progress = values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE);
        return new MaterialWays.Player(stranded(), purse(), currency -> ShopOffer.balance(values, currency), crafted(),
                MinionPlanner.hours(settings.get(MinionPlanner.EMPTY)), compactor(progress), progress, this::rate, odds::factor,
                mob -> DropOdds.pace(trackers, mob), mob -> trackers.tracker(DropOdds.KILLS).total(DropOdds.counter(mob)),
                NpcStock.today(values));
    }

    /** Items an hour the player made of this kind, 0 when it was too little or mixed with others. */
    private double rate(String counter) {
        int colon = counter.indexOf(':');
        String name = counter.substring(colon + 1);
        return switch (counter.substring(0, colon)) {
            case "garden" -> trackers.tracker(CROPS).total(name + ".rate");
            case "wood" -> mostly(WOOD, name, trackers.tracker(WOOD).session("logs"));
            case "gem" -> mostly(GEMS, name, GEMSTONES.stream().mapToDouble(trackers.tracker(GEMS)::session).sum());
            default -> 0;
        };
    }

    private double mostly(Id id, String counter, double all) {
        double some = trackers.tracker(id).session(counter);
        return some >= ENOUGH && some >= MOSTLY * all ? trackers.tracker(id).perHour(counter) : 0;
    }

    /** To one digit: an hour more or less of a rate changes no choice worth a new list. */
    private static long rough(double value) {
        if (value <= 0) return 0;
        double step = Math.pow(10, Math.floor(Math.log10(value)));
        return Math.round(Math.round(value / step) * step);
    }

    @Override
    public Object state() {
        var state = new ArrayList<Object>(Arrays.asList(values.get(SkyblockValues.PROFILE_ID), stranded(), rough(purse().orElse(0)), island(), luck(),
                settings.get(MinionPlanner.EMPTY), settings.get(MinionPlanner.UPGRADES), settings.get(DropOdds.SHOWN),
                System.identityHashCode(values.get(PlayerProgress.VALUE).orElse(null)), values.get(SkyblockValues.CRAFTED_MINIONS)));
        var list = plan();
        if (list == null) return state;
        for (var leaf : list.leaves()) {
            for (var place : GatherPlaces.of(leaf.key())) if (!place.rate().isEmpty()) state.add(rough(rate(place.rate())));
        }
        return state;
    }

    @Override public String island() { return values.get(SkyblockValues.ISLAND).map(Islands::id).orElse(""); }

    @Override
    public String luck() {
        return !settings.get(DropOdds.SHOWN) ? "" : values.get(MagicFind.TOTAL).map(find -> DropOdds.with(find).strip()).orElse("");
    }
}
