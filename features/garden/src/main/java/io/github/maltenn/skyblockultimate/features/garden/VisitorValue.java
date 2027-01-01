package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressReading;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;

/** Last offer per visitor in this Garden session. Never intercepts menu clicks. */
@RegisterFeature(id = "garden.visitor_value", islands = {"garden"}, ownOnly = true)
public final class VisitorValue implements Feature {
    public static final Setting<String> PRICE_SOURCE = Setting.choice("garden.visitor_value.price_source",
            "insta", "insta", "order");
    public static final Setting<Long> RARE_MIN = Setting.wholeNumber("garden.visitor_value.rare_min",
            1_000_000, 0, 10_000_000_000L);
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle("garden.visitor_value.highlight_accept", true);
    public static final ValueKey<Double> COST = ValueKey.of("garden.visitor_cost", Double.class);
    public static final ValueKey<Double> REWARD = ValueKey.of("garden.visitor_reward_value", Double.class);
    public static final ValueKey<Double> PROFIT = ValueKey.of("garden.visitor_profit", Double.class);
    public static final ValueKey<Long> BRASS = ValueKey.of("garden.visitor_brass", Long.class);
    public static final ValueKey<Double> RATE = ValueKey.of("garden.coins_per_brass", Double.class);
    public static final ValueKey<Double> TOTAL = ValueKey.of("garden.visitors_total_profit", Double.class);

    private final Map<String, VisitorOffer> offers = new HashMap<>();
    private final Set<VisitorOffer.Item> announced = new HashSet<>();
    private boolean fired;
    private Optional<Menu> menu = Optional.empty();
    private Optional<VisitorOffer> current = Optional.empty();
    private Element panel = Element.EMPTY;
    private Optional<SlotDecoration> tint = Optional.empty();
    private Prices prices;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private Recipes recipes;
    private Tracker milestones;
    private ValuePublisher<Double> cost;
    private ValuePublisher<Double> reward;
    private ValuePublisher<Double> profit;
    private ValuePublisher<Long> brass;
    private ValuePublisher<Double> rate;
    private ValuePublisher<Double> total;

    private Subscription registration;

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.VISITORS.join(context);
        ProgressReading.READING.join(context);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        recipes = context.service(Recipes.class);
        milestones = context.service(Trackers.class).tracker(Id.of("garden.milestones"));
        cost = context.own(values.publish(COST));
        reward = context.own(values.publish(REWARD));
        profit = context.own(values.publish(PROFIT));
        brass = context.own(values.publish(BRASS));
        rate = context.own(values.publish(RATE));
        total = context.own(values.publish(TOTAL));
        var panels = context.service(MenuPanels.class);
        MenuPanels.Provider provider = contents -> contents.menu().equals(menu) ? panel : Element.EMPTY;
        registration = panels.add(context.featureId(), provider);
        context.own(() -> registration.close());
        Runnable redraw = () -> {
            registration.close();
            registration = panels.add(context.featureId(), provider);
            refresh();
        };
        context.on(PricesUpdated.class, event -> redraw.run());
        context.own(values.observe(PlayerProgress.VALUE, ignored -> {
            if (current.isPresent()) redraw.run();
        }));
        context.own(context.service(SlotOverlays.class).addIcons(context.featureId(), (name, lore, open) ->
                tint.isPresent() && settings.get(HIGHLIGHT) && menu.filter(open::equals).isPresent()
                        && VisitorOffer.ACCEPT.compiled().matcher(name).matches()
                        ? tint : Optional.empty()));
        context.on(MenuChanged.class, event -> update(event.menu()));
        context.own(settings.onChange(PRICE_SOURCE, ignored -> refresh()));
        for (var fee : List.of(BazaarTax.PERCENT, AuctionFees.CLAIM_PERCENT)) {
            context.own(values.observe(fee, ignored -> refresh()));
        }
        context.own(settings.onChange(RARE_MIN, ignored -> refresh()));
        update(context.service(SkyblockState.class).menu());
    }

    private void update(Optional<Menu> open) {
        menu = open;
        var next = open.flatMap(m -> VisitorOffer.read(m, values.get(Visitors.NAMES).orElse("")));
        if (!next.equals(current)) {
            current = next;
            announced.clear();
            fired = false;
            current.ifPresent(offer -> offers.put(offer.name(), offer));
            refresh();
        }
    }

    private void refresh() {
        boolean order = settings.get(PRICE_SOURCE).equals("order");
        var fees = VisitorQuote.Fees.of(values);
        var exchange = VisitorQuote.best(prices, fees);
        double sum = 0;
        boolean complete = true;
        VisitorQuote active = null;
        for (VisitorOffer offer : offers.values()) {
            var quote = VisitorQuote.price(offer, prices, order, exchange, fees);
            if (quote.profit().isEmpty()) {
                complete = false;
            } else {
                sum += quote.profit().getAsDouble();
            }
            if (offer.equals(current.orElse(null))) {
                active = quote;
            }
        }
        publish(total, complete ? OptionalDouble.of(sum) : OptionalDouble.empty());
        if (active == null) {
            panel = Element.EMPTY;
            tint = Optional.empty();
            cost.clear();
            reward.clear();
            profit.clear();
            brass.clear();
            rate.clear();
            return;
        }
        VisitorOffer offer = current.orElseThrow();
        publish(cost, active.cost());
        publish(reward, active.rewardValue());
        publish(profit, active.profit());
        brass.set(offer.brass());
        exchange.ifPresentOrElse(best -> rate.set(best.rate()), rate::clear);
        long minimum = settings.get(RARE_MIN);
        panel = active.panel(offer, exchange, order, minimum, farm(offer));
        // A visitor served for the first time counts for the Garden for good, so no red on that offer.
        tint = active.profit().isEmpty() || active.profit().getAsDouble() < 0 && VisitorWorld.firstVisit(menu) ? Optional.empty()
                : Optional.of(SlotDecoration.highlight(active.profit().getAsDouble() < 0 ? 0x60FF5555 : 0x6055FF55));
        if (!fired && active.profit().isPresent()) {
            fired = true;
            triggers.fire(Id.of("garden.visitor_offer"), Map.of("name", offer.name(), "brass", offer.brass(),
                    "cost", active.cost().getAsDouble(), "profit", active.profit().getAsDouble()));
        }
        for (var line : active.rewards()) {
            if (line.rare(minimum) && announced.add(line.item())) {
                triggers.fire(Id.of("garden.visitor_rare_reward"), Map.of("name", offer.name(),
                        "item", line.item().name(), "value", line.value().getAsDouble()));
            }
        }
    }

    private OptionalLong farm(VisitorOffer offer) {
        List<Map.Entry<String, Long>> items = new ArrayList<>();
        for (var item : offer.requests()) {
            var id = prices.idForName(item.name());
            if (id.isEmpty()) return OptionalLong.empty();
            items.add(Map.entry(id.get(), item.count()));
        }
        var available = new VisitorRecipes(recipes, values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE));
        return FarmTime.seconds(items, available, CropMilestones.read(milestones).rates());
    }

    private static void publish(ValuePublisher<Double> publisher, OptionalDouble amount) {
        amount.ifPresentOrElse(publisher::set, publisher::clear);
    }
}
