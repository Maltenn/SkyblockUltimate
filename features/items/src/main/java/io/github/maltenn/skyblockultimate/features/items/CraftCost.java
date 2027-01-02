package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "items.craft_cost")
public final class CraftCost implements Feature, Tooltips.ShiftProvider {
    private static final String ID = "items.craft_cost";
    public static final Setting<String> BUY = CraftCosts.BUY;
    public static final Setting<Long> DEPTH = CraftCosts.DEPTH;
    public static final Setting<Boolean> FORGE = CraftCosts.FORGE;
    public static final Setting<Boolean> PROFIT = Setting.toggle(ID + ".profit", true);
    public static final Setting<Long> MIN_SAVING = Setting.wholeNumber(ID + ".min_saving", 3, 0, 100);
    public static final ValueKey<String> ITEM = ValueKey.of(ID + "_item", String.class);
    public static final ValueKey<Double> LAST = ValueKey.of(ID + "_last", Double.class);
    public static final ValueKey<Double> SAVING = ValueKey.of(ID + "_saving", Double.class);
    public static final ValueKey<Double> GAIN = ValueKey.of(ID + "_profit", Double.class);
    static final Id PROFITABLE = Id.of(ID + "_profitable");

    private record Hover(String key, int count) {}
    private record State(boolean profitable, long update) {}
    private final Map<Hover, CraftCostLines.View> cache = new HashMap<>();
    private final Map<String, State> states = new HashMap<>();
    private CraftCosts graph;
    private Settings settings;
    private Prices prices;
    private Triggers triggers;
    private ValuePublisher<String> item;
    private ValuePublisher<Double> last, saving, profit;
    private long stamp = -1;
    private long update;
    private SkyblockItem previous;
    private Hover hover;
    private CraftCostLines.View view;
    private BazaarTax tax;
    private Values values;
    private Trackers trackers;
    private CraftAccess.Inputs inputs;
    private CraftAccess access;
    private boolean checkAccess;

