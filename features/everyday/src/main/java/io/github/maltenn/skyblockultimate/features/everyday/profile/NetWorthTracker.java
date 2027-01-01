package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileViewer.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import java.util.function.BooleanSupplier;

final class NetWorthTracker {
    static final Id CROSSED = Id.of("profile.networth_crossed");
    static final ValueKey<Long> TOTAL = ValueKey.of("profile.networth", Long.class);
    static final ValueKey<Long> SELL = ValueKey.of("profile.networth_sellable", Long.class);
    static final ValueKey<Long> BOUND = ValueKey.of("profile.networth_soulbound", Long.class);
    static final ValueKey<Long> COINS = ValueKey.of("profile.networth_coins", Long.class);
    static final ValueKey<Long> COUNT = ValueKey.of("profile.networth_categories", Long.class);
    static final ValueKey<Double> AGE = ValueKey.of("profile.networth_oldest_hours", Double.class);
    static final ValueKey<String> BEST = ValueKey.of("profile.networth_top", String.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of("profile.networth_card", Boolean.class);

    private final ValuePublisher<Long> total, sell, bound, coins, count;
    private final ValuePublisher<Double> age;
    private final ValuePublisher<String> best;
    private final ValuePublisher<Boolean> show;
    private final ValuePublisher<Long> stale;
    private static final ValueKey<Long> STALE_AGE = ValueKey.of("profile.networth_stale", Long.class);
    private final Values values;
    private final Tracker tracker;
    private final InstantSource clock;
    private final Prices prices;
    private ItemUpgrades costs;
    private final Triggers triggers;
    private final Runnable schedule, publish;
    final Settings settings;
    final NetWorthPrices pricer;
    private NetWorthBook book;
    NetWorth.Sheet sheet;
    private String key, mode;
    private boolean baseline = true, dirty, nameOnly;
    /** The highest step reached: taking armor off and on again reaches nothing new. */
    private long reached;

    NetWorthTracker(FeatureContext ctx, Tracker tracker, BooleanSupplier ready, Runnable schedule, Runnable publish) {
        this.tracker = tracker;
        this.schedule = schedule;
        this.publish = publish;
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        clock = ctx.service(InstantSource.class);
        prices = ctx.service(Prices.class);
        try {
            costs = ctx.service(ItemUpgrades.class);
        } catch (IllegalStateException unavailable) {
            // A catalogue is optional in replays.
        }
        triggers = ctx.service(Triggers.class);
        pricer = new NetWorthPrices(prices);
        total = ctx.own(values.publish(TOTAL));
        sell = ctx.own(values.publish(SELL));
        bound = ctx.own(values.publish(BOUND));
        coins = ctx.own(values.publish(COINS));
        count = ctx.own(values.publish(COUNT));
        age = ctx.own(values.publish(AGE));
        best = ctx.own(values.publish(BEST));
        show = ctx.own(values.publish(SHOW));
        stale = ctx.own(values.publish(STALE_AGE));
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder("everyday.networth").hiddenByDefault().name("Net worth")
                .placement(Placement.below(Id.of("everyday.auctions"), 4)).show(Show.WHEN_ACTIVE)
                .activity(TOTAL, SELL).content(r -> {
                    long amount = r.get(TOTAL).orElse(0L);
                    if (!r.get(SHOW).orElse(false) || amount <= 0) return Element.EMPTY;
                    var rows = new ArrayList<Element>();
                    rows.add(Ui.keyRow("Net worth", ProfilePages.shortCoins(amount)));
                    r.get(SELL).filter(v -> v > 0).ifPresent(v ->
                            rows.add(Ui.row("Sellable", ProfilePages.shortCoins(v), Tone.NEUTRAL)));
                    r.get(STALE_AGE).ifPresent(hours -> rows.add(Ui.row("Oldest", hours + " h ago", Tone.WARNING)));
                    return Ui.card(rows.toArray(Element[]::new));
                }).preview(SHOW, true).preview(TOTAL, 1240000000L).preview(SELL, 1100000000L).build()));
        ctx.own(ctx.service(MenuPanels.class).add(ctx.featureId(), contents -> {
            if (ready.getAsBoolean() && settings.get(NETWORTH) && contents.menu().isPresent()
                    && book.menu(contents, clock.millis())) changed(false);
            return Element.EMPTY;
        }));
        ctx.on(PricesUpdated.class, ignored -> {
            if (book != null && book.reprice()) {
                dirty = true;
                schedule.run();
            }
            reprice();
        });
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> baseline = true));
        ctx.own(values.observe(SkyblockValues.SERVER, ignored -> baseline = true));
        ctx.own(settings.onChange(UPGRADES, ignored -> reprice()));
        ctx.own(settings.onChange(PRICE, ignored -> reprice()));
        ctx.own(settings.onChange(NETWORTH, ignored -> { baseline = true; refreshChests(); reprice(); }));
        ctx.own(settings.onChange(CHESTS, ignored -> { refreshChests(); restep(); }));
        ctx.own(settings.onChange(MUSEUM, ignored -> restep()));
        ctx.own(settings.onChange(SOULBOUND, ignored -> restep()));
        ctx.own(settings.onChange(TOP, ignored -> compute(false)));
        ctx.own(settings.onChange(STALE, ignored -> {
            card();
            publish.run();
        }));
        ctx.own(settings.onChange(CARD, ignored -> card()));
        ctx.own(settings.onChange(STEP, ignored -> restep()));
    }

    /** @param nameOnly the ID is not known yet; another profile can have this name, so nothing is loaded or saved */
    void select(String key, boolean identifying, String mode, boolean nameOnly) {
        NetWorthBook early = book;
        this.nameOnly = nameOnly;
        this.key = "nw:" + key;
        this.mode = identifying && !this.mode.isBlank() ? this.mode : mode;
        book = NetWorthBook.load(prices, nameOnly ? "" : tracker.label(this.key).orElse(""));
        book.pricing(pricer);
        book.costs(costs);
        if (identifying) book.merge(early);
        dirty = identifying;
        sheet = null;
        baseline = true;
        clear();
        reprice();
    }

    private void refreshChests() {
        if (book != null) book.value("items.island_chest_stock",
                settings.get(CHESTS) ? values.get(IslandChestStock.STOCK).orElse(null) : null, clock.millis());
    }

    void save() {
        if (dirty && sheet != null && !nameOnly) {
            tracker.setLabel(key, book.save(sheet));
            dirty = false;
        }
    }

    private boolean rift() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("the_rift"::equals).isPresent();
    }

    void inventory(InventorySnapshot snapshot) {
        if (!settings.get(NETWORTH) || rift()) return;
        if (book.inventory(snapshot, clock.millis())) changed(false);
        else if (visible()) baseline = false;
    }

    void value(String id, Object value, boolean initial) {
        if (id.equals("skyblock.profile_mode") && value != null) {
            mode = value.toString();
            reprice();
            return;
        }
        if (!settings.get(NETWORTH) || (id.startsWith("skyblock.armor_") || id.equals("wardrobe.value")) && rift()) return;
        if (id.equals("items.island_chest_stock")) {
            // Every chest reading is an estimate, even the first one weeks into a session.
            // compute(false) advances reached without announcing a gain or masking the next real gain.
            if (settings.get(CHESTS) && book.value(id, value, clock.millis())) compute(false);
            return;
        }
        if (book.value(id, value, clock.millis())) {
            boolean estimate = id.startsWith("items.storage_") || id.equals("items.museum_value")
                    || id.equals("wardrobe.value") || id.equals("wardrobe.slot") || id.equals("foraging.box_value");
            changed(initial || estimate);
        }
    }

    private void changed(boolean silent) {
        dirty = true;
        boolean migration = book.healed();
        if (migration) baseline = true;
        compute(!silent);
        schedule.run();
    }

    private void reprice() {
        if (book == null) return;
        pricer.includeUpgrades(settings.get(UPGRADES));
        pricer.reset(settings.get(PRICE), mode);
        restep();
    }

    /** Other prices or settings: the new total is where the next step counts from. */
    private void restep() {
        reached = 0;
        compute(false);
    }

    boolean visible() { return settings.get(NETWORTH) && sheet != null && !sheet.parts().isEmpty(); }

    private void card() {
        if (visible() && settings.get(CARD) && sheet.total() > 0) {
            show.set(true);
            double hours = (clock.millis() - sheet.oldest()) / 3600000.0;
            if (hours > settings.get(STALE)) stale.set((long) hours);
            else stale.clear();
        } else {
            show.clear();
            stale.clear();
        }
    }

    long chestSeen(NetWorth.Stack stack) { return book.chestSeen(stack); }

    String name(NetWorth.Stack s) {
        return s.name() == null ? prices.nameForId(s.key()).orElse(s.key()) : s.name();
    }

    private void clear() {
        total.clear();
        sell.clear();
        bound.clear();
        coins.clear();
        count.clear();
        age.clear();
        best.clear();
        stale.clear();
        show.clear();
    }

    private void compute(boolean movement) {
        if (book == null) return;
        if (settings.get(NETWORTH)) sheet = NetWorth.compute(book.holdings(), pricer,
                settings.get(MUSEUM), settings.get(SOULBOUND), settings.get(TOP).intValue());
        if (!visible()) {
            clear();
            baseline = true;
        } else {
            boolean priced = sheet.parts().stream().anyMatch(part -> part.value() > 0 || part.lumpOnly());
            if (priced) {
                total.set(sheet.total());
                sell.set(sheet.sellable());
                bound.set(sheet.soulbound());
            } else {
                total.clear();
                sell.clear();
                bound.clear();
            }
            if (sheet.parts().stream().anyMatch(p -> p.category() == NetWorth.Category.BANK
                    || p.category() == NetWorth.Category.PURSE)) coins.set(sheet.coins());
            else coins.clear();
            count.set((long) sheet.parts().size());
            age.set(Math.max(0, clock.millis() - sheet.oldest()) / 3600000.0);
            sheet.best().map(this::name).ifPresentOrElse(best::set, best::clear);
            card();
            long step = settings.get(STEP);
            long level = step > 0 ? sheet.total() / step : 0;
            if (movement && !baseline && level > reached) {
                triggers.fire(CROSSED, Map.of("total", sheet.total(), "threshold", level * step));
            }
            reached = baseline ? level : Math.max(reached, level);
            if (movement && priced) baseline = false;
        }
        publish.run();
    }
}
