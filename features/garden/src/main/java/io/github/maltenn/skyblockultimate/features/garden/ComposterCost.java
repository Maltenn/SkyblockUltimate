package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "garden.composter_cost", islands = {"garden"}, ownOnly = true)
public final class ComposterCost implements Feature {
    private static final String PREFIX = "garden.composter_cost.";
    public static final Setting<String> INPUT = Setting.choice(PREFIX + "input_price", "buy", "buy", "order");
    public static final Setting<String> OUTPUT = Setting.choice(PREFIX + "output_price", "insta", "insta", "order");
    public static final Setting<Long> TOP = Setting.wholeNumber(PREFIX + "top", 5, 1, 10);
    public static final Setting<Long> WARN = Setting.wholeNumber(PREFIX + "warn_minutes", 30, 0, 1440);
    public static final Setting<Boolean> LOSS_ALERT = Setting.toggle(PREFIX + "unprofitable_alert", false);
    public static final Setting<Boolean> CHANGE_ALERT = Setting.toggle(PREFIX + "cheapest_alert", false);

    public static final ValueKey<String> CHEAPEST_MATTER =
            ValueKey.of("garden.composter_cheapest_matter", String.class);
    public static final ValueKey<String> CHEAPEST_FUEL =
            ValueKey.of("garden.composter_cheapest_fuel", String.class);
    public static final ValueKey<Double> COST_PER_COMPOST =
            ValueKey.of("garden.composter_cost_per_compost", Double.class);
    public static final ValueKey<Double> PROFIT_PER_COMPOST =
            ValueKey.of("garden.composter_profit_per_compost", Double.class);
    public static final ValueKey<Double> PROFIT_PER_HOUR =
            ValueKey.of("garden.composter_profit_per_hour", Double.class);
    public static final ValueKey<Double> COMPOSTS_PER_HOUR =
            ValueKey.of("garden.composter_composts_per_hour", Double.class);
    public static final ValueKey<Double> FILL_COST =
            ValueKey.of("garden.composter_fill_cost", Double.class);
    public static final ValueKey<Long> EMPTY_IN =
            ValueKey.of("garden.composter_empty_in", Long.class);
    public static final ValueKey<String> LIMIT =
            ValueKey.of("garden.composter_limit", String.class);
    public static final ValueKey<Boolean> LEVELS_KNOWN =
            ValueKey.of("garden.composter_levels_known", Boolean.class);
    public static final ValueKey<Boolean> LOW =
            ValueKey.of("garden.composter_low", Boolean.class);

    private ValuePublisher<String> cheapestMatter;
    private ValuePublisher<String> cheapestFuel;
    private ValuePublisher<Double> costPerCompost;
    private ValuePublisher<Double> profitPerCompost;
    private ValuePublisher<Double> profitPerHour;
    private ValuePublisher<Double> compostsPerHour;
    private ValuePublisher<Double> fillCost;
    private ValuePublisher<Long> emptyIn;
    private ValuePublisher<String> limit;
    private ValuePublisher<Boolean> levelsKnown;
    private ValuePublisher<Boolean> low;
    private static final ComposterInputs DATA = ComposterInputs.load();
    private final ComposterLevels levels = new ComposterLevels();
    private Values values;
    private Prices prices;
    private static final Setting<Boolean> GARDEN_CARD = Setting.toggle("garden.hud.enabled", true);

    private Settings settings;
    private Hud hud;
    private Alerts alerts;
    private Triggers triggers;
    private Element panel = Element.EMPTY;
    private Map<Element, PanelPart> parts = Map.of();
    private boolean menuOpen;
    private ComposterQuote quote;
    /** The profile's tracker, once the profile is known. */
    private Tracker saved;
    private long lastMatter = -1;
    private long lastFuel = -1;

    /** Alerts already given. A new visit to the Garden can read prices before the profile is known. */
    private static final class Sent {
        boolean loss;
        boolean low;
    }

