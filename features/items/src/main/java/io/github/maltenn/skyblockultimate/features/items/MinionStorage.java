package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;

@RegisterFeature(id = "items.minion_storage")
public final class MinionStorage implements Feature {
    private static final String PREFIX = "items.minion_storage.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Boolean> XP_RATE = Setting.toggle(PREFIX + "xp_rate", true);
    public static final Setting<Double> ITEMS_PER_ACTION = Setting.number(PREFIX + "items_per_action", 0, 0, 64);
    public static final Setting<String> PRICE = Setting.choice(PREFIX + "price", "bazaar_sell",
            "bazaar_sell", "npc", "bazaar_buy");
    public static final Setting<Long> WINDOW = Setting.wholeNumber(PREFIX + "window_ms", 2500, 500, 10000);
    public static final Setting<Boolean> FULL_ALERT = Setting.toggle(PREFIX + "full_alert", false);

    static final ValueKey<Double> XP = ValueKey.of("items.minion_storage_xp", Double.class);
    static final ValueKey<String> SKILL = ValueKey.of("items.minion_storage_skill", String.class);
    static final ValueKey<Boolean> KNOWN = ValueKey.of("items.minion_storage_known", Boolean.class);
    static final ValueKey<Double> ACTIONS = ValueKey.of("items.minion_actions_per_hour", Double.class);
    static final ValueKey<Double> ITEMS = ValueKey.of("items.minion_items_per_hour", Double.class);
    static final ValueKey<Double> COINS = ValueKey.of("items.minion_coins_per_hour", Double.class);
    static final ValueKey<Long> MINUTES = ValueKey.of("items.minion_full_in_minutes", Long.class);
    static final ValueKey<Long> LEARNED = ValueKey.of("items.minion_xp_rates_learned", Long.class);
    static final ValueKey<Boolean> TURBO = ValueKey.of("mayor.perk.turbo_minions.active", Boolean.class);
    private static final Id LEARN_EVENT = Id.of("items.minion_xp_learned");
    private static final Id FULL_EVENT = Id.of("items.minion_storage_full");

    /** A chest seen longer ago may hold more by now, so the XP of a collection cannot be split. */
    private static final long FRESH = 60_000;