    @Override public void activate(FeatureContext context) {
        ProgressReading.READING.join(context);
        trackers = context.service(Trackers.class);
        inputs = null;
        access = null;
        checkAccess = true;
        graph = context.service(CraftCosts.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        tax = context.service(BazaarTax.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        item = context.own(values.publish(ITEM));
        last = context.own(values.publish(LAST));
        saving = context.own(values.publish(SAVING));
        profit = context.own(values.publish(GAIN));
        reset();
        var clock = context.service(InstantSource.class);
        context.on(MenuChanged.class, event -> {
            if (event.contentsArrived()) event.menu().ifPresent(menu ->
                    CraftSteps.observePage(menu, values, prices, trackers, clock));
            checkAccess = true;
        });
        context.own(values.observe(PlayerProgress.VALUE, ignored -> checkAccess = true));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> checkAccess = true));
        context.own(values.observe(CraftSteps.SAVED_RECIPES, ignored -> checkAccess = true));
        context.on(ServerChanged.class, ignored -> reset());
        context.on(GameContextChanged.class, ignored -> reset());
        context.on(PricesUpdated.class, ignored -> update++);
        context.own(settings.onChange(BUY, ignored -> reset()));
        context.own(settings.onChange(DEPTH, ignored -> reset()));
        context.own(settings.onChange(FORGE, ignored -> reset()));
        context.own(settings.onChange(PROFIT, ignored -> reset()));
        context.own(settings.onChange(MIN_SAVING, ignored -> reset()));
        context.own(values.observe(ForgeTime.QUICK, ignored -> stamp = -1));
        context.own(values.observe(ForgeTime.MOLTEN, ignored -> stamp = -1));
        context.own(values.observe(BazaarTax.PERCENT, ignored -> reset()));
        context.own(values.observe(AuctionFees.CLAIM_PERCENT, ignored -> reset()));
        context.own(settings.onChange(PriceTooltips.STACK, ignored -> reset()));
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this));
    }

    private void reset() {
        states.clear();
        cache.clear();
        previous = null;
        hover = null;
        item.clear();
        last.clear();
        saving.clear();
        profit.clear();
    }

    @Override public List<TooltipLine> lines(SkyblockItem stack, boolean shift) {
        if (checkAccess) {
            checkAccess = false;
            var next = CraftAccess.Inputs.read(values);
            if (!next.equals(inputs)) {
                inputs = next;
                access = null;
                states.clear();
                stamp = -1;
            }
        }
        long current = graph.version();
        if (stamp != current) {
            stamp = current;
            cache.clear();
            previous = null;
            hover = null;
        }
        if (previous != stack) {
            String key = prices.priceKey(stack);
            int count = settings.get(PriceTooltips.STACK) ? Math.max(1, stack.count()) : 1;
            if (hover == null || hover.count != count || !hover.key.equals(key)) {
                hover = new Hover(key, count);
                view = cache.computeIfAbsent(hover, this::evaluate);
                publish(key);
            }
            previous = stack;
        }
        return shift ? view.shift() : view.normal();
    }

    private CraftCostLines.View evaluate(Hover request) {
        String key = request.key;
        // A potion whose kind is unknown, or an icon with its id (the Healer class), is not the Water Bottle.
        if (key.equals("POTION")) return CraftCostLines.View.EMPTY;
        var recipe = graph.production(key);
        if (recipe.isEmpty()) return CraftCostLines.View.EMPTY;
        var quote = recipe.get();
        var lock = lock(quote);
        var direct = graph.direct(key);
        // Production can break a price tie in favor of crafting. The same cost at a shop needs no unlock.
        if (!lock.isEmpty() && direct.isPresent() && direct.get().route() == CraftQuote.Route.NPC_SHOP
                && direct.get().unitCost() == quote.unitCost()) {
            quote = direct.get();
            lock = "";
        }
        double buy = lock.isEmpty() && direct.isPresent() ? direct.get().unitCost() : 0;
        double net = lock.isEmpty() && settings.get(PROFIT) && prices.valuation() != Valuation.NPC ? sale(key, request.count) : 0;
        return CraftCostLines.build(quote, request.count, buy, net, settings.get(MIN_SAVING),
                id -> ShoppingListBook.name(prices, id), ForgeTime.of(values), lock);
    }

    private String lock(CraftQuote quote) {
        if (quote.route() != CraftQuote.Route.CRAFT) return "";
        // AcrossWarps still holds the last book until the server identifies this profile.
        if (access == null) access = inputs.profile() == null ? new CraftAccess(inputs.progress()) : inputs.build(trackers);
        var own = access.lock(quote.key(), ShoppingListBook.name(prices, quote.key()));
        if (own.isPresent()) return label("Locked", own.get());
        return partLock(quote, settings.get(DEPTH).intValue(), new HashSet<>());
    }

    private String partLock(CraftQuote quote, int depth, Set<String> path) {
        if (depth <= 1 || !path.add(quote.key())) return "";
        for (var part : quote.parts()) {
            if (part.route() != CraftQuote.Route.CRAFT || path.contains(part.key())) continue;
            String name = ShoppingListBook.name(prices, part.key());
            var reason = access.lock(part.key(), name);
            if (reason.isPresent()) return label(name + " locked", reason.get());
            if (depth <= 2) continue;
            // A fresh root search can take a cheaper path outside the parent's depth or through an ancestor.
            var child = graph.production(part.key()).orElse(null);
            if (child == null || child.route() != CraftQuote.Route.CRAFT || child.unitCost() != part.unitCost()) continue;
            String nested = partLock(child, depth - 1, path);
            if (!nested.isEmpty()) return nested;
        }
        path.remove(quote.key());
        return "";
    }

    private static String label(String prefix, String reason) {
        return reason.isEmpty() ? prefix : prefix + " · " + reason;
    }

    private double sale(String key, int count) {
        return sale(prices, tax.points(), AuctionFees.claimRate(values), key, count);
    }

    /** What selling pays after Bazaar tax or auction fees, 0 without a price. */
    static double sale(Prices prices, long tax, double claim, String key, int count) {
        var sell = prices.bazaarSell(key);
        if (sell.isPresent()) return sell.getAsDouble() * count * (1 - tax / 10000.0);
        var bin = prices.cleanBin(key).isPresent() ? prices.usualClean(key) : usual(prices, key);
        return ListingQuote.quote(bin, OptionalDouble.empty(), OptionalDouble.empty(),
                count, true, false, "exact", 0, claim).net();
    }

    /** The lowest BIN, but no more than it usually is: a single dear listing is nobody's price. */
    static OptionalDouble usual(Prices prices, String key) {
        var lowest = prices.lowestBin(key);
        double typical = typical(prices, key).orElse(0);
        return typical > 0 ? OptionalDouble.of(Math.min(typical, lowest.getAsDouble())) : lowest;
    }

    /**
     * What buying one costs for a plan: the usual lowest BIN of the last three days (one day without it). A single listing,
     * absurdly dear or cheap, does not change it. Empty while nobody sells one, the lowest BIN without a history.
     */
    static OptionalDouble typical(Prices prices, String key) {
        var lowest = prices.lowestBin(key);
        if (lowest.orElse(0) <= 0) return OptionalDouble.empty();
        for (int days : new int[]{3, 1}) {
            var median = prices.averageBin(key, days);
            if (median.orElse(0) > 0) return median;
        }
        return lowest;
    }

    private void publish(String key) {
        if (view.cost() > 0) item.set(key);
        else item.clear();
        positive(last, view.cost());
        positive(saving, view.saving());
        positive(profit, view.profit());
        // A missing sale is not evidence of an unprofitable market. Re-establish
        // the baseline when both prices are known again.
        if (view.cost() <= 0 || view.profit() <= -view.cost()) {
            states.remove(key);
            return;
        }
        boolean now = view.profit() > 0 && view.profit() * 100 >= settings.get(MIN_SAVING) * view.cost();
        State before = states.put(key, new State(now, update));
        if (now && before != null && !before.profitable && before.update != update)
            triggers.fire(PROFITABLE, Map.of("item", key, "profit", view.profit(), "cost", view.cost()));
    }

    private static void positive(ValuePublisher<Double> output, double amount) {
        if (amount > 0) output.set(amount);
        else output.clear();
    }
}
