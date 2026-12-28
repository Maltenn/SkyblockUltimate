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
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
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
    public static final Setting<Boolean> PAYBACK = Setting.toggle(PREFIX + "payback", true);
    public static final Setting<Double> ITEMS_PER_ACTION = Setting.number(PREFIX + "items_per_action", 0, 0, 64);
    /** {@code auto} is instant sell, and NPC where the shared item values are (Ironman, Stranded, Bingo). */
    public static final Setting<String> PRICE = Setting.choice(PREFIX + "price", "auto",
            "auto", "bazaar_sell", "npc", "bazaar_buy");
    public static final Setting<Long> WINDOW = Setting.wholeNumber(PREFIX + "window_ms", 2500, 500, 10000);
    public static final Setting<Boolean> FULL_ALERT = Setting.toggle(PREFIX + "full_alert", false);

    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", false);
    public static final Setting<Boolean> LABEL_NAME = Setting.toggle(PREFIX + "label_name", false).more().onlyIf(LABELS);
    public static final Setting<Long> LABEL_RANGE = Setting.wholeNumber(PREFIX + "label_range", 24, 4, 48).more().onlyIf(LABELS);

    /** Of the player's minions that were opened: how many can fill up, how many are full by now, seconds to the next. */
    static final ValueKey<Long> FILLING = ValueKey.of("items.minions_known", Long.class);
    static final ValueKey<Long> FULL = ValueKey.of("items.minions_full", Long.class);
    static final ValueKey<Long> NEXT_FULL = ValueKey.of("items.minions_next_full_seconds", Long.class);
    static final ValueKey<Double> XP = ValueKey.of("items.minion_storage_xp", Double.class);
    /** With the table's share, so apart from what was learned: a rule on the learned XP never fires on a guess. */
    static final ValueKey<Double> ESTIMATE = ValueKey.of("items.minion_storage_xp_estimate", Double.class);
    static final ValueKey<String> SKILL = ValueKey.of("items.minion_storage_skill", String.class);
    static final ValueKey<Boolean> KNOWN = ValueKey.of("items.minion_storage_known", Boolean.class);
    static final ValueKey<Double> ACTIONS = ValueKey.of("items.minion_actions_per_hour", Double.class);
    static final ValueKey<Double> ITEMS = ValueKey.of("items.minion_items_per_hour", Double.class);
    static final ValueKey<Double> COINS = ValueKey.of("items.minion_coins_per_hour", Double.class);
    static final ValueKey<Double> PAYBACK_DAYS = ValueKey.of("items.minion_payback_days", Double.class);
    static final ValueKey<Long> MINUTES = ValueKey.of("items.minion_full_in_minutes", Long.class);
    static final ValueKey<Long> LEARNED = ValueKey.of("items.minion_xp_rates_learned", Long.class);
    static final ValueKey<Boolean> TURBO = ValueKey.of("mayor.perk.turbo_minions.active", Boolean.class);
    static final ValueKey<Boolean> MOAR_SKILLZ = ValueKey.of("mayor.perk.moar_skillz.active", Boolean.class);
    /** Derpy's perk gives 50% more skill XP (docs/game/islands-events-mayors.md). */
    private static final double SKILLZ = 1.5;
    private static final Id LEARN_EVENT = Id.of("items.minion_xp_learned");
    private static final Id FULL_EVENT = Id.of("items.minion_storage_full");

    /** A chest seen longer ago may hold more by now, so the XP of a collection cannot be split. */
    private static final long FRESH = 60_000;

    private final XpRates rates = new XpRates();
    private static final AcrossWarps<Set<String>> ANNOUNCED = new AcrossWarps<>(HashSet::new);
    private Set<String> announced = new HashSet<>();
    private ValuePublisher<Double> xp, estimated, actions, items, coins, payback;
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
    /** Every tier at full price, kept until prices or recipes change. */
    private MinionUpgrades upgrades;
    private long upgradeCatalogue;
    private Valuation upgradeValuation;
    private final Map<String, RawForm> forms = new HashMap<>();
    private long catalogue;
    private Menu menu;
    private boolean open;
    private MinionStorageReading reading;
    private boolean identified;
    private long readAt, heldCoins = PlacedMinion.NONE;
    private MinionLabels labels;
    private ValuePublisher<Long> filling, full, nextFull;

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
        estimated = context.own(values.publish(ESTIMATE));
        skill = context.own(values.publish(SKILL));
        known = context.own(values.publish(KNOWN));
        actions = context.own(values.publish(ACTIONS));
        items = context.own(values.publish(ITEMS));
        coins = context.own(values.publish(COINS));
        payback = context.own(values.publish(PAYBACK_DAYS));
        minutes = context.own(values.publish(MINUTES));
        learned = context.own(values.publish(LEARNED));
        context.own(this::closeCards);
        labels = new MinionLabels(context, tracker);
        filling = context.own(values.publish(FILLING));
        full = context.own(values.publish(FULL));
        nextFull = context.own(values.publish(NEXT_FULL));
        watch = new CollectWatch(rates, settings.get(WINDOW));
        context.own(settings.onChange(WINDOW, millis -> {
            watch.window(millis);
            settle(clock.millis());
        }));
        for (Setting<?> setting : List.of(PANEL, HOVER, XP_RATE, PAYBACK, ITEMS_PER_ACTION, PRICE, FULL_ALERT)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        for (var perk : List.of(TURBO, MOAR_SKILLZ)) {
            context.own(values.observe(perk, ignored -> {
                if (menu != null) refresh();
            }));
        }
        for (var tax : List.of(BazaarTax.PERCENT, AuctionFees.CLAIM_PERCENT)) {
            context.own(values.observe(tax, ignored -> {
                if (menu != null) refresh();
            }));
        }
        context.own(settings.onChange(MinionHelper.PRICE, ignored -> {
            upgrades = null;
            refresh();
        }));
        context.on(PricesUpdated.class, ignored -> {
            upgrades = null;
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
            fullness();
        });
    }

    private void fullness() {
        var now = labels.fullness();
        if (now.known() == 0) {
            filling.clear();
            full.clear();
        } else {
            filling.set(now.known());
            full.set(now.full());
        }
        // Whole minutes, so nothing that shows it is rebuilt every second.
        if (now.nextAt() == 0) nextFull.clear();
        else nextFull.set(Math.ceilDiv(now.nextAt() - clock.millis(), 60_000L) * 60);
    }

    private void reset(boolean hasProfile) {
        identified = hasProfile;
        labels.profile(hasProfile);
        fullness();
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

    /** From the player's own collections, and 0 for what gives no XP. */
    private Optional<XpRates.Rate> learnedRate(String id) {
        return rates.rate(id, this::form).or(() -> MinionXpTable.find(id).filter(r -> r.xpPerItem() == 0));
    }

    /** The player's own rate, else the table's. */
    private Optional<XpRates.Rate> rate(String id) {
        return learnedRate(id).or(() -> MinionXpTable.find(id).map(r -> values.get(MOAR_SKILLZ).orElse(false)
                ? new XpRates.Rate(r.skill(), r.xpPerItem() * SKILLZ, r.samples()) : r));
    }

    private boolean home() {
        return Islands.own(values, "private_island");
    }

    private void read(Menu next) {
        boolean follows = open;
        open = next != null;
        if (!open) labels.closed();
        var inside = next == null || !home() ? null : chests.read(next, clock.millis()).orElse(null);
        if (inside != null || chest != null) {
            menu = inside == null ? null : next;
            chest = inside;
            if (inside != null) {
                labels.chest(chests.corner(), inside);
                refresh();
                return;
            }
            closeCards();
        }
        if (next == null || !next.type().equals("minion")) {
            if (menu == null) return;
            next = null;
        }
        if (menu == null && next != null) {
            chests.minionOpened(clock.millis(), follows);
            labels.opened(follows);
        }
        var snapshot = next == null ? null : MinionStorageReading.read(next).orElse(null);
        long now = clock.millis();
        // On close only an already elapsed window is safe to settle. Drop unfinished samples.
        if (snapshot == null || watch.sameMinion(snapshot)) settle(now);
        // An empty minion reads the same before and after its slots arrive.
        boolean arrived = menu != null && menu.items().isEmpty() && next != null && !next.items().isEmpty();
        menu = next;
        long coins = next == null ? PlacedMinion.NONE : MinionStorageReading.heldCoins(next);
        boolean paid = coins != heldCoins;
        heldCoins = coins;
        if (Objects.equals(reading, snapshot)) {
            if ((paid || arrived) && reading != null) {
                readAt = now;
                refresh();
            }
            return;
        }
        var own = chests.own(now);
        if (watch.onReading(snapshot, now, own.map(MinionChests.Chest::stored).orElse(Map.of()),
                !chests.unread(now) && own.filter(c -> now - c.at() > FRESH).isEmpty())) {
            chests.collected();
            labels.collected(!watch.byHand());
        }
        reading = snapshot;
        readAt = now;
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
        if (source.equals("npc") || source.equals("auto") && prices.valuation() == Valuation.NPC) {
            var npc = prices.npcSell(id);
            return npc.orElse(0) > 0 ? npc : OptionalDouble.empty();
        }
        var price = source.equals("bazaar_buy") ? prices.bazaarBuy(id) : prices.bazaarSell(id);
        return price.isPresent() ? price : prices.lowestBin(id);
    }

    /** What one brings once it is sold. A payback decides, so the Bazaar's tax or the Auction House's fees come off. */
    private OptionalDouble netPrice(String id) {
        var price = unitPrice(id);
        String source = settings.get(PRICE);
        if (price.isEmpty() || source.equals("npc") || source.equals("auto") && prices.valuation() == Valuation.NPC) {
            return price;
        }
        var fees = SaleFees.of(values);
        boolean bazaar = (source.equals("bazaar_buy") ? prices.bazaarBuy(id) : prices.bazaarSell(id)).isPresent();
        return OptionalDouble.of(bazaar ? fees.afterBazaar(price.getAsDouble()) : fees.afterBin(price.getAsDouble()));
    }

    private Optional<MinionPayback> payback(MinionTable.Minion minion, OptionalDouble coinsPerHour, double seconds,
                                            boolean turbo) {
        if (!settings.get(PAYBACK) || coinsPerHour.isEmpty()) return Optional.empty();
        if (upgrades == null || upgradeCatalogue != recipes.version() || upgradeValuation != prices.valuation()) {
            upgradeValuation = prices.valuation();
            upgradeCatalogue = recipes.version();
            upgrades = new MinionUpgrades(recipes, prices, settings.get(MinionHelper.PRICE), MinionStock.none(prices));
        }
        long placed = values.get(MinionHelper.PLACED).orElse(0L);
        // A mayor's double output lasts five days, not until the tier has paid for itself.
        double hourly = coinsPerHour.getAsDouble() / (turbo ? 2 : 1);
        // One more minion starts without this one's fuel and upgrades, so at the tier's own speed.
        double share = Math.min(1, seconds / minion.stats(reading.tier()).time().orElse(seconds));
        boolean room = placed > 0 && placed < values.get(MinionHelper.SLOTS).orElse(0L);
        return Optional.ofNullable(MinionPayback.of(minion, reading.tier(), hourly,
                room ? OptionalDouble.of(hourly * share) : OptionalDouble.empty(), upgrades));
    }

    /** An Enchanted Lava Bucket never burns out and adds 25% of the tier's own speed (its item lore). */
    private Optional<MinionStorageCard.Fuel> fuel(MinionTable.Minion minion, OptionalDouble coinsPerHour, double seconds,
                                                  boolean turbo) {
        if (!settings.get(PAYBACK) || coinsPerHour.orElse(0) <= 0 || prices.valuation() == Valuation.NPC
                || minion.name().equals("Inferno Minion") || !MinionStorageReading.noFuel(menu)) return Optional.empty();
        double cost = prices.bazaarBuy("ENCHANTED_LAVA_BUCKET").orElse(0);
        if (cost <= 0) return Optional.empty();
        double share = Math.min(1, seconds / minion.stats(reading.tier()).time().orElse(seconds));
        double perDay = 24 * 0.25 * share * coinsPerHour.getAsDouble() / (turbo ? 2 : 1);
        // A bucket that needs more than a year is no advice.
        return perDay > 0 && cost / perDay <= 365 ? Optional.of(new MinionStorageCard.Fuel(perDay, cost / perDay))
                : Optional.empty();
    }

    private void refreshChest() {
        if (settings.get(PANEL)) {
            show(MinionStorageCard.chest(chest, XpRates.estimateWith(chest.stored(), this::rate)));
        }
        hover(item -> item.skyblockId().filter(id -> !id.isBlank()));
    }

    private void show(Element card) {
        panel = panels.add(owner, contents -> contents.menu().filter(view -> view.equals(menu)).isPresent() ? card : Element.EMPTY);
    }

    private void hover(Function<MenuItem, Optional<String>> stack) {
        if (!settings.get(HOVER)) return;
        hover = panels.addHover(owner, (view, item, shift) -> view.equals(menu)
                ? stack.apply(item).map(id -> MinionStorageCard.hover(item, rate(id)))
                        .orElse(Element.EMPTY) : Element.EMPTY);
    }

    private void closeCards() {
        if (panel != null) panel.close();
        if (hover != null) hover.close();
        panel = hover = null;
    }

    private static void publish(ValuePublisher<Double> value, XpRates.Estimate xp) {
        if (xp.totals().isEmpty()) value.clear();
        else value.set(xp.total());
    }

    /** One item cannot stand for what an Inferno Minion makes, so only a learned rate shows there. */
    private boolean hourly(XpRates.Rate rate) {
        return settings.get(XP_RATE) && rate.xpPerItem() > 0
                && !(rate.base() && reading.name().equals("Inferno Minion"));
    }

    private void refresh() {
        closeCards();
        if (reading == null) {
            for (var publisher : List.of(xp, estimated, skill, known, actions, items, coins, payback, minutes)) publisher.clear();
            if (chest != null) refreshChest();
            return;
        }
        long now = clock.millis();
        boolean turbo = values.get(TURBO).orElse(false);
        var table = MinionTable.find(reading.name());
        var product = table.filter(m -> m.harvest() > 0).map(MinionTable.Minion::product);
        // The menu's own numbers include every boost, so the table only stands in for missing ones.
        var stats = table.map(m -> m.stats(reading.tier())).orElse(MinionMenuReading.Stats.EMPTY);
        boolean plain = reading.actionSeconds().isEmpty() && stats.time().isPresent();
        var shown = new MinionStorageReading(reading.name(), reading.tier(), reading.stored(), reading.storedTotal(),
                reading.capacity().isPresent() ? reading.capacity() : stats.storage(),
                plain ? stats.time() : reading.actionSeconds());
        var main = shown.mainItem().or(() -> product);
        double units = main.flatMap(id -> product.map(raw -> form(id).per(form(raw)).orElse(1))).orElse(1.0);
        double yield = settings.get(ITEMS_PER_ACTION);
        if (yield <= 0) yield = table.map(MinionTable.Minion::harvest).orElse(1.0);
        var alone = ProductionEstimate.of(shown, yield, turbo, reading.name().equals("Inferno Minion")
                ? ignored -> OptionalDouble.empty() : this::unitPrice, main, units);
        var family = product.or(() -> main).map(this::form);
        var others = ProductionEstimate.INSTEAD.contains(reading.name()) || family.isEmpty() ? Map.<String, Double>of()
                : ProductionEstimate.beside(reading.stored(), id -> form(id).per(family.get()));
        double mainItems = alone.itemsPerHour();
        var output = alone.with(others, this::unitPrice);
        var beside = chests.own(now);
        var stored = new HashMap<>(reading.stored());
        beside.ifPresent(c -> c.stored().forEach((id, count) -> stored.merge(id, count, Long::sum)));
        var estimate = XpRates.estimateWith(stored, this::rate);
        var own = XpRates.estimateWith(stored, this::learnedRate);
        var mainRate = main.flatMap(this::rate);
        known.set(!own.totals().isEmpty() && own.exact() && !chests.unread(now));
        publish(xp, own);
        publish(estimated, estimate);
        mainRate.filter(r -> !r.base()).map(XpRates.Rate::skill).or(() -> MinionSkills.skillOf(reading.name()))
                .or(() -> mainRate.map(XpRates.Rate::skill))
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
        // The Coins row counts the items at their price. What decides (a tier, a bucket) counts what a sale leaves.
        var net = ProductionEstimate.of(shown, yield, turbo, reading.name().equals("Inferno Minion")
                ? ignored -> OptionalDouble.empty() : this::netPrice, main, units).with(others, this::netPrice).coinsPerHour();
        boolean taxed = net.isPresent() && net.getAsDouble() < output.coinsPerHour().orElse(0);
        var next = table.flatMap(m -> payback(m, net, shown.actionSeconds().orElse(0), turbo));
        next.map(MinionPayback::days).filter(OptionalDouble::isPresent)
                .ifPresentOrElse(d -> payback.set(d.getAsDouble()), payback::clear);
        if (reading.full()) minutes.set(0L);
        else if (output.hoursToFull().isPresent()) minutes.set(output.minutes());
        else minutes.clear();

        // Before the slots arrive the minion only looks empty.
        if (!menu.items().isEmpty()) {
            labels.read(shown, output, units, readAt, beside.orElse(null), heldCoins);
        }

        if (settings.get(PANEL)) {
            show(MinionStorageCard.panel(shown, estimate, output, mainRate.filter(this::hourly), units,
                    turbo, new MinionStorageCard.Around(product.filter(id -> stored.isEmpty())
                            .map(id -> ShoppingListBook.name(prices, id)), plain, beside, chests.unread(now),
                            mainRate.isEmpty(), mainItems, next,
                            table.flatMap(m -> fuel(m, net, shown.actionSeconds().orElse(0), turbo)), taxed)));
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