    private final XpRates rates = new XpRates();
    private static final AcrossWarps<Set<String>> ANNOUNCED = new AcrossWarps<>(HashSet::new);
    private Set<String> announced = new HashSet<>();
    private ValuePublisher<Double> xp, actions, items, coins;
    private ValuePublisher<Long> minutes, learned;
    private ValuePublisher<String> skill;
    private ValuePublisher<Boolean> known;
    private Id owner;
    private Settings settings;
    private Values values;
    private Prices prices;
    private Tracker tracker;
    private Triggers triggers;
    private Alerts alerts;
    private InstantSource clock;
    private MenuPanels panels;
    private Subscription panel, hover;
    private CollectWatch watch;
    private final MinionChests chests = new MinionChests();
    private MinionChests.Chest chest;
    private Recipes recipes;
    private final Map<String, RawForm> forms = new HashMap<>();
    private long catalogue;
    private Menu menu;
    private boolean open;
    private MinionStorageReading reading;
    private boolean identified;

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        recipes = context.service(Recipes.class);
        tracker = context.service(Trackers.class).tracker(owner);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        panels = context.service(MenuPanels.class);
        xp = context.own(values.publish(XP));
        skill = context.own(values.publish(SKILL));
        known = context.own(values.publish(KNOWN));
        actions = context.own(values.publish(ACTIONS));
        items = context.own(values.publish(ITEMS));
        coins = context.own(values.publish(COINS));
        minutes = context.own(values.publish(MINUTES));
        learned = context.own(values.publish(LEARNED));
        context.own(this::closeCards);
        watch = new CollectWatch(rates, settings.get(WINDOW));
        context.own(settings.onChange(WINDOW, millis -> {
            watch.window(millis);
            settle(clock.millis());
        }));
        for (Setting<?> setting : List.of(PANEL, HOVER, XP_RATE, ITEMS_PER_ACTION, PRICE, FULL_ALERT)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(values.observe(TURBO, ignored -> {
            if (menu != null) refresh();
        }));
        context.on(PricesUpdated.class, ignored -> {
            if (menu != null) refresh();
        });
        values.get(SkyblockValues.PROFILE_ID).ifPresent(id -> announced = ANNOUNCED.of(values, id));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            announced = id.map(profile -> ANNOUNCED.of(values, profile)).orElseGet(HashSet::new);
            reset(id.isPresent());
        }));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reset(false);
        });
        reset(values.get(SkyblockValues.PROFILE_ID).isPresent());
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> chests.clear()));
        context.on(EntityUsed.class, chests::use);
        context.on(BlockUsed.class, chests::use);
        context.on(MenuChanged.class, e -> read(e.menu().orElse(null)));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
        context.on(SkillXpGained.class, e -> {
            if (reading == null) return;
            long now = clock.millis();
            settle(now);
            watch.onXp(e.skill(), e.gained(), now);
        });
        context.scheduler().every(20, () -> {
            if (reading != null) settle(clock.millis());
        });
    }

    private void reset(boolean hasProfile) {
        identified = hasProfile;
        watch.onReading(null, 0);
        rates.restore(identified ? tracker.label("rates").orElse("") : "");
        if (identified) learned.set((long) rates.size());
        else learned.clear();
        watch.onReading(reading, clock.millis());
        refresh();
    }

    private RawForm form(String id) {
        if (catalogue != recipes.version()) {
            catalogue = recipes.version();
            forms.clear();
        }
        return forms.computeIfAbsent(id, item -> RawForm.of(recipes, item));
    }

    private boolean home() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("private_island"::equals).isPresent();
    }

    private void read(Menu next) {
        boolean follows = open;
        open = next != null;
        var inside = next == null || !home() ? null : chests.read(next, clock.millis()).orElse(null);
        if (inside != null || chest != null) {
            menu = inside == null ? null : next;
            chest = inside;
            if (inside != null) {
                refresh();
                return;
            }
            closeCards();
        }
        if (next == null || !next.type().equals("minion")) {
            if (menu == null) return;
            next = null;
        }
        if (menu == null) chests.minionOpened(clock.millis(), follows);
        var snapshot = next == null ? null : MinionStorageReading.read(next).orElse(null);
        long now = clock.millis();
        // On close only an already elapsed window is safe to settle. Drop unfinished samples.
        if (snapshot == null || watch.sameMinion(snapshot)) settle(now);
        menu = next;
        if (Objects.equals(reading, snapshot)) return;
        var own = chests.own(now);
        if (watch.onReading(snapshot, now, own.map(MinionChests.Chest::stored).orElse(Map.of()),
                !chests.unread(now) && own.filter(c -> now - c.at() > FRESH).isEmpty())) chests.collected();
        reading = snapshot;
        refresh();
    }

    private void settle(long now) {
        watch.settle(now).ifPresent(sample -> {
            if (!rates.learn(sample.id(), sample.skill(), sample.removed(), sample.xp())) return;
            if (identified) {
                tracker.setLabel("rates", rates.label());
                learned.set((long) rates.size());
            }
            refresh();
            triggers.fire(LEARN_EVENT, Map.of("item", sample.id(), "skill", sample.skill(),
                    "xp_per_item", rates.rate(sample.id()).orElseThrow().xpPerItem()));
        });
    }

    private OptionalDouble unitPrice(String id) {
        String source = settings.get(PRICE);
        if (source.equals("npc")) return prices.npcSell(id);
        var price = source.equals("bazaar_buy") ? prices.bazaarBuy(id) : prices.bazaarSell(id);
        return price.isPresent() ? price : prices.lowestBin(id);
    }

    private void refreshChest() {
        if (settings.get(PANEL)) {
            show(MinionStorageCard.chest(chest, rates.estimate(chest.stored(), this::form)));
        }
        hover(item -> item.skyblockId().filter(id -> !id.isBlank()));
    }

    private void show(Element card) {
        panel = panels.add(owner, contents -> contents.menu().filter(view -> view.equals(menu)).isPresent() ? card : Element.EMPTY);
    }

    private void hover(Function<MenuItem, Optional<String>> stack) {
        if (!settings.get(HOVER)) return;
        hover = panels.addHover(owner, (view, item, shift) -> view.equals(menu)
                ? stack.apply(item).map(id -> MinionStorageCard.hover(item, rates.rate(id, this::form)))
                        .orElse(Element.EMPTY) : Element.EMPTY);
    }

    private void closeCards() {
        if (panel != null) panel.close();
        if (hover != null) hover.close();
        panel = hover = null;
    }

    private void refresh() {
        closeCards();
        if (reading == null) {
            for (var publisher : List.of(xp, skill, known, actions, items, coins, minutes)) publisher.clear();
            if (chest != null) refreshChest();
            return;
        }
        long now = clock.millis();
        boolean turbo = values.get(TURBO).orElse(false);
        var table = MinionTable.find(reading.name());
        var product = table.map(MinionTable.Minion::product);
        // The menu's own numbers include every boost, so the table only stands in for missing ones.
        var stats = table.map(m -> m.stats(reading.tier())).orElse(MinionMenuReading.Stats.EMPTY);
        boolean plain = reading.actionSeconds().isEmpty() && stats.time().isPresent();
        var shown = new MinionStorageReading(reading.name(), reading.tier(), reading.stored(), reading.storedTotal(),
                reading.capacity().isPresent() ? reading.capacity() : stats.storage(),
                plain ? stats.time() : reading.actionSeconds());
        var main = shown.mainItem().or(() -> product);
        double units = main.flatMap(id -> product.map(raw -> form(id).per(form(raw)).orElse(1))).orElse(1.0);
        double yield = settings.get(ITEMS_PER_ACTION);
        if (yield <= 0) yield = product.map(ProductionEstimate::yield).orElse(1.0);
        var output = ProductionEstimate.of(shown, yield, turbo, reading.name().equals("Inferno Minion")
                ? ignored -> OptionalDouble.empty() : this::unitPrice, main, units);
        var beside = chests.own(now);
        var stored = new HashMap<>(reading.stored());
        beside.ifPresent(c -> c.stored().forEach((id, count) -> stored.merge(id, count, Long::sum)));
        var estimate = rates.estimate(stored, this::form);
        var mainRate = main.flatMap(id -> rates.rate(id, this::form));
        known.set(!stored.isEmpty() && estimate.exact() && !chests.unread(now));
        if (estimate.totals().isEmpty()) xp.clear();
        else xp.set(estimate.total());
        mainRate.map(XpRates.Rate::skill).or(() -> MinionSkills.skillOf(reading.name()))
                .or(() -> estimate.totals().keySet().stream().sorted().findFirst())
                .ifPresentOrElse(skill::set, skill::clear);
        if (output.actionsPerHour() > 0) {
            actions.set(output.actionsPerHour());
            items.set(output.itemsPerHour());
        } else {
            actions.clear();
            items.clear();
        }
        output.coinsPerHour().ifPresentOrElse(coins::set, coins::clear);
        if (reading.full()) minutes.set(0L);
        else if (output.hoursToFull().isPresent()) minutes.set(output.minutes());
        else minutes.clear();

        if (settings.get(PANEL)) {
            show(MinionStorageCard.panel(shown, estimate, output, mainRate.filter(r -> settings.get(XP_RATE)), units,
                    turbo, new MinionStorageCard.Around(product.filter(id -> stored.isEmpty())
                            .map(id -> ShoppingListBook.name(prices, id)), plain, beside, chests.unread(now))));
        }
        hover(MinionStorageReading::storageId);
        if (reading.full()) {
            String label = reading.name() + " " + Format.roman(reading.tier());
            if (announced.add(label)) {
                triggers.fire(FULL_EVENT, Map.of("minion", reading.name(), "tier", (long) reading.tier()));
                if (settings.get(FULL_ALERT)) alerts.line(label + " storage full", 3);
            }
        }
    }
}