    private static final Kept<Sent> KEPT = new Kept<>(Sent::new);
    private Sent sent;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        sent = KEPT.open(context);
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        hud = context.service(Hud.class);
        triggers = context.service(Triggers.class);
        cheapestMatter = context.own(values.publish(CHEAPEST_MATTER));
        cheapestFuel = context.own(values.publish(CHEAPEST_FUEL));
        costPerCompost = context.own(values.publish(COST_PER_COMPOST));
        profitPerCompost = context.own(values.publish(PROFIT_PER_COMPOST));
        profitPerHour = context.own(values.publish(PROFIT_PER_HOUR));
        compostsPerHour = context.own(values.publish(COMPOSTS_PER_HOUR));
        fillCost = context.own(values.publish(FILL_COST));
        emptyIn = context.own(values.publish(EMPTY_IN));
        limit = context.own(values.publish(LIMIT));
        levelsKnown = context.own(values.publish(LEVELS_KNOWN));
        low = context.own(values.publish(LOW));
        var tracker = context.service(Trackers.class).tracker(context.featureId());
        values.get(SkyblockValues.PROFILE_ID).ifPresent(id -> attach(tracker));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            id.ifPresentOrElse(key -> attach(tracker), this::detach);
            refresh();
        }));
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> {
            detach();
            KEPT.forget(values);
            sent = KEPT.of(values);
            refresh();
        }));
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents ->
                contents.menu().filter(ComposterCost::isComposter).isPresent() ? panel : Element.EMPTY,
                element -> Optional.ofNullable(parts.get(element))));
        context.own(values.observe(SackStock.STOCK, ignored -> {
            if (menuOpen) refresh();
        }));
        context.on(MenuChanged.class, event -> menu(event.menu()));
        context.on(PricesUpdated.class, event -> reprice());
        context.own(values.observe(BazaarTax.PERCENT, ignored -> reprice()));
        context.own(settings.onChange(INPUT, ignored -> reprice()));
        context.own(settings.onChange(OUTPUT, ignored -> reprice()));
        context.own(settings.onChange(TOP, ignored -> refresh()));
        context.own(settings.onChange(WARN, ignored -> refresh()));
        // Read all three published values together after Composter has processed this update.
        context.on(TabWidgetChanged.class, EventPriority.LATE, event -> {
            if (event.name().equals("Composter")) {
                refresh();
            }
        });
        context.own(values.observe(Composter.TIME_LEFT, time -> {
            if (time.isEmpty() || lastMatter < 0) {
                refresh();
            }
        }));
        menu(context.service(SkyblockState.class).menu());
        reprice();
    }

    /** A new visit to the Garden must not repeat an alert, so the profile remembers both. */
    private void attach(Tracker tracker) {
        if (saved != null) detach();
        saved = tracker;
        sent = KEPT.of(values);
        levels.attach(tracker);
        lossSent(sent.loss || flag("loss_sent"));
        lowSent(sent.low || flag("low_sent"));
    }

    private void detach() {
        saved = null;
        levels.detach();
    }

    private boolean flag(String key) {
        return saved.label(key).filter("true"::equals).isPresent();
    }

    private void lossSent(boolean sent) {
        this.sent.loss = sent;
        remember("loss_sent", sent);
    }

    private void lowSent(boolean sent) {
        this.sent.low = sent;
        remember("low_sent", sent);
    }

    private void remember(String key, boolean sent) {
        if (saved != null && flag(key) != sent) saved.setLabel(key, Boolean.toString(sent));
    }

    private static boolean isComposter(Menu menu) {
        return menu.type().equals("composter") || menu.type().equals("composter_upgrades");
    }

    private void menu(Optional<Menu> open) {
        menuOpen = open.filter(ComposterCost::isComposter).isPresent();
        if (menuOpen) {
            open.filter(m -> m.type().equals("composter_upgrades")).ifPresent(levels::read);
            refresh();
        } else {
            panel = Element.EMPTY;
        }
    }

    private void reprice() {
        var next = ComposterQuote.read(DATA, prices, settings.get(INPUT).equals("order"),
                settings.get(OUTPUT).equals("order"), BazaarTax.points(values) / 10_000.0);
        pick("matter", cheapestMatter, next.matter(), quote == null ? List.of() : quote.matter());
        pick("fuel", cheapestFuel, next.fuel(), quote == null ? List.of() : quote.fuel());
        quote = next;
        refresh();
    }

    private void pick(String kind, ValuePublisher<String> publisher, List<ComposterQuote.Input> ranked,
                      List<ComposterQuote.Input> previous) {
        if (ranked.isEmpty()) {
            publisher.clear();
            return;
        }
        var item = ranked.getFirst();
        publisher.set(item.name());
        if (!previous.isEmpty() && !previous.getFirst().name().equals(item.name())) {
            triggers.fire(Id.of("garden.composter_cheapest_changed"), Map.of("kind", kind,
                    "item", item.name(), "per_thousand", item.perThousand()));
            if (settings.get(CHANGE_ALERT)) {
                asked("Cheapest " + kind + " · " + item.name());
            }
        }
    }

    private void refresh() {
        if (quote == null) {
            return;
        }
        ComposterMath math = levels.math();
        levelsKnown.set(levels.known());
        compostsPerHour.set(math.perHour());
        // Time is the last field set by the stock reader and also signals its withdrawal.
        boolean available = values.get(Composter.TIME_LEFT).isPresent();
        long matter = available ? values.get(Composter.ORGANIC_MATTER).orElse(-1L) : -1;
        long fuel = available ? values.get(Composter.FUEL).orElse(-1L) : -1;
        updateRun(math, matter, fuel);
        long organicGap = matter < 0 ? -1 : Math.max(0, math.maxMatter() - matter);
        long fuelGap = fuel < 0 ? -1 : Math.max(0, math.maxFuel() - fuel);
        Double profit = null;
        Double hourly = null;
        if (quote.matter().isEmpty() || quote.fuel().isEmpty()) {
            costPerCompost.clear();
            fillCost.clear();
        } else {
            var organic = quote.matter().getFirst();
            var energy = quote.fuel().getFirst();
            double cost = (math.matter() * organic.perThousand() + math.fuel() * energy.perThousand())
                    / 1000 / math.yieldPerCycle();
            costPerCompost.set(cost);
            if (organicGap >= 0 && fuelGap >= 0) {
                fillCost.set(organic.fillCost(organicGap) + energy.fillCost(fuelGap));
            } else {
                fillCost.clear();
            }
            if (quote.output().isPresent()) {
                profit = quote.output().getAsDouble() - cost;
                hourly = profit * math.perHour();
                profitPerCompost.set(profit);
                profitPerHour.set(hourly);
                if (profit > cost * 0.05) {
                    lossSent(false);
                } else if (profit < 0 && !sent.loss) {
                    lossSent(true);
                    triggers.fire(Id.of("garden.composter_unprofitable"), Map.of("profit_per_hour", hourly,
                            "matter", organic.name(), "fuel", energy.name()));
                    if (settings.get(LOSS_ALERT)) {
                        asked("Composting at a loss");
                    }
                }
            }
        }
        if (profit == null) {
            profitPerCompost.clear();
            profitPerHour.clear();
        }
        if (menuOpen) {
            var clicks = new IdentityHashMap<Element, PanelPart>();
            panel = quote.panel(levels.known(), settings.get(TOP).intValue(), organicGap, fuelGap, hourly, profit,
                    this::stored, prices.valuation() == Valuation.MARKET, clicks);
            parts = clicks;
        }
    }

    private long stored(String id) {
        return values.get(SackStock.STOCK).flatMap(stock -> stock.forItem(id)).map(SackStock.Entry::amount).orElse(0L);
    }

    private void updateRun(ComposterMath math, long matter, long fuel) {
        boolean refill = matter > lastMatter || fuel > lastFuel;
        lastMatter = matter;
        lastFuel = fuel;
        String time = values.get(Composter.TIME_LEFT).orElse("");
        if (matter < 0 || fuel < 0 || time.isBlank()) {
            emptyIn.clear();
            limit.clear();
            low.clear();
            return;
        }
        var run = math.remaining(matter, fuel, GardenTab.seconds(time).orElse(-1));
        boolean stopped = Composter.inactive(time);
        long seconds = stopped ? 0 : run.seconds();
        emptyIn.set(seconds);
        limit.set(run.limit());
        long threshold = settings.get(WARN) * 60;
        boolean warning = !stopped && seconds < threshold;
        low.set(warning);
        // A small tank never reaches twice a long lead. Half way from the lead to full rearms it then.
        long full = math.remaining(math.maxMatter(), math.maxFuel(), -1).seconds();
        long rearm = full > threshold ? Math.min(2 * threshold, (threshold + full) / 2) : 2 * threshold;
        if (refill && seconds > rearm) {
            lowSent(false);
        } else if (warning && !sent.low) {
            lowSent(true);
            triggers.fire(Id.of("garden.composter_running_low"), Map.of("minutes", seconds / 60, "limit", run.limit()));
            // The Garden card says it from now on until it is filled: the same in chat is once too often.
            if (settings.get(GARDEN_CARD) && hud.switchedOn(Id.of("garden.hud"))) alerts.sound(Alerts.Sound.BELL);
            else alert("Composter low on " + run.limit());
        }
    }

    /** For the two alerts that are off until the player turns them on. */
    private void asked(String title) {
        alerts.asked("minecraft:composter", title, 2);
        alerts.sound(Alerts.Sound.BELL);
    }

    private void alert(String title) {
        alerts.notice("minecraft:composter", title, 2);
        alerts.sound(Alerts.Sound.BELL);
    }
}
